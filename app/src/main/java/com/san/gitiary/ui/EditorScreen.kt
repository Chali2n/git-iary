package com.san.gitiary.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.san.gitiary.data.MarkdownDocument
import com.san.gitiary.data.VaultFile
import com.san.gitiary.logic.Autosave
import com.san.gitiary.logic.EditorMode
import com.san.gitiary.logic.EditorRules
import com.san.gitiary.viewmodel.VaultViewModel

private enum class SaveState { SAVED, SAVING }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    file: VaultFile,
    viewModel: VaultViewModel,
    onClose: () -> Unit
) {
    val filename = file.filename
    var document by remember(filename) { mutableStateOf(file.document) }
    var mode by remember(filename) { mutableStateOf(EditorRules.initialMode(file.document)) }
    var saveState by remember(filename) { mutableStateOf(SaveState.SAVED) }
    var dirty by remember(filename) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latestDocument = rememberUpdatedState(document)
    val isDark = LocalIsDark.current

    val autosave = remember(filename) {
        Autosave(
            scope = scope,
            debounceMs = EditorRules.AUTOSAVE_DEBOUNCE_MS,
            saveAction = { viewModel.saveDocumentNow(filename, latestDocument.value) },
            onSaving = { saveState = SaveState.SAVING },
            onSaved = {
                saveState = SaveState.SAVED
                dirty = false
            }
        )
    }

    fun updateDocument(updated: MarkdownDocument) {
        document = updated
        dirty = true
        autosave.scheduleSave()
    }

    val close: () -> Unit = {
        if (dirty) {
            autosave.cancel()
            viewModel.saveDocumentInBackground(filename, document)
        } else {
            autosave.cancel()
        }
        onClose()
    }

    BackHandler(onBack = close)

    DisposableEffect(filename) {
        onDispose {
            if (dirty) {
                autosave.cancel()
                viewModel.saveDocumentInBackground(filename, latestDocument.value)
            } else {
                autosave.cancel()
            }
        }
    }

    val savedLabel = if (saveState == SaveState.SAVING) "Saving…" else if (dirty) "Edited" else "Saved"
    val wordCount = EditorRules.wordCount(document.body)
    val isDiary = document.get("type")?.lowercase() == "diary"

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = close) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(savedLabel, style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "$wordCount words",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            mode = if (mode == EditorMode.EDIT) EditorMode.PREVIEW else EditorMode.EDIT
                        }
                    ) {
                        Text(if (mode == EditorMode.EDIT) "Preview" else "Edit")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            OutlinedTextField(
                value = document.get("title").orEmpty(),
                onValueChange = { newTitle -> updateDocument(document.set("title", newTitle)) },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
            if (isDiary) {
                MoodPicker(
                    currentMood = document.get("mood")?.trim()?.toIntOrNull()?.takeIf { it in 1..5 },
                    isDark = isDark,
                    onSelect = { level ->
                        val current = document.get("mood")?.trim()?.toIntOrNull()
                        val updated = if (current == level) {
                            document.remove("mood")
                        } else {
                            document.set("mood", level.toString())
                        }
                        updateDocument(updated)
                    }
                )
            }
            if (mode == EditorMode.EDIT) {
                OutlinedTextField(
                    value = document.body,
                    onValueChange = { newBody ->
                        updateDocument(document.copy(body = newBody))
                    },
                    placeholder = { Text("Write in Markdown…") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrect = true
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            } else {
                MarkdownPreview(
                    markdown = document.body,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MoodPicker(
    currentMood: Int?,
    isDark: Boolean,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (level in 1..5) {
            val label = MoodPalette.labels[level - 1]
            val selected = currentMood == level
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button) { onSelect(level) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MoodPalette.colorFor(level, isDark))
                        .then(
                            if (selected) {
                                Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
