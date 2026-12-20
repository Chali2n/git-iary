package com.san.gitiary

import com.san.gitiary.data.FrontMatterParser
import com.san.gitiary.data.VaultFile
import com.san.gitiary.data.VaultRules
import com.san.gitiary.data.VaultType
import com.san.gitiary.data.ViewTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VaultRulesTest {

    private fun file(
        name: String,
        text: String,
        modified: Long = 0L
    ): VaultFile = VaultFile(name, FrontMatterParser.parse(text), modified)

    private val note = file(
        "note-20261220-110000.md",
        "---\ntype: note\ntitle: Shopping list\ncreated: 2026-12-20T11:00:00-05:00\ncategory:\n---\nMilk and eggs"
    )
    private val diary = file(
        "2026-12-20.md",
        "---\ntype: diary\ndate: 2026-12-20\ntitle: A day\nmood: 4\ncategory:\n---\nDiary body"
    )
    private val inboxIdeas = file(
        "inbox-20261220-110000.md",
        "---\ntype: inbox\ncategory: ideas\ncreated: 2026-12-20T11:00:00-05:00\n---\nIdea text"
    )
    private val inboxReading = file(
        "inbox-20261220-110100.md",
        "---\ntype: inbox\ncategory: reading\ncreated: 2026-12-20T11:01:00-05:00\n---\nReading text"
    )
    private val untyped = file(
        "plain.md",
        "No front matter here\nJust text"
    )

    @Test
    fun typeCombinationsLandInExactlyTheirViews() {
        assertTrue(VaultRules.inView(note, ViewTab.NOTES))
        assertFalse(VaultRules.inView(note, ViewTab.TIMELINE))
        assertFalse(VaultRules.inView(note, ViewTab.INBOX))

        assertTrue(VaultRules.inView(diary, ViewTab.TIMELINE))
        assertFalse(VaultRules.inView(diary, ViewTab.NOTES))
        assertFalse(VaultRules.inView(diary, ViewTab.INBOX))

        assertTrue(VaultRules.inView(inboxIdeas, ViewTab.INBOX))
        assertFalse(VaultRules.inView(inboxIdeas, ViewTab.NOTES))
        assertFalse(VaultRules.inView(inboxIdeas, ViewTab.TIMELINE))
    }

    @Test
    fun untypedFileAppearsInNotesOnly() {
        assertEquals(VaultType.NOTE, untyped.effectiveType)
        assertTrue(VaultRules.inView(untyped, ViewTab.NOTES))
        assertFalse(VaultRules.inView(untyped, ViewTab.TIMELINE))
        assertFalse(VaultRules.inView(untyped, ViewTab.INBOX))
        assertEquals("No front matter here Just text", untyped.headline)
    }

    @Test
    fun inboxCategoryFilterMatchesCaseInsensitivelyAndAllShowsEverything() {
        assertTrue(VaultRules.matchesInboxCategory(inboxIdeas, null))
        assertTrue(VaultRules.matchesInboxCategory(inboxIdeas, "ideas"))
        assertTrue(VaultRules.matchesInboxCategory(inboxIdeas, "IDEAS"))
        assertFalse(VaultRules.matchesInboxCategory(inboxIdeas, "reading"))
        assertEquals(listOf("ideas", "reading"), VaultRules.inboxCategories(listOf(note, inboxReading, inboxIdeas, diary)))
    }

    @Test
    fun inboxSortsOldestToNewestBetweenCategories() {
        val sorted = VaultRules.sortInbox(listOf(inboxReading, inboxIdeas))
        assertEquals(listOf(inboxIdeas, inboxReading), sorted)
    }

    @Test
    fun timelineSortsNewestDateFirst() {
        val older = file(
            "2026-12-19.md",
            "---\ntype: diary\ndate: 2026-12-19\nmood: 2\n---\nOlder"
        )
        val newer = file(
            "2026-12-20.md",
            "---\ntype: diary\ndate: 2026-12-20\nmood: 5\n---\nNewer"
        )
        assertEquals(listOf(newer, older), VaultRules.sortTimeline(listOf(older, newer)))
        assertEquals(2, older.mood)
        assertEquals(5, newer.mood)
    }

    @Test
    fun notesSortNewestModifiedFirst() {
        val old = file(
            "note-20261220-100000.md",
            "---\ntype: note\ntitle: Old\n---\nOld",
            modified = 1000L
        )
        val new = file(
            "note-20261220-110000.md",
            "---\ntype: note\ntitle: New\n---\nNew",
            modified = 2000L
        )
        assertEquals(listOf(new, old), VaultRules.sortNotes(listOf(old, new)))
    }

    @Test
    fun searchMatchesTitleOrFilenameOnly() {
        assertTrue(VaultRules.matchesSearch(note, "shopping"))
        assertTrue(VaultRules.matchesSearch(note, "20261220"))
        assertTrue(VaultRules.matchesSearch(note, ""))
        assertFalse(VaultRules.matchesSearch(note, "Milk"))
        assertTrue(VaultRules.matchesSearch(untyped, "plain"))
    }

    @Test
    fun diaryDateFallsBackFromMetaToFilenameToCreated() {
        val fromMeta = file(
            "inbox-filed.md",
            "---\ntype: diary\ndate: 2026-12-20\ncategory: ideas\ncreated: 2026-12-18T09:00:00-05:00\n---\nBody"
        )
        assertEquals(LocalDate.of(2026, 12, 20), fromMeta.diaryDate())

        val fromFilename = file("2026-12-19.md", "---\ntype: diary\n---\nBody")
        assertEquals(LocalDate.of(2026, 12, 19), fromFilename.diaryDate())

        val fromCreated = file(
            "inbox-20261218-090000.md",
            "---\ntype: diary\ncategory: ideas\ncreated: 2026-12-18T09:00:00-05:00\n---\nBody"
        )
        assertEquals(LocalDate.of(2026, 12, 18), fromCreated.diaryDate())
    }
}
