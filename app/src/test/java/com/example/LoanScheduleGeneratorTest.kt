package com.example

import com.example.data.local.entity.InterestMethod
import com.example.domain.calculator.ExtraPaymentMode
import com.example.domain.calculator.LoanScheduleGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LoanScheduleGeneratorTest {

    private val startDay = LocalDate.of(2026, 1, 10).toEpochDay()

    @Test
    fun `flat schedule sums exactly to principal with zero rounding drift`() {
        val principal = 10_000_000L // Rs. 100,000.00
        val schedule = LoanScheduleGenerator.generateSchedule(
            loanId = 1,
            principalCents = principal,
            annualRateBps = 1200, // 12%
            method = InterestMethod.FLAT,
            termMonths = 12,
            startDateEpochDay = startDay,
            dueDay = 5
        )
        assertEquals(12, schedule.size)
        assertEquals(principal, schedule.sumOf { it.principalCents })
        assertEquals(1_200_000L, schedule.sumOf { it.interestCents }) // 12% of 100,000 = 12,000
    }

    @Test
    fun `reducing balance schedule sums exactly to principal and decreases interest over time`() {
        val principal = 12_000_000L // Rs. 120,000.00
        val schedule = LoanScheduleGenerator.generateSchedule(
            loanId = 1,
            principalCents = principal,
            annualRateBps = 1500, // 15%
            method = InterestMethod.REDUCING,
            termMonths = 12,
            startDateEpochDay = startDay,
            dueDay = 15
        )
        assertEquals(12, schedule.size)
        assertEquals(principal, schedule.sumOf { it.principalCents })
        assertTrue(schedule.first().interestCents > schedule.last().interestCents)
    }

    @Test
    fun `zero interest credit card EPP splits principal cleanly`() {
        val principal = 10_000_00L // Rs. 10,000.00
        val schedule = LoanScheduleGenerator.generateSchedule(
            loanId = 2,
            principalCents = principal,
            annualRateBps = 0,
            method = InterestMethod.REDUCING,
            termMonths = 3,
            startDateEpochDay = startDay,
            dueDay = 20
        )
        assertEquals(3, schedule.size)
        assertEquals(principal, schedule.sumOf { it.principalCents })
        assertEquals(0L, schedule.sumOf { it.interestCents })
    }

    @Test
    fun `extra payment reduce term shortens months while lower installment keeps months`() {
        val originalEmi = LoanScheduleGenerator.calculateMonthlyInstallmentCents(
            principalCents = 10_000_000L,
            annualRateBps = 1400,
            method = InterestMethod.REDUCING,
            termMonths = 12
        )
        val afterExtraPrincipal = 6_000_000L // paid Rs. 40,000 extra
        val nextDue = LocalDate.of(2026, 3, 5).toEpochDay()

        val reducedTerm = LoanScheduleGenerator.recalculateRemainingSchedule(
            loanId = 1,
            remainingPrincipalCents = afterExtraPrincipal,
            annualRateBps = 1400,
            method = InterestMethod.REDUCING,
            remainingInstallmentCount = 12,
            targetInstallmentCents = originalEmi,
            nextDueDateEpochDay = nextDue,
            dueDay = 5,
            nextInstallmentNumber = 1,
            mode = ExtraPaymentMode.REDUCE_TERM
        )
        val loweredInstallment = LoanScheduleGenerator.recalculateRemainingSchedule(
            loanId = 1,
            remainingPrincipalCents = afterExtraPrincipal,
            annualRateBps = 1400,
            method = InterestMethod.REDUCING,
            remainingInstallmentCount = 12,
            targetInstallmentCents = originalEmi,
            nextDueDateEpochDay = nextDue,
            dueDay = 5,
            nextInstallmentNumber = 1,
            mode = ExtraPaymentMode.LOWER_INSTALLMENT
        )

        assertTrue("Expected reduced term (${reducedTerm.size}) < 12", reducedTerm.size < 12)
        assertEquals(afterExtraPrincipal, reducedTerm.sumOf { it.principalCents })
        assertEquals(12, loweredInstallment.size)
        assertEquals(afterExtraPrincipal, loweredInstallment.sumOf { it.principalCents })
        val newEmi = loweredInstallment.first().principalCents + loweredInstallment.first().interestCents
        assertTrue("Expected lowered EMI ($newEmi) < original ($originalEmi)", newEmi < originalEmi)
    }
}
