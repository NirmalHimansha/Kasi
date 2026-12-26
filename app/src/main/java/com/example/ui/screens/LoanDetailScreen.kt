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
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.material3.Switch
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
import com.example.data.local.entity.InstallmentStatus
import com.example.data.local.entity.LoanInstallmentEntity
import com.example.domain.calculator.ExtraPaymentMode
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.MonthBoundaryHelper
import com.example.ui.components.KasiCard
import com.example.ui.theme.KasiMoneyStyleLarge
import com.example.ui.theme.KasiMoneyStyleSmall
import com.example.ui.theme.LocalKasiColors
import com.example.ui.viewmodel.LoansUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val scheduleDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailScreen(
    loanId: Long,
    uiState: LoansUiState,
    onRecordPayment: (
        payFromAccountId: Long,
        principalCents: Long,
        interestCents: Long,
        feeCents: Long,
        installmentToMarkPaid: LoanInstallmentEntity?,
        isExtraPayment: Boolean,
        extraPaymentMode: ExtraPaymentMode,
        note: String
    ) -> Unit,
    onEditInstallment: (LoanInstallmentEntity, Long, Long) -> Unit,
    onBack: () -> Unit
) {
    val summary = remember(loanId, uiState) {
        (uiState.activeLoans + uiState.closedLoans).firstOrNull { it.loan.id == loanId }
    }
    val installments = uiState.installmentsByLoan[loanId].orEmpty()
    val history = uiState.transactionsByLoan[loanId].orEmpty()
    val hideBalances = uiState.preferences.hideBalances
    val kasiColors = LocalKasiColors.current

    var showPayDialog by remember { mutableStateOf(false) }
    var payAsExtra by remember { mutableStateOf(false) }
    var payInstallmentTarget by remember { mutableStateOf<LoanInstallmentEntity?>(null) }
    var editInstallmentTarget by remember { mutableStateOf<LoanInstallmentEntity?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(summary?.loan?.lenderName ?: "Loan Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        if (summary == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Loan not found", style = MaterialTheme.typography.titleMedium)
            }
            return@Scaffold
        }

        val loan = summary.loan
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
                        Text(
                            text = "REMAINING CAPITAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = MoneyFormatter.format(summary.remainingPrincipalCents, loan.currency, hidden = hideBalances),
                            style = KasiMoneyStyleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { summary.progress },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = if (loan.isClosed) kasiColors.income else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Paid capital", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(MoneyFormatter.formatCompact(summary.paidPrincipalCents, loan.currency, hideBalances), style = KasiMoneyStyleSmall, color = kasiColors.income)
                            }
                            Column {
                                Text("Paid interest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(MoneyFormatter.formatCompact(summary.paidInterestCents, loan.currency, hideBalances), style = KasiMoneyStyleSmall, color = kasiColors.expense)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total interest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(MoneyFormatter.formatCompact(summary.totalScheduledInterestCents, loan.currency, hideBalances), style = KasiMoneyStyleSmall)
                            }
                        }
                    }
                }

                if (!loan.isClosed && uiState.activeAccounts.isNotEmpty()) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    payAsExtra = false
                                    payInstallmentTarget = summary.nextInstallment
                                    showPayDialog = true
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Pay Installment")
                            }
                            OutlinedButton(
                                onClick = {
                                    payAsExtra = true
                                    payInstallmentTarget = null
                                    showPayDialog = true
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Extra Payment")
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Repayment Schedule (${installments.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Tap any pending row to edit capital & interest to match your lender statement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(installments, key = { it.id }) { inst ->
                    val isPaid = inst.status == InstallmentStatus.PAID
                    KasiCard(
                        onClick = if (!isPaid) ({ editInstallmentTarget = inst }) else null,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (isPaid) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Paid", tint = kasiColors.income)
                                Spacer(Modifier.width(8.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${inst.installmentNumber} · ${LocalDate.ofEpochDay(inst.dueDateEpochDay).format(scheduleDateFmt)}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = buildString {
                                        append("Cap ${MoneyFormatter.formatCompact(inst.principalCents, loan.currency, hideBalances)}")
                                        append(" + Int ${MoneyFormatter.formatCompact(inst.interestCents, loan.currency, hideBalances)}")
                                        if (inst.isUserEdited) append(" · Edited")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = MoneyFormatter.format(inst.principalCents + inst.interestCents, loan.currency, hidden = hideBalances),
                                style = KasiMoneyStyleSmall,
                                color = if (isPaid) kasiColors.income else MaterialTheme.colorScheme.onSurface
                            )
                            if (!isPaid) {
                                IconButton(onClick = { editInstallmentTarget = inst }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit installment", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                if (history.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("Payment & Ledger History", style = MaterialTheme.typography.titleMedium)
                    }
                    items(history, key = { it.id }) { tx ->
                        KasiCard(contentPadding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.type.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${MonthBoundaryHelper.formatDateTime(tx.timestamp)}${if (tx.note.isNotBlank()) " · ${tx.note}" else ""}",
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

    if (showPayDialog && summary != null) {
        RecordLoanPaymentDialog(
            loanCurrency = summary.loan.currency,
            accounts = uiState.activeAccounts,
            defaultPrincipal = if (payAsExtra) 0L else (payInstallmentTarget?.principalCents ?: summary.loan.installmentCents),
            defaultInterest = if (payAsExtra) 0L else (payInstallmentTarget?.interestCents ?: 0L),
            initialExtra = payAsExtra,
            onDismiss = { showPayDialog = false },
            onConfirm = { accId, cap, intr, fee, isExtra, mode, note ->
                onRecordPayment(accId, cap, intr, fee, if (isExtra) null else payInstallmentTarget, isExtra, mode, note)
                showPayDialog = false
            }
        )
    }

    editInstallmentTarget?.let { inst ->
        EditInstallmentDialog(
            installment = inst,
            onDismiss = { editInstallmentTarget = null },
            onSave = { p, i ->
                onEditInstallment(inst, p, i)
                editInstallmentTarget = null
            }
        )
    }
}

@Composable
private fun RecordLoanPaymentDialog(
    loanCurrency: com.example.domain.model.CurrencyCode,
    accounts: List<AccountEntity>,
    defaultPrincipal: Long,
    defaultInterest: Long,
    initialExtra: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, Long, Long, Boolean, ExtraPaymentMode, String) -> Unit
) {
    var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var principalText by remember { mutableStateOf(MoneyFormatter.centsToInputString(defaultPrincipal)) }
    var interestText by remember { mutableStateOf(MoneyFormatter.centsToInputString(defaultInterest)) }
    var feeText by remember { mutableStateOf("") }
    var isExtra by remember { mutableStateOf(initialExtra) }
    var mode by remember { mutableStateOf(ExtraPaymentMode.REDUCE_TERM) }
    var note by remember { mutableStateOf("") }

    val pCents = MoneyFormatter.parseToCents(principalText) ?: 0L
    val iCents = MoneyFormatter.parseToCents(interestText) ?: 0L
    val fCents = MoneyFormatter.parseToCents(feeText) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isExtra) "Extra / Early Payment" else "Record Loan Payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts, key = { it.id }) { acc ->
                        FilterChip(
                            selected = selectedAccId == acc.id,
                            onClick = { selectedAccId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it },
                    label = { Text("Capital (${loanCurrency.symbol}) — reduces loan") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = interestText,
                    onValueChange = { interestText = it },
                    label = { Text("Interest (${loanCurrency.symbol}) — expense") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it },
                    label = { Text("Optional fee (${loanCurrency.symbol}) — expense") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Early / extra payment", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isExtra, onCheckedChange = { isExtra = it })
                }
                if (isExtra) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExtraPaymentMode.entries.forEach { option ->
                            FilterChip(
                                selected = mode == option,
                                onClick = { mode = option },
                                label = { Text(option.label) }
                            )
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
                enabled = selectedAccId != 0L && (pCents > 0L || iCents > 0L || fCents > 0L),
                onClick = { onConfirm(selectedAccId, pCents, iCents, fCents, isExtra, mode, note) }
            ) { Text("Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditInstallmentDialog(
    installment: LoanInstallmentEntity,
    onDismiss: () -> Unit,
    onSave: (Long, Long) -> Unit
) {
    var principalText by remember { mutableStateOf(MoneyFormatter.centsToInputString(installment.principalCents)) }
    var interestText by remember { mutableStateOf(MoneyFormatter.centsToInputString(installment.interestCents)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Installment #${installment.installmentNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it },
                    label = { Text("Capital amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = interestText,
                    onValueChange = { interestText = it },
                    label = { Text("Interest amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = MoneyFormatter.parseToCents(principalText) ?: 0L
                    val i = MoneyFormatter.parseToCents(interestText) ?: 0L
                    onSave(p, i)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
