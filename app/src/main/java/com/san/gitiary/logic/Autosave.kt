package com.san.gitiary.logic

import com.san.gitiary.data.MarkdownDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class EditorMode { PREVIEW, EDIT }

object EditorRules {
    const val AUTOSAVE_DEBOUNCE_MS = 500L

    /** Existing files open in preview; empty or brand-new files open in edit. */
    fun initialMode(document: MarkdownDocument): EditorMode {
        val title = document.get("title").orEmpty()
        return if (document.body.isBlank() && title.isBlank()) {
            EditorMode.EDIT
        } else {
            EditorMode.PREVIEW
        }
    }

    fun wordCount(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }
}

/**
 * Debounced autosave. Call [scheduleSave] on every change; [flush] writes
 * immediately (used when leaving the editor).
 */
class Autosave(
    private val scope: CoroutineScope,
    private val debounceMs: Long = EditorRules.AUTOSAVE_DEBOUNCE_MS,
    private val saveAction: suspend () -> Unit,
    private val onSaving: () -> Unit = {},
    private val onSaved: () -> Unit = {}
) {
    private var pending: Job? = null

    fun scheduleSave() {
        pending?.cancel()
        onSaving()
        pending = scope.launch {
            delay(debounceMs)
            saveAction()
            pending = null
            onSaved()
        }
    }

    suspend fun flush() {
        pending?.cancel()
        pending = null
        onSaving()
        saveAction()
        onSaved()
    }

    fun cancel() {
        pending?.cancel()
        pending = null
    }
}
