package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.CategoryKind
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.MonthBoundaryHelper
import com.example.ui.components.KasiIcons
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalKasiColors
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickTransactionSheet(
    editing: TransactionEntity?,
    activeAccounts: List<AccountEntity>,
    activeCategories: List<CategoryEntity>,
    lastUsedAccountId: Long?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        categoryId: Long?,
        timestamp: Long,
        note: String
    ) -> Unit,
    onDelete: ((TransactionEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val kasiColors = LocalKasiColors.current

    var type by remember(editing) {
        mutableStateOf(
            when (editing?.type) {
                TransactionType.INCOME -> TransactionType.INCOME
                else -> TransactionType.EXPENSE
            }
        )
    }
    var amountBuffer by remember(editing) {
        mutableStateOf(editing?.let { MoneyFormatter.centsToInputString(it.amountCents) } ?: "")
    }
    var selectedAccountId by remember(editing, activeAccounts, lastUsedAccountId) {
        mutableLongStateOf(
            editing?.accountId
                ?: lastUsedAccountId?.takeIf { id -> activeAccounts.any { it.id == id } }
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
        )
    }
    val filteredCategories = remember(activeCategories, type) {
        activeCategories.filter { cat ->
            cat.kind == CategoryKind.BOTH ||
                (type == TransactionType.EXPENSE && cat.kind == CategoryKind.EXPENSE) ||
                (type == TransactionType.INCOME && cat.kind == CategoryKind.INCOME)
        }
    }
    var selectedCategoryId by remember(editing, filteredCategories) {
        mutableStateOf(
            editing?.categoryId?.takeIf { id -> filteredCategories.any { it.id == id } }
                ?: filteredCategories.firstOrNull()?.id
        )
    }
    var timestamp by remember(editing) { mutableLongStateOf(editing?.timestamp ?: System.currentTimeMillis()) }
    var note by remember(editing) { mutableStateOf(editing?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedAccount = activeAccounts.firstOrNull { it.id == selectedAccountId }
    val currency = selectedAccount?.currency ?: CurrencyCode.LKR
    val accentColor = if (type == TransactionType.INCOME) kasiColors.income else kasiColors.expense
    val parsedCents = MoneyFormatter.parseToCents(amountBuffer) ?: 0L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: Expense / Income toggle + optional delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == TransactionType.EXPENSE,
                        onClick = { type = TransactionType.EXPENSE },
                        label = { Text("Expense") },
                        modifier = Modifier.testTag("tx_type_expense")
                    )
                    FilterChip(
                        selected = type == TransactionType.INCOME,
                        onClick = { type = TransactionType.INCOME },
                        label = { Text("Income") },
                        modifier = Modifier.testTag("tx_type_income")
                    )
                }
                if (editing != null && onDelete != null) {
                    IconButton(
                        onClick = {
                            onDelete(editing)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("delete_tx_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete transaction",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Large tabular amount display
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = currency.symbol,
                        style = MaterialTheme.typography.titleLarge,
                        color = accentColor
                    )
                    Text(
                        text = if (amountBuffer.isEmpty()) "0.00" else amountBuffer,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("amount_display")
                    )
                }
            }

            // Account chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(activeAccounts, key = { it.id }) { account ->
                    val selected = account.id == selectedAccountId
                    FilterChip(
                        selected = selected,
                        onClick = { selectedAccountId = account.id },
                        label = { Text("${account.name} (${account.currency.code})") },
                        modifier = Modifier.testTag("tx_account_${account.id}")
                    )
                }
            }

            // Category tile grid (tap 2 of the 3-tap flow)
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 176.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(filteredCategories, key = { it.id }) { cat ->
                    val selected = cat.id == selectedCategoryId
                    val catColor = Color(cat.colorHex)
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) catColor.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .clickable { selectedCategoryId = cat.id }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("tx_category_${cat.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = KasiIcons.byKey(cat.iconKey),
                            contentDescription = cat.name,
                            tint = if (selected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Note & Date row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Add note (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_note_input")
                )
                Surface(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.height(54.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = "Pick date",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = MonthBoundaryHelper.formatDayHeader(
                                MonthBoundaryHelper.localDateOf(timestamp)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Built-in Numeric Keypad
            NumericKeypad(
                onKey = { key ->
                    amountBuffer = appendAmountKey(amountBuffer, key)
                },
                onBackspace = {
                    if (amountBuffer.isNotEmpty()) amountBuffer = amountBuffer.dropLast(1)
                }
            )

            // Save button (tap 3 of 3-tap flow)
            Button(
                onClick = {
                    if (parsedCents > 0L && selectedAccountId != 0L) {
                        onSave(
                            editing?.id ?: 0L,
                            type,
                            parsedCents,
                            selectedAccountId,
                            selectedCategoryId,
                            timestamp,
                            note
                        )
                    }
                },
                enabled = parsedCents > 0L && selectedAccountId != 0L,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_tx_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (editing == null) "Save ${type.label}" else "Update ${type.label}")
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = timestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                            val currentTime = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalTime()
                            val keepTime: LocalTime = currentTime
                            timestamp = pickedDate.atTime(keepTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

private fun appendAmountKey(current: String, key: String): String {
    if (key == ".") {
        if (current.contains(".")) return current
        return if (current.isEmpty()) "0." else "$current."
    }
    if (current == "0") return key
    val dotIndex = current.indexOf('.')
    if (dotIndex != -1 && current.length - dotIndex - 1 >= 2) return current
    if (current.replace(".", "").length >= 11) return current
    return current + key
}

@Composable
private fun NumericKeypad(
    onKey: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(".", "0", "DEL")
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { label ->
                    Surface(
                        onClick = {
                            if (label == "DEL") onBackspace() else onKey(label)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("keypad_${if (label == ".") "dot" else label.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (label == "DEL") {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Backspace",
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = label,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
