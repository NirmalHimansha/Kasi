package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.TransactionEntity
import com.example.domain.calculator.AccountBalance
import com.example.domain.calculator.UpcomingDueKind
import com.example.domain.model.AccountType
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.MonthBoundaryHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconBadge
import com.example.ui.components.KasiCard
import com.example.ui.components.SpendingDonutChart
import com.example.ui.theme.KasiMoneyStyleLarge
import com.example.ui.theme.KasiMoneyStyleMedium
import com.example.ui.theme.KasiMoneyStyleSmall
import com.example.ui.theme.LocalKasiColors
import com.example.ui.viewmodel.DashboardUiState
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dashDueFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onToggleHideBalances: () -> Unit,
    onToggleDisplayCurrency: () -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (Long) -> Unit,
    onOpenCreditCard: (Long) -> Unit,
    onOpenLoanDetail: (Long) -> Unit,
    onOpenLoansHub: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onViewAllTransactions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val metrics = uiState.metrics
    val kasiColors = LocalKasiColors.current

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Kasi",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = MonthBoundaryHelper.formatMonthLabel(uiState.yearMonth),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = onToggleDisplayCurrency,
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("currency_toggle_button")
                            ) {
                                Text(
                                    text = prefs.displayCurrency.code,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                            IconButton(
                                onClick = onToggleHideBalances,
                                modifier = Modifier.testTag("hide_balances_button")
                            ) {
                                Icon(
                                    imageVector = if (prefs.hideBalances) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (prefs.hideBalances) "Show balances" else "Hide balances",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Hero Total Balance + Net Worth strip
                if (metrics != null) {
                    item {
                        val heroBrush = Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.colorScheme.surfaceContainer
                            )
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                        ) {
                            Box(modifier = Modifier.background(heroBrush).padding(20.dp)) {
                                Column {
                                    Text(
                                        text = "TOTAL BALANCE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = MoneyFormatter.format(
                                            cents = metrics.totalBalanceCents,
                                            currency = prefs.displayCurrency,
                                            hidden = prefs.hideBalances
                                        ),
                                        style = KasiMoneyStyleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("dashboard_total_balance")
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        NetWorthStat(
                                            label = "Owed to me",
                                            value = MoneyFormatter.formatCompact(metrics.owedToMeCents, prefs.displayCurrency, prefs.hideBalances),
                                            color = kasiColors.income,
                                            modifier = Modifier.weight(1f)
                                        )
                                        NetWorthStat(
                                            label = "I owe",
                                            value = MoneyFormatter.formatCompact(metrics.iOweCents, prefs.displayCurrency, prefs.hideBalances),
                                            color = kasiColors.expense,
                                            modifier = Modifier.weight(1f)
                                        )
                                        NetWorthStat(
                                            label = "Net worth",
                                            value = MoneyFormatter.formatCompact(metrics.netWorthCents, prefs.displayCurrency, prefs.hideBalances),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Empty-state quick start on very first launch
                    if (!uiState.hasAnyAccounts) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                title = "Welcome to Kasi",
                                message = "All 16 default Sri Lankan categories are ready. Start by adding your Cash Wallet, Bank Account, or Credit Card.",
                                actionLabel = "Add first account",
                                onAction = onAddAccount,
                                actionTestTag = "dashboard_quick_start_button"
                            )
                        }
                    } else {
                        // Account Cards Carousel
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(metrics.accountBalances, key = { it.account.id }) { item ->
                                    DashboardAccountTile(
                                        item = item,
                                        hideBalances = prefs.hideBalances,
                                        onClick = {
                                            if (item.account.type == AccountType.CREDIT_CARD) {
                                                onOpenCreditCard(item.account.id)
                                            } else {
                                                onEditAccount(item.account.id)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // This Month Income / Expense / Net
                        item {
                            val summary = metrics.monthlySummary
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KasiCard(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = null,
                                            tint = kasiColors.income,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Income",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = MoneyFormatter.formatCompact(summary.incomeCents, prefs.displayCurrency, prefs.hideBalances),
                                        style = KasiMoneyStyleMedium,
                                        color = kasiColors.income,
                                        maxLines = 1
                                    )
                                }
                                KasiCard(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = null,
                                            tint = kasiColors.expense,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Expense",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = MoneyFormatter.formatCompact(summary.expenseCents, prefs.displayCurrency, prefs.hideBalances),
                                        style = KasiMoneyStyleMedium,
                                        color = kasiColors.expense,
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            KasiCard(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "This month net",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = MoneyFormatter.format(
                                            summary.netCents,
                                            prefs.displayCurrency,
                                            showSign = true,
                                            hidden = prefs.hideBalances
                                        ),
                                        style = KasiMoneyStyleSmall,
                                        color = if (summary.netCents >= 0L) kasiColors.income else kasiColors.expense
                                    )
                                }
                            }
                        }

                        // Spending by Category Chart
                        item {
                            KasiCard {
                                Text(
                                    text = "Spending by category",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(14.dp))
                                if (metrics.monthlySummary.categoryBreakdown.isEmpty()) {
                                    Text(
                                        text = "No expenses recorded this month yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    SpendingDonutChart(
                                        items = metrics.monthlySummary.categoryBreakdown,
                                        totalExpenseCents = metrics.monthlySummary.expenseCents,
                                        currency = prefs.displayCurrency,
                                        hideBalances = prefs.hideBalances
                                    )
                                }
                            }
                        }

                        // Upcoming Loan Installments, Credit Card Due & People Debts
                        if (uiState.upcomingDueItems.isNotEmpty()) {
                            item {
                                KasiCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Upcoming due",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        TextButton(onClick = onOpenLoansHub) { Text("Manage") }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        uiState.upcomingDueItems.take(4).forEach { due ->
                                            val accent = when (due.kind) {
                                                UpcomingDueKind.DEBT_LENT -> kasiColors.income
                                                UpcomingDueKind.CREDIT_CARD_DUE -> MaterialTheme.colorScheme.primary
                                                else -> kasiColors.expense
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(due.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        "${due.subtitle} · ${due.dueDate.format(dashDueFmt)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                TextButton(
                                                    onClick = {
                                                        when (due.kind) {
                                                            UpcomingDueKind.LOAN_INSTALLMENT -> onOpenLoanDetail(due.referenceId)
                                                            UpcomingDueKind.CREDIT_CARD_DUE -> onOpenCreditCard(due.referenceId)
                                                            else -> onOpenLoansHub()
                                                        }
                                                    }
                                                ) {
                                                    Text(
                                                        MoneyFormatter.formatCompact(due.amountCents, due.currency, prefs.hideBalances),
                                                        style = KasiMoneyStyleSmall,
                                                        color = accent
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Recent Transactions
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent transactions",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (uiState.recentTransactions.isNotEmpty()) {
                                    TextButton(onClick = onViewAllTransactions) {
                                        Text("See all")
                                    }
                                }
                            }
                        }

                        if (uiState.recentTransactions.isEmpty()) {
                            item {
                                KasiCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                    Text(
                                        text = "Tap the amber + button below to record your first expense or income.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(uiState.recentTransactions, key = { it.id }) { tx ->
                                TransactionRowCard(
                                    tx = tx,
                                    account = uiState.accountsById[tx.accountId],
                                    category = tx.categoryId?.let { uiState.categoriesById[it] },
                                    hideBalances = prefs.hideBalances,
                                    onClick = { onEditTransaction(tx) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetWorthStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = KasiMoneyStyleSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DashboardAccountTile(
    item: AccountBalance,
    hideBalances: Boolean,
    onClick: () -> Unit
) {
    val account = item.account
    val kasiColors = LocalKasiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, Color(account.colorHex).copy(alpha = 0.3f)),
        modifier = Modifier
            .width(164.dp)
            .testTag("dashboard_account_${account.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(
                    iconKey = account.iconKey,
                    colorHex = account.colorHex,
                    size = 34.dp,
                    iconSize = 16.dp
                )
                Text(
                    text = account.currency.code,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = account.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = MoneyFormatter.formatCompact(item.balanceCents, account.currency, hideBalances),
                style = KasiMoneyStyleSmall,
                color = if (item.balanceCents < 0L) kasiColors.expense else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
