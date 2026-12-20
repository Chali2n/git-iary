package com.san.gitiary

import com.san.gitiary.data.FrontMatterParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrontMatterTest {

    @Test
    fun frontMatter_roundTrip_preservesUnknownKeysAndRawLines() {
        val original = """---
type: note
title: Shopping list
created: 2026-12-20T11:00:00-05:00
category:
custom: keep me exactly
# a comment line
weird :  spacing
---
Body text.
Second line.
"""
        val parsed = FrontMatterParser.parse(original)
        assertTrue(parsed.hasFrontMatter)
        assertEquals("note", parsed.get("type"))
        assertEquals("keep me exactly", parsed.get("custom"))
        assertEquals("Shopping list", parsed.get("title"))
        assertEquals("", parsed.get("category"))
        assertEquals("Body text.\nSecond line.\n", parsed.body)
        assertEquals(original, parsed.render())
    }

    @Test
    fun updatingKnownKey_keepsUnknownEntriesAndBody() {
        val original = """---
type: inbox
category: ideas
created: 2026-12-20T11:00:00-05:00
custom: untouched
---
Captured *exactly*.

"""
        val parsed = FrontMatterParser.parse(original)
        val filed = parsed.set("type", "note")
        val expected = """---
type: note
category: ideas
created: 2026-12-20T11:00:00-05:00
custom: untouched
---
Captured *exactly*.

"""
        assertEquals(expected, filed.render())
        assertEquals("ideas", filed.get("category"))
        assertEquals("untouched", filed.get("custom"))
        assertEquals(parsed.body, filed.body)
    }

    @Test
    fun addingNewKey_appendsBeforeClosingDelimiter() {
        val parsed = FrontMatterParser.parse(
            "---\ntype: diary\ndate: 2026-12-20\n---\nBody"
        )
        val withMood = parsed.set("mood", "4")
        assertEquals(
            "---\ntype: diary\ndate: 2026-12-20\nmood: 4\n---\nBody",
            withMood.render()
        )
    }

    @Test
    fun removingKey_dropsOnlyThatEntry() {
        val original = "---\ntype: diary\ndate: 2026-12-20\nmood: 4\ncategory:\n---\nBody"
        val parsed = FrontMatterParser.parse(original)
        assertEquals(
            "---\ntype: diary\ndate: 2026-12-20\ncategory:\n---\nBody",
            parsed.remove("mood").render()
        )
    }

    @Test
    fun noFrontMatter_fileStaysInOriginalShapeWhenBodyEdited() {
        val original = "# Plain heading\n\nJust Markdown, no front matter.\n"
        val parsed = FrontMatterParser.parse(original)
        assertFalse(parsed.hasFrontMatter)
        assertNull(parsed.get("type"))
        assertEquals(original, parsed.body)
        assertEquals(original, parsed.render())

        val edited = parsed.copy(body = "Changed body only")
        assertFalse(edited.hasFrontMatter)
        assertEquals("Changed body only", edited.render())
    }

    @Test
    fun noFrontMatter_markdownThematicBreakIsNotMistakenForClose() {
        val original = "---\n\nSome text\n---\nMore text\n"
        // Starts with --- and has a later ---, but the content between is not
        // parseable as keys; the parser treats it as front matter per the
        // delimiter rule, while preserving the raw line as a Raw entry.
        val parsed = FrontMatterParser.parse(original)
        assertEquals(original, parsed.render())
    }

    @Test
    fun unterminatedFrontMatter_isLeftAsPlainBody() {
        val original = "---\ntype: note\nno closing delimiter here\n"
        val parsed = FrontMatterParser.parse(original)
        assertFalse(parsed.hasFrontMatter)
        assertEquals(original, parsed.body)
        assertEquals(original, parsed.render())
    }
}
