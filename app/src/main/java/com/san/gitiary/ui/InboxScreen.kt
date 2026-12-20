package com.san.gitiary.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.san.gitiary.data.VaultFile
import com.san.gitiary.data.VaultRules
import com.san.gitiary.data.VaultType
import com.san.gitiary.data.ViewTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    files: List<VaultFile>,
    filter: String?,
    onFilterChange: (String?) -> Unit,
    composerCategory: String,
    onComposerCategoryChange: (String) -> Unit,
    draft: String,
    onDraftChange: (String) -> Unit,
    listState: LazyListState,
    onOpen: (VaultFile) -> Unit,
    onSend: (String, String) -> Unit,
    onFileIt: (String, VaultType) -> Unit,
    onDelete: (String) -> Unit
) {
    val inboxFiles = remember(files) {
        VaultRules.sortInbox(files.filter { VaultRules.inView(it, ViewTab.INBOX) })
    }
    val categories = remember(files) { VaultRules.inboxCategories(files) }
    val chipCategories = remember(categories, filter) {
        if (filter != null && categories.none { it.equals(filter, ignoreCase = true) }) {
            categories + filter
        } else {
            categories
        }
    }
    val pickerCategories = remember(files, composerCategory) {
        val base = (VaultRules.allCategories(files) + listOf(composerCategory, "uncategorized"))
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
        base
    }
    val visible = remember(inboxFiles, filter) {
        inboxFiles.filter { VaultRules.matchesInboxCategory(it, filter) }
    }

    var categoryMenuOpen by remember { mutableStateOf(false) }
    var newCategoryDialogOpen by remember { mutableStateOf(false) }
    var fileItTarget by remember { mutableStateOf<VaultFile?>(null) }
    var deleteTarget by remember { mutableStateOf<VaultFile?>(null) }

    // Keep the newest capture in view when a capture was just sent, without
    // disturbing preserved scroll position when returning to the tab.
    var lastVisibleCount by remember { mutableStateOf(visible.size) }
    LaunchedEffect(visible.size, filter) {
        if (visible.size > lastVisibleCount && visible.isNotEmpty()) {
            listState.scrollToItem(visible.lastIndex)
        }
        lastVisibleCount = visible.size
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Inbox") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (inboxFiles.isEmpty()) {
                    Text(
                        text = "Nothing captured yet — type below and send",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                } else if (visible.isEmpty()) {
                    Text(
                        text = "No captures in this category — pick All or type below",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(visible, key = { it.filename }) { file ->
                            CaptureBubble(
                                file = file,
                                onOpen = { onOpen(file) },
                                onFileItRequest = { fileItTarget = file },
                                onDeleteRequest = { deleteTarget = file }
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == null,
                    onClick = { onFilterChange(null) },
                    label = { Text("All") }
                )
                for (category in chipCategories) {
                    FilterChip(
                        selected = filter != null && filter.equals(category, ignoreCase = true),
                        onClick = { onFilterChange(category) },
                        label = { Text(category) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    OutlinedButton(
                        onClick = { categoryMenuOpen = true },
                        modifier = Modifier.widthIn(max = 132.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = composerCategory.ifBlank { "uncategorized" },
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Pick category")
                    }
                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false }
                    ) {
                        for (category in pickerCategories) {
                            DropdownMenuItem(
                                text = { Text(category) },
                                onClick = {
                                    onComposerCategoryChange(category)
                                    categoryMenuOpen = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("New category…") },
                            onClick = {
                                categoryMenuOpen = false
                                newCategoryDialogOpen = true
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Capture a thought…") },
                    maxLines = 4
                )
                FilledIconButton(
                    onClick = {
                        val category = composerCategory.ifBlank { "uncategorized" }
                        onSend(draft, category)
                        onDraftChange("")
                        if (filter != null && !filter.equals(category, ignoreCase = true)) {
                            onFilterChange(null)
                        }
                    },
                    enabled = draft.isNotBlank()
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Send capture")
                }
            }
        }
    }

    if (newCategoryDialogOpen) {
        NewCategoryDialog(
            onConfirm = { name ->
                onComposerCategoryChange(name)
                newCategoryDialogOpen = false
            },
            onDismiss = { newCategoryDialogOpen = false }
        )
    }

    fileItTarget?.let { file ->
        FileItDialog(
            onPick = { target ->
                onFileIt(file.filename, target)
                fileItTarget = null
            },
            onDismiss = { fileItTarget = null }
        )
    }

    deleteTarget?.let { file ->
        ConfirmDeleteDialog(
            title = "Delete capture?",
            message = "“${file.headline.take(80)}” will be removed from the vault folder.",
            onConfirm = {
                onDelete(file.filename)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CaptureBubble(
    file: VaultFile,
    onOpen: () -> Unit,
    onFileItRequest: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Box(modifier = Modifier.widthIn(max = 320.dp)) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 4.dp,
                    bottomStart = 16.dp,
                    bottomEnd = 16.dp
                ),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                tonalElevation = 1.dp,
                modifier = Modifier.combinedClickable(
                    onClick = onOpen,
                    onLongClick = { menuOpen = true }
                )
            ) {
                Column(modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = file.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Capture actions",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = file.body,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                DropdownMenuItem(
                    text = { Text("File it") },
                    onClick = {
                        menuOpen = false
                        onFileItRequest()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuOpen = false
                        onDeleteRequest()
                    }
                )
            }
        }
    }
}

@Composable
private fun NewCategoryDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New category") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Category name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
