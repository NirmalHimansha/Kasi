package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.AccountRepository
import com.example.data.repository.TransactionRepository
import com.example.domain.calculator.AccountBalance
import com.example.domain.calculator.BalanceCalculator
import com.example.domain.model.AccountType
import com.example.domain.model.CurrencyCode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AccountsUiState(
    val isLoading: Boolean = true,
    val activeAccounts: List<AccountBalance> = emptyList(),
    val archivedAccounts: List<AccountBalance> = emptyList(),
    val totalIncludedCents: Long = 0L,
    val preferences: AppPreferences = AppPreferences()
)

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    transactionRepository: TransactionRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<AccountsUiState> = combine(
        accountRepository.allAccounts,
        transactionRepository.allTransactions,
        settingsDataStore.preferencesFlow
    ) { accounts, transactions, prefs ->
        val allBalances = BalanceCalculator.computeAllAccountBalances(
            accounts = accounts,
            transactions = transactions,
            displayCurrency = prefs.displayCurrency,
            manualUsdToLkrRateScaled = prefs.manualUsdToLkrRateScaled
        )
        val active = allBalances.filter { !it.account.isArchived }
        val archived = allBalances.filter { it.account.isArchived }
        val total = active.filter { it.account.includeInTotal }.sumOf { it.balanceInDisplayCurrencyCents }
        AccountsUiState(
            isLoading = false,
            activeAccounts = active,
            archivedAccounts = archived,
            totalIncludedCents = total,
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountsUiState()
    )

    suspend fun getAccount(id: Long): AccountEntity? = accountRepository.getById(id)

    suspend fun canDeleteAccount(id: Long): Boolean = accountRepository.canDelete(id)

    fun saveAccount(
        existingId: Long,
        name: String,
        type: AccountType,
        currency: CurrencyCode,
        openingBalanceCents: Long,
        colorHex: Long,
        iconKey: String,
        includeInTotal: Boolean,
        isArchived: Boolean = false,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                _messages.emit("Please enter an account name")
                return@launch
            }
            if (existingId == 0L) {
                accountRepository.insert(
                    AccountEntity(
                        name = trimmed,
                        type = type,
                        currency = currency,
                        openingBalanceCents = openingBalanceCents,
                        colorHex = colorHex,
                        iconKey = iconKey,
                        includeInTotal = includeInTotal,
                        isArchived = isArchived
                    )
                )
            } else {
                val existing = accountRepository.getById(existingId) ?: return@launch
                accountRepository.update(
                    existing.copy(
                        name = trimmed,
                        type = type,
                        currency = currency,
                        openingBalanceCents = openingBalanceCents,
                        colorHex = colorHex,
                        iconKey = iconKey,
                        includeInTotal = includeInTotal,
                        isArchived = isArchived
                    )
                )
            }
            onSaved()
        }
    }

    fun toggleArchive(account: AccountEntity) {
        viewModelScope.launch {
            accountRepository.setArchived(account.id, !account.isArchived)
            _messages.emit(if (!account.isArchived) "${account.name} archived" else "${account.name} restored")
        }
    }

    fun toggleIncludeInTotal(account: AccountEntity) {
        viewModelScope.launch {
            accountRepository.update(account.copy(includeInTotal = !account.includeInTotal))
        }
    }

    fun tryDeleteAccount(account: AccountEntity, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val deleted = accountRepository.deleteIfEmpty(account)
            if (deleted) {
                _messages.emit("${account.name} deleted")
                onDeleted()
            } else {
                _messages.emit("Cannot delete an account with transactions. Archive it instead.")
            }
        }
    }
}
