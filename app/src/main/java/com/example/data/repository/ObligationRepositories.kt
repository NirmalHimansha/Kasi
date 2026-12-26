package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.KasiDatabase
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.CreditCardDetailDao
import com.example.data.local.dao.DebtDao
import com.example.data.local.dao.LoanDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entity.CreditCardDetailEntity
import com.example.data.local.entity.DebtDirection
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtStatus
import com.example.data.local.entity.InstallmentStatus
import com.example.data.local.entity.InterestMethod
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanInstallmentEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.calculator.ExtraPaymentMode
import com.example.domain.calculator.LoanScheduleGenerator
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CreditCardRepository @Inject constructor(
    private val database: KasiDatabase,
    private val creditCardDetailDao: CreditCardDetailDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao
) {
    val allDetails: Flow<List<CreditCardDetailEntity>> = creditCardDetailDao.observeAll()

    fun observeDetail(accountId: Long): Flow<CreditCardDetailEntity?> =
        creditCardDetailDao.observeByAccountId(accountId)

    suspend fun getDetail(accountId: Long): CreditCardDetailEntity? =
        creditCardDetailDao.getByAccountId(accountId)

    suspend fun saveDetail(detail: CreditCardDetailEntity) {
        val existing = creditCardDetailDao.getByAccountId(detail.accountId)
        val toSave = if (existing != null) detail.copy(id = existing.id) else detail
        creditCardDetailDao.upsert(toSave)
    }

    /**
     * Pays a credit card as an atomic TRANSFER from [fromAccountId] -> [cardAccountId],
     * never counted as income/expense. Optional [feeCents] is logged as a FEE expense.
     */
    suspend fun recordCardPayment(
        fromAccountId: Long,
        cardAccountId: Long,
        fromCurrency: CurrencyCode,
        amountCents: Long,
        toAmountCents: Long,
        feeCents: Long,
        fxRateScaled: Long?,
        timestamp: Long,
        note: String
    ) {
        database.withTransaction {
            val groupId = UUID.randomUUID().toString()
            transactionDao.insertTransaction(
                TransactionEntity(
                    type = TransactionType.TRANSFER,
                    amountCents = amountCents,
                    currency = fromCurrency,
                    fxRateScaled = fxRateScaled,
                    accountId = fromAccountId,
                    toAccountId = cardAccountId,
                    toAmountCents = toAmountCents,
                    linkedGroupId = groupId,
                    timestamp = timestamp,
                    note = note.ifBlank { "Credit card payment" },
                    affectsAccount = true
                )
            )
            if (feeCents > 0L) {
                val feeCategory = findLoanChargesCategoryId()
                transactionDao.insertTransaction(
                    TransactionEntity(
                        type = TransactionType.FEE,
                        amountCents = feeCents,
                        currency = fromCurrency,
                        fxRateScaled = fxRateScaled,
                        accountId = fromAccountId,
                        categoryId = feeCategory,
                        linkedGroupId = groupId,
                        timestamp = timestamp,
                        note = "Card payment fee",
                        affectsAccount = true
                    )
                )
            }
        }
    }

    private suspend fun findLoanChargesCategoryId(): Long? {
        val all = categoryDao.observeAllCategories().first()
        return all.firstOrNull { it.name.contains("Loan interest", ignoreCase = true) }?.id
            ?: all.firstOrNull { it.name.equals("Other", ignoreCase = true) }?.id
    }
}

@Singleton
class LoanRepository @Inject constructor(
    private val database: KasiDatabase,
    private val loanDao: LoanDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao
) {
    val allLoans: Flow<List<LoanEntity>> = loanDao.observeAllLoans()
    val allInstallments: Flow<List<LoanInstallmentEntity>> = loanDao.observeAllInstallments()

    fun observeInstallments(loanId: Long): Flow<List<LoanInstallmentEntity>> =
        loanDao.observeInstallmentsForLoan(loanId)

    fun observeTransactions(loanId: Long): Flow<List<TransactionEntity>> =
        loanDao.observeTransactionsForLoan(loanId)

    suspend fun getLoan(loanId: Long): LoanEntity? = loanDao.getLoanById(loanId)

    /**
     * Creates a new loan (or credit card EPP installment plan), generates its full schedule,
     * and if it is a brand-new disbursement (not existing & not a card EPP), adds cash to
     * [disbursementAccountId] via LOAN_DISBURSEMENT (excluded from income).
     */
    suspend fun createLoan(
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
        fxRateScaled: Long?,
        zoneId: ZoneId
    ): Long = database.withTransaction {
        val effectivePrincipal = if (isExistingOpening && openingOutstandingCents > 0L) {
            openingOutstandingCents
        } else {
            principalCents
        }
        val computedInstallment = if (installmentCents > 0L) {
            installmentCents
        } else {
            LoanScheduleGenerator.calculateMonthlyInstallmentCents(
                principalCents = effectivePrincipal,
                annualRateBps = annualRateBps,
                method = method,
                termMonths = termMonths
            )
        }
        val loanId = loanDao.insertLoan(
            LoanEntity(
                lenderName = lenderName.trim(),
                currency = currency,
                principalCents = principalCents,
                annualRateBps = annualRateBps,
                method = method,
                termMonths = termMonths,
                startDateEpochDay = startDateEpochDay,
                installmentCents = computedInstallment,
                dueDay = dueDay.coerceIn(1, 28),
                disbursementAccountId = if (isExistingOpening) null else disbursementAccountId,
                linkedCardAccountId = linkedCardAccountId,
                isExistingOpening = isExistingOpening,
                openingOutstandingCents = if (isExistingOpening) effectivePrincipal else 0L,
                isClosed = false,
                note = note.trim()
            )
        )

        val schedule = LoanScheduleGenerator.generateSchedule(
            loanId = loanId,
            principalCents = effectivePrincipal,
            annualRateBps = annualRateBps,
            method = method,
            termMonths = termMonths,
            startDateEpochDay = startDateEpochDay,
            dueDay = dueDay.coerceIn(1, 28),
            fixedInstallmentCents = if (method == InterestMethod.REDUCING) computedInstallment else null
        )
        if (schedule.isNotEmpty()) {
            loanDao.insertInstallments(schedule)
        }

        if (!isExistingOpening && linkedCardAccountId == null && disbursementAccountId != null) {
            val ts = LocalDate.ofEpochDay(startDateEpochDay)
                .atTime(12, 0)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
            transactionDao.insertTransaction(
                TransactionEntity(
                    type = TransactionType.LOAN_DISBURSEMENT,
                    amountCents = principalCents,
                    currency = currency,
                    fxRateScaled = fxRateScaled,
                    accountId = disbursementAccountId,
                    loanId = loanId,
                    timestamp = ts,
                    note = "Loan received from ${lenderName.trim()}",
                    affectsAccount = true
                )
            )
        }
        loanId
    }

    suspend fun updateInstallment(installment: LoanInstallmentEntity) {
        loanDao.updateInstallment(installment.copy(isUserEdited = true))
    }

    suspend fun toggleLoanClosed(loan: LoanEntity) {
        loanDao.updateLoan(loan.copy(isClosed = !loan.isClosed))
    }

    /**
     * Records a regular installment or early/extra payment atomically:
     * - Capital part reduces loan & account balance (NOT expense)
     * - Interest & fees reduce account balance (ARE expenses under "Loan interest and charges")
     * - Recalculates remaining pending schedule when [isExtraPayment] is true or balance changes.
     */
    suspend fun recordLoanPayment(
        loan: LoanEntity,
        payFromAccountId: Long,
        principalCents: Long,
        interestCents: Long,
        feeCents: Long,
        installmentToMarkPaid: LoanInstallmentEntity?,
        isExtraPayment: Boolean,
        extraPaymentMode: ExtraPaymentMode,
        fxRateScaled: Long?,
        timestamp: Long,
        note: String
    ) = database.withTransaction {
        val groupId = UUID.randomUUID().toString()
        val interestCatId = findLoanChargesCategoryId()

        if (principalCents > 0L) {
            transactionDao.insertTransaction(
                TransactionEntity(
                    type = TransactionType.LOAN_PRINCIPAL,
                    amountCents = principalCents,
                    currency = loan.currency,
                    fxRateScaled = fxRateScaled,
                    accountId = payFromAccountId,
                    linkedGroupId = groupId,
                    loanId = loan.id,
                    loanInstallmentId = installmentToMarkPaid?.id,
                    timestamp = timestamp,
                    note = note.ifBlank {
                        if (isExtraPayment) "Extra principal · ${loan.lenderName}"
                        else "Loan capital · ${loan.lenderName}"
                    },
                    affectsAccount = true
                )
            )
        }
        if (interestCents > 0L) {
            transactionDao.insertTransaction(
                TransactionEntity(
                    type = TransactionType.LOAN_INTEREST,
                    amountCents = interestCents,
                    currency = loan.currency,
                    fxRateScaled = fxRateScaled,
                    accountId = payFromAccountId,
                    categoryId = interestCatId,
                    linkedGroupId = groupId,
                    loanId = loan.id,
                    loanInstallmentId = installmentToMarkPaid?.id,
                    timestamp = timestamp,
                    note = "Loan interest · ${loan.lenderName}",
                    affectsAccount = true
                )
            )
        }
        if (feeCents > 0L) {
            transactionDao.insertTransaction(
                TransactionEntity(
                    type = TransactionType.FEE,
                    amountCents = feeCents,
                    currency = loan.currency,
                    fxRateScaled = fxRateScaled,
                    accountId = payFromAccountId,
                    categoryId = interestCatId,
                    linkedGroupId = groupId,
                    loanId = loan.id,
                    loanInstallmentId = installmentToMarkPaid?.id,
                    timestamp = timestamp,
                    note = "Loan fee · ${loan.lenderName}",
                    affectsAccount = true
                )
            )
        }

        if (installmentToMarkPaid != null) {
            loanDao.updateInstallment(
                installmentToMarkPaid.copy(
                    status = InstallmentStatus.PAID,
                    paidGroupId = groupId
                )
            )
        }

        // Recompute remaining balance directly from ledger rows
        val starting = if (loan.isExistingOpening && loan.openingOutstandingCents > 0L) {
            loan.openingOutstandingCents
        } else loan.principalCents
        val actualPaid = loanDao.sumPaidPrincipalForLoan(loan.id)
        val remainingPrincipal = (starting - actualPaid).coerceAtLeast(0L)

        if (remainingPrincipal == 0L) {
            loanDao.deletePendingInstallments(loan.id)
            loanDao.updateLoan(loan.copy(isClosed = true))
        } else if (isExtraPayment) {
            val existingSchedule = loanDao.getInstallmentsForLoan(loan.id)
            val pending = existingSchedule.filter { it.status == InstallmentStatus.PENDING }
            if (pending.isNotEmpty()) {
                val firstPending = pending.first()
                loanDao.deletePendingInstallments(loan.id)
                val rebuilt = LoanScheduleGenerator.recalculateRemainingSchedule(
                    loanId = loan.id,
                    remainingPrincipalCents = remainingPrincipal,
                    annualRateBps = loan.annualRateBps,
                    method = loan.method,
                    remainingInstallmentCount = pending.size,
                    targetInstallmentCents = loan.installmentCents,
                    nextDueDateEpochDay = firstPending.dueDateEpochDay,
                    dueDay = loan.dueDay,
                    nextInstallmentNumber = firstPending.installmentNumber,
                    mode = extraPaymentMode
                )
                if (rebuilt.isNotEmpty()) {
                    loanDao.insertInstallments(rebuilt)
                    if (extraPaymentMode == ExtraPaymentMode.LOWER_INSTALLMENT) {
                        val newEmi = rebuilt.first().principalCents + rebuilt.first().interestCents
                        loanDao.updateLoan(loan.copy(installmentCents = newEmi))
                    }
                }
            }
        }
    }

    suspend fun deleteLoan(loan: LoanEntity) {
        database.withTransaction {
            loanDao.deleteLoan(loan)
        }
    }

    private suspend fun findLoanChargesCategoryId(): Long? {
        val all = categoryDao.observeAllCategories().first()
        return all.firstOrNull { it.name.contains("Loan interest", ignoreCase = true) }?.id
            ?: all.firstOrNull { it.name.equals("Other", ignoreCase = true) }?.id
    }
}

@Singleton
class DebtRepository @Inject constructor(
    private val database: KasiDatabase,
    private val debtDao: DebtDao,
    private val transactionDao: TransactionDao
) {
    val allDebts: Flow<List<DebtEntity>> = debtDao.observeAllDebts()

    suspend fun getDebt(debtId: Long): DebtEntity? = debtDao.getDebtById(debtId)

    suspend fun createDebt(
        personName: String,
        direction: DebtDirection,
        currency: CurrencyCode,
        amountCents: Long,
        accountId: Long?,
        dateEpochDay: Long,
        dueDateEpochDay: Long?,
        isExistingOpening: Boolean,
        note: String,
        fxRateScaled: Long?,
        zoneId: ZoneId
    ): Long = database.withTransaction {
        val debtId = debtDao.insertDebt(
            DebtEntity(
                personName = personName.trim(),
                direction = direction,
                currency = currency,
                amountCents = amountCents,
                accountId = if (isExistingOpening) null else accountId,
                dateEpochDay = dateEpochDay,
                dueDateEpochDay = dueDateEpochDay,
                isExistingOpening = isExistingOpening,
                note = note.trim()
            )
        )
        if (!isExistingOpening && accountId != null) {
            val ts = LocalDate.ofEpochDay(dateEpochDay)
                .atTime(12, 0)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
            transactionDao.insertTransaction(
                TransactionEntity(
                    type = if (direction == DebtDirection.LENT) TransactionType.DEBT_LENT else TransactionType.DEBT_BORROWED,
                    amountCents = amountCents,
                    currency = currency,
                    fxRateScaled = fxRateScaled,
                    accountId = accountId,
                    debtId = debtId,
                    timestamp = ts,
                    note = if (direction == DebtDirection.LENT) "Lent to ${personName.trim()}" else "Borrowed from ${personName.trim()}",
                    affectsAccount = true
                )
            )
        }
        debtId
    }

    suspend fun recordRepayment(
        debt: DebtEntity,
        accountId: Long,
        amountCents: Long,
        fxRateScaled: Long?,
        timestamp: Long,
        note: String
    ) = database.withTransaction {
        if (amountCents <= 0L) return@withTransaction
        transactionDao.insertTransaction(
            TransactionEntity(
                type = if (debt.direction == DebtDirection.LENT) TransactionType.DEBT_REPAY_IN else TransactionType.DEBT_REPAY_OUT,
                amountCents = amountCents,
                currency = debt.currency,
                fxRateScaled = fxRateScaled,
                accountId = accountId,
                debtId = debt.id,
                timestamp = timestamp,
                note = note.ifBlank {
                    if (debt.direction == DebtDirection.LENT) "Repayment from ${debt.personName}"
                    else "Repaid to ${debt.personName}"
                },
                affectsAccount = true
            )
        )
        // Recalculate remaining to mark SETTLED accurately
        val repayType = if (debt.direction == DebtDirection.LENT) {
            TransactionType.DEBT_REPAY_IN.name
        } else {
            TransactionType.DEBT_REPAY_OUT.name
        }
        val repaid = debtDao.sumRepaidForDebt(debt.id, repayType)
        val remaining = (debt.amountCents - repaid - debt.writeOffCents).coerceAtLeast(0L)
        if (remaining == 0L) {
            debtDao.updateDebt(debt.copy(status = DebtStatus.SETTLED))
        }
    }

    suspend fun writeOff(debt: DebtEntity, remainingCents: Long) {
        if (remainingCents <= 0L) return
        debtDao.updateDebt(
            debt.copy(
                writeOffCents = debt.writeOffCents + remainingCents,
                status = DebtStatus.WRITTEN_OFF
            )
        )
    }

    suspend fun reopenDebt(debt: DebtEntity) {
        debtDao.updateDebt(debt.copy(status = DebtStatus.OPEN))
    }
}
