package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.ChecklistItem
import com.example.data.Note
import com.example.data.NoteCategory
import com.example.data.NoteDraft
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Date
import java.util.UUID

/**
 * Handles exporting notes/checklists to UTF-8 BOM .txt files (so Persian opens cleanly on
 * Windows Notepad, macOS, and Android), importing .txt files back with checkbox detection,
 * saving via zero-permission SAF, and sharing via FileProvider.
 */
object TxtExporter {
    // UTF-8 BOM ensures proper Persian rendering in Windows Notepad & spreadsheet viewers
    private const val UTF8_BOM = "\uFEFF"
    private const val SEPARATOR = "════════════════════════════════════════"
    private const val THIN_SEPARATOR = "────────────────────────────────────────"

    fun sanitizeFileName(rawTitle: String, fallback: String = "yadegar_note"): String {
        val cleaned = rawTitle
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_')
            .take(40)
        return if (cleaned.isBlank()) fallback else cleaned
    }

    fun suggestedFileName(note: Note): String {
        val base = sanitizeFileName(note.title, "note")
        return "yadegar_${base}_${PersianUtils.formatFileStamp()}.txt"
    }

    fun suggestedBundleFileName(count: Int): String =
        "yadegar_backup_${count}_notes_${PersianUtils.formatFileStamp()}.txt"

    fun formatSingleNote(note: Note, includeBom: Boolean = true): String {
        val sb = StringBuilder()
        if (includeBom) sb.append(UTF8_BOM)

        val displayTitle = note.title.ifBlank { "بدون عنوان" }
        sb.appendLine(displayTitle)
        sb.appendLine(THIN_SEPARATOR)
        sb.appendLine("دسته‌بندی: ${note.categoryEnum.persianLabel}")
        if (note.tags.isNotEmpty()) {
            sb.appendLine("برچسب‌ها: ${note.tags.joinToString("، ") { "#$it" }}")
        }
        val ts = note.updatedAt?.toDate() ?: note.createdAt?.toDate() ?: Date()
        sb.appendLine("آخرین ویرایش: ${PersianUtils.formatDateTime(ts)}")
        if (note.checklist.isNotEmpty()) {
            sb.appendLine(
                "وضعیت کارها: ${PersianUtils.toPersianDigits(note.completedCount)} از ${PersianUtils.toPersianDigits(note.totalTaskCount)} انجام شده"
            )
        }
        sb.appendLine()

        if (note.body.isNotBlank()) {
            sb.appendLine(note.body.trimEnd())
            if (note.checklist.isNotEmpty()) sb.appendLine()
        }

        if (note.checklist.isNotEmpty()) {
            sb.appendLine("فهرست کارها:")
            note.checklist.sortedBy { it.order }.forEach { item ->
                val box = if (item.done) "[✓]" else "[ ]"
                sb.appendLine("$box ${item.text}")
            }
        }
        return sb.toString()
    }

    fun formatMultipleNotes(notes: List<Note>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine("پشتیبان یادداشت‌های یادنگار")
        sb.appendLine("تاریخ خروجی: ${PersianUtils.formatDateTime(Date())}")
        sb.appendLine("تعداد یادداشت‌ها: ${PersianUtils.toPersianDigits(notes.size)}")
        sb.appendLine(SEPARATOR)
        sb.appendLine()

        notes.forEachIndexed { index, note ->
            sb.appendLine("یادداشت ${PersianUtils.toPersianDigits(index + 1)}:")
            sb.append(formatSingleNote(note, includeBom = false).trimEnd())
            sb.appendLine()
            sb.appendLine()
            if (index < notes.lastIndex) {
                sb.appendLine(SEPARATOR)
                sb.appendLine()
            }
        }
        return sb.toString()
    }

    fun parseImportedText(rawContent: String, suggestedTitle: String): NoteDraft {
        val normalized = rawContent
            .removePrefix(UTF8_BOM)
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()

        if (normalized.isEmpty()) {
            return NoteDraft(title = suggestedTitle.removeSuffix(".txt").take(Note.MAX_TITLE_LENGTH))
        }

        val lines = normalized.split("\n")
        val bodyLines = mutableListOf<String>()
        val checklist = mutableListOf<ChecklistItem>()
        val importedTags = mutableListOf<String>()
        var importedCategory = NoteCategory.GENERAL
        val checkboxRegex = Regex("^\\s*\\[([xX✓✔\\s])\\]\\s+(.*)$")

        var startIndex = 0
        val firstLine = lines.first().trim()
        val title = if (firstLine.isNotEmpty() && !checkboxRegex.matches(firstLine) && firstLine.length <= Note.MAX_TITLE_LENGTH) {
            startIndex = 1
            firstLine
        } else {
            suggestedTitle.removeSuffix(".txt").take(Note.MAX_TITLE_LENGTH)
        }

        for (i in startIndex until lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed == THIN_SEPARATOR || trimmed == SEPARATOR || trimmed == "فهرست کارها:") {
                continue
            }
            if (trimmed.startsWith("دسته‌بندی:")) {
                val label = trimmed.removePrefix("دسته‌بندی:").trim()
                importedCategory = NoteCategory.entries.firstOrNull { it.persianLabel == label } ?: NoteCategory.GENERAL
                continue
            }
            if (trimmed.startsWith("برچسب‌ها:")) {
                val rawTags = trimmed.removePrefix("برچسب‌ها:").split("،", ",")
                rawTags.map { it.trim().removePrefix("#").take(Note.MAX_TAG_LENGTH) }
                    .filter { it.isNotEmpty() }
                    .forEach { if (importedTags.size < Note.MAX_TAGS && it !in importedTags) importedTags.add(it) }
                continue
            }
            if (trimmed.startsWith("آخرین ویرایش:") || trimmed.startsWith("وضعیت کارها:")) {
                continue
            }
            val match = checkboxRegex.matchEntire(line)
            if (match != null && checklist.size < Note.MAX_CHECKLIST_ITEMS) {
                val mark = match.groupValues[1].trim()
                val text = match.groupValues[2].trim().take(ChecklistItem.MAX_ITEM_TEXT_LENGTH)
                if (text.isNotEmpty()) {
                    checklist.add(
                        ChecklistItem(
                            itemId = "imp_${checklist.size}_${UUID.randomUUID().toString().take(8)}",
                            text = text,
                            done = mark.isNotEmpty(),
                            order = checklist.size.toLong()
                        )
                    )
                }
            } else {
                bodyLines.add(line)
            }
        }

        return NoteDraft(
            title = title.take(Note.MAX_TITLE_LENGTH),
            body = bodyLines.joinToString("\n").trim().take(Note.MAX_BODY_LENGTH),
            category = importedCategory,
            tags = importedTags,
            checklist = checklist
        )
    }

    fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
            stream.write(content.toByteArray(StandardCharsets.UTF_8))
            stream.flush()
        } ?: error("دسترسی به مسیر ذخیره‌سازی برقرار نشد.")
    }

    fun readFromUri(context: Context, uri: Uri): Result<Pair<String, String>> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(StandardCharsets.UTF_8).readText()
        } ?: error("امکان خواندن فایل انتخاب‌شده وجود ندارد.")
        val rawName = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            ?.take(80)
            ?: "یادداشت واردشده"
        rawName to text
    }

    fun shareTxtFile(
        context: Context,
        fileName: String,
        content: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Keep cache tidy by removing files older than 24h
        val cutoff = System.currentTimeMillis() - 86_400_000L
        exportDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }

        val targetFile = File(exportDir, sanitizeFileName(fileName.removeSuffix(".txt"), "yadegar") + ".txt")
        targetFile.writeBytes(content.toByteArray(StandardCharsets.UTF_8))

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName.removeSuffix(".txt"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(fileName, uri)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun sharePlainText(context: Context, subject: String, content: String): Result<Unit> = runCatching {
        val cleanText = content.removePrefix(UTF8_BOM)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, cleanText)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری یادداشت"))
    }

    fun copyToClipboard(context: Context, label: String, content: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, content.removePrefix(UTF8_BOM)))
    }
}
