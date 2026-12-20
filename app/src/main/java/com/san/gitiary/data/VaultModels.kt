package com.san.gitiary.data

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

enum class VaultType(val value: String) {
    NOTE("note"),
    DIARY("diary"),
    INBOX("inbox")
}

enum class ViewTab { NOTES, TIMELINE, INBOX }

data class VaultFile(
    val filename: String,
    val document: MarkdownDocument,
    val lastModified: Long
) {
    val typeValue: String? get() = document.get("type")?.takeIf { it.isNotBlank() }

    /** Unknown/missing types are treated as notes so no file is ever hidden. */
    val effectiveType: VaultType
        get() = when (typeValue?.lowercase()) {
            "diary" -> VaultType.DIARY
            "inbox" -> VaultType.INBOX
            else -> VaultType.NOTE
        }

    val title: String get() = document.get("title").orEmpty()
    val created: String? get() = document.get("created")?.takeIf { it.isNotBlank() }
    val dateText: String? get() = document.get("date")?.takeIf { it.isNotBlank() }
    val mood: Int? get() = document.get("mood")?.trim()?.toIntOrNull()?.takeIf { it in 1..5 }
    val body: String get() = document.body

    val category: String
        get() = document.get("category")?.trim()?.takeIf { it.isNotBlank() } ?: "uncategorized"

    val hasCategory: Boolean
        get() = !document.get("category").isNullOrBlank()

    val previewLines: String
        get() = body.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString(" ")

    val headline: String
        get() = title.ifBlank {
            previewLines.take(80).ifBlank { filename.removeSuffix(".md") }
        }

    fun diaryDate(): LocalDate? {
        dateText?.let { raw ->
            runCatching { return LocalDate.parse(raw) }
        }
        DiaryNaming.dateFromFilename(filename)?.let { return it }
        created?.let { raw ->
            runCatching { return OffsetDateTime.parse(raw).toLocalDate() }
            runCatching { return LocalDate.parse(raw.take(10)) }
        }
        return null
    }

    fun createdInstant(): java.time.Instant? {
        created?.let { raw ->
            runCatching { return OffsetDateTime.parse(raw).toInstant() }
        }
        return null
    }
}

object DiaryNaming {
    private val filenameRegex = Regex("^(\\d{4})-(\\d{2})-(\\d{2})\\.md$")

    fun filenameFor(date: LocalDate): String =
        "%04d-%02d-%02d.md".format(date.year, date.monthValue, date.dayOfMonth)

    fun dateFromFilename(filename: String): LocalDate? {
        val match = filenameRegex.matchEntire(filename) ?: return null
        return runCatching {
            LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt()
            )
        }.getOrNull()
    }

    fun timestampFor(date: java.time.ZonedDateTime): String =
        "%04d%02d%02d-%02d%02d%02d".format(
            date.year,
            date.monthValue,
            date.dayOfMonth,
            date.hour,
            date.minute,
            date.second
        )
}

object VaultRules {
    fun inView(file: VaultFile, tab: ViewTab): Boolean = when (tab) {
        ViewTab.NOTES -> file.effectiveType == VaultType.NOTE
        ViewTab.TIMELINE -> file.effectiveType == VaultType.DIARY
        ViewTab.INBOX -> file.effectiveType == VaultType.INBOX
    }

    fun matchesSearch(file: VaultFile, query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return file.title.contains(needle, ignoreCase = true) ||
            file.filename.contains(needle, ignoreCase = true)
    }

    fun matchesInboxCategory(file: VaultFile, filter: String?): Boolean {
        if (filter == null) return true
        return file.category.equals(filter, ignoreCase = true)
    }

    fun sortNotes(files: List<VaultFile>): List<VaultFile> =
        files.sortedWith(
            compareByDescending<VaultFile> { it.lastModified }
                .thenByDescending { it.filename }
        )

    fun sortTimeline(files: List<VaultFile>): List<VaultFile> =
        files.sortedWith(
            compareByDescending<VaultFile> { it.diaryDate() ?: LocalDate.MIN }
                .thenByDescending { it.lastModified }
                .thenByDescending { it.filename }
        )

    fun sortInbox(files: List<VaultFile>): List<VaultFile> =
        files.sortedWith(
            compareBy<VaultFile> { it.filename }
                .thenBy { it.created ?: "" }
        )

    fun inboxCategories(files: List<VaultFile>): List<String> =
        files.asSequence()
            .filter { it.effectiveType == VaultType.INBOX }
            .map { it.category }
            .distinct()
            .sortedBy { it.lowercase() }
            .toList()

    fun allCategories(files: List<VaultFile>): List<String> =
        files.asSequence()
            .map { it.category }
            .distinct()
            .sortedBy { it.lowercase() }
            .toList()

    fun localDateOf(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        java.time.Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
}
