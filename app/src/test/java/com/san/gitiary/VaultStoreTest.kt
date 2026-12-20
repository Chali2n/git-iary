package com.san.gitiary

import com.san.gitiary.data.VaultRules
import com.san.gitiary.data.VaultStore
import com.san.gitiary.data.VaultType
import com.san.gitiary.data.ViewTab
import com.san.gitiary.logic.EditorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneOffset
import java.time.ZonedDateTime

class VaultStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val fixedNow: ZonedDateTime =
        ZonedDateTime.of(2026, 12, 20, 11, 0, 0, 0, ZoneOffset.ofHours(-5))

    private fun newStore(now: ZonedDateTime = fixedNow): VaultStore =
        VaultStore(File(temp.root, "vaults/default")) { now }

    @Test
    fun firstRunSeedsOneNoteOneDiaryAndTwoInboxCaptures() {
        val store = newStore()
        store.ensureSeeded()
        val files = store.scan()

        assertEquals(4, files.size)

        val notes = files.filter { VaultRules.inView(it, ViewTab.NOTES) }
        assertEquals(1, notes.size)
        assertEquals("Welcome — this is a note", notes.first().title)
        assertTrue(notes.first().filename.startsWith("note-"))

        val diary = files.filter { VaultRules.inView(it, ViewTab.TIMELINE) }
        assertEquals(1, diary.size)
        assertEquals("2026-12-20.md", diary.first().filename)
        assertEquals("2026-12-20", diary.first().dateText)
        assertEquals(4, diary.first().mood)

        val inbox = files.filter { VaultRules.inView(it, ViewTab.INBOX) }
        assertEquals(2, inbox.size)
        assertEquals(2, inbox.map { it.category }.distinct().size)
        assertTrue(inbox.any { it.filename.startsWith("inbox-") })
    }

    @Test
    fun reseedingDoesNotHappenOnceFolderExistsEvenIfEmpty() {
        val store = newStore()
        store.ensureSeeded()
        val dir = store.directory()
        dir.listFiles()!!.forEach { it.delete() }
        assertTrue(store.scan().isEmpty())
        store.ensureSeeded()
        assertEquals(0, store.scan().size)
    }

    @Test
    fun inboxCaptureWritesExactTextAndFrontMatter() {
        val store = newStore()
        val text = "  Hello **world**\nsecond line  "
        val captured = store.captureInbox(text, "ideas")
        assertEquals("inbox-20261220-110000.md", captured.filename)

        val raw = File(store.directory(), captured.filename).readText()
        val expected = """---
type: inbox
category: ideas
created: 2026-12-20T11:00:00-05:00
---
  Hello **world**
second line  """
        assertEquals(expected, raw)

        val parsed = store.read(captured.filename)!!
        assertEquals("inbox", parsed.get("type"))
        assertEquals("ideas", parsed.get("category"))
        assertEquals("2026-12-20T11:00:00-05:00", parsed.get("created"))
        assertEquals(text, parsed.body)
    }

    @Test
    fun categoryDefaultsToLastUsedOrUncategorized() {
        val store = newStore()
        val first = store.captureInbox("no category yet", null)
        assertEquals("uncategorized", first.category)

        val second = store.captureInbox("with ideas", "ideas")
        assertEquals("ideas", second.category)
        assertEquals("ideas", store.lastUsedCategory())

        val third = store.captureInbox("reuses last", null)
        assertEquals("ideas", third.category)
    }

    @Test
    fun sameSecondCapturesGetUniqueTimestampedFilenames() {
        val store = newStore()
        val first = store.captureInbox("one", "ideas")
        val second = store.captureInbox("two", "ideas")
        assertEquals("inbox-20261220-110000.md", first.filename)
        assertEquals("inbox-20261220-110001.md", second.filename)
    }

    @Test
    fun fileItFlipsTypeOnlyAndKeepsFilenameCategoryAndBodyByteIdentical() {
        val store = newStore()
        val captured = store.captureInbox("Keep\nthis body  exactly.", "ideas")
        val beforeRaw = File(store.directory(), captured.filename).readText()
        val beforeBody = store.read(captured.filename)!!.body

        val filed = store.fileIt(captured.filename, VaultType.NOTE)
        assertEquals(captured.filename, filed.filename)
        assertEquals("ideas", filed.category)
        assertEquals(beforeBody, store.read(captured.filename)!!.body)

        val afterRaw = File(store.directory(), captured.filename).readText()
        val expected = beforeRaw.replaceFirst("type: inbox", "type: note")
        assertEquals(expected, afterRaw)
        assertEquals("note", store.read(captured.filename)!!.get("type"))

        val files = store.scan()
        assertTrue(VaultRules.inView(files.first { it.filename == captured.filename }, ViewTab.NOTES))
        assertFalse(VaultRules.inView(files.first { it.filename == captured.filename }, ViewTab.INBOX))
    }

    @Test
    fun fileItAsDiaryLandsInTimelineNotNotesOrInbox() {
        val store = newStore()
        val captured = store.captureInbox("A diary moment", "journal")
        val filed = store.fileIt(captured.filename, VaultType.DIARY)
        assertEquals("diary", filed.document.get("type"))
        assertEquals("journal", filed.document.get("category"))
        val files = store.scan()
        assertTrue(VaultRules.inView(files.first { it.filename == captured.filename }, ViewTab.TIMELINE))
        assertFalse(VaultRules.inView(files.first { it.filename == captured.filename }, ViewTab.NOTES))
        assertFalse(VaultRules.inView(files.first { it.filename == captured.filename }, ViewTab.INBOX))
        // Filing as diary does not invent a date key — only type changed.
        assertNull(filed.document.get("date"))
        assertNotNull(filed.diaryDate())
    }

    @Test(expected = IllegalArgumentException::class)
    fun fileItRejectsInboxTarget() {
        val store = newStore()
        val captured = store.captureInbox("text", "ideas")
        store.fileIt(captured.filename, VaultType.INBOX)
    }

    @Test
    fun renameTitleChangesTitleNeverFilename() {
        val store = newStore()
        val created = store.createNote()
        val renamed = store.renameTitle(created.filename, "Renamed note")
        assertEquals(created.filename, renamed.filename)
        assertEquals("Renamed note", renamed.title)
        assertEquals(created.document.body, renamed.document.body)
        assertTrue(File(store.directory(), created.filename).isFile)
    }

    @Test
    fun newNoteUsesTimestampedFilenameAndTemplateOrder() {
        val store = newStore()
        val note = store.createNote()
        assertEquals("note-20261220-110000.md", note.filename)
        val expected = """---
type: note
title:
created: 2026-12-20T11:00:00-05:00
category:
---
"""
        assertEquals(expected, File(store.directory(), note.filename).readText())
    }

    @Test
    fun todayDiaryIsCreatedOnFirstWriteOnly() {
        val store = newStore()
        val draft = store.todayDiaryFile()
        assertEquals("2026-12-20.md", draft.filename)
        assertFalse(File(store.directory(), draft.filename).exists())
        assertEquals("diary", draft.document.get("type"))
        assertEquals("2026-12-20", draft.document.get("date"))
        assertEquals(EditorMode.EDIT, com.san.gitiary.logic.EditorRules.initialMode(draft.document))

        store.saveDocument(draft.filename, draft.document.copy(body = "Today was good."))
        assertTrue(File(store.directory(), draft.filename).exists())
        val reopened = store.todayDiaryFile()
        assertEquals("Today was good.", reopened.body)
        assertEquals("diary", reopened.document.get("type"))
    }

    @Test
    fun todayDiaryFilenameChangesAcrossYearBoundary() {
        val dec31 = ZonedDateTime.of(2026, 12, 31, 23, 59, 59, 0, ZoneOffset.ofHours(-5))
        val store = newStore(dec31)
        assertEquals("2026-12-31.md", store.todayDiaryFile().filename)

        val jan1 = dec31.plusSeconds(1)
        assertEquals("2027-01-01.md", newStore(jan1).todayDiaryFile().filename)
    }

    @Test
    fun savingNoFrontMatterFileKeepsOriginalShape() {
        val store = newStore()
        store.directory().mkdirs()
        val original = "# Plain\n\nNo front matter.\n"
        File(store.directory(), "plain.md").writeText(original)
        val loaded = store.load("plain.md")!!
        assertFalse(loaded.document.hasFrontMatter)
        assertEquals(original, loaded.document.body)

        val edited = loaded.document.copy(body = "# Plain\n\nEdited body.\n")
        store.saveDocument("plain.md", edited)
        assertEquals("# Plain\n\nEdited body.\n", File(store.directory(), "plain.md").readText())
    }
}
