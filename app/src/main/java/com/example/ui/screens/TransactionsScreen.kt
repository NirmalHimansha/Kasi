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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.DeleteOutline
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
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.MonthBoundaryHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconBadge
import com.example.ui.components.KasiCard
import com.example.ui.theme.KasiMoneyStyleSmall
import com.example.ui.theme.LocalKasiColors
import com.example.ui.viewmodel.TransactionsUiState

@Composable
fun TransactionsScreen(
    uiState: TransactionsUiState,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onAddTransaction: () -> Unit,
    onAddAccountFirst: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column {
                        Text(
                            text = "Transactions",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val count = uiState.groupedTransactions.sumOf { it.items.size }
                        Text(
                            text = "$count recorded",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.groupedTransactions.isEmpty()) {
                    item {
                        Spacer(Modifier.height(12.dp))
                        if (uiState.activeAccounts.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                title = "Create an account first",
                                message = "Add a cash wallet or bank account before recording your first expense or income.",
                                actionLabel = "Add account",
                                onAction = onAddAccountFirst,
                                actionTestTag = "tx_empty_add_account"
                            )
                        } else {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                title = "No transactions yet",
                                message = "Tap + to log an expense or income in just 3 taps.",
                                actionLabel = "Add transaction",
                                onAction = onAddTransaction,
                                actionTestTag = "tx_empty_add_tx"
                            )
                        }
                    }
                } else {
                    uiState.groupedTransactions.forEach { group ->
                        item(key = "header_${group.date}") {
                            Text(
                                text = group.headerLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                            )
                        }
                        items(group.items, key = { it.id }) { tx ->
                            TransactionRowCard(
                                tx = tx,
                                account = uiState.accountsById[tx.accountId],
                                category = tx.categoryId?.let { uiState.categoriesById[it] },
                                hideBalances = uiState.preferences.hideBalances,
                                onClick = { onEditTransaction(tx) },
                                onDelete = { onDeleteTransaction(tx) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    account: AccountEntity?,
    category: CategoryEntity?,
    hideBalances: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val kasiColors = LocalKasiColors.current
    val isIncome = tx.type.countsAsIncomeReport
    val amountColor = if (isIncome) kasiColors.income else kasiColors.expense
    val signedCents = if (isIncome) tx.amountCents else -tx.amountCents

    KasiCard(
        onClick = onClick,
        modifier = Modifier.testTag("tx_row_${tx.id}"),
        contentPadding = PaddingValues(start = 12.dp, end = if (onDelete != null) 4.dp else 14.dp, top = 10.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                iconKey = category?.iconKey ?: "category",
                colorHex = category?.colorHex ?: 0xFF9CA3AF,
                size = 40.dp,
                iconSize = 18.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category?.name ?: tx.type.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(account?.name ?: "Account")
                        if (tx.note.isNotBlank()) append(" · ${tx.note}")
                        append(" · ${MonthBoundaryHelper.formatTime(tx.timestamp)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = MoneyFormatter.format(signedCents, tx.currency, showSign = true, hidden = hideBalances),
                style = KasiMoneyStyleSmall,
                color = amountColor
            )
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_row_${tx.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete transaction",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
