package com.san.gitiary

import com.san.gitiary.data.DiaryNaming
import com.san.gitiary.data.FrontMatterParser
import com.san.gitiary.logic.EditorMode
import com.san.gitiary.logic.EditorRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class DiaryAndEditorTest {

    @Test
    fun diaryFilenameMapsBothWaysIncludingBoundaries() {
        val dates = listOf(
            LocalDate.of(2025, 12, 31),
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2024, 2, 29),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2026, 6, 1)
        )
        for (date in dates) {
            val filename = DiaryNaming.filenameFor(date)
            assertEquals(date, DiaryNaming.dateFromFilename(filename))
        }
        assertEquals("2025-12-31.md", DiaryNaming.filenameFor(LocalDate.of(2025, 12, 31)))
        assertEquals("2026-01-01.md", DiaryNaming.filenameFor(LocalDate.of(2026, 1, 1)))
        assertEquals("2024-02-29.md", DiaryNaming.filenameFor(LocalDate.of(2024, 2, 29)))
    }

    @Test
    fun nonDateFilenamesDoNotParseAsDiaryDates() {
        assertNull(DiaryNaming.dateFromFilename("note-20261220-110000.md"))
        assertNull(DiaryNaming.dateFromFilename("inbox-20261220-110000.md"))
        assertNull(DiaryNaming.dateFromFilename("2026-13-01.md"))
        assertNull(DiaryNaming.dateFromFilename("2026-02-30.md"))
        assertNull(DiaryNaming.dateFromFilename("2026-1-1.md"))
    }

    @Test
    fun timestampNamingCrossesMonthAndYearBoundariesAtLocalMidnight() {
        val endOfYear = ZonedDateTime.of(2026, 12, 31, 23, 59, 59, 0, ZoneOffset.ofHours(-5))
        val newYear = endOfYear.plusSeconds(1)
        assertEquals("20261231-235959", DiaryNaming.timestampFor(endOfYear))
        assertEquals("20270101-000000", DiaryNaming.timestampFor(newYear))
        assertEquals(
            "note-20270101-000000.md",
            "note-${DiaryNaming.timestampFor(newYear)}.md"
        )
    }

    @Test
    fun previewVsEditInitialState() {
        val newNote = FrontMatterParser.parse(
            "---\ntype: note\ntitle:\ncreated: 2026-12-20T11:00:00-05:00\ncategory:\n---\n"
        )
        assertEquals(EditorMode.EDIT, EditorRules.initialMode(newNote))

        val plainEmpty = FrontMatterParser.parse("")
        assertEquals(EditorMode.EDIT, EditorRules.initialMode(plainEmpty))

        val existingNote = FrontMatterParser.parse(
            "---\ntype: note\ntitle: Shopping list\n---\nMilk"
        )
        assertEquals(EditorMode.PREVIEW, EditorRules.initialMode(existingNote))

        val titledOnly = FrontMatterParser.parse(
            "---\ntype: diary\ntitle: A day\n---\n"
        )
        assertEquals(EditorMode.PREVIEW, EditorRules.initialMode(titledOnly))

        val seededInbox = FrontMatterParser.parse(
            "---\ntype: inbox\ncategory: ideas\ncreated: 2026-12-20T11:00:00-05:00\n---\nIdea"
        )
        assertEquals(EditorMode.PREVIEW, EditorRules.initialMode(seededInbox))
    }

    @Test
    fun wordCountCountsWhitespaceSeparatedWords() {
        assertEquals(0, EditorRules.wordCount(""))
        assertEquals(0, EditorRules.wordCount("   \n\t "))
        assertEquals(1, EditorRules.wordCount("one"))
        assertEquals(4, EditorRules.wordCount("one two\n\nthree\tfour "))
    }
}
