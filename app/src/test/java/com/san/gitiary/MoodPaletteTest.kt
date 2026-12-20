package com.san.gitiary

import com.san.gitiary.ui.MoodPalette
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodPaletteTest {

    @Test
    fun paletteMatchesBriefExactly() {
        val light = listOf("#D4382F", "#F0936B", "#D8D5CD", "#79C26A", "#2A9356")
        val dark = listOf("#EF5A50", "#F7B08F", "#66645F", "#8FD27F", "#34A35B")
        for (mood in 1..5) {
            assertEquals(light[mood - 1], MoodPalette.hexFor(mood, isDark = false))
            assertEquals(dark[mood - 1], MoodPalette.hexFor(mood, isDark = true))
        }
        assertEquals(listOf("awful", "bad", "okay", "good", "great"), MoodPalette.labels)
    }
}
