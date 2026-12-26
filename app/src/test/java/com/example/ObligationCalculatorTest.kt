package com.example

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CreditCardDetailEntity
import com.example.data.local.entity.DebtDirection
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtStatus
import com.example.data.local.entity.InterestMethod
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.calculator.BalanceCalculator
import com.example.domain.calculator.ObligationCalculator
import com.example.domain.model.AccountType
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ObligationCalculatorTest {

    @Test
    fun `credit card utilization includes debt plus linked EPP and computes min due`() {
        val card = AccountEntity(
            id = 10,
            name = "Commercial Visa",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.LKR,
            openingBalanceCents = -2_000_000L, // Rs. 20,000 debt
            colorHex = 0xFFF5A623,
            iconKey = "credit_card"
        )
        val detail = CreditCardDetailEntity(
            accountId = 10,
            creditLimitCents = 10_000_000L, // Rs. 100,000 limit
            statementDay = 15,
            dueDay = 5,
            minPaymentBps = 500 // 5%
        )
        val eppLoan = LoanEntity(
            id = 1,
            lenderName = "Laptop EPP",
            currency = CurrencyCode.LKR,
            principalCents = 3_000_000L, // Rs. 30,000 EPP remaining
            annualRateBps = 0,
            method = InterestMethod.REDUCING,
            termMonths = 12,
            startDateEpochDay = LocalDate.of(2026, 1, 1).toEpochDay(),
            installmentCents = 250_000L,
            dueDay = 5,
            linkedCardAccountId = 10
        )
        val loanSummary = ObligationCalculator.computeLoanSummary(eppLoan, emptyList(), emptyList())
        val ccSummary = ObligationCalculator.computeCreditCardSummary(
            account = card,
            detail = detail,
            transactions = emptyList(),
            loanSummaries = listOf(loanSummary),
            today = LocalDate.of(2026, 12, 10)
        )

        assertEquals(2_000_000L, ccSummary.debtCents)
        assertEquals(5_000_000L, ccSummary.availableCreditCents) // 100k - (20k + 30k)
        assertEquals(0.5f, ccSummary.utilizationRatio, 0.001f)
        assertEquals(100_000L, ccSummary.estimatedMinDueCents) // 5% of 20k = 1,000
        assertEquals(LocalDate.of(2027, 1, 5), ccSummary.nextDueDate)
    }

    @Test
    fun `partial debt repayments and write off update remaining accurately`() {
        val debt = DebtEntity(
            id = 7,
            personName = "Kasun",
            direction = DebtDirection.LENT,
            currency = CurrencyCode.LKR,
            amountCents = 1_000_000L, // Rs. 10,000
            dateEpochDay = LocalDate.of(2026, 11, 1).toEpochDay(),
            writeOffCents = 200_000L, // Rs. 2,000 written off
            status = DebtStatus.OPEN
        )
        val txs = listOf(
            TransactionEntity(id = 1, type = TransactionType.DEBT_REPAY_IN, amountCents = 300_000L, currency = CurrencyCode.LKR, accountId = 1, debtId = 7, timestamp = 1L)
        )
        val summary = ObligationCalculator.computeDebtSummary(debt, txs)
        assertEquals(300_000L, summary.repaidCents)
        assertEquals(500_000L, summary.remainingCents) // 10k - 3k - 2k = 5k
    }

    @Test
    fun `dashboard net worth never double counts credit card debt`() {
        val bank = AccountEntity(id = 1, name = "Bank", type = AccountType.BANK, currency = CurrencyCode.LKR, openingBalanceCents = 10_000_000L, colorHex = 0xFF22C55E, iconKey = "bank")
        val card = AccountEntity(id = 2, name = "Visa", type = AccountType.CREDIT_CARD, currency = CurrencyCode.LKR, openingBalanceCents = -1_000_000L, colorHex = 0xFFF87171, iconKey = "credit_card")
        val lentDebt = DebtEntity(id = 1, personName = "Amal", direction = DebtDirection.LENT, currency = CurrencyCode.LKR, amountCents = 2_000_000L, dateEpochDay = 1L)
        val borrowedDebt = DebtEntity(id = 2, personName = "Nimal", direction = DebtDirection.BORROWED, currency = CurrencyCode.LKR, amountCents = 500_000L, dateEpochDay = 1L)
        val loan = LoanEntity(id = 1, lenderName = "Sampath", currency = CurrencyCode.LKR, principalCents = 4_000_000L, annualRateBps = 1200, method = InterestMethod.REDUCING, termMonths = 12, startDateEpochDay = 1L, installmentCents = 350_000L, dueDay = 5)

        val loanSummaries = listOf(ObligationCalculator.computeLoanSummary(loan, emptyList(), emptyList()))
        val debtSummaries = listOf(
            ObligationCalculator.computeDebtSummary(lentDebt, emptyList()),
            ObligationCalculator.computeDebtSummary(borrowedDebt, emptyList())
        )
        val (owedToMe, iOwe) = ObligationCalculator.computeDashboardObligations(
            loanSummaries = loanSummaries,
            debtSummaries = debtSummaries,
            displayCurrency = CurrencyCode.LKR,
            manualUsdToLkrRateScaled = 3_000_000L
        )
        val metrics = BalanceCalculator.computeDashboardMetrics(
            accounts = listOf(bank, card),
            transactions = emptyList(),
            categories = emptyList(),
            yearMonth = YearMonth.of(2026, 12),
            displayCurrency = CurrencyCode.LKR,
            manualUsdToLkrRateScaled = 3_000_000L,
            owedToMeCents = owedToMe,
            iOweCents = iOwe
        )

        // totalBalance = 100k - 10k = 90k
        // owedToMe = 20k
        // iOwe = 40k (loan) + 5k (borrowed) = 45k (credit card NOT double-counted!)
        // netWorth = 90k + 20k - 45k = 65k
        assertEquals(9_000_000L, metrics.totalBalanceCents)
        assertEquals(2_000_000L, owedToMe)
        assertEquals(4_500_000L, iOwe)
        assertEquals(6_500_000L, metrics.netWorthCents)
    }
}
