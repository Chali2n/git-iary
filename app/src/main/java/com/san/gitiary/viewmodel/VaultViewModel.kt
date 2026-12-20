package com.san.gitiary.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.san.gitiary.data.MarkdownDocument
import com.san.gitiary.data.VaultFile
import com.san.gitiary.data.VaultStore
import com.san.gitiary.data.VaultType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val store = VaultStore(File(application.filesDir, "vaults/default"))

    private val _files = MutableStateFlow<List<VaultFile>>(emptyList())
    val files: StateFlow<List<VaultFile>> = _files.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _defaultCategory = MutableStateFlow<String?>(null)
    val defaultCategory: StateFlow<String?> = _defaultCategory.asStateFlow()

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                store.ensureSeeded()
                _defaultCategory.value = store.lastUsedCategory()
                _files.value = store.scan()
            }
            _loaded.value = true
        }
    }

    private suspend fun reload() {
        withContext(Dispatchers.IO) {
            _files.value = store.scan()
            _defaultCategory.value = store.lastUsedCategory()
        }
    }

    fun createNote(onCreated: (VaultFile) -> Unit) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { store.createNote() }
            reload()
            onCreated(file)
        }
    }

    fun openToday(onOpened: (VaultFile) -> Unit) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { store.todayDiaryFile() }
            reload()
            onOpened(file)
        }
    }

    fun captureInbox(text: String, category: String?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.captureInbox(text, category) }
            reload()
        }
    }

    fun fileIt(filename: String, target: VaultType) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.fileIt(filename, target) }
            reload()
        }
    }

    fun deleteFile(filename: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.delete(filename) }
            reload()
        }
    }

    fun renameTitle(filename: String, title: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.renameTitle(filename, title) }
            reload()
        }
    }

    suspend fun saveDocumentNow(filename: String, document: MarkdownDocument) {
        withContext(Dispatchers.IO) {
            store.saveDocument(filename, document)
            _files.value = store.scan()
        }
    }

    fun saveDocumentInBackground(filename: String, document: MarkdownDocument) {
        viewModelScope.launch {
            saveDocumentNow(filename, document)
        }
    }
}
