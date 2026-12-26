package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.AccountRepository
import com.example.data.repository.CategoryRepository
import com.example.data.repository.TransactionRepository
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.domain.util.MonthBoundaryHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class TransactionDayGroup(
    val date: LocalDate,
    val headerLabel: String,
    val items: List<TransactionEntity>
)

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val groupedTransactions: List<TransactionDayGroup> = emptyList(),
    val activeAccounts: List<AccountEntity> = emptyList(),
    val accountsById: Map<Long, AccountEntity> = emptyMap(),
    val activeCategories: List<CategoryEntity> = emptyList(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
    val preferences: AppPreferences = AppPreferences()
)

sealed interface TransactionEvent {
    data class DeletedWithUndo(val label: String) : TransactionEvent
    data class Message(val text: String) : TransactionEvent
}

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
    private val settingsDataStore: SettingsDataStore,
    private val zoneId: ZoneId
) : ViewModel() {

    private var lastDeletedSnapshot: List<TransactionEntity> = emptyList()

    private val _events = MutableSharedFlow<TransactionEvent>()
    val events: SharedFlow<TransactionEvent> = _events.asSharedFlow()

    val uiState: StateFlow<TransactionsUiState> = combine(
        transactionRepository.allTransactions,
        accountRepository.allAccounts,
        categoryRepository.allCategories,
        settingsDataStore.preferencesFlow
    ) { transactions, accounts, categories, prefs ->
        val today = LocalDate.now(zoneId)
        val grouped = transactions
            .groupBy { MonthBoundaryHelper.localDateOf(it.timestamp, zoneId) }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) ->
                TransactionDayGroup(
                    date = date,
                    headerLabel = MonthBoundaryHelper.formatDayHeader(date, today),
                    items = list
                )
            }
        TransactionsUiState(
            isLoading = false,
            groupedTransactions = grouped,
            activeAccounts = accounts.filter { !it.isArchived },
            accountsById = accounts.associateBy { it.id },
            activeCategories = categories.filter { !it.isArchived },
            categoriesById = categories.associateBy { it.id },
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TransactionsUiState()
    )

    fun saveTransaction(
        existingId: Long,
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        categoryId: Long?,
        timestamp: Long,
        note: String,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            if (amountCents <= 0L) {
                _events.emit(TransactionEvent.Message("Enter an amount greater than 0"))
                return@launch
            }
            val account = uiState.value.accountsById[accountId]
            if (account == null) {
                _events.emit(TransactionEvent.Message("Select an account first"))
                return@launch
            }
            val fxRate = if (account.currency == CurrencyCode.USD) {
                uiState.value.preferences.manualUsdToLkrRateScaled
            } else {
                null
            }
            transactionRepository.save(
                TransactionEntity(
                    id = existingId,
                    type = type,
                    amountCents = amountCents,
                    currency = account.currency,
                    fxRateScaled = fxRate,
                    accountId = account.id,
                    categoryId = categoryId,
                    timestamp = timestamp,
                    note = note.trim(),
                    affectsAccount = true
                )
            )
            settingsDataStore.setLastUsedAccountId(account.id)
            onSaved()
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            val removed = transactionRepository.deleteForUndo(tx)
            if (removed.isNotEmpty()) {
                lastDeletedSnapshot = removed
                val catName = tx.categoryId?.let { uiState.value.categoriesById[it]?.name } ?: tx.type.label
                _events.emit(TransactionEvent.DeletedWithUndo("Deleted $catName"))
            }
        }
    }

    fun undoLastDelete() {
        val snapshot = lastDeletedSnapshot
        if (snapshot.isEmpty()) return
        lastDeletedSnapshot = emptyList()
        viewModelScope.launch {
            transactionRepository.restore(snapshot)
        }
    }
}
