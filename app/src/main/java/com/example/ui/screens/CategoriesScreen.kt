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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CategoryEntity
import com.example.domain.model.CategoryKind
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.IconBadge
import com.example.ui.components.IconPickerRow
import com.example.ui.components.KasiCard
import com.example.ui.components.KasiIcons
import com.example.ui.viewmodel.CategoriesUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    uiState: CategoriesUiState,
    onSaveCategory: (
        existingId: Long,
        name: String,
        parentId: Long?,
        kind: CategoryKind,
        colorHex: Long,
        iconKey: String
    ) -> Unit,
    onToggleArchive: (CategoryEntity) -> Unit,
    onBack: () -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Categories") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCategory = null
                    showEditor = true
                },
                modifier = Modifier.testTag("add_category_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add category")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.activeGroups, key = { it.parent.id }) { group ->
                    KasiCard(
                        onClick = {
                            editingCategory = group.parent
                            showEditor = true
                        },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(iconKey = group.parent.iconKey, colorHex = group.parent.colorHex)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(group.parent.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = buildString {
                                        append(group.parent.kind.label)
                                        if (group.subcategories.isNotEmpty()) {
                                            append(" · ${group.subcategories.size} subcategories")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onToggleArchive(group.parent) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Archive,
                                    contentDescription = "Archive ${group.parent.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (group.subcategories.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                group.subcategories.forEach { sub ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconBadge(
                                            iconKey = sub.iconKey,
                                            colorHex = sub.colorHex,
                                            size = 32.dp,
                                            iconSize = 16.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = sub.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = {
                                                editingCategory = sub
                                                showEditor = true
                                            }
                                        ) {
                                            Text("Edit")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.archivedCategories.isNotEmpty()) {
                    item {
                        Text(
                            text = "Archived (${uiState.archivedCategories.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp, start = 4.dp)
                        )
                    }
                    items(uiState.archivedCategories, key = { it.id }) { cat ->
                        KasiCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconBadge(iconKey = cat.iconKey, colorHex = cat.colorHex)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onToggleArchive(cat) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Unarchive,
                                        contentDescription = "Restore ${cat.name}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        CategoryEditorDialog(
            existing = editingCategory,
            parentOptions = uiState.parentOptions,
            onDismiss = { showEditor = false },
            onSave = { name, parentId, kind, colorHex, iconKey ->
                onSaveCategory(
                    editingCategory?.id ?: 0L,
                    name,
                    parentId,
                    kind,
                    colorHex,
                    iconKey
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun CategoryEditorDialog(
    existing: CategoryEntity?,
    parentOptions: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (String, Long?, CategoryKind, Long, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var kind by remember { mutableStateOf(existing?.kind ?: CategoryKind.EXPENSE) }
    var parentId by remember { mutableStateOf(existing?.parentId) }
    var colorHex by remember { mutableLongStateOf(existing?.colorHex ?: KasiIcons.colorPalette.first()) }
    var iconKey by remember { mutableStateOf(existing?.iconKey ?: "category") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                if (existing == null || existing.parentId != null) {
                    Text(
                        text = "Parent (optional subcategory)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = parentId == null,
                            onClick = { parentId = null },
                            label = { Text("None") }
                        )
                        parentOptions.take(2).forEach { parent ->
                            FilterChip(
                                selected = parentId == parent.id,
                                onClick = { parentId = parent.id },
                                label = { Text(parent.name.take(10)) }
                            )
                        }
                    }
                }
                ColorSwatchRow(selectedColorHex = colorHex, onSelect = { colorHex = it })
                IconPickerRow(
                    selectedIconKey = iconKey,
                    accentColorHex = colorHex,
                    onSelect = { iconKey = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, parentId, kind, colorHex, iconKey) },
                modifier = Modifier.testTag("save_category_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
