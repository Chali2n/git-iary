package com.san.gitiary.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.san.gitiary.data.AppTheme

val LocalIsDark = staticCompositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = Color(0xFF355E3B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7F0BD),
    onPrimaryContainer = Color(0xFF00210A),
    secondary = Color(0xFF52634F),
    secondaryContainer = Color(0xFFD5E8D0),
    onSecondaryContainer = Color(0xFF101F10),
    tertiary = Color(0xFF3A6470),
    background = Color(0xFFF8FAF3),
    surface = Color(0xFFF8FAF3),
    surfaceVariant = Color(0xFFDEE5D8),
    onSurfaceVariant = Color(0xFF424940)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CD4A2),
    onPrimary = Color(0xFF033917),
    primaryContainer = Color(0xFF1B4D27),
    onPrimaryContainer = Color(0xFFB7F0BD),
    secondary = Color(0xFFB9CCB4),
    secondaryContainer = Color(0xFF3B4B39),
    onSecondaryContainer = Color(0xFFD5E8D0),
    tertiary = Color(0xFFA2CDDB),
    background = Color(0xFF11140F),
    surface = Color(0xFF11140F),
    surfaceVariant = Color(0xFF424940),
    onSurfaceVariant = Color(0xFFC2C9BD)
)

/** Mood 1..5 palette from the Stage 1 brief. */
object MoodPalette {
    private val lightHex = listOf(
        "#D4382F", "#F0936B", "#D8D5CD", "#79C26A", "#2A9356"
    )
    private val darkHex = listOf(
        "#EF5A50", "#F7B08F", "#66645F", "#8FD27F", "#34A35B"
    )
    private val light = listOf(
        Color(0xFFD4382F),
        Color(0xFFF0936B),
        Color(0xFFD8D5CD),
        Color(0xFF79C26A),
        Color(0xFF2A9356)
    )
    private val dark = listOf(
        Color(0xFFEF5A50),
        Color(0xFFF7B08F),
        Color(0xFF66645F),
        Color(0xFF8FD27F),
        Color(0xFF34A35B)
    )

    val labels = listOf("awful", "bad", "okay", "good", "great")

    fun colorFor(mood: Int, isDark: Boolean): Color {
        val index = (mood - 1).coerceIn(0, 4)
        return if (isDark) dark[index] else light[index]
    }

    fun hexFor(mood: Int, isDark: Boolean): String {
        val index = (mood - 1).coerceIn(0, 4)
        return if (isDark) darkHex[index] else lightHex[index]
    }
}

@Composable
fun GitIaryTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val dark = when (theme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }
    CompositionLocalProvider(LocalIsDark provides dark) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            content = content
        )
    }
}
