package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.DebtDirection
import com.example.data.local.entity.DebtStatus
import com.example.data.local.entity.InterestMethod
import com.example.domain.calculator.CreditCardSummary
import com.example.domain.calculator.DebtSummary
import com.example.domain.calculator.LoanScheduleGenerator
import com.example.domain.calculator.LoanSummary
import com.example.domain.calculator.PersonDebtGroup
import com.example.domain.model.CurrencyCode
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconBadge
import com.example.ui.components.KasiCard
import com.example.ui.theme.KasiMoneyStyleLarge
import com.example.ui.theme.KasiMoneyStyleMedium
import com.example.ui.theme.KasiMoneyStyleSmall
import com.example.ui.theme.LocalKasiColors
import com.example.ui.viewmodel.CreditCardsUiState
import com.example.ui.viewmodel.DebtsUiState
import com.example.ui.viewmodel.LoansUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ObligationsTab(val label: String) {
    LOANS("Loans"),
    CARDS("Cards"),
    PEOPLE("People")
}

private val shortDueFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

@Composable
fun LoansHubScreen(
    loansState: LoansUiState,
    cardsState: CreditCardsUiState,
    debtsState: DebtsUiState,
    onOpenLoanDetail: (Long) -> Unit,
    onOpenCardDetail: (Long) -> Unit,
    onAddCreditCardAccount: () -> Unit,
    onCreateLoan: (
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
        onCreated: (Long) -> Unit
    ) -> Unit,
    onPayCard: (
        fromAccount: AccountEntity,
        cardAccount: AccountEntity,
        amountCents: Long,
        feeCents: Long,
        note: String
    ) -> Unit,
    onCreateDebt: (
        personName: String,
        direction: DebtDirection,
        currency: CurrencyCode,
        amountCents: Long,
        accountId: Long?,
        dateEpochDay: Long,
        dueDateEpochDay: Long?,
        isExistingOpening: Boolean,
        note: String
    ) -> Unit,
    onRecordDebtRepayment: (DebtSummary, AccountEntity, Long, String) -> Unit,
    onWriteOffDebt: (DebtSummary) -> Unit,
    initialTab: ObligationsTab = ObligationsTab.LOANS,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    var showAddLoanDialog by remember { mutableStateOf(false) }
    var showAddDebtDialog by remember { mutableStateOf(false) }
    var payCardTarget by remember { mutableStateOf<CreditCardSummary?>(null) }
    var repayDebtTarget by remember { mutableStateOf<DebtSummary?>(null) }
    var writeOffTarget by remember { mutableStateOf<DebtSummary?>(null) }

    val hideBalances = loansState.preferences.hideBalances
    val displayCurrency = loansState.preferences.displayCurrency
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
                                text = "Loans & Credit",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Bank loans, cards & people debts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FloatingActionButton(
                            onClick = {
                                when (selectedTab) {
                                    ObligationsTab.LOANS -> showAddLoanDialog = true
                                    ObligationsTab.CARDS -> onAddCreditCardAccount()
                                    ObligationsTab.PEOPLE -> showAddDebtDialog = true
                                }
                            },
                            modifier = Modifier.testTag("obligations_add_fab"),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add ${selectedTab.label}")
                        }
                    }
                }

                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ObligationsTab.entries.forEachIndexed { idx, tab ->
                            SegmentedButton(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = ObligationsTab.entries.size
                                ),
                                modifier = Modifier.testTag("obligations_tab_${tab.name.lowercase()}")
                            ) {
                                Text(tab.label)
                            }
                        }
                    }
                }

                when (selectedTab) {
                    ObligationsTab.LOANS -> {
                        item {
                            KasiCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                Text(
                                    text = "REMAINING LOAN CAPITAL (${displayCurrency.code})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = MoneyFormatter.format(loansState.totalRemainingCents, displayCurrency, hidden = hideBalances),
                                    style = KasiMoneyStyleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Paid capital", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            MoneyFormatter.formatCompact(loansState.totalPaidPrincipalCents, displayCurrency, hideBalances),
                                            style = KasiMoneyStyleSmall,
                                            color = kasiColors.income
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Interest paid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            MoneyFormatter.formatCompact(loansState.totalPaidInterestCents, displayCurrency, hideBalances),
                                            style = KasiMoneyStyleSmall,
                                            color = kasiColors.expense
                                        )
                                    }
                                }
                            }
                        }

                        if (loansState.activeLoans.isEmpty() && loansState.closedLoans.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.AccountBalance,
                                    title = "No loans tracked yet",
                                    message = "Add bank/finance loans or existing balances with flat or reducing-balance schedules.",
                                    actionLabel = "Add loan",
                                    onAction = { showAddLoanDialog = true },
                                    actionTestTag = "empty_add_loan_button"
                                )
                            }
                        } else {
                            items(loansState.activeLoans, key = { it.loan.id }) { summary ->
                                LoanSummaryCard(
                                    summary = summary,
                                    hideBalances = hideBalances,
                                    onClick = { onOpenLoanDetail(summary.loan.id) }
                                )
                            }
                            if (loansState.closedLoans.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Closed (${loansState.closedLoans.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                    )
                                }
                                items(loansState.closedLoans, key = { it.loan.id }) { summary ->
                                    LoanSummaryCard(
                                        summary = summary,
                                        hideBalances = hideBalances,
                                        onClick = { onOpenLoanDetail(summary.loan.id) }
                                    )
                                }
                            }
                        }
                    }

                    ObligationsTab.CARDS -> {
                        item {
                            KasiCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                Text(
                                    text = "TOTAL CREDIT CARD DEBT (${displayCurrency.code})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = MoneyFormatter.format(cardsState.totalDebtCents, displayCurrency, hidden = hideBalances),
                                    style = KasiMoneyStyleLarge,
                                    color = if (cardsState.totalDebtCents > 0L) kasiColors.expense else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Combined limit: ${MoneyFormatter.formatCompact(cardsState.totalLimitCents, displayCurrency, hideBalances)} · Already subtracted from Dashboard total",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (cardsState.cards.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.CreditCard,
                                    title = "No credit cards added",
                                    message = "Add a Credit Card account to track credit limit, utilization, statement due dates, payments, and installment plans.",
                                    actionLabel = "Add credit card",
                                    onAction = onAddCreditCardAccount,
                                    actionTestTag = "empty_add_card_button"
                                )
                            }
                        } else {
                            items(cardsState.cards, key = { it.account.id }) { card ->
                                CreditCardHubCard(
                                    card = card,
                                    hideBalances = hideBalances,
                                    onOpen = { onOpenCardDetail(card.account.id) },
                                    onPay = { payCardTarget = card }
                                )
                            }
                        }
                    }

                    ObligationsTab.PEOPLE -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KasiCard(
                                    modifier = Modifier.weight(1f),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Text("Owed to me", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        MoneyFormatter.formatCompact(debtsState.totalOwedToMeCents, displayCurrency, hideBalances),
                                        style = KasiMoneyStyleMedium,
                                        color = kasiColors.income
                                    )
                                }
                                KasiCard(
                                    modifier = Modifier.weight(1f),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Text("I owe", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        MoneyFormatter.formatCompact(debtsState.totalIOweCents, displayCurrency, hideBalances),
                                        style = KasiMoneyStyleMedium,
                                        color = kasiColors.expense
                                    )
                                }
                            }
                        }

                        if (debtsState.personGroups.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Group,
                                    title = "No money lent or borrowed",
                                    message = "Track IOUs by person with partial repayments, due dates, existing debts, and write-offs.",
                                    actionLabel = "Record debt",
                                    onAction = { showAddDebtDialog = true },
                                    actionTestTag = "empty_add_debt_button"
                                )
                            }
                        } else {
                            items(debtsState.personGroups, key = { it.personName }) { group ->
                                PersonDebtGroupCard(
                                    group = group,
                                    displayCurrency = displayCurrency,
                                    hideBalances = hideBalances,
                                    onRepay = { repayDebtTarget = it },
                                    onWriteOff = { writeOffTarget = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLoanDialog) {
        AddLoanDialog(
            accounts = loansState.activeAccounts,
            onDismiss = { showAddLoanDialog = false },
            onCreate = { lender, currency, principal, rateBps, method, term, startDay, inst, dueDay, disbAcc, linkedCard, isExisting, openingOut, note ->
                onCreateLoan(
                    lender, currency, principal, rateBps, method, term, startDay, inst, dueDay,
                    disbAcc, linkedCard, isExisting, openingOut, note
                ) { newId ->
                    showAddLoanDialog = false
                    onOpenLoanDetail(newId)
                }
            }
        )
    }

    if (showAddDebtDialog) {
        AddDebtDialog(
            accounts = debtsState.activeAccounts,
            onDismiss = { showAddDebtDialog = false },
            onCreate = { person, direction, currency, amount, accId, dateDay, dueDay, isExisting, note ->
                onCreateDebt(person, direction, currency, amount, accId, dateDay, dueDay, isExisting, note)
                showAddDebtDialog = false
            }
        )
    }

    payCardTarget?.let { card ->
        PayCreditCardDialog(
            card = card,
            paymentAccounts = cardsState.paymentAccounts,
            onDismiss = { payCardTarget = null },
            onConfirm = { fromAcc, amountCents, feeCents, note ->
                onPayCard(fromAcc, card.account, amountCents, feeCents, note)
                payCardTarget = null
            }
        )
    }

    repayDebtTarget?.let { debtSummary ->
        RepayDebtDialog(
            debtSummary = debtSummary,
            accounts = debtsState.activeAccounts,
            onDismiss = { repayDebtTarget = null },
            onConfirm = { acc, amountCents, note ->
                onRecordDebtRepayment(debtSummary, acc, amountCents, note)
                repayDebtTarget = null
            }
        )
    }

    writeOffTarget?.let { debtSummary ->
        AlertDialog(
            onDismissRequest = { writeOffTarget = null },
            title = { Text("Write off remaining balance?") },
            text = {
                Text(
                    "Mark ${MoneyFormatter.format(debtSummary.remainingCents, debtSummary.debt.currency)} for ${debtSummary.debt.personName} as written off without changing any account balance."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onWriteOffDebt(debtSummary)
                        writeOffTarget = null
                    }
                ) { Text("Write off") }
            },
            dismissButton = {
                TextButton(onClick = { writeOffTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LoanSummaryCard(
    summary: LoanSummary,
    hideBalances: Boolean,
    onClick: () -> Unit
) {
    val loan = summary.loan
    val kasiColors = LocalKasiColors.current
    KasiCard(
        onClick = onClick,
        modifier = Modifier.testTag("loan_card_${loan.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                iconKey = if (loan.linkedCardAccountId != null) "credit_card" else "bank",
                colorHex = if (loan.isClosed) 0xFF9CA3AF else 0xFFF5A623
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(loan.lenderName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = buildString {
                        append(if (loan.linkedCardAccountId != null) "Card EPP" else loan.method.label)
                        append(" · ${(loan.annualRateBps / 100.0)}%")
                        if (loan.isClosed) append(" · Closed")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyFormatter.formatCompact(summary.remainingPrincipalCents, loan.currency, hideBalances),
                    style = KasiMoneyStyleMedium,
                    color = if (loan.isClosed) kasiColors.income else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "left",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { summary.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (loan.isClosed) kasiColors.income else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        summary.nextInstallment?.let { next ->
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Next: #${next.installmentNumber} due ${LocalDate.ofEpochDay(next.dueDateEpochDay).format(shortDueFmt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = MoneyFormatter.format(next.principalCents + next.interestCents, loan.currency, hidden = hideBalances),
                    style = KasiMoneyStyleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CreditCardHubCard(
    card: CreditCardSummary,
    hideBalances: Boolean,
    onOpen: () -> Unit,
    onPay: () -> Unit
) {
    val kasiColors = LocalKasiColors.current
    val utilColor = when {
        card.utilizationRatio >= 0.9f -> kasiColors.expense
        card.utilizationRatio >= 0.7f -> MaterialTheme.colorScheme.primary
        else -> kasiColors.income
    }
    KasiCard(
        onClick = onOpen,
        modifier = Modifier.testTag("credit_card_hub_${card.account.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(iconKey = "credit_card", colorHex = card.account.colorHex)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(card.account.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = buildString {
                        append(card.detail?.issuerName?.takeIf { it.isNotBlank() } ?: "Credit Card")
                        card.detail?.lastFourDigits?.takeIf { it.isNotBlank() }?.let { append(" •••• $it") }
                        if (card.activeEppCount > 0) append(" · ${card.activeEppCount} EPP")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyFormatter.format(card.debtCents, card.account.currency, hidden = hideBalances),
                    style = KasiMoneyStyleMedium,
                    color = if (card.debtCents > 0L) kasiColors.expense else MaterialTheme.colorScheme.onSurface
                )
                Text("owed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (card.creditLimitCents > 0L) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { card.utilizationRatio.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = utilColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "Available: ${MoneyFormatter.formatCompact(card.availableCreditCents, card.account.currency, hideBalances)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(card.utilizationRatio * 100).toInt()}% used",
                    style = MaterialTheme.typography.labelSmall,
                    color = utilColor
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.nextDueDate?.let { "Due ${it.format(shortDueFmt)}" } ?: "Tap to set limit & due day",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onPay,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pay Card")
            }
        }
    }
}

@Composable
private fun PersonDebtGroupCard(
    group: PersonDebtGroup,
    displayCurrency: CurrencyCode,
    hideBalances: Boolean,
    onRepay: (DebtSummary) -> Unit,
    onWriteOff: (DebtSummary) -> Unit
) {
    val kasiColors = LocalKasiColors.current
    val netColor = when {
        group.netCents > 0L -> kasiColors.income
        group.netCents < 0L -> kasiColors.expense
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    KasiCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    iconKey = "family_restroom",
                    colorHex = if (group.netCents >= 0L) 0xFF22C55E else 0xFFF87171,
                    size = 38.dp,
                    iconSize = 18.dp
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(group.personName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = when {
                            group.netCents > 0L -> "Owes you"
                            group.netCents < 0L -> "You owe"
                            else -> "Settled"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = MoneyFormatter.formatCompact(kotlin.math.abs(group.netCents), displayCurrency, hideBalances),
                style = KasiMoneyStyleMedium,
                color = netColor
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            group.items.forEach { ds ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        append(ds.debt.direction.label)
                                        if (ds.debt.note.isNotBlank()) append(" · ${ds.debt.note}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(ds.debt.status.label)
                                        ds.debt.dueDateEpochDay?.let {
                                            append(" · Due ${LocalDate.ofEpochDay(it).format(shortDueFmt)}")
                                        }
                                        if (ds.debt.isExistingOpening) append(" · Existing")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = MoneyFormatter.format(ds.remainingCents, ds.debt.currency, hidden = hideBalances),
                                style = KasiMoneyStyleSmall,
                                color = if (ds.debt.direction == DebtDirection.LENT) kasiColors.income else kasiColors.expense
                            )
                        }
                        if (ds.debt.status == DebtStatus.OPEN && ds.remainingCents > 0L) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onWriteOff(ds) }) {
                                    Text("Write off", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(4.dp))
                                TextButton(onClick = { onRepay(ds) }) {
                                    Text(if (ds.debt.direction == DebtDirection.LENT) "Mark received" else "Repay")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddLoanDialog(
    accounts: List<AccountEntity>,
    linkedCardAccount: AccountEntity? = null,
    onDismiss: () -> Unit,
    onCreate: (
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
        note: String
    ) -> Unit
) {
    var lender by remember { mutableStateOf(linkedCardAccount?.let { "${it.name} EPP" } ?: "") }
    var currency by remember { mutableStateOf(linkedCardAccount?.currency ?: CurrencyCode.LKR) }
    var principalText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf(if (linkedCardAccount != null) "0" else "14.5") }
    var method by remember { mutableStateOf(InterestMethod.REDUCING) }
    var termText by remember { mutableStateOf("12") }
    var dueDayText by remember { mutableStateOf("5") }
    var installmentText by remember { mutableStateOf("") }
    var isExisting by remember { mutableStateOf(false) }
    var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var note by remember { mutableStateOf("") }

    val principalCents = MoneyFormatter.parseToCents(principalText) ?: 0L
    val rateBps = ((rateText.toDoubleOrNull() ?: 0.0) * 100).toInt().coerceAtLeast(0)
    val termMonths = (termText.toIntOrNull() ?: 12).coerceAtLeast(1)
    val estimatedEmi = remember(principalCents, rateBps, method, termMonths) {
        if (principalCents > 0L) {
            LoanScheduleGenerator.calculateMonthlyInstallmentCents(principalCents, rateBps, method, termMonths)
        } else 0L
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (linkedCardAccount != null) "Convert to Card EPP" else "Add Loan")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = lender,
                    onValueChange = { lender = it },
                    label = { Text(if (linkedCardAccount != null) "Plan name" else "Lender / Bank") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().testTag("loan_lender_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { option ->
                        FilterChip(
                            selected = currency == option,
                            onClick = { currency = option },
                            label = { Text(option.code) }
                        )
                    }
                }
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it },
                    label = { Text(if (isExisting) "Outstanding balance" else "Principal amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("loan_principal_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Rate % p.a.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = termText,
                        onValueChange = { termText = it },
                        label = { Text("Months") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InterestMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it },
                        label = { Text("Due day (1-28)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = installmentText,
                        onValueChange = { installmentText = it },
                        label = { Text("Installment") },
                        placeholder = {
                            if (estimatedEmi > 0L) Text(MoneyFormatter.centsToInputString(estimatedEmi))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (estimatedEmi > 0L) {
                    Text(
                        text = "Est. monthly installment: ${MoneyFormatter.format(estimatedEmi, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (linkedCardAccount == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Existing loan", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Don't add money to any account",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = isExisting, onCheckedChange = { isExisting = it })
                    }
                    if (!isExisting && accounts.isNotEmpty()) {
                        Text("Deposit loan into:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(accounts, key = { it.id }) { acc ->
                                FilterChip(
                                    selected = selectedAccId == acc.id,
                                    onClick = { selectedAccId = acc.id },
                                    label = { Text(acc.name) }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = lender.isNotBlank() && principalCents > 0L,
                onClick = {
                    val customInst = MoneyFormatter.parseToCents(installmentText) ?: estimatedEmi
                    val dueDay = (dueDayText.toIntOrNull() ?: 5).coerceIn(1, 28)
                    onCreate(
                        lender, currency, principalCents, rateBps, method, termMonths,
                        LocalDate.now().toEpochDay(), customInst, dueDay,
                        if (isExisting) null else selectedAccId,
                        linkedCardAccount?.id,
                        isExisting,
                        if (isExisting) principalCents else 0L,
                        note
                    )
                },
                modifier = Modifier.testTag("save_loan_button")
            ) { Text("Create Loan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDebtDialog(
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onCreate: (
        personName: String,
        direction: DebtDirection,
        currency: CurrencyCode,
        amountCents: Long,
        accountId: Long?,
        dateEpochDay: Long,
        dueDateEpochDay: Long?,
        isExistingOpening: Boolean,
        note: String
    ) -> Unit
) {
    var personName by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(DebtDirection.LENT) }
    var currency by remember { mutableStateOf(CurrencyCode.LKR) }
    var amountText by remember { mutableStateOf("") }
    var isExisting by remember { mutableStateOf(false) }
    var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var dueDateEpochDay by remember { mutableStateOf<Long?>(null) }
    var showDuePicker by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    val amountCents = MoneyFormatter.parseToCents(amountText) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Money Lent / Borrowed") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebtDirection.entries.forEach { d ->
                        FilterChip(
                            selected = direction == d,
                            onClick = { direction = d },
                            label = { Text(d.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Person name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().testTag("debt_person_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { c ->
                        FilterChip(
                            selected = currency == c,
                            onClick = { currency = c },
                            label = { Text(c.code) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("debt_amount_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Existing debt", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Don't change any account balance",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isExisting, onCheckedChange = { isExisting = it })
                }
                if (!isExisting && accounts.isNotEmpty()) {
                    Text("Account:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts, key = { it.id }) { acc ->
                            FilterChip(
                                selected = selectedAccId == acc.id,
                                onClick = { selectedAccId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showDuePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        dueDateEpochDay?.let { "Due: ${LocalDate.ofEpochDay(it).format(shortDueFmt)}" }
                            ?: "Optional due date"
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = personName.isNotBlank() && amountCents > 0L,
                onClick = {
                    onCreate(
                        personName, direction, currency, amountCents,
                        if (isExisting) null else selectedAccId,
                        LocalDate.now().toEpochDay(), dueDateEpochDay, isExisting, note
                    )
                },
                modifier = Modifier.testTag("save_debt_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDuePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDuePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { ms ->
                            dueDateEpochDay = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                        }
                        showDuePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDuePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun PayCreditCardDialog(
    card: CreditCardSummary,
    paymentAccounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onConfirm: (fromAccount: AccountEntity, amountCents: Long, feeCents: Long, note: String) -> Unit
) {
    var selectedFromId by remember {
        mutableStateOf(
            card.detail?.defaultPaymentAccountId?.takeIf { id -> paymentAccounts.any { it.id == id } }
                ?: paymentAccounts.firstOrNull()?.id
        )
    }
    var amountText by remember { mutableStateOf(MoneyFormatter.centsToInputString(card.debtCents)) }
    var feeText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val fromAcc = paymentAccounts.firstOrNull { it.id == selectedFromId }
    val amountCents = MoneyFormatter.parseToCents(amountText) ?: 0L
    val feeCents = MoneyFormatter.parseToCents(feeText) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pay ${card.account.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (paymentAccounts.isEmpty()) {
                    Text("Add a bank or cash account first to pay this credit card.")
                } else {
                    Text("Pay from:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(paymentAccounts, key = { it.id }) { acc ->
                            FilterChip(
                                selected = selectedFromId == acc.id,
                                onClick = { selectedFromId = acc.id },
                                label = { Text("${acc.name} (${acc.currency.code})") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Payment amount") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("Optional fee (recorded as expense)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Recorded as a transfer — does not count as income or expense.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = fromAcc != null && amountCents > 0L,
                onClick = { fromAcc?.let { onConfirm(it, amountCents, feeCents, note) } }
            ) { Text("Pay Card") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RepayDebtDialog(
    debtSummary: DebtSummary,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onConfirm: (AccountEntity, Long, String) -> Unit
) {
    var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var amountText by remember { mutableStateOf(MoneyFormatter.centsToInputString(debtSummary.remainingCents)) }
    var note by remember { mutableStateOf("") }
    val acc = accounts.firstOrNull { it.id == selectedAccId }
    val amountCents = MoneyFormatter.parseToCents(amountText) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (debtSummary.debt.direction == DebtDirection.LENT) "Receive from ${debtSummary.debt.personName}"
                else "Repay ${debtSummary.debt.personName}"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Remaining: ${MoneyFormatter.format(debtSummary.remainingCents, debtSummary.debt.currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts, key = { it.id }) { a ->
                        FilterChip(
                            selected = selectedAccId == a.id,
                            onClick = { selectedAccId = a.id },
                            label = { Text(a.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Repayment amount (partial OK)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = acc != null && amountCents > 0L,
                onClick = { acc?.let { onConfirm(it, amountCents, note) } }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
