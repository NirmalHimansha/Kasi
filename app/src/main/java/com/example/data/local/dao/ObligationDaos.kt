package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CreditCardDetailEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanInstallmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CreditCardDetailDao {
    @Query("SELECT * FROM credit_card_details")
    fun observeAll(): Flow<List<CreditCardDetailEntity>>

    @Query("SELECT * FROM credit_card_details WHERE accountId = :accountId LIMIT 1")
    fun observeByAccountId(accountId: Long): Flow<CreditCardDetailEntity?>

    @Query("SELECT * FROM credit_card_details WHERE accountId = :accountId LIMIT 1")
    suspend fun getByAccountId(accountId: Long): CreditCardDetailEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(detail: CreditCardDetailEntity): Long

    @Query("DELETE FROM credit_card_details WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: Long)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY isClosed ASC, createdAt DESC")
    fun observeAllLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getLoanById(id: Long): LoanEntity?

    @Query("SELECT * FROM loan_installments ORDER BY loanId ASC, installmentNumber ASC")
    fun observeAllInstallments(): Flow<List<LoanInstallmentEntity>>

    @Query("SELECT * FROM loan_installments WHERE loanId = :loanId ORDER BY installmentNumber ASC")
    fun observeInstallmentsForLoan(loanId: Long): Flow<List<LoanInstallmentEntity>>

    @Query("SELECT * FROM loan_installments WHERE loanId = :loanId ORDER BY installmentNumber ASC")
    suspend fun getInstallmentsForLoan(loanId: Long): List<LoanInstallmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: LoanEntity): Long

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Delete
    suspend fun deleteLoan(loan: LoanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallments(items: List<LoanInstallmentEntity>)

    @Update
    suspend fun updateInstallment(item: LoanInstallmentEntity)

    @Query("DELETE FROM loan_installments WHERE loanId = :loanId AND status = 'PENDING'")
    suspend fun deletePendingInstallments(loanId: Long)

    @Query("DELETE FROM loan_installments WHERE loanId = :loanId")
    suspend fun deleteAllInstallmentsForLoan(loanId: Long)

    @Query("SELECT * FROM transactions WHERE loanId = :loanId ORDER BY timestamp DESC, id DESC")
    fun observeTransactionsForLoan(loanId: Long): Flow<List<com.example.data.local.entity.TransactionEntity>>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM transactions WHERE loanId = :loanId AND type = 'LOAN_PRINCIPAL'")
    suspend fun sumPaidPrincipalForLoan(loanId: Long): Long
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY CASE status WHEN 'OPEN' THEN 0 WHEN 'SETTLED' THEN 1 ELSE 2 END, dateEpochDay DESC, id DESC")
    fun observeAllDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getDebtById(id: Long): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity): Long

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Delete
    suspend fun deleteDebt(debt: DebtEntity)

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM transactions WHERE debtId = :debtId AND type = :repayType")
    suspend fun sumRepaidForDebt(debtId: Long, repayType: String): Long
}
