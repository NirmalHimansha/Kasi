package com.example.domain.calculator

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.MonthBoundaryHelper
import java.time.YearMonth
import java.time.ZoneId

data class AccountBalance(
    val account: AccountEntity,
    val balanceCents: Long,
    val balanceInDisplayCurrencyCents: Long,
    val transactionCount: Int
)

data class CategorySpending(
    val categoryId: Long,
    val categoryName: String,
    val colorHex: Long,
    val iconKey: String,
    val amountCents: Long,
    val percentage: Float
)

data class MonthlySummary(
    val yearMonth: YearMonth,
    val incomeCents: Long,
    val expenseCents: Long,
    val netCents: Long,
    val categoryBreakdown: List<CategorySpending>
)

data class DashboardMetrics(
    val totalBalanceCents: Long,
    val owedToMeCents: Long,
    val iOweCents: Long,
    val netWorthCents: Long,
    val accountBalances: List<AccountBalance>,
    val monthlySummary: MonthlySummary
)

object BalanceCalculator {

    /**
     * Derives the native-currency balance for a single account purely from opening balance
     * plus every ledger transaction touching it where affectsAccount == true.
     *
     * Credit card accounts naturally represent debt as a negative balance.
     */
    fun computeAccountBalanceCents(
        account: AccountEntity,
        transactions: List<TransactionEntity>
    ): Long {
        var balance = account.openingBalanceCents
        for (tx in transactions) {
            if (!tx.affectsAccount) continue
            when (tx.type) {
                TransactionType.INCOME,
                TransactionType.LOAN_DISBURSEMENT,
                TransactionType.DEBT_BORROWED,
                TransactionType.DEBT_REPAY_IN -> {
                    if (tx.accountId == account.id) {
                        balance += tx.amountCents
                    }
                }
                TransactionType.EXPENSE,
                TransactionType.FEE,
                TransactionType.LOAN_PRINCIPAL,
                TransactionType.LOAN_INTEREST,
                TransactionType.DEBT_LENT,
                TransactionType.DEBT_REPAY_OUT -> {
                    if (tx.accountId == account.id) {
                        balance -= tx.amountCents
                    }
                }
                TransactionType.TRANSFER -> {
                    if (tx.accountId == account.id) {
                        balance -= tx.amountCents
                    }
                    if (tx.toAccountId == account.id) {
                        balance += (tx.toAmountCents ?: tx.amountCents)
                    }
                }
            }
        }
        return balance
    }

    fun computeAllAccountBalances(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        displayCurrency: CurrencyCode,
        manualUsdToLkrRateScaled: Long
    ): List<AccountBalance> {
        return accounts.map { account ->
            val nativeBalance = computeAccountBalanceCents(account, transactions)
            val converted = MoneyFormatter.convert(
                amountCents = nativeBalance,
                from = account.currency,
                to = displayCurrency,
                usdToLkrRateScaled = manualUsdToLkrRateScaled
            )
            val txCount = transactions.count { it.accountId == account.id || it.toAccountId == account.id }
            AccountBalance(
                account = account,
                balanceCents = nativeBalance,
                balanceInDisplayCurrencyCents = converted,
                transactionCount = txCount
            )
        }
    }

    /**
     * Converts a single transaction amount into [displayCurrency] for historical reports / monthly totals.
     * Uses the rate stored on the USD transaction at entry time (fxRateScaled), falling back to
     * [fallbackUsdToLkrRateScaled] only if missing.
     */
    fun convertForReport(
        tx: TransactionEntity,
        displayCurrency: CurrencyCode,
        fallbackUsdToLkrRateScaled: Long
    ): Long {
        val rate = tx.fxRateScaled ?: fallbackUsdToLkrRateScaled
        return MoneyFormatter.convert(
            amountCents = tx.amountCents,
            from = tx.currency,
            to = displayCurrency,
            usdToLkrRateScaled = rate
        )
    }

    fun computeMonthlySummary(
        yearMonth: YearMonth,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        displayCurrency: CurrencyCode,
        fallbackUsdToLkrRateScaled: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MonthlySummary {
        val range = MonthBoundaryHelper.monthRange(yearMonth, zoneId)
        val inMonth = transactions.filter { it.timestamp >= range.startInclusive && it.timestamp < range.endExclusive }
        val categoryMap = categories.associateBy { it.id }

        var income = 0L
        var expense = 0L
        val expenseByRootCategory = mutableMapOf<Long, Long>()

        for (tx in inMonth) {
            when {
                tx.type.countsAsIncomeReport -> {
                    income += convertForReport(tx, displayCurrency, fallbackUsdToLkrRateScaled)
                }
                tx.type.countsAsExpenseReport -> {
                    val amount = convertForReport(tx, displayCurrency, fallbackUsdToLkrRateScaled)
                    expense += amount
                    val rawCat = tx.categoryId?.let { categoryMap[it] }
                    val rootCatId = rawCat?.parentId ?: rawCat?.id ?: -1L
                    expenseByRootCategory[rootCatId] = (expenseByRootCategory[rootCatId] ?: 0L) + amount
                }
            }
        }

        val breakdown = expenseByRootCategory.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .map { (catId, amount) ->
                val cat = categoryMap[catId]
                val pct = if (expense > 0L) amount.toFloat() / expense.toFloat() else 0f
                CategorySpending(
                    categoryId = catId,
                    categoryName = cat?.name ?: "Other",
                    colorHex = cat?.colorHex ?: 0xFF9CA3AF,
                    iconKey = cat?.iconKey ?: "category",
                    amountCents = amount,
                    percentage = pct
                )
            }

        return MonthlySummary(
            yearMonth = yearMonth,
            incomeCents = income,
            expenseCents = expense,
            netCents = income - expense,
            categoryBreakdown = breakdown
        )
    }

    fun computeDashboardMetrics(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        yearMonth: YearMonth,
        displayCurrency: CurrencyCode,
        manualUsdToLkrRateScaled: Long,
        owedToMeCents: Long = 0L,
        iOweCents: Long = 0L,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DashboardMetrics {
        val activeAccounts = accounts.filter { !it.isArchived }
        val balances = computeAllAccountBalances(
            accounts = activeAccounts,
            transactions = transactions,
            displayCurrency = displayCurrency,
            manualUsdToLkrRateScaled = manualUsdToLkrRateScaled
        )
        val totalBalance = balances
            .filter { it.account.includeInTotal }
            .sumOf { it.balanceInDisplayCurrencyCents }
        val netWorth = totalBalance + owedToMeCents - iOweCents
        val summary = computeMonthlySummary(
            yearMonth = yearMonth,
            transactions = transactions,
            categories = categories,
            displayCurrency = displayCurrency,
            fallbackUsdToLkrRateScaled = manualUsdToLkrRateScaled,
            zoneId = zoneId
        )
        return DashboardMetrics(
            totalBalanceCents = totalBalance,
            owedToMeCents = owedToMeCents,
            iOweCents = iOweCents,
            netWorthCents = netWorth,
            accountBalances = balances,
            monthlySummary = summary
        )
    }
}
