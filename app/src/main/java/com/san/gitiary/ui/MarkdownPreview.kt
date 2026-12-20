package com.san.gitiary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Bullet(val text: String) : MarkdownBlock
    data class Numbered(val number: Int, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Code(val text: String) : MarkdownBlock
}

private fun parseBlocks(markdown: String): List<MarkdownBlock> {
    val lines = markdown.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                val code = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    code.add(lines[i])
                    i++
                }
                if (i < lines.size) i++
                blocks.add(MarkdownBlock.Code(code.joinToString("\n")))
            }
            trimmed.isEmpty() -> {
                i++
            }
            trimmed.startsWith("#") -> {
                val match = Regex("^(#{1,6})\\s+(.*)$").matchEntire(trimmed)
                if (match != null) {
                    blocks.add(
                        MarkdownBlock.Heading(
                            level = match.groupValues[1].length,
                            text = match.groupValues[2]
                        )
                    )
                } else {
                    blocks.add(MarkdownBlock.Paragraph(trimmed))
                }
                i++
            }
            trimmed.startsWith(">") -> {
                val text = trimmed.removePrefix(">").removePrefix(" ").trim()
                blocks.add(MarkdownBlock.Quote(text))
                i++
            }
            Regex("^\\s*[-*+]\\s+.*$").matches(line) -> {
                val text = line.trim().drop(1).trim()
                blocks.add(MarkdownBlock.Bullet(text))
                i++
            }
            Regex("^\\s*\\d+[.)]\\s+.*$").matches(line) -> {
                val match = Regex("^\\s*(\\d+)[.)]\\s+(.*)$").matchEntire(line)
                if (match != null) {
                    blocks.add(
                        MarkdownBlock.Numbered(
                            number = match.groupValues[1].toIntOrNull() ?: 1,
                            text = match.groupValues[2]
                        )
                    )
                } else {
                    blocks.add(MarkdownBlock.Paragraph(trimmed))
                }
                i++
            }
            else -> {
                val paragraph = mutableListOf(line)
                i++
                while (i < lines.size) {
                    val next = lines[i]
                    val nextTrimmed = next.trim()
                    val special = nextTrimmed.isEmpty() ||
                        nextTrimmed.startsWith("#") ||
                        nextTrimmed.startsWith(">") ||
                        nextTrimmed.startsWith("```") ||
                        Regex("^\\s*[-*+]\\s+.*$").matches(next) ||
                        Regex("^\\s*\\d+[.)]\\s+.*$").matches(next)
                    if (special) break
                    paragraph.add(next)
                    i++
                }
                blocks.add(MarkdownBlock.Paragraph(paragraph.joinToString(" ") { it.trim() }))
            }
        }
    }
    return blocks
}

private fun appendInline(
    builder: AnnotatedString.Builder,
    text: String,
    baseStyle: SpanStyle,
    linkColor: Color,
    codeBackground: Color
) {
    val plain = StringBuilder()
    fun flushPlain() {
        if (plain.isNotEmpty()) {
            builder.pushStyle(baseStyle)
            builder.append(plain.toString())
            builder.pop()
            plain.clear()
        }
    }

    var i = 0
    while (i < text.length) {
        if (text.startsWith("**", i)) {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                flushPlain()
                appendInline(
                    builder,
                    text.substring(i + 2, end),
                    baseStyle.merge(SpanStyle(fontWeight = FontWeight.Bold)),
                    linkColor,
                    codeBackground
                )
                i = end + 2
                continue
            }
        }
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                flushPlain()
                builder.pushStyle(
                    baseStyle.merge(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBackground
                        )
                    )
                )
                builder.append(text.substring(i + 1, end))
                builder.pop()
                i = end + 1
                continue
            }
        }
        if (text[i] == '[') {
            val closeBracket = text.indexOf(']', i + 1)
            if (closeBracket > i + 1 &&
                closeBracket + 1 < text.length &&
                text[closeBracket + 1] == '('
            ) {
                val closeParen = text.indexOf(')', closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    flushPlain()
                    builder.pushStyle(
                        baseStyle.merge(
                            SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    )
                    builder.append(text.substring(i + 1, closeBracket))
                    builder.pop()
                    i = closeParen + 1
                    continue
                }
            }
        }
        val ch = text[i]
        if (ch == '*' || ch == '_') {
            val previousSame = i > 0 && text[i - 1] == ch
            val nextSame = i + 1 < text.length && text[i + 1] == ch
            if (!previousSame && !nextSame) {
                val end = text.indexOf(ch, i + 1)
                if (end > i + 1) {
                    val afterIsSame = end + 1 < text.length && text[end + 1] == ch
                    if (!afterIsSame) {
                        flushPlain()
                        appendInline(
                            builder,
                            text.substring(i + 1, end),
                            baseStyle.merge(SpanStyle(fontStyle = FontStyle.Italic)),
                            linkColor,
                            codeBackground
                        )
                        i = end + 1
                        continue
                    }
                }
            }
        }
        plain.append(ch)
        i++
    }
    flushPlain()
}

@Composable
private fun inlineMarkdownText(text: String, baseStyle: SpanStyle = SpanStyle()): AnnotatedString {
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant
    return remember(text, linkColor, codeBackground, baseStyle) {
        buildAnnotatedString {
            appendInline(this, text, baseStyle, linkColor, codeBackground)
        }
    }
}

@Composable
fun MarkdownPreview(markdown: String, modifier: Modifier = Modifier) {
    val blocks = remember(markdown) { parseBlocks(markdown) }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val quoteColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (markdown.isBlank()) {
            Text(
                text = "Nothing here yet — switch to Edit to start writing.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        for (block in blocks) {
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        3 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = inlineMarkdownText(block.text, SpanStyle(fontWeight = FontWeight.Bold)),
                        style = style,
                        color = onSurface
                    )
                }
                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = inlineMarkdownText(block.text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = onSurface
                    )
                }
                is MarkdownBlock.Bullet -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", style = MaterialTheme.typography.bodyLarge, color = onSurface)
                        Text(
                            text = inlineMarkdownText(block.text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = onSurface
                        )
                    }
                }
                is MarkdownBlock.Numbered -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${block.number}.", style = MaterialTheme.typography.bodyLarge, color = onSurface)
                        Text(
                            text = inlineMarkdownText(block.text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = onSurface
                        )
                    }
                }
                is MarkdownBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(quoteColor)
                        )
                        Text(
                            text = inlineMarkdownText(block.text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is MarkdownBlock.Code -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = block.text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}
