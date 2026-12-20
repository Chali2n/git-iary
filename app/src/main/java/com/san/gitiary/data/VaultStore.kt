package com.san.gitiary.data

import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * File-backed vault. Everything is plain Markdown in one flat directory;
 * files are the database.
 */
class VaultStore(
    private val vaultDir: File,
    private val now: () -> ZonedDateTime = {
        ZonedDateTime.now(ZoneId.systemDefault())
    }
) {
    private val isoFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME

    fun directory(): File = vaultDir

    /**
     * Seed sample files on first run only. If the directory already exists
     * (even empty because the owner deleted everything) we do not reseed.
     */
    fun ensureSeeded() {
        if (vaultDir.exists()) return
        vaultDir.mkdirs()
        val current = currentTime()
        val noteTime = current.minusMinutes(3)
        val diaryTime = current.minusMinutes(2)
        val inboxOneTime = current.minusMinutes(1)
        val inboxTwoTime = current

        writeDocument(
            timestampFilename("note", noteTime),
            MarkdownDocument(
                hasFrontMatter = true,
                frontMatter = listOf(
                    FrontMatterLine.Entry("type", "note"),
                    FrontMatterLine.Entry("title", "Welcome — this is a note"),
                    FrontMatterLine.Entry("created", noteTime.format(isoFormatter)),
                    FrontMatterLine.Entry("category", "")
                ),
                body = "Everything in git-iary is just a Markdown file in one folder.\n" +
                    "Open this note, toggle to Edit, or delete it — samples are ordinary files."
            )
        )

        val today = current.toLocalDate()
        writeDocument(
            DiaryNaming.filenameFor(today),
            MarkdownDocument(
                hasFrontMatter = true,
                frontMatter = listOf(
                    FrontMatterLine.Entry("type", "diary"),
                    FrontMatterLine.Entry("date", today.toString()),
                    FrontMatterLine.Entry("title", "Welcome to your timeline"),
                    FrontMatterLine.Entry("mood", "4"),
                    FrontMatterLine.Entry("category", "")
                ),
                body = "Today's entry lives in Timeline. Tap Today any time to open or create the day's file,\n" +
                    "and pick a mood dot below the title."
            )
        )

        writeDocument(
            timestampFilename("inbox", inboxOneTime),
            MarkdownDocument(
                hasFrontMatter = true,
                frontMatter = listOf(
                    FrontMatterLine.Entry("type", "inbox"),
                    FrontMatterLine.Entry("category", "ideas"),
                    FrontMatterLine.Entry("created", inboxOneTime.format(isoFormatter))
                ),
                body = "Try a one-folder Markdown vault for notes, diary, and quick captures."
            )
        )

        writeDocument(
            timestampFilename("inbox", inboxTwoTime),
            MarkdownDocument(
                hasFrontMatter = true,
                frontMatter = listOf(
                    FrontMatterLine.Entry("type", "inbox"),
                    FrontMatterLine.Entry("category", "reading"),
                    FrontMatterLine.Entry("created", inboxTwoTime.format(isoFormatter))
                ),
                body = "Stage 2 adds git sync; Stage 1 stays fully offline."
            )
        )
    }

    fun scan(): List<VaultFile> {
        val files = vaultDir.listFiles { file ->
            file.isFile && file.name.endsWith(".md", ignoreCase = true)
        } ?: return emptyList()
        return files.mapNotNull { load(it.name) }
    }

    fun load(filename: String): VaultFile? {
        val file = File(vaultDir, filename)
        if (!file.isFile) return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        return VaultFile(
            filename = filename,
            document = FrontMatterParser.parse(text),
            lastModified = file.lastModified()
        )
    }

    fun read(filename: String): MarkdownDocument? = load(filename)?.document

    fun saveDocument(filename: String, document: MarkdownDocument): VaultFile {
        writeDocument(filename, document)
        return load(filename)!!
    }

    fun delete(filename: String): Boolean {
        val file = File(vaultDir, filename)
        return file.isFile && file.delete()
    }

    fun createNote(): VaultFile {
        val time = currentTime()
        val filename = uniqueTimestampFilename("note", time)
        val document = MarkdownDocument(
            hasFrontMatter = true,
            frontMatter = listOf(
                FrontMatterLine.Entry("type", "note"),
                FrontMatterLine.Entry("title", ""),
                FrontMatterLine.Entry("created", time.format(isoFormatter)),
                FrontMatterLine.Entry("category", "")
            ),
            body = ""
        )
        return saveDocument(filename, document)
    }

    /**
     * Today's diary file: the persisted file if it exists, otherwise an
     * in-memory draft. The file is only written to disk on the first edit /
     * save (created on first write).
     */
    fun todayDiaryFile(): VaultFile {
        val time = currentTime()
        val today = time.toLocalDate()
        val filename = DiaryNaming.filenameFor(today)
        load(filename)?.let { return it }
        val document = MarkdownDocument(
            hasFrontMatter = true,
            frontMatter = listOf(
                FrontMatterLine.Entry("type", "diary"),
                FrontMatterLine.Entry("date", today.toString()),
                FrontMatterLine.Entry("title", ""),
                FrontMatterLine.Entry("mood", ""),
                FrontMatterLine.Entry("category", "")
            ),
            body = ""
        )
        return VaultFile(
            filename = filename,
            document = document,
            lastModified = time.toInstant().toEpochMilli()
        )
    }

    fun captureInbox(text: String, category: String?): VaultFile {
        val time = currentTime()
        val normalizedCategory = category?.trim()?.takeIf { it.isNotEmpty() }
            ?: lastUsedCategory()
            ?: "uncategorized"
        val filename = uniqueTimestampFilename("inbox", time)
        val document = MarkdownDocument(
            hasFrontMatter = true,
            frontMatter = listOf(
                FrontMatterLine.Entry("type", "inbox"),
                FrontMatterLine.Entry("category", normalizedCategory),
                FrontMatterLine.Entry("created", time.format(isoFormatter))
            ),
            body = text
        )
        return saveDocument(filename, document)
    }

    /**
     * Flip only `type`, leaving filename, category, all other front-matter
     * lines, and the body untouched.
     */
    fun fileIt(filename: String, target: VaultType): VaultFile {
        require(target == VaultType.NOTE || target == VaultType.DIARY) {
            "Inbox captures can only be filed as note or diary"
        }
        val existing = load(filename) ?: error("File not found: $filename")
        val updated = existing.document.set("type", target.value)
        return saveDocument(filename, updated)
    }

    fun renameTitle(filename: String, title: String): VaultFile {
        val existing = load(filename) ?: error("File not found: $filename")
        return saveDocument(filename, existing.document.set("title", title))
    }

    /** Last category used by a capture, or null if there is none. */
    fun lastUsedCategory(): String? {
        return scan()
            .filter { it.effectiveType == VaultType.INBOX }
            .filter { it.hasCategory }
            .sortedWith(compareByDescending<VaultFile> { it.filename })
            .firstOrNull()
            ?.category
    }

    private fun currentTime(): ZonedDateTime =
        now().truncatedTo(ChronoUnit.SECONDS)

    private fun timestampFilename(prefix: String, time: ZonedDateTime): String =
        "$prefix-${DiaryNaming.timestampFor(time)}.md"

    private fun uniqueTimestampFilename(prefix: String, time: ZonedDateTime): String {
        var candidate = time
        while (true) {
            val name = timestampFilename(prefix, candidate)
            if (!File(vaultDir, name).exists()) return name
            candidate = candidate.plusSeconds(1)
        }
    }

    private fun writeDocument(filename: String, document: MarkdownDocument) {
        vaultDir.mkdirs()
        val target = File(vaultDir, filename)
        val temp = File(vaultDir, ".$filename.tmp")
        temp.writeText(document.render())
        if (!temp.renameTo(target)) {
            target.writeText(document.render())
            temp.delete()
        }
    }

    fun offsetOf(time: ZonedDateTime): OffsetDateTime = time.toOffsetDateTime()
}
