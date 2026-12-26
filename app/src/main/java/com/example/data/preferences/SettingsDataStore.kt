package com.example.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.domain.model.CurrencyCode
import com.example.domain.model.ThemeMode
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class AppPreferences(
    val hideBalances: Boolean = false,
    val displayCurrency: CurrencyCode = CurrencyCode.LKR,
    val manualUsdToLkrRateScaled: Long = MoneyFormatter.DEFAULT_USD_TO_LKR_RATE_SCALED,
    val lastUsedAccountId: Long? = null,
    val themeMode: ThemeMode = ThemeMode.DARK
)

@Singleton
class SettingsDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val DISPLAY_CURRENCY = stringPreferencesKey("display_currency")
        val USD_TO_LKR_RATE_SCALED = longPreferencesKey("usd_to_lkr_rate_scaled")
        val LAST_USED_ACCOUNT_ID = longPreferencesKey("last_used_account_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferencesFlow: Flow<AppPreferences> = dataStore.data.map { prefs ->
        val currencyName = prefs[Keys.DISPLAY_CURRENCY]
        val themeName = prefs[Keys.THEME_MODE]
        AppPreferences(
            hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
            displayCurrency = currencyName?.let { runCatching { CurrencyCode.valueOf(it) }.getOrNull() }
                ?: CurrencyCode.LKR,
            manualUsdToLkrRateScaled = prefs[Keys.USD_TO_LKR_RATE_SCALED]
                ?: MoneyFormatter.DEFAULT_USD_TO_LKR_RATE_SCALED,
            lastUsedAccountId = prefs[Keys.LAST_USED_ACCOUNT_ID],
            themeMode = themeName?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK
        )
    }

    suspend fun toggleHideBalances() {
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDE_BALANCES] ?: false
            prefs[Keys.HIDE_BALANCES] = !current
        }
    }

    suspend fun setHideBalances(hidden: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.HIDE_BALANCES] = hidden }
    }

    suspend fun setDisplayCurrency(currency: CurrencyCode) {
        dataStore.edit { prefs -> prefs[Keys.DISPLAY_CURRENCY] = currency.name }
    }

    suspend fun setUsdToLkrRateScaled(rateScaled: Long) {
        if (rateScaled > 0L) {
            dataStore.edit { prefs -> prefs[Keys.USD_TO_LKR_RATE_SCALED] = rateScaled }
        }
    }

    suspend fun setLastUsedAccountId(accountId: Long) {
        dataStore.edit { prefs -> prefs[Keys.LAST_USED_ACCOUNT_ID] = accountId }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = themeMode.name }
    }
}
