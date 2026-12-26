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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.InterestMethod
import com.example.domain.model.CurrencyCode
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.MonthBoundaryHelper
import com.example.ui.components.KasiCard
import com.example.ui.theme.KasiMoneyStyleLarge
import com.example.ui.theme.KasiMoneyStyleSmall
import com.example.ui.theme.LocalKasiColors
import com.example.ui.viewmodel.CreditCardsUiState
import java.time.format.DateTimeFormatter
import java.util.Locale

private val cardDueDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditCardDetailScreen(
    accountId: Long,
    cardsState: CreditCardsUiState,
    onSaveDetail: (
        creditLimitCents: Long,
        statementDay: Int,
        dueDay: Int,
        minPaymentBps: Int,
        defaultPaymentAccountId: Long?,
        issuerName: String,
        lastFourDigits: String
    ) -> Unit,
    onPayCard: (fromAccount: AccountEntity, cardAccount: AccountEntity, amountCents: Long, feeCents: Long, note: String) -> Unit,
    onCreateEppLoan: (
        lenderName: String,
        currency: CurrencyCode,
        principalCents: Long,
        annualRateBps: Int,
        method: InterestMethod,
        termMonths: Int,
        startDateEpochDay: Long,
        installmentCents: Long,
        dueDay: Int,
        linkedCardAccountId: Long,
        note: String
    ) -> Unit,
    onOpenLoanDetail: (Long) -> Unit,
    onEditAccount: () -> Unit,
    onBack: () -> Unit
) {
    val card = remember(accountId, cardsState) { cardsState.cards.firstOrNull { it.account.id == accountId } }
    val linkedEpps = cardsState.linkedLoansByCard[accountId].orEmpty()
    val cardTxs = cardsState.transactionsByAccount[accountId].orEmpty().take(15)
    val hideBalances = cardsState.preferences.hideBalances
    val kasiColors = LocalKasiColors.current

    var showPayDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showAddEppDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(card?.account?.name ?: "Credit Card") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onEditAccount) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit account")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        if (card == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Card not found")
            }
            return@Scaffold
        }

        val utilColor = when {
            card.utilizationRatio >= 0.9f -> kasiColors.expense
            card.utilizationRatio >= 0.7f -> MaterialTheme.colorScheme.primary
            else -> kasiColors.income
        }

        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    KasiCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Text("CURRENT DEBT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = MoneyFormatter.format(card.debtCents, card.account.currency, hidden = hideBalances),
                            style = KasiMoneyStyleLarge,
                            color = if (card.debtCents > 0L) kasiColors.expense else MaterialTheme.colorScheme.onSurface
                        )
                        if (card.creditLimitCents > 0L) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { card.utilizationRatio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = utilColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Limit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(MoneyFormatter.formatCompact(card.creditLimitCents, card.account.currency, hideBalances), style = KasiMoneyStyleSmall)
                                }
                                Column {
                                    Text("Available", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(MoneyFormatter.formatCompact(card.availableCreditCents, card.account.currency, hideBalances), style = KasiMoneyStyleSmall, color = kasiColors.income)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Est. Min Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(MoneyFormatter.formatCompact(card.estimatedMinDueCents, card.account.currency, hideBalances), style = KasiMoneyStyleSmall)
                                }
                            }
                        }
                        card.nextDueDate?.let { due ->
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Statement day ${card.detail?.statementDay ?: "-"} · Next payment due ${due.format(cardDueDateFmt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showPayDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Pay Card") }
                        OutlinedButton(
                            onClick = { showAddEppDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Add EPP Plan") }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Card Limit, Statement & Due Settings") }
                }

                item {
                    Text("Installment Plans (EPP)", style = MaterialTheme.typography.titleMedium)
                }
                if (linkedEpps.isEmpty()) {
                    item {
                        KasiCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Text(
                                "No installment plans linked to this card. Tap \"Add EPP Plan\" to track 0% or interest-bearing card installments like a loan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(linkedEpps, key = { it.loan.id }) { epp ->
                        KasiCard(onClick = { onOpenLoanDetail(epp.loan.id) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(epp.loan.lenderName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${epp.remainingInstallmentsCount} installments left",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    MoneyFormatter.format(epp.remainingPrincipalCents, epp.loan.currency, hidden = hideBalances),
                                    style = KasiMoneyStyleSmall
                                )
                            }
                        }
                    }
                }

                if (cardTxs.isNotEmpty()) {
                    item {
                        Text("Recent Card Activity", style = MaterialTheme.typography.titleMedium)
                    }
                    items(cardTxs, key = { it.id }) { tx ->
                        KasiCard(contentPadding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.note.ifBlank { tx.type.label }, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        MonthBoundaryHelper.formatDateTime(tx.timestamp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    MoneyFormatter.format(tx.amountCents, tx.currency, hidden = hideBalances),
                                    style = KasiMoneyStyleSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPayDialog && card != null) {
        PayCreditCardDialog(
            card = card,
            paymentAccounts = cardsState.paymentAccounts,
            onDismiss = { showPayDialog = false },
            onConfirm = { fromAcc, amount, fee, note ->
                onPayCard(fromAcc, card.account, amount, fee, note)
                showPayDialog = false
            }
        )
    }

    if (showAddEppDialog && card != null) {
        AddLoanDialog(
            accounts = cardsState.paymentAccounts,
            linkedCardAccount = card.account,
            onDismiss = { showAddEppDialog = false },
            onCreate = { lender, currency, principal, rateBps, method, term, startDay, inst, dueDay, _, _, _, _, note ->
                onCreateEppLoan(lender, currency, principal, rateBps, method, term, startDay, inst, dueDay, card.account.id, note)
                showAddEppDialog = false
            }
        )
    }

    if (showSettingsDialog && card != null) {
        var limitText by remember { mutableStateOf(MoneyFormatter.centsToInputString(card.creditLimitCents)) }
        var statementDayText by remember { mutableStateOf((card.detail?.statementDay ?: 15).toString()) }
        var dueDayText by remember { mutableStateOf((card.detail?.dueDay ?: 5).toString()) }
        var minPctText by remember { mutableStateOf(((card.detail?.minPaymentBps ?: 500) / 100.0).toString()) }
        var issuer by remember { mutableStateOf(card.detail?.issuerName ?: "") }
        var lastFour by remember { mutableStateOf(card.detail?.lastFourDigits ?: "") }
        var defaultPayId by remember { mutableStateOf(card.detail?.defaultPaymentAccountId) }

        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Card Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("Credit limit (${card.account.currency.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = statementDayText,
                            onValueChange = { statementDayText = it },
                            label = { Text("Statement day") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dueDayText,
                            onValueChange = { dueDayText = it },
                            label = { Text("Due day") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = issuer,
                            onValueChange = { issuer = it },
                            label = { Text("Bank / Issuer") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lastFour,
                            onValueChange = { lastFour = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("Last 4") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = minPctText,
                        onValueChange = { minPctText = it },
                        label = { Text("Minimum payment %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (cardsState.paymentAccounts.isNotEmpty()) {
                        Text("Default payment account:", style = MaterialTheme.typography.labelSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(cardsState.paymentAccounts, key = { it.id }) { acc ->
                                FilterChip(
                                    selected = defaultPayId == acc.id,
                                    onClick = { defaultPayId = acc.id },
                                    label = { Text(acc.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveDetail(
                            MoneyFormatter.parseToCents(limitText) ?: 0L,
                            (statementDayText.toIntOrNull() ?: 15).coerceIn(1, 28),
                            (dueDayText.toIntOrNull() ?: 5).coerceIn(1, 28),
                            ((minPctText.toDoubleOrNull() ?: 5.0) * 100).toInt().coerceIn(100, 10_000),
                            defaultPayId,
                            issuer,
                            lastFour
                        )
                        showSettingsDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Cancel") } }
        )
    }
}
