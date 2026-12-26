package com.example.domain.calculator

import com.example.data.local.entity.InstallmentStatus
import com.example.data.local.entity.InterestMethod
import com.example.data.local.entity.LoanInstallmentEntity
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

enum class ExtraPaymentMode(val label: String) {
    REDUCE_TERM("Reduce loan term"),
    LOWER_INSTALLMENT("Lower installment amount")
}

object LoanScheduleGenerator {

    private val MC = MathContext(16, RoundingMode.HALF_UP)

    /**
     * Generates an amortization schedule strictly in integer cents (Long) using BigDecimal math.
     * Supports both FLAT and REDUCING balance loans (including 0% credit card EPP plans).
     */
    fun generateSchedule(
        loanId: Long,
        principalCents: Long,
        annualRateBps: Int,
        method: InterestMethod,
        termMonths: Int,
        startDateEpochDay: Long,
        dueDay: Int,
        startInstallmentNumber: Int = 1,
        fixedInstallmentCents: Long? = null
    ): List<LoanInstallmentEntity> {
        if (principalCents <= 0L || termMonths <= 0) return emptyList()
        val safeDueDay = dueDay.coerceIn(1, 28)
        val firstDueDate = firstDueDateAfter(LocalDate.ofEpochDay(startDateEpochDay), safeDueDay)

        return when (method) {
            InterestMethod.FLAT -> generateFlat(
                loanId, principalCents, annualRateBps, termMonths, firstDueDate, safeDueDay, startInstallmentNumber
            )
            InterestMethod.REDUCING -> generateReducing(
                loanId, principalCents, annualRateBps, termMonths, firstDueDate, safeDueDay, startInstallmentNumber, fixedInstallmentCents
            )
        }
    }

    /**
     * Calculates standard monthly EMI for display/defaults.
     */
    fun calculateMonthlyInstallmentCents(
        principalCents: Long,
        annualRateBps: Int,
        method: InterestMethod,
        termMonths: Int
    ): Long {
        if (principalCents <= 0L || termMonths <= 0) return 0L
        return when (method) {
            InterestMethod.FLAT -> {
                val annualRate = BigDecimal.valueOf(annualRateBps.toLong()).divide(BigDecimal.valueOf(10_000L), MC)
                val years = BigDecimal.valueOf(termMonths.toLong()).divide(BigDecimal.valueOf(12L), MC)
                val totalInterest = BigDecimal.valueOf(principalCents).multiply(annualRate).multiply(years)
                BigDecimal.valueOf(principalCents).add(totalInterest)
                    .divide(BigDecimal.valueOf(termMonths.toLong()), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            }
            InterestMethod.REDUCING -> {
                if (annualRateBps <= 0) {
                    return BigDecimal.valueOf(principalCents)
                        .divide(BigDecimal.valueOf(termMonths.toLong()), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                }
                val r = monthlyRate(annualRateBps)
                val onePlusR = BigDecimal.ONE.add(r, MC)
                val factor = onePlusR.pow(termMonths, MC)
                val numerator = BigDecimal.valueOf(principalCents).multiply(r, MC).multiply(factor, MC)
                val denominator = factor.subtract(BigDecimal.ONE, MC)
                numerator.divide(denominator, 0, RoundingMode.HALF_UP).longValueExact()
            }
        }
    }

    /**
     * Recalculates remaining pending installments after an early/extra principal payment.
     * - REDUCE_TERM (default): keeps the installment amount roughly constant, shortening remaining months.
     * - LOWER_INSTALLMENT: spreads remaining principal across the same remaining count of months.
     */
    fun recalculateRemainingSchedule(
        loanId: Long,
        remainingPrincipalCents: Long,
        annualRateBps: Int,
        method: InterestMethod,
        remainingInstallmentCount: Int,
        targetInstallmentCents: Long,
        nextDueDateEpochDay: Long,
        dueDay: Int,
        nextInstallmentNumber: Int,
        mode: ExtraPaymentMode
    ): List<LoanInstallmentEntity> {
        if (remainingPrincipalCents <= 0L || remainingInstallmentCount <= 0) return emptyList()
        val safeDueDay = dueDay.coerceIn(1, 28)
        val firstDue = LocalDate.ofEpochDay(nextDueDateEpochDay)

        return if (mode == ExtraPaymentMode.LOWER_INSTALLMENT || targetInstallmentCents <= 0L) {
            generateScheduleFromFirstDue(
                loanId = loanId,
                principalCents = remainingPrincipalCents,
                annualRateBps = annualRateBps,
                method = method,
                termMonths = remainingInstallmentCount,
                firstDueDate = firstDue,
                dueDay = safeDueDay,
                startInstallmentNumber = nextInstallmentNumber,
                fixedInstallmentCents = null
            )
        } else {
            // Reduce term: keep payment close to targetInstallmentCents until balance reaches 0
            val out = mutableListOf<LoanInstallmentEntity>()
            var balance = remainingPrincipalCents
            val r = if (method == InterestMethod.REDUCING && annualRateBps > 0) monthlyRate(annualRateBps) else BigDecimal.ZERO
            val flatInterestPerMonth = if (method == InterestMethod.FLAT && annualRateBps > 0) {
                BigDecimal.valueOf(remainingPrincipalCents)
                    .multiply(BigDecimal.valueOf(annualRateBps.toLong()), MC)
                    .divide(BigDecimal.valueOf(120_000L), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            } else 0L

            var index = 0
            val maxIterations = remainingInstallmentCount.coerceAtLeast(1) + 2
            while (balance > 0L && index < maxIterations) {
                val interest = if (method == InterestMethod.REDUCING) {
                    if (annualRateBps <= 0) 0L
                    else BigDecimal.valueOf(balance).multiply(r, MC).setScale(0, RoundingMode.HALF_UP).longValueExact()
                } else {
                    flatInterestPerMonth
                }
                val proposedPrincipal = (targetInstallmentCents - interest).coerceAtLeast(1L)
                val principal = if (proposedPrincipal >= balance || index == maxIterations - 1) balance else proposedPrincipal
                balance -= principal
                val dueDate = dateForMonth(firstDue.plusMonths(index.toLong()), safeDueDay)
                out.add(
                    LoanInstallmentEntity(
                        loanId = loanId,
                        installmentNumber = nextInstallmentNumber + index,
                        dueDateEpochDay = dueDate.toEpochDay(),
                        principalCents = principal,
                        interestCents = interest,
                        status = InstallmentStatus.PENDING
                    )
                )
                index++
            }
            out
        }
    }

    private fun generateScheduleFromFirstDue(
        loanId: Long,
        principalCents: Long,
        annualRateBps: Int,
        method: InterestMethod,
        termMonths: Int,
        firstDueDate: LocalDate,
        dueDay: Int,
        startInstallmentNumber: Int,
        fixedInstallmentCents: Long?
    ): List<LoanInstallmentEntity> = when (method) {
        InterestMethod.FLAT -> generateFlat(
            loanId, principalCents, annualRateBps, termMonths, firstDueDate, dueDay, startInstallmentNumber
        )
        InterestMethod.REDUCING -> generateReducing(
            loanId, principalCents, annualRateBps, termMonths, firstDueDate, dueDay, startInstallmentNumber, fixedInstallmentCents
        )
    }

    private fun generateFlat(
        loanId: Long,
        principalCents: Long,
        annualRateBps: Int,
        termMonths: Int,
        firstDueDate: LocalDate,
        dueDay: Int,
        startInstallmentNumber: Int
    ): List<LoanInstallmentEntity> {
        val annualRate = BigDecimal.valueOf(annualRateBps.toLong()).divide(BigDecimal.valueOf(10_000L), MC)
        val years = BigDecimal.valueOf(termMonths.toLong()).divide(BigDecimal.valueOf(12L), MC)
        val totalInterestCents = BigDecimal.valueOf(principalCents)
            .multiply(annualRate, MC)
            .multiply(years, MC)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()

        val basePrincipal = principalCents / termMonths
        val baseInterest = totalInterestCents / termMonths
        var remPrincipal = principalCents
        var remInterest = totalInterestCents

        return (0 until termMonths).map { i ->
            val isLast = i == termMonths - 1
            val p = if (isLast) remPrincipal else basePrincipal
            val intr = if (isLast) remInterest else baseInterest
            remPrincipal -= p
            remInterest -= intr
            val due = dateForMonth(firstDueDate.plusMonths(i.toLong()), dueDay)
            LoanInstallmentEntity(
                loanId = loanId,
                installmentNumber = startInstallmentNumber + i,
                dueDateEpochDay = due.toEpochDay(),
                principalCents = p,
                interestCents = intr,
                status = InstallmentStatus.PENDING
            )
        }
    }

    private fun generateReducing(
        loanId: Long,
        principalCents: Long,
        annualRateBps: Int,
        termMonths: Int,
        firstDueDate: LocalDate,
        dueDay: Int,
        startInstallmentNumber: Int,
        fixedInstallmentCents: Long?
    ): List<LoanInstallmentEntity> {
        val emi = fixedInstallmentCents?.takeIf { it > 0L }
            ?: calculateMonthlyInstallmentCents(principalCents, annualRateBps, InterestMethod.REDUCING, termMonths)
        val r = if (annualRateBps > 0) monthlyRate(annualRateBps) else BigDecimal.ZERO
        var remaining = principalCents

        val items = mutableListOf<LoanInstallmentEntity>()
        for (i in 0 until termMonths) {
            if (remaining <= 0L) break
            val interest = if (annualRateBps <= 0) {
                0L
            } else {
                BigDecimal.valueOf(remaining).multiply(r, MC).setScale(0, RoundingMode.HALF_UP).longValueExact()
            }
            val isLast = i == termMonths - 1
            val principal = if (isLast) {
                remaining
            } else {
                (emi - interest).coerceIn(0L, remaining)
            }
            remaining -= principal
            val due = dateForMonth(firstDueDate.plusMonths(i.toLong()), dueDay)
            items.add(
                LoanInstallmentEntity(
                    loanId = loanId,
                    installmentNumber = startInstallmentNumber + i,
                    dueDateEpochDay = due.toEpochDay(),
                    principalCents = principal,
                    interestCents = interest,
                    status = InstallmentStatus.PENDING
                )
            )
        }
        return items
    }

    private fun monthlyRate(annualRateBps: Int): BigDecimal =
        BigDecimal.valueOf(annualRateBps.toLong())
            .divide(BigDecimal.valueOf(120_000L), MC) // bps / 10000 / 12

    private fun firstDueDateAfter(startDate: LocalDate, dueDay: Int): LocalDate {
        val nextMonth = startDate.plusMonths(1)
        return dateForMonth(nextMonth, dueDay)
    }

    private fun dateForMonth(date: LocalDate, day: Int): LocalDate {
        val ym = YearMonth.from(date)
        return ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))
    }
}
