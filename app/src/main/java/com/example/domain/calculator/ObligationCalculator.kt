package com.example.domain.calculator

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CreditCardDetailEntity
import com.example.data.local.entity.DebtDirection
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtStatus
import com.example.data.local.entity.InstallmentStatus
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanInstallmentEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.AccountType
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.domain.util.MoneyFormatter
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max

data class CreditCardSummary(
    val account: AccountEntity,
    val detail: CreditCardDetailEntity?,
    val balanceCents: Long, // negative = debt owed on card
    val debtCents: Long,    // positive magnitude of owed debt
    val creditLimitCents: Long,
    val availableCreditCents: Long,
    val utilizationRatio: Float,
    val estimatedMinDueCents: Long,
    val nextDueDate: LocalDate?,
    val activeEppCount: Int,
    val activeEppRemainingCents: Long
)

data class LoanSummary(
    val loan: LoanEntity,
    val startingBalanceCents: Long,
    val paidPrincipalCents: Long,
    val paidInterestCents: Long,
    val remainingPrincipalCents: Long,
    val totalScheduledInterestCents: Long,
    val progress: Float,
    val nextInstallment: LoanInstallmentEntity?,
    val remainingInstallmentsCount: Int
)

data class DebtSummary(
    val debt: DebtEntity,
    val repaidCents: Long,
    val remainingCents: Long,
    val progress: Float
)

data class PersonDebtGroup(
    val personName: String,
    val totalLentRemainingCents: Long,     // in display currency
    val totalBorrowedRemainingCents: Long, // in display currency
    val netCents: Long,                    // positive = they owe me, negative = I owe them
    val items: List<DebtSummary>
)

data class UpcomingDueItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val dueDate: LocalDate,
    val amountCents: Long,
    val currency: CurrencyCode,
    val kind: UpcomingDueKind,
    val referenceId: Long
)

enum class UpcomingDueKind {
    LOAN_INSTALLMENT,
    DEBT_LENT,
    DEBT_BORROWED,
    CREDIT_CARD_DUE
}

object ObligationCalculator {

    fun computeCreditCardSummary(
        account: AccountEntity,
        detail: CreditCardDetailEntity?,
        transactions: List<TransactionEntity>,
        loanSummaries: List<LoanSummary>,
        today: LocalDate = LocalDate.now()
    ): CreditCardSummary {
        val balance = BalanceCalculator.computeAccountBalanceCents(account, transactions)
        val debt = if (balance < 0L) -balance else 0L
        val limit = detail?.creditLimitCents ?: 0L
        val linkedEpps = loanSummaries.filter { it.loan.linkedCardAccountId == account.id && !it.loan.isClosed }
        val eppRemaining = linkedEpps.sumOf { it.remainingPrincipalCents }
        val committed = debt + eppRemaining
        val available = if (limit > 0L) max(0L, limit - committed) else 0L
        val utilization = if (limit > 0L) (committed.toFloat() / limit.toFloat()).coerceIn(0f, 1.5f) else 0f
        val minDue = if (debt > 0L && detail != null) {
            (debt * detail.minPaymentBps) / 10_000L
        } else 0L
        val nextDue = detail?.let { nextOccurrenceOfDay(it.dueDay, today) }

        return CreditCardSummary(
            account = account,
            detail = detail,
            balanceCents = balance,
            debtCents = debt,
            creditLimitCents = limit,
            availableCreditCents = available,
            utilizationRatio = utilization,
            estimatedMinDueCents = minDue,
            nextDueDate = nextDue,
            activeEppCount = linkedEpps.size,
            activeEppRemainingCents = eppRemaining
        )
    }

    fun computeLoanSummary(
        loan: LoanEntity,
        installments: List<LoanInstallmentEntity>,
        transactions: List<TransactionEntity>
    ): LoanSummary {
        val startingBalance = if (loan.isExistingOpening && loan.openingOutstandingCents > 0L) {
            loan.openingOutstandingCents
        } else {
            loan.principalCents
        }
        val loanTxs = transactions.filter { it.loanId == loan.id }
        val paidPrincipal = loanTxs.filter { it.type == TransactionType.LOAN_PRINCIPAL }.sumOf { it.amountCents }
        val paidInterest = loanTxs.filter { it.type == TransactionType.LOAN_INTEREST }.sumOf { it.amountCents }
        val remainingPrincipal = (startingBalance - paidPrincipal).coerceAtLeast(0L)
        val totalScheduledInterest = installments.sumOf { it.interestCents }
        val progress = if (startingBalance > 0L) {
            (paidPrincipal.toFloat() / startingBalance.toFloat()).coerceIn(0f, 1f)
        } else 1f
        val pending = installments.filter { it.status == InstallmentStatus.PENDING || it.status == InstallmentStatus.PARTIAL }
            .sortedBy { it.dueDateEpochDay }

        return LoanSummary(
            loan = loan,
            startingBalanceCents = startingBalance,
            paidPrincipalCents = paidPrincipal,
            paidInterestCents = paidInterest,
            remainingPrincipalCents = remainingPrincipal,
            totalScheduledInterestCents = totalScheduledInterest,
            progress = progress,
            nextInstallment = pending.firstOrNull(),
            remainingInstallmentsCount = pending.size
        )
    }

    fun computeDebtSummary(
        debt: DebtEntity,
        transactions: List<TransactionEntity>
    ): DebtSummary {
        val debtTxs = transactions.filter { it.debtId == debt.id }
        val repaid = when (debt.direction) {
            DebtDirection.LENT -> debtTxs.filter { it.type == TransactionType.DEBT_REPAY_IN }.sumOf { it.amountCents }
            DebtDirection.BORROWED -> debtTxs.filter { it.type == TransactionType.DEBT_REPAY_OUT }.sumOf { it.amountCents }
        }
        val remaining = (debt.amountCents - repaid - debt.writeOffCents).coerceAtLeast(0L)
        val progress = if (debt.amountCents > 0L) {
            ((repaid + debt.writeOffCents).toFloat() / debt.amountCents.toFloat()).coerceIn(0f, 1f)
        } else 1f
        return DebtSummary(
            debt = debt,
            repaidCents = repaid,
            remainingCents = remaining,
            progress = progress
        )
    }

    fun groupDebtsByPerson(
        summaries: List<DebtSummary>,
        displayCurrency: CurrencyCode,
        manualUsdToLkrRateScaled: Long
    ): List<PersonDebtGroup> {
        return summaries
            .groupBy { it.debt.personName.trim() }
            .entries
            .map { (person, list) ->
                val lentRem = list
                    .filter { it.debt.direction == DebtDirection.LENT && it.debt.status == DebtStatus.OPEN }
                    .sumOf {
                        MoneyFormatter.convert(it.remainingCents, it.debt.currency, displayCurrency, manualUsdToLkrRateScaled)
                    }
                val borrowedRem = list
                    .filter { it.debt.direction == DebtDirection.BORROWED && it.debt.status == DebtStatus.OPEN }
                    .sumOf {
                        MoneyFormatter.convert(it.remainingCents, it.debt.currency, displayCurrency, manualUsdToLkrRateScaled)
                    }
                PersonDebtGroup(
                    personName = person,
                    totalLentRemainingCents = lentRem,
                    totalBorrowedRemainingCents = borrowedRem,
                    netCents = lentRem - borrowedRem,
                    items = list.sortedByDescending { it.debt.dateEpochDay }
                )
            }
            .sortedByDescending { kotlin.math.abs(it.netCents) }
    }

    /**
     * Computes Dashboard "Owed to me" and "I owe" strictly excluding regular credit card
     * revolving balances (since CC negative balances are already subtracted in totalBalanceCents).
     * Active non-card loans + open personal borrowings = I owe.
     * Note: credit card EPP plans linked to a card also represent future principal to repay.
     */
    fun computeDashboardObligations(
        loanSummaries: List<LoanSummary>,
        debtSummaries: List<DebtSummary>,
        displayCurrency: CurrencyCode,
        manualUsdToLkrRateScaled: Long
    ): Pair<Long, Long> {
        val owedToMe = debtSummaries
            .filter { it.debt.direction == DebtDirection.LENT && it.debt.status == DebtStatus.OPEN }
            .sumOf {
                MoneyFormatter.convert(it.remainingCents, it.debt.currency, displayCurrency, manualUsdToLkrRateScaled)
            }

        val borrowed = debtSummaries
            .filter { it.debt.direction == DebtDirection.BORROWED && it.debt.status == DebtStatus.OPEN }
            .sumOf {
                MoneyFormatter.convert(it.remainingCents, it.debt.currency, displayCurrency, manualUsdToLkrRateScaled)
            }

        val openLoans = loanSummaries
            .filter { !it.loan.isClosed }
            .sumOf {
                MoneyFormatter.convert(it.remainingPrincipalCents, it.loan.currency, displayCurrency, manualUsdToLkrRateScaled)
            }

        return owedToMe to (openLoans + borrowed)
    }

    fun computeUpcomingDueItems(
        loanSummaries: List<LoanSummary>,
        debtSummaries: List<DebtSummary>,
        creditCards: List<CreditCardSummary>,
        today: LocalDate = LocalDate.now(),
        horizonDays: Long = 35L
    ): List<UpcomingDueItem> {
        val limitDate = today.plusDays(horizonDays)
        val items = mutableListOf<UpcomingDueItem>()

        loanSummaries.filter { !it.loan.isClosed }.forEach { ls ->
            val next = ls.nextInstallment ?: return@forEach
            val due = LocalDate.ofEpochDay(next.dueDateEpochDay)
            if (!due.isAfter(limitDate)) {
                items.add(
                    UpcomingDueItem(
                        id = "loan_${ls.loan.id}_${next.id}",
                        title = ls.loan.lenderName,
                        subtitle = "Installment #${next.installmentNumber}",
                        dueDate = due,
                        amountCents = next.principalCents + next.interestCents,
                        currency = ls.loan.currency,
                        kind = UpcomingDueKind.LOAN_INSTALLMENT,
                        referenceId = ls.loan.id
                    )
                )
            }
        }

        debtSummaries
            .filter { it.debt.status == DebtStatus.OPEN && it.remainingCents > 0L && it.debt.dueDateEpochDay != null }
            .forEach { ds ->
                val due = LocalDate.ofEpochDay(ds.debt.dueDateEpochDay!!)
                if (!due.isAfter(limitDate)) {
                    items.add(
                        UpcomingDueItem(
                            id = "debt_${ds.debt.id}",
                            title = ds.debt.personName,
                            subtitle = if (ds.debt.direction == DebtDirection.LENT) "Due to you" else "You owe",
                            dueDate = due,
                            amountCents = ds.remainingCents,
                            currency = ds.debt.currency,
                            kind = if (ds.debt.direction == DebtDirection.LENT) UpcomingDueKind.DEBT_LENT else UpcomingDueKind.DEBT_BORROWED,
                            referenceId = ds.debt.id
                        )
                    )
                }
            }

        creditCards
            .filter { it.account.type == AccountType.CREDIT_CARD && !it.account.isArchived && it.debtCents > 0L && it.nextDueDate != null }
            .forEach { cc ->
                val due = cc.nextDueDate!!
                if (!due.isAfter(limitDate)) {
                    items.add(
                        UpcomingDueItem(
                            id = "cc_${cc.account.id}",
                            title = cc.account.name,
                            subtitle = "Credit card payment due",
                            dueDate = due,
                            amountCents = cc.debtCents,
                            currency = cc.account.currency,
                            kind = UpcomingDueKind.CREDIT_CARD_DUE,
                            referenceId = cc.account.id
                        )
                    )
                }
            }

        return items.sortedBy { it.dueDate }
    }

    fun nextOccurrenceOfDay(dayOfMonth: Int, today: LocalDate = LocalDate.now()): LocalDate {
        val safeDay = dayOfMonth.coerceIn(1, 28)
        val currentYm = YearMonth.from(today)
        val thisMonthDate = currentYm.atDay(safeDay.coerceAtMost(currentYm.lengthOfMonth()))
        return if (!thisMonthDate.isBefore(today)) {
            thisMonthDate
        } else {
            val nextYm = currentYm.plusMonths(1)
            nextYm.atDay(safeDay.coerceAtMost(nextYm.lengthOfMonth()))
        }
    }
}
