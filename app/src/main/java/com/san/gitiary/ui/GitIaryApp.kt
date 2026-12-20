package com.san.gitiary.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.san.gitiary.data.AppTheme
import com.san.gitiary.data.SettingsStore
import com.san.gitiary.data.VaultFile
import com.san.gitiary.data.ViewTab
import com.san.gitiary.viewmodel.VaultViewModel

@Composable
fun GitIaryApp() {
    val context = LocalContext.current
    var theme by remember { mutableStateOf(SettingsStore.getTheme(context)) }

    GitIaryTheme(theme = theme) {
        val viewModel: VaultViewModel = viewModel()
        val files by viewModel.files.collectAsState()
        val loaded by viewModel.loaded.collectAsState()
        val defaultCategory by viewModel.defaultCategory.collectAsState()

        var tab by rememberSaveable { mutableStateOf(ViewTab.NOTES) }
        var settingsOpen by rememberSaveable { mutableStateOf(false) }
        var editorFile by remember { mutableStateOf<VaultFile?>(null) }
        var notesQuery by rememberSaveable { mutableStateOf("") }
        var inboxFilter by remember { mutableStateOf<String?>(null) }
        var inboxDraft by rememberSaveable { mutableStateOf("") }
        var composerCategory by rememberSaveable { mutableStateOf("") }

        val notesListState = rememberLazyListState()
        val timelineListState = rememberLazyListState()
        val inboxListState = rememberLazyListState()

        LaunchedEffect(loaded, defaultCategory) {
            if (composerCategory.isBlank() && loaded) {
                composerCategory = SettingsStore.getLastCategory(context)
                    ?: defaultCategory
                    ?: "uncategorized"
            }
        }

        val editor = editorFile
        if (editor != null) {
            EditorScreen(
                file = editor,
                viewModel = viewModel,
                onClose = { editorFile = null }
            )
            return@GitIaryTheme
        }

        if (settingsOpen) {
            SettingsScreen(
                theme = theme,
                onThemeChange = { newTheme ->
                    theme = newTheme
                    SettingsStore.setTheme(context, newTheme)
                },
                onBack = { settingsOpen = false }
            )
            return@GitIaryTheme
        }

        Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == ViewTab.NOTES,
                        onClick = { tab = ViewTab.NOTES },
                        icon = { Icon(Icons.Default.List, contentDescription = null) },
                        label = { Text("Notes") }
                    )
                    NavigationBarItem(
                        selected = tab == ViewTab.TIMELINE,
                        onClick = { tab = ViewTab.TIMELINE },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text("Timeline") }
                    )
                    NavigationBarItem(
                        selected = tab == ViewTab.INBOX,
                        onClick = { tab = ViewTab.INBOX },
                        icon = { Icon(Icons.Default.Email, contentDescription = null) },
                        label = { Text("Inbox") }
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (!loaded) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    when (tab) {
                        ViewTab.NOTES -> NotesScreen(
                            files = files,
                            query = notesQuery,
                            onQueryChange = { notesQuery = it },
                            listState = notesListState,
                            onOpen = { editorFile = it },
                            onCreate = {
                                viewModel.createNote { created -> editorFile = created }
                            },
                            onRename = { filename, title -> viewModel.renameTitle(filename, title) },
                            onDelete = { filename -> viewModel.deleteFile(filename) },
                            onOpenSettings = { settingsOpen = true }
                        )
                        ViewTab.TIMELINE -> TimelineScreen(
                            files = files,
                            listState = timelineListState,
                            onOpen = { editorFile = it },
                            onToday = {
                                viewModel.openToday { opened -> editorFile = opened }
                            }
                        )
                        ViewTab.INBOX -> InboxScreen(
                            files = files,
                            filter = inboxFilter,
                            onFilterChange = { inboxFilter = it },
                            composerCategory = composerCategory,
                            onComposerCategoryChange = { composerCategory = it },
                            draft = inboxDraft,
                            onDraftChange = { inboxDraft = it },
                            listState = inboxListState,
                            onOpen = { editorFile = it },
                            onSend = { text, category ->
                                composerCategory = category
                                SettingsStore.setLastCategory(context, category)
                                viewModel.captureInbox(text, category)
                            },
                            onFileIt = { filename, target -> viewModel.fileIt(filename, target) },
                            onDelete = { filename -> viewModel.deleteFile(filename) }
                        )
                    }
                }
            }
        }
    }
}
