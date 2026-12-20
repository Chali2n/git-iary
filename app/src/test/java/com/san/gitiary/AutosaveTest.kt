package com.san.gitiary

import com.san.gitiary.data.FrontMatterParser
import com.san.gitiary.data.VaultStore
import com.san.gitiary.logic.Autosave
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneOffset
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class AutosaveTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val fixedNow: ZonedDateTime =
        ZonedDateTime.of(2026, 12, 20, 11, 0, 0, 0, ZoneOffset.ofHours(-5))

    @Test
    fun autosaveWritesExactTextAfterDebounce() = runTest {
        val store = VaultStore(File(temp.root, "vaults/default")) { fixedNow }
        val note = store.createNote()
        val edited = note.document.copy(body = "Hello **world**\nline two\n")
        var savedCallbacks = 0

        val autosave = Autosave(
            scope = this,
            debounceMs = 500L,
            saveAction = { store.saveDocument(note.filename, edited) },
            onSaved = { savedCallbacks++ }
        )
        autosave.scheduleSave()

        advanceTimeBy(499)
        runCurrent()
        assertEquals("", store.read(note.filename)!!.body)
        assertEquals(0, savedCallbacks)

        advanceTimeBy(1)
        runCurrent()
        assertEquals("Hello **world**\nline two\n", store.read(note.filename)!!.body)
        assertEquals(edited.render(), File(store.directory(), note.filename).readText())
        assertEquals(1, savedCallbacks)
    }

    @Test
    fun rapidEditsOnlyWriteTheLatestText() = runTest {
        val store = VaultStore(File(temp.root, "vaults/default")) { fixedNow }
        val note = store.createNote()
        var latest = note.document.copy(body = "first")
        val autosave = Autosave(
            scope = this,
            debounceMs = 500L,
            saveAction = { store.saveDocument(note.filename, latest) }
        )

        autosave.scheduleSave()
        advanceTimeBy(300)
        runCurrent()
        latest = note.document.copy(body = "second and final")
        autosave.scheduleSave()

        advanceTimeBy(300)
        runCurrent()
        // 600ms since first edit, but only 300ms since the second: still not saved.
        assertEquals("", store.read(note.filename)!!.body)

        advanceTimeBy(200)
        runCurrent()
        assertEquals("second and final", store.read(note.filename)!!.body)
    }

    @Test
    fun flushWritesImmediatelyAndCancelsPendingDebounce() = runTest {
        val store = VaultStore(File(temp.root, "vaults/default")) { fixedNow }
        val note = store.createNote()
        var saveCount = 0
        val autosave = Autosave(
            scope = this,
            debounceMs = 500L,
            saveAction = {
                saveCount++
                store.saveDocument(note.filename, note.document.copy(body = "flushed text"))
            }
        )

        autosave.scheduleSave()
        advanceTimeBy(100)
        runCurrent()
        assertFalse(store.read(note.filename)!!.body.isNotEmpty())

        autosave.flush()
        assertEquals(1, saveCount)
        assertEquals("flushed text", store.read(note.filename)!!.body)

        advanceTimeBy(1000)
        runCurrent()
        assertEquals(1, saveCount)

        // Saving a no-front-matter doc keeps its original shape.
        val plain = FrontMatterParser.parse("plain body")
        assertEquals("plain body", plain.render())
        assertTrue(plain.body.isNotEmpty())
    }
}
