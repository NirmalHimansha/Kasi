package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CreditCardDetailEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanInstallmentEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.AccountRepository
import com.example.data.repository.CategoryRepository
import com.example.data.repository.CreditCardRepository
import com.example.data.repository.DebtRepository
import com.example.data.repository.LoanRepository
import com.example.data.repository.TransactionRepository
import com.example.domain.calculator.BalanceCalculator
import com.example.domain.calculator.CreditCardSummary
import com.example.domain.calculator.DashboardMetrics
import com.example.domain.calculator.ObligationCalculator
import com.example.domain.calculator.UpcomingDueItem
import com.example.domain.model.AccountType
import com.example.domain.model.CurrencyCode
import com.example.domain.util.MonthBoundaryHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class DashboardUiState(
    val isLoading: Boolean = true,
    val preferences: AppPreferences = AppPreferences(),
    val yearMonth: YearMonth = YearMonth.now(),
    val metrics: DashboardMetrics? = null,
    val creditCards: List<CreditCardSummary> = emptyList(),
    val upcomingDueItems: List<UpcomingDueItem> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val accountsById: Map<Long, AccountEntity> = emptyMap(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
    val hasAnyAccounts: Boolean = false
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
    transactionRepository: TransactionRepository,
    creditCardRepository: CreditCardRepository,
    loanRepository: LoanRepository,
    debtRepository: DebtRepository,
    private val settingsDataStore: SettingsDataStore,
    private val zoneId: ZoneId
) : ViewModel() {

    private val coreFlow = combine(
        accountRepository.allAccounts,
        categoryRepository.allCategories,
        transactionRepository.allTransactions,
        settingsDataStore.preferencesFlow
    ) { accounts, categories, transactions, prefs ->
        CoreDashboardInputs(accounts, categories, transactions, prefs)
    }

    private val obligationFlow = combine(
        creditCardRepository.allDetails,
        loanRepository.allLoans,
        loanRepository.allInstallments,
        debtRepository.allDebts
    ) { cardDetails, loans, installments, debts ->
        ObligationDashboardInputs(cardDetails, loans, installments, debts)
    }

    val uiState: StateFlow<DashboardUiState> = combine(coreFlow, obligationFlow) { core, obl ->
        val currentMonth = MonthBoundaryHelper.currentYearMonth(zoneId = zoneId)
        val today = LocalDate.now(zoneId)
        val instByLoan = obl.installments.groupBy { it.loanId }
        val loanSummaries = obl.loans.map { loan ->
            ObligationCalculator.computeLoanSummary(loan, instByLoan[loan.id].orEmpty(), core.transactions)
        }
        val debtSummaries = obl.debts.map { debt ->
            ObligationCalculator.computeDebtSummary(debt, core.transactions)
        }
        val detailsByAcc = obl.cardDetails.associateBy { it.accountId }
        val cardSummaries = core.accounts
            .filter { it.type == AccountType.CREDIT_CARD && !it.isArchived }
            .map { acc ->
                ObligationCalculator.computeCreditCardSummary(
                    account = acc,
                    detail = detailsByAcc[acc.id],
                    transactions = core.transactions,
                    loanSummaries = loanSummaries,
                    today = today
                )
            }
        val (owedToMe, iOwe) = ObligationCalculator.computeDashboardObligations(
            loanSummaries = loanSummaries,
            debtSummaries = debtSummaries,
            displayCurrency = core.prefs.displayCurrency,
            manualUsdToLkrRateScaled = core.prefs.manualUsdToLkrRateScaled
        )
        val metrics = BalanceCalculator.computeDashboardMetrics(
            accounts = core.accounts,
            transactions = core.transactions,
            categories = core.categories,
            yearMonth = currentMonth,
            displayCurrency = core.prefs.displayCurrency,
            manualUsdToLkrRateScaled = core.prefs.manualUsdToLkrRateScaled,
            owedToMeCents = owedToMe,
            iOweCents = iOwe,
            zoneId = zoneId
        )
        val upcoming = ObligationCalculator.computeUpcomingDueItems(
            loanSummaries = loanSummaries,
            debtSummaries = debtSummaries,
            creditCards = cardSummaries,
            today = today
        )
        DashboardUiState(
            isLoading = false,
            preferences = core.prefs,
            yearMonth = currentMonth,
            metrics = metrics,
            creditCards = cardSummaries,
            upcomingDueItems = upcoming,
            recentTransactions = core.transactions.take(6),
            accountsById = core.accounts.associateBy { it.id },
            categoriesById = core.categories.associateBy { it.id },
            hasAnyAccounts = core.accounts.isNotEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun toggleHideBalances() {
        viewModelScope.launch {
            settingsDataStore.toggleHideBalances()
        }
    }

    fun toggleDisplayCurrency() {
        viewModelScope.launch {
            val current = uiState.value.preferences.displayCurrency
            val next = if (current == CurrencyCode.LKR) CurrencyCode.USD else CurrencyCode.LKR
            settingsDataStore.setDisplayCurrency(next)
        }
    }

    private data class CoreDashboardInputs(
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val transactions: List<TransactionEntity>,
        val prefs: AppPreferences
    )

    private data class ObligationDashboardInputs(
        val cardDetails: List<CreditCardDetailEntity>,
        val loans: List<LoanEntity>,
        val installments: List<LoanInstallmentEntity>,
        val debts: List<DebtEntity>
    )
}
