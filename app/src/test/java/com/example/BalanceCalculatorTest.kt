package com.example

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.calculator.BalanceCalculator
import com.example.domain.model.AccountType
import com.example.domain.model.CategoryKind
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.domain.util.MonthBoundaryHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class BalanceCalculatorTest {

    private val colombo = MonthBoundaryHelper.COLOMBO_ZONE
    private val dec2026 = YearMonth.of(2026, 12)
    private val midDec = dec2026.atDay(15).atTime(10, 0).atZone(colombo).toInstant().toEpochMilli()

    private val foodCat = CategoryEntity(id = 1, name = "Food", kind = CategoryKind.EXPENSE, colorHex = 0xFFF59E0B, iconKey = "restaurant")
    private val lunchSubCat = CategoryEntity(id = 2, name = "Lunch", parentId = 1, kind = CategoryKind.EXPENSE, colorHex = 0xFFF59E0B, iconKey = "restaurant")
    private val salaryCat = CategoryEntity(id = 3, name = "Salary", kind = CategoryKind.INCOME, colorHex = 0xFF22C55E, iconKey = "payments")

    @Test
    fun `credit card debt and excluded accounts compute total correctly`() {
        val wallet = AccountEntity(id = 1, name = "Wallet", type = AccountType.CASH, currency = CurrencyCode.LKR, openingBalanceCents = 100_000L, colorHex = 0xFF22C55E, iconKey = "wallet")
        val card = AccountEntity(id = 2, name = "Visa", type = AccountType.CREDIT_CARD, currency = CurrencyCode.LKR, openingBalanceCents = -25_000L, colorHex = 0xFFF87171, iconKey = "credit_card")
        val secretSavings = AccountEntity(id = 3, name = "FD", type = AccountType.SAVINGS, currency = CurrencyCode.LKR, openingBalanceCents = 500_000L, colorHex = 0xFF38BDF8, iconKey = "savings", includeInTotal = false)
        val archived = AccountEntity(id = 4, name = "Old", type = AccountType.BANK, currency = CurrencyCode.LKR, openingBalanceCents = 999_999L, colorHex = 0xFF9CA3AF, iconKey = "bank", isArchived = true)

        val txs = listOf(
            TransactionEntity(id = 1, type = TransactionType.INCOME, amountCents = 50_000L, currency = CurrencyCode.LKR, accountId = 1, categoryId = 3, timestamp = midDec),
            TransactionEntity(id = 2, type = TransactionType.EXPENSE, amountCents = 15_000L, currency = CurrencyCode.LKR, accountId = 2, categoryId = 2, timestamp = midDec)
        )

        val metrics = BalanceCalculator.computeDashboardMetrics(
            accounts = listOf(wallet, card, secretSavings, archived),
            transactions = txs,
            categories = listOf(foodCat, lunchSubCat, salaryCat),
            yearMonth = dec2026,
            displayCurrency = CurrencyCode.LKR,
            manualUsdToLkrRateScaled = 3_000_000L,
            zoneId = colombo
        )

        // Wallet = 1000 + 500 = 1500.00; Card = -250 - 150 = -400.00; Total = 1100.00
        assertEquals(150_000L, metrics.accountBalances.first { it.account.id == 1L }.balanceCents)
        assertEquals(-40_000L, metrics.accountBalances.first { it.account.id == 2L }.balanceCents)
        assertEquals(110_000L, metrics.totalBalanceCents)
        assertEquals(110_000L, metrics.netWorthCents)

        // Subcategory Lunch (150.00) rolls up into parent Food
        assertEquals(1, metrics.monthlySummary.categoryBreakdown.size)
        assertEquals("Food", metrics.monthlySummary.categoryBreakdown.first().categoryName)
        assertEquals(15_000L, metrics.monthlySummary.categoryBreakdown.first().amountCents)
    }

    @Test
    fun `transfers never count as income or expense`() {
        val bank = AccountEntity(id = 1, name = "Bank", type = AccountType.BANK, currency = CurrencyCode.LKR, openingBalanceCents = 500_000L, colorHex = 0xFF38BDF8, iconKey = "bank")
        val cash = AccountEntity(id = 2, name = "Cash", type = AccountType.CASH, currency = CurrencyCode.LKR, openingBalanceCents = 10_000L, colorHex = 0xFF22C55E, iconKey = "wallet")
        val txs = listOf(
            TransactionEntity(id = 1, type = TransactionType.TRANSFER, amountCents = 100_000L, currency = CurrencyCode.LKR, accountId = 1, toAccountId = 2, toAmountCents = 100_000L, timestamp = midDec)
        )

        val metrics = BalanceCalculator.computeDashboardMetrics(
            accounts = listOf(bank, cash),
            transactions = txs,
            categories = emptyList(),
            yearMonth = dec2026,
            displayCurrency = CurrencyCode.LKR,
            manualUsdToLkrRateScaled = 3_000_000L,
            zoneId = colombo
        )

        assertEquals(400_000L, metrics.accountBalances.first { it.account.id == 1L }.balanceCents)
        assertEquals(110_000L, metrics.accountBalances.first { it.account.id == 2L }.balanceCents)
        assertEquals(510_000L, metrics.totalBalanceCents)
        assertEquals(0L, metrics.monthlySummary.incomeCents)
        assertEquals(0L, metrics.monthlySummary.expenseCents)
    }

    @Test
    fun `dashboard uses manual FX rate while monthly report uses stored transaction rate`() {
        val usdAcc = AccountEntity(id = 1, name = "USD", type = AccountType.SAVINGS, currency = CurrencyCode.USD, openingBalanceCents = 10_000L, colorHex = 0xFF2DD4BF, iconKey = "savings") // $100
        val txs = listOf(
            // Earned $100 when rate was 290.00 LKR/USD
            TransactionEntity(id = 1, type = TransactionType.INCOME, amountCents = 10_000L, currency = CurrencyCode.USD, fxRateScaled = 2_900_000L, accountId = 1, categoryId = 3, timestamp = midDec)
        )

        // Manual rate is now 310.00 LKR/USD
        val metrics = BalanceCalculator.computeDashboardMetrics(
            accounts = listOf(usdAcc),
            transactions = txs,
            categories = listOf(salaryCat),
            yearMonth = dec2026,
            displayCurrency = CurrencyCode.LKR,
            manualUsdToLkrRateScaled = 3_100_000L,
            zoneId = colombo
        )

        // Balance = $200 * 310 = 62,000.00 LKR
        assertEquals(6_200_000L, metrics.totalBalanceCents)
        // Report income = $100 * 290 (stored rate) = 29,000.00 LKR
        assertEquals(2_900_000L, metrics.monthlySummary.incomeCents)
    }
}
