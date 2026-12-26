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
import com.example.domain.calculator.BalanceCalculator
import com.example.domain.calculator.DashboardMetrics
import com.example.domain.model.CurrencyCode
import com.example.domain.util.MonthBoundaryHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class DashboardUiState(
    val isLoading: Boolean = true,
    val preferences: AppPreferences = AppPreferences(),
    val yearMonth: YearMonth = YearMonth.now(),
    val metrics: DashboardMetrics? = null,
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val accountsById: Map<Long, AccountEntity> = emptyMap(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
    val hasAnyAccounts: Boolean = false
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
    transactionRepository: TransactionRepository,
    private val settingsDataStore: SettingsDataStore,
    private val zoneId: ZoneId
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        accountRepository.allAccounts,
        categoryRepository.allCategories,
        transactionRepository.allTransactions,
        settingsDataStore.preferencesFlow
    ) { accounts, categories, transactions, prefs ->
        val currentMonth = MonthBoundaryHelper.currentYearMonth(zoneId = zoneId)
        val metrics = BalanceCalculator.computeDashboardMetrics(
            accounts = accounts,
            transactions = transactions,
            categories = categories,
            yearMonth = currentMonth,
            displayCurrency = prefs.displayCurrency,
            manualUsdToLkrRateScaled = prefs.manualUsdToLkrRateScaled,
            owedToMeCents = 0L, // Wired in P4
            iOweCents = 0L,     // Wired in P4
            zoneId = zoneId
        )
        DashboardUiState(
            isLoading = false,
            preferences = prefs,
            yearMonth = currentMonth,
            metrics = metrics,
            recentTransactions = transactions.take(6),
            accountsById = accounts.associateBy { it.id },
            categoriesById = categories.associateBy { it.id },
            hasAnyAccounts = accounts.isNotEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun toggleHideBalances() {
        viewModelScope.launch {
            settingsDataStore.toggleHideBalances()
        }
    }

    fun toggleDisplayCurrency() {
        viewModelScope.launch {
            val current = uiState.value.preferences.displayCurrency
            val next = if (current == CurrencyCode.LKR) CurrencyCode.USD else CurrencyCode.LKR
            settingsDataStore.setDisplayCurrency(next)
        }
    }
}
