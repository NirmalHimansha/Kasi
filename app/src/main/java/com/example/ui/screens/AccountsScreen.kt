package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.calculator.AccountBalance
import com.example.domain.model.AccountType
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconBadge
import com.example.ui.components.KasiCard
import com.example.ui.theme.KasiMoneyStyleLarge
import com.example.ui.theme.KasiMoneyStyleMedium
import com.example.ui.theme.LocalKasiColors
import com.example.ui.viewmodel.AccountsUiState

@Composable
fun AccountsScreen(
    uiState: AccountsUiState,
    onAddAccount: () -> Unit,
    onEditAccount: (Long) -> Unit,
    onToggleIncludeInTotal: (AccountBalance) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val grouped = AccountType.entries.mapNotNull { type ->
        val list = uiState.activeAccounts.filter { it.account.type == type }
        if (list.isEmpty()) null else type to list
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Accounts",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${uiState.activeAccounts.size} active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FloatingActionButton(
                            onClick = onAddAccount,
                            modifier = Modifier.testTag("add_account_fab"),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add account"
                            )
                        }
                    }
                }

                if (uiState.activeAccounts.isEmpty() && uiState.archivedAccounts.isEmpty()) {
                    item {
                        Spacer(Modifier.height(12.dp))
                        EmptyStateCard(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "No accounts yet",
                            message = "Add your cash wallet, bank accounts, savings, or credit cards to start tracking balances.",
                            actionLabel = "Add first account",
                            onAction = onAddAccount,
                            actionTestTag = "empty_add_account_button"
                        )
                    }
                } else {
                    item {
                        KasiCard(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "Total included (${prefs.displayCurrency.code})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = MoneyFormatter.format(
                                    cents = uiState.totalIncludedCents,
                                    currency = prefs.displayCurrency,
                                    hidden = prefs.hideBalances
                                ),
                                style = KasiMoneyStyleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    grouped.forEach { (type, list) ->
                        item {
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                            )
                        }
                        items(list, key = { it.account.id }) { item ->
                            AccountRowCard(
                                item = item,
                                hideBalances = prefs.hideBalances,
                                onClick = { onEditAccount(item.account.id) },
                                onToggleInclude = { onToggleIncludeInTotal(item) }
                            )
                        }
                    }

                    if (uiState.archivedAccounts.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.padding(top = 12.dp, start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Archive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Archived (${uiState.archivedAccounts.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(uiState.archivedAccounts, key = { it.account.id }) { item ->
                            AccountRowCard(
                                item = item,
                                hideBalances = prefs.hideBalances,
                                onClick = { onEditAccount(item.account.id) },
                                onToggleInclude = null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountRowCard(
    item: AccountBalance,
    hideBalances: Boolean,
    onClick: () -> Unit,
    onToggleInclude: (() -> Unit)?
) {
    val account = item.account
    val kasiColors = LocalKasiColors.current
    val balanceColor = when {
        item.balanceCents < 0L -> kasiColors.expense
        account.isArchived -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    KasiCard(
        onClick = onClick,
        modifier = Modifier.testTag("account_card_${account.id}"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(iconKey = account.iconKey, colorHex = account.colorHex)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(account.currency.code)
                        if (account.type == AccountType.CREDIT_CARD && item.balanceCents < 0L) {
                            append(" · Debt")
                        }
                        if (!account.includeInTotal && !account.isArchived) {
                            append(" · Excluded")
                        }
                        if (account.isArchived) {
                            append(" · Archived")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = MoneyFormatter.format(item.balanceCents, account.currency, hidden = hideBalances),
                style = KasiMoneyStyleMedium,
                color = balanceColor
            )
            if (onToggleInclude != null) {
                IconButton(onClick = onToggleInclude) {
                    Icon(
                        imageVector = if (account.includeInTotal) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (account.includeInTotal) "Included in total" else "Excluded from total",
                        tint = if (account.includeInTotal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
