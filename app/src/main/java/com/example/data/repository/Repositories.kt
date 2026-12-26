package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.DefaultCategories
import com.example.data.local.KasiDatabase
import com.example.data.local.dao.AccountDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountRepository @Inject constructor(
    private val accountDao: AccountDao
) {
    val allAccounts: Flow<List<AccountEntity>> = accountDao.observeAllAccounts()
    val activeAccounts: Flow<List<AccountEntity>> = accountDao.observeActiveAccounts()

    suspend fun getById(id: Long): AccountEntity? = accountDao.getAccountById(id)

    suspend fun insert(account: AccountEntity): Long = accountDao.insertAccount(account)

    suspend fun update(account: AccountEntity) = accountDao.updateAccount(account)

    suspend fun setArchived(id: Long, archived: Boolean) = accountDao.setArchived(id, archived)

    suspend fun canDelete(accountId: Long): Boolean = accountDao.countTransactionsForAccount(accountId) == 0

    /**
     * Never deletes an account that has transactions; returns false if blocked.
     */
    suspend fun deleteIfEmpty(account: AccountEntity): Boolean {
        return if (accountDao.countTransactionsForAccount(account.id) == 0) {
            accountDao.deleteAccount(account)
            true
        } else {
            false
        }
    }
}

@Singleton
class CategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao
) {
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()
    val activeCategories: Flow<List<CategoryEntity>> = categoryDao.observeActiveCategories()

    suspend fun seedDefaultsIfEmpty() {
        if (categoryDao.countCategories() == 0) {
            categoryDao.insertCategories(DefaultCategories.list())
        }
    }

    suspend fun getById(id: Long): CategoryEntity? = categoryDao.getCategoryById(id)

    suspend fun insert(category: CategoryEntity): Long = categoryDao.insertCategory(category)

    suspend fun update(category: CategoryEntity) = categoryDao.updateCategory(category)

    suspend fun setArchived(id: Long, archived: Boolean) = categoryDao.setArchived(id, archived)
}

@Singleton
class TransactionRepository @Inject constructor(
    private val database: KasiDatabase,
    private val transactionDao: TransactionDao
) {
    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.observeAllTransactions()

    fun observeInRange(startInclusive: Long, endExclusive: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeTransactionsInRange(startInclusive, endExclusive)

    suspend fun getById(id: Long): TransactionEntity? = transactionDao.getTransactionById(id)

    suspend fun save(transaction: TransactionEntity): Long =
        if (transaction.id == 0L) {
            transactionDao.insertTransaction(transaction)
        } else {
            transactionDao.updateTransaction(transaction)
            transaction.id
        }

    /**
     * Deletes a transaction (or its whole linked group) and returns the removed rows
     * so Undo can restore them atomically with original IDs and timestamps.
     */
    suspend fun deleteForUndo(transaction: TransactionEntity): List<TransactionEntity> =
        database.withTransaction {
            val groupId = transaction.linkedGroupId
            if (groupId != null) {
                val groupItems = transactionDao.getTransactionsByGroup(groupId)
                transactionDao.deleteByGroup(groupId)
                groupItems
            } else {
                val existing = transactionDao.getTransactionById(transaction.id) ?: return@withTransaction emptyList()
                transactionDao.deleteById(existing.id)
                listOf(existing)
            }
        }

    suspend fun restore(items: List<TransactionEntity>) {
        if (items.isNotEmpty()) {
            database.withTransaction {
                transactionDao.insertTransactions(items)
            }
        }
    }
}
