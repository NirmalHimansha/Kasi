package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CreditCardDetailEntity
import com.example.data.local.entity.DebtDirection
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.InterestMethod
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanInstallmentEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.AccountRepository
import com.example.data.repository.CreditCardRepository
import com.example.data.repository.DebtRepository
import com.example.data.repository.LoanRepository
import com.example.data.repository.TransactionRepository
import com.example.domain.calculator.CreditCardSummary
import com.example.domain.calculator.DebtSummary
import com.example.domain.calculator.ExtraPaymentMode
import com.example.domain.calculator.LoanSummary
import com.example.domain.calculator.ObligationCalculator
import com.example.domain.calculator.PersonDebtGroup
import com.example.domain.model.AccountType
import com.example.domain.model.CurrencyCode
import com.example.domain.util.MoneyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class LoansUiState(
    val isLoading: Boolean = true,
    val activeLoans: List<LoanSummary> = emptyList(),
    val closedLoans: List<LoanSummary> = emptyList(),
    val installmentsByLoan: Map<Long, List<LoanInstallmentEntity>> = emptyMap(),
    val transactionsByLoan: Map<Long, List<TransactionEntity>> = emptyMap(),
    val activeAccounts: List<AccountEntity> = emptyList(),
    val creditCardAccounts: List<AccountEntity> = emptyList(),
    val totalRemainingCents: Long = 0L,
    val totalPaidPrincipalCents: Long = 0L,
    val totalPaidInterestCents: Long = 0L,
    val preferences: AppPreferences = AppPreferences()
)

@HiltViewModel
class LoansViewModel @Inject constructor(
    private val loanRepository: LoanRepository,
    accountRepository: AccountRepository,
    transactionRepository: TransactionRepository,
    settingsDataStore: SettingsDataStore,
    private val zoneId: ZoneId
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<LoansUiState> = combine(
        loanRepository.allLoans,
        loanRepository.allInstallments,
        accountRepository.allAccounts,
        transactionRepository.allTransactions,
        settingsDataStore.preferencesFlow
    ) { loans, installments, accounts, transactions, prefs ->
        val instByLoan = installments.groupBy { it.loanId }
        val txByLoan = transactions.filter { it.loanId != null }.groupBy { it.loanId!! }
        val summaries = loans.map { loan ->
            ObligationCalculator.computeLoanSummary(
                loan = loan,
                installments = instByLoan[loan.id].orEmpty(),
                transactions = txByLoan[loan.id].orEmpty()
            )
        }
        val active = summaries.filter { !it.loan.isClosed }
        val closed = summaries.filter { it.loan.isClosed }
        val totalRem = active.sumOf {
            MoneyFormatter.convert(it.remainingPrincipalCents, it.loan.currency, prefs.displayCurrency, prefs.manualUsdToLkrRateScaled)
        }
        val totalPaidP = summaries.sumOf {
            MoneyFormatter.convert(it.paidPrincipalCents, it.loan.currency, prefs.displayCurrency, prefs.manualUsdToLkrRateScaled)
        }
        val totalPaidI = summaries.sumOf {
            MoneyFormatter.convert(it.paidInterestCents, it.loan.currency, prefs.displayCurrency, prefs.manualUsdToLkrRateScaled)
        }
        val activeAccs = accounts.filter { !it.isArchived }
        LoansUiState(
            isLoading = false,
            activeLoans = active,
            closedLoans = closed,
            installmentsByLoan = instByLoan,
            transactionsByLoan = txByLoan,
            activeAccounts = activeAccs,
            creditCardAccounts = activeAccs.filter { it.type == AccountType.CREDIT_CARD },
            totalRemainingCents = totalRem,
            totalPaidPrincipalCents = totalPaidP,
            totalPaidInterestCents = totalPaidI,
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LoansUiState()
    )

    fun createLoan(
        lenderName: String,
        currency: CurrencyCode,
        principalCents: Long,
        annualRateBps: Int,
        method: InterestMethod,
        termMonths: Int,
        startDateEpochDay: Long,
        installmentCents: Long,
        dueDay: Int,
        disbursementAccountId: Long?,
        linkedCardAccountId: Long?,
        isExistingOpening: Boolean,
        openingOutstandingCents: Long,
        note: String,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            if (lenderName.isBlank() || principalCents <= 0L || termMonths <= 0) {
                _messages.emit("Enter lender, principal, and term")
                return@launch
            }
            val fxRate = if (currency == CurrencyCode.USD) {
                uiState.value.preferences.manualUsdToLkrRateScaled
            } else null
            val id = loanRepository.createLoan(
                lenderName = lenderName,
                currency = currency,
                principalCents = principalCents,
                annualRateBps = annualRateBps,
                method = method,
                termMonths = termMonths,
                startDateEpochDay = startDateEpochDay,
                installmentCents = installmentCents,
                dueDay = dueDay,
                disbursementAccountId = disbursementAccountId,
                linkedCardAccountId = linkedCardAccountId,
                isExistingOpening = isExistingOpening,
                openingOutstandingCents = openingOutstandingCents,
                note = note,
                fxRateScaled = fxRate,
                zoneId = zoneId
            )
            _messages.emit("Loan added with schedule")
            onCreated(id)
        }
    }

    fun updateInstallment(installment: LoanInstallmentEntity, principalCents: Long, interestCents: Long) {
        viewModelScope.launch {
            loanRepository.updateInstallment(
                installment.copy(principalCents = principalCents.coerceAtLeast(0L), interestCents = interestCents.coerceAtLeast(0L))
            )
            _messages.emit("Installment #${installment.installmentNumber} updated")
        }
    }

    fun recordPayment(
        loan: LoanEntity,
        payFromAccountId: Long,
        principalCents: Long,
        interestCents: Long,
        feeCents: Long,
        installmentToMarkPaid: LoanInstallmentEntity?,
        isExtraPayment: Boolean,
        extraPaymentMode: ExtraPaymentMode,
        note: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            if (principalCents <= 0L && interestCents <= 0L && feeCents <= 0L) {
                _messages.emit("Enter a payment amount")
                return@launch
            }
            val fxRate = if (loan.currency == CurrencyCode.USD) {
                uiState.value.preferences.manualUsdToLkrRateScaled
            } else null
            loanRepository.recordLoanPayment(
                loan = loan,
                payFromAccountId = payFromAccountId,
                principalCents = principalCents,
                interestCents = interestCents,
                feeCents = feeCents,
                installmentToMarkPaid = installmentToMarkPaid,
                isExtraPayment = isExtraPayment,
                extraPaymentMode = extraPaymentMode,
                fxRateScaled = fxRate,
                timestamp = System.currentTimeMillis(),
                note = note
            )
            _messages.emit(if (isExtraPayment) "Extra payment recorded" else "Loan payment recorded")
            onDone()
        }
    }

    fun toggleClosed(loan: LoanEntity) {
        viewModelScope.launch {
            loanRepository.toggleLoanClosed(loan)
        }
    }
}

data class DebtsUiState(
    val isLoading: Boolean = true,
    val personGroups: List<PersonDebtGroup> = emptyList(),
    val allDebts: List<DebtSummary> = emptyList(),
    val transactionsByDebt: Map<Long, List<TransactionEntity>> = emptyMap(),
    val activeAccounts: List<AccountEntity> = emptyList(),
    val totalOwedToMeCents: Long = 0L,
    val totalIOweCents: Long = 0L,
    val preferences: AppPreferences = AppPreferences()
)

@HiltViewModel
class DebtsViewModel @Inject constructor(
    private val debtRepository: DebtRepository,
    accountRepository: AccountRepository,
    transactionRepository: TransactionRepository,
    settingsDataStore: SettingsDataStore,
    private val zoneId: ZoneId
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<DebtsUiState> = combine(
        debtRepository.allDebts,
        accountRepository.allAccounts,
        transactionRepository.allTransactions,
        settingsDataStore.preferencesFlow
    ) { debts, accounts, transactions, prefs ->
        val txByDebt = transactions.filter { it.debtId != null }.groupBy { it.debtId!! }
        val summaries = debts.map { debt ->
            ObligationCalculator.computeDebtSummary(debt, txByDebt[debt.id].orEmpty())
        }
        val groups = ObligationCalculator.groupDebtsByPerson(
            summaries = summaries,
            displayCurrency = prefs.displayCurrency,
            manualUsdToLkrRateScaled = prefs.manualUsdToLkrRateScaled
        )
        val owedToMe = groups.sumOf { it.totalLentRemainingCents }
        val iOwe = groups.sumOf { it.totalBorrowedRemainingCents }
        DebtsUiState(
            isLoading = false,
            personGroups = groups,
            allDebts = summaries,
            transactionsByDebt = txByDebt,
            activeAccounts = accounts.filter { !it.isArchived },
            totalOwedToMeCents = owedToMe,
            totalIOweCents = iOwe,
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DebtsUiState()
    )

    fun createDebt(
        personName: String,
        direction: DebtDirection,
        currency: CurrencyCode,
        amountCents: Long,
        accountId: Long?,
        dateEpochDay: Long,
        dueDateEpochDay: Long?,
        isExistingOpening: Boolean,
        note: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            if (personName.isBlank() || amountCents <= 0L) {
                _messages.emit("Enter person name and amount")
                return@launch
            }
            val fxRate = if (currency == CurrencyCode.USD) {
                uiState.value.preferences.manualUsdToLkrRateScaled
            } else null
            debtRepository.createDebt(
                personName = personName,
                direction = direction,
                currency = currency,
                amountCents = amountCents,
                accountId = accountId,
                dateEpochDay = dateEpochDay,
                dueDateEpochDay = dueDateEpochDay,
                isExistingOpening = isExistingOpening,
                note = note,
                fxRateScaled = fxRate,
                zoneId = zoneId
            )
            _messages.emit(if (direction == DebtDirection.LENT) "Recorded money lent" else "Recorded money borrowed")
            onDone()
        }
    }

    fun recordRepayment(
        debt: DebtEntity,
        accountId: Long,
        amountCents: Long,
        note: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            if (amountCents <= 0L) {
                _messages.emit("Enter a repayment amount")
                return@launch
            }
            val fxRate = if (debt.currency == CurrencyCode.USD) {
                uiState.value.preferences.manualUsdToLkrRateScaled
            } else null
            debtRepository.recordRepayment(
                debt = debt,
                accountId = accountId,
                amountCents = amountCents,
                fxRateScaled = fxRate,
                timestamp = System.currentTimeMillis(),
                note = note
            )
            _messages.emit("Repayment recorded")
            onDone()
        }
    }

    fun writeOff(summary: DebtSummary) {
        viewModelScope.launch {
            debtRepository.writeOff(summary.debt, summary.remainingCents)
            _messages.emit("Written off remaining balance for ${summary.debt.personName}")
        }
    }
}

data class CreditCardsUiState(
    val isLoading: Boolean = true,
    val cards: List<CreditCardSummary> = emptyList(),
    val paymentAccounts: List<AccountEntity> = emptyList(),
    val linkedLoansByCard: Map<Long, List<LoanSummary>> = emptyMap(),
    val transactionsByAccount: Map<Long, List<TransactionEntity>> = emptyMap(),
    val totalDebtCents: Long = 0L,
    val totalLimitCents: Long = 0L,
    val preferences: AppPreferences = AppPreferences()
)

@HiltViewModel
class CreditCardsViewModel @Inject constructor(
    private val creditCardRepository: CreditCardRepository,
    accountRepository: AccountRepository,
    loanRepository: LoanRepository,
    transactionRepository: TransactionRepository,
    settingsDataStore: SettingsDataStore,
    private val zoneId: ZoneId
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<CreditCardsUiState> = combine(
        accountRepository.allAccounts,
        creditCardRepository.allDetails,
        loanRepository.allLoans,
        loanRepository.allInstallments,
        transactionRepository.allTransactions,
        settingsDataStore.preferencesFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val accounts = values[0] as List<AccountEntity>
        @Suppress("UNCHECKED_CAST")
        val details = values[1] as List<CreditCardDetailEntity>
        @Suppress("UNCHECKED_CAST")
        val loans = values[2] as List<LoanEntity>
        @Suppress("UNCHECKED_CAST")
        val installments = values[3] as List<LoanInstallmentEntity>
        @Suppress("UNCHECKED_CAST")
        val transactions = values[4] as List<TransactionEntity>
        val prefs = values[5] as AppPreferences

        val detailsByAcc = details.associateBy { it.accountId }
        val instByLoan = installments.groupBy { it.loanId }
        val loanSummaries = loans.map {
            ObligationCalculator.computeLoanSummary(it, instByLoan[it.id].orEmpty(), transactions)
        }
        val today = LocalDate.now(zoneId)
        val cardAccounts = accounts.filter { it.type == AccountType.CREDIT_CARD && !it.isArchived }
        val cardSummaries = cardAccounts.map { acc ->
            ObligationCalculator.computeCreditCardSummary(
                account = acc,
                detail = detailsByAcc[acc.id],
                transactions = transactions,
                loanSummaries = loanSummaries,
                today = today
            )
        }
        val linkedByCard = loanSummaries.filter { it.loan.linkedCardAccountId != null }
            .groupBy { it.loan.linkedCardAccountId!! }
        val txByAcc = transactions.groupBy { it.accountId }
        val totalDebt = cardSummaries.sumOf {
            MoneyFormatter.convert(it.debtCents, it.account.currency, prefs.displayCurrency, prefs.manualUsdToLkrRateScaled)
        }
        val totalLimit = cardSummaries.sumOf {
            MoneyFormatter.convert(it.creditLimitCents, it.account.currency, prefs.displayCurrency, prefs.manualUsdToLkrRateScaled)
        }
        CreditCardsUiState(
            isLoading = false,
            cards = cardSummaries,
            paymentAccounts = accounts.filter { !it.isArchived && it.type != AccountType.CREDIT_CARD },
            linkedLoansByCard = linkedByCard,
            transactionsByAccount = txByAcc,
            totalDebtCents = totalDebt,
            totalLimitCents = totalLimit,
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CreditCardsUiState()
    )

    fun saveCardDetail(
        accountId: Long,
        creditLimitCents: Long,
        statementDay: Int,
        dueDay: Int,
        minPaymentBps: Int,
        defaultPaymentAccountId: Long?,
        issuerName: String,
        lastFourDigits: String,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            creditCardRepository.saveDetail(
                CreditCardDetailEntity(
                    accountId = accountId,
                    creditLimitCents = creditLimitCents.coerceAtLeast(0L),
                    statementDay = statementDay.coerceIn(1, 28),
                    dueDay = dueDay.coerceIn(1, 28),
                    minPaymentBps = minPaymentBps.coerceIn(100, 10_000),
                    defaultPaymentAccountId = defaultPaymentAccountId,
                    issuerName = issuerName.trim(),
                    lastFourDigits = lastFourDigits.filter { it.isDigit() }.take(4)
                )
            )
            _messages.emit("Credit card details saved")
            onSaved()
        }
    }

    fun payCard(
        fromAccount: AccountEntity,
        cardAccount: AccountEntity,
        amountCents: Long,
        feeCents: Long,
        note: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            if (amountCents <= 0L) {
                _messages.emit("Enter a payment amount")
                return@launch
            }
            val rate = uiState.value.preferences.manualUsdToLkrRateScaled
            val toAmount = MoneyFormatter.convert(amountCents, fromAccount.currency, cardAccount.currency, rate)
            val storedFx = if (fromAccount.currency == CurrencyCode.USD || cardAccount.currency == CurrencyCode.USD) rate else null
            creditCardRepository.recordCardPayment(
                fromAccountId = fromAccount.id,
                cardAccountId = cardAccount.id,
                fromCurrency = fromAccount.currency,
                amountCents = amountCents,
                toAmountCents = toAmount,
                feeCents = feeCents,
                fxRateScaled = storedFx,
                timestamp = System.currentTimeMillis(),
                note = note
            )
            _messages.emit("Payment sent to ${cardAccount.name}")
            onDone()
        }
    }
}
