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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.domain.model.AccountType
import com.example.domain.model.CurrencyCode
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.IconPickerRow
import com.example.ui.components.KasiCard
import com.example.ui.components.KasiIcons
import com.example.ui.viewmodel.AccountsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditorScreen(
    accountId: Long,
    viewModel: AccountsViewModel,
    onBack: () -> Unit,
    initialType: AccountType = AccountType.CASH
) {
    var existingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var canDelete by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(initialType) }
    var currency by remember { mutableStateOf(CurrencyCode.LKR) }
    var openingBalanceText by remember { mutableStateOf("") }
    var colorHex by remember { mutableLongStateOf(KasiIcons.colorPalette.first()) }
    var iconKey by remember { mutableStateOf(KasiIcons.defaultKeyForAccount(initialType)) }
    var includeInTotal by remember { mutableStateOf(true) }
    var isArchived by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var balanceError by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(accountId) {
        if (accountId != 0L) {
            val loaded = viewModel.getAccount(accountId)
            existingAccount = loaded
            if (loaded != null) {
                name = loaded.name
                type = loaded.type
                currency = loaded.currency
                openingBalanceText = MoneyFormatter.centsToInputString(loaded.openingBalanceCents)
                colorHex = loaded.colorHex
                iconKey = loaded.iconKey
                includeInTotal = loaded.includeInTotal
                isArchived = loaded.isArchived
                canDelete = viewModel.canDeleteAccount(loaded.id)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (accountId == 0L) "New Account" else "Edit Account") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("account_editor_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            nameError = null
                        },
                        label = { Text("Account name") },
                        placeholder = { Text("e.g. Cash Wallet, Commercial Bank") },
                        isError = nameError != null,
                        supportingText = nameError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_name_input")
                    )
                }

                item {
                    Text(
                        text = "Account type",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccountType.entries.take(2).forEach { option ->
                            FilterChip(
                                selected = type == option,
                                onClick = {
                                    type = option
                                    if (accountId == 0L) iconKey = KasiIcons.defaultKeyForAccount(option)
                                },
                                label = { Text(option.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccountType.entries.drop(2).forEach { option ->
                            FilterChip(
                                selected = type == option,
                                onClick = {
                                    type = option
                                    if (accountId == 0L) iconKey = KasiIcons.defaultKeyForAccount(option)
                                },
                                label = { Text(option.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Currency",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CurrencyCode.entries.forEach { option ->
                            FilterChip(
                                selected = currency == option,
                                onClick = { currency = option },
                                label = { Text("${option.code} (${option.symbol})") },
                                modifier = Modifier.testTag("currency_chip_${option.code.lowercase()}")
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = openingBalanceText,
                        onValueChange = {
                            openingBalanceText = it
                            balanceError = null
                        },
                        label = {
                            Text(
                                if (type == AccountType.CREDIT_CARD) "Opening balance (negative = debt)"
                                else "Opening balance (${currency.symbol})"
                            )
                        },
                        placeholder = { Text("0.00") },
                        isError = balanceError != null,
                        supportingText = balanceError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_opening_balance_input")
                    )
                }

                item {
                    Text(
                        text = "Color",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    ColorSwatchRow(selectedColorHex = colorHex, onSelect = { colorHex = it })
                }

                item {
                    Text(
                        text = "Icon",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    IconPickerRow(
                        selectedIconKey = iconKey,
                        accentColorHex = colorHex,
                        onSelect = { iconKey = it }
                    )
                }

                item {
                    KasiCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Include in total balance",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Shows this account in Dashboard net worth.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = includeInTotal,
                                onCheckedChange = { includeInTotal = it }
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            if (name.trim().isEmpty()) {
                                nameError = "Enter an account name"
                                return@Button
                            }
                            val parsed = if (openingBalanceText.isBlank()) {
                                0L
                            } else {
                                MoneyFormatter.parseToCents(openingBalanceText, allowNegative = true)
                            }
                            if (parsed == null) {
                                balanceError = "Enter a valid number"
                                return@Button
                            }
                            viewModel.saveAccount(
                                existingId = accountId,
                                name = name,
                                type = type,
                                currency = currency,
                                openingBalanceCents = parsed,
                                colorHex = colorHex,
                                iconKey = iconKey,
                                includeInTotal = includeInTotal,
                                isArchived = isArchived,
                                onSaved = onBack
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_account_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (accountId == 0L) "Create Account" else "Save Changes")
                    }
                }

                if (existingAccount != null) {
                    item {
                        val acc = existingAccount!!
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.toggleArchive(acc)
                                    onBack()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("archive_account_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = if (acc.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (acc.isArchived) "Unarchive" else "Archive")
                            }
                            if (canDelete) {
                                OutlinedButton(
                                    onClick = { showDeleteDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("delete_account_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        if (!canDelete) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Accounts with transactions cannot be deleted. You can archive them to preserve history.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog && existingAccount != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete account?") },
            text = { Text("This empty account will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.tryDeleteAccount(existingAccount!!, onDeleted = onBack)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
