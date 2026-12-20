package com.san.gitiary.data

/**
 * A single line inside a front-matter block.
 *
 * [raw] keeps the original line exactly as it appeared in the source file so
 * untouched keys (including unknown ones and odd spacing) round-trip
 * byte-for-byte. Newly written or updated entries leave [raw] null and are
 * rendered from [key] and [value].
 */
sealed interface FrontMatterLine {
    data class Entry(
        val key: String,
        val value: String,
        val raw: String? = null
    ) : FrontMatterLine

    data class Raw(val text: String) : FrontMatterLine
}

/**
 * Hand-rolled Markdown + YAML-ish front matter document.
 *
 * A document without front matter renders back to its body unchanged, so
 * plain Markdown files keep their original shape when edited and saved.
 */
data class MarkdownDocument(
    val hasFrontMatter: Boolean,
    val frontMatter: List<FrontMatterLine>,
    val body: String
) {
    fun get(key: String): String? =
        frontMatter.asSequence()
            .filterIsInstance<FrontMatterLine.Entry>()
            .firstOrNull { it.key == key }
            ?.value

    /** Set (or add) a front-matter key, preserving all other lines and their order. */
    fun set(key: String, value: String): MarkdownDocument {
        val index = frontMatter.indexOfFirst {
            it is FrontMatterLine.Entry && it.key == key
        }
        val updated = frontMatter.toMutableList()
        if (index >= 0) {
            updated[index] = FrontMatterLine.Entry(key, value)
        } else {
            updated.add(FrontMatterLine.Entry(key, value))
        }
        return copy(hasFrontMatter = true, frontMatter = updated)
    }

    fun remove(key: String): MarkdownDocument {
        if (!hasFrontMatter) return this
        return copy(
            frontMatter = frontMatter.filterNot {
                it is FrontMatterLine.Entry && it.key == key
            }
        )
    }

    fun render(): String {
        if (!hasFrontMatter) return body
        val sb = StringBuilder()
        sb.append("---\n")
        for (line in frontMatter) {
            when (line) {
                is FrontMatterLine.Entry -> {
                    if (line.raw != null) {
                        sb.append(line.raw).append('\n')
                    } else {
                        sb.append(line.key).append(':')
                        if (line.value.isNotEmpty()) sb.append(' ').append(line.value)
                        sb.append('\n')
                    }
                }
                is FrontMatterLine.Raw -> sb.append(line.text).append('\n')
            }
        }
        sb.append("---\n")
        sb.append(body)
        return sb.toString()
    }
}

object FrontMatterParser {
    private val keyValue = Regex("^([A-Za-z0-9_-]+):(.*)$")

    fun parse(text: String): MarkdownDocument {
        val lines = text.split('\n')
        if (lines.isEmpty() || stripCr(lines[0]) != "---") {
            return MarkdownDocument(false, emptyList(), text)
        }
        var closingIndex = -1
        for (i in 1 until lines.size) {
            if (stripCr(lines[i]) == "---") {
                closingIndex = i
                break
            }
        }
        if (closingIndex == -1) {
            // Unterminated block is not front matter: leave the file alone.
            return MarkdownDocument(false, emptyList(), text)
        }

        val entries = mutableListOf<FrontMatterLine>()
        for (i in 1 until closingIndex) {
            val rawLine = lines[i]
            val clean = stripCr(rawLine)
            val match = keyValue.matchEntire(clean)
            if (match != null) {
                entries.add(
                    FrontMatterLine.Entry(
                        key = match.groupValues[1],
                        value = match.groupValues[2].trim(),
                        raw = rawLine
                    )
                )
            } else {
                entries.add(FrontMatterLine.Raw(rawLine))
            }
        }

        val body = if (closingIndex + 1 < lines.size) {
            lines.subList(closingIndex + 1, lines.size).joinToString("\n")
        } else {
            ""
        }
        return MarkdownDocument(true, entries, body)
    }

    private fun stripCr(line: String): String =
        if (line.endsWith("\r")) line.dropLast(1) else line
}
