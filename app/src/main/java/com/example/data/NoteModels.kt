package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class NoteCategory(val wireName: String, val persianLabel: String) {
    GENERAL("GENERAL", "عمومی"),
    PERSONAL("PERSONAL", "شخصی"),
    WORK("WORK", "کاری"),
    SHOPPING("SHOPPING", "خرید"),
    IDEA("IDEA", "ایده"),
    IMPORTANT("IMPORTANT", "مهم");

    companion object {
        fun fromWire(raw: String?): NoteCategory =
            entries.firstOrNull { it.wireName == raw } ?: GENERAL
    }
}

enum class NoteColorKey(val wireName: String, val persianLabel: String) {
    IVORY("IVORY", "عاجی"),
    SAGE("SAGE", "مریم‌گلی"),
    SKY("SKY", "آسمانی"),
    SAND("SAND", "شنی"),
    ROSE("ROSE", "سفالی"),
    LAVENDER("LAVENDER", "یاسی");

    companion object {
        fun fromWire(raw: String?): NoteColorKey =
            entries.firstOrNull { it.wireName == raw } ?: IVORY
    }
}

enum class NoteKind(val wireName: String) {
    NOTE("NOTE"),
    CHECKLIST("CHECKLIST"),
    MIXED("MIXED");

    companion object {
        fun derive(body: String, checklist: List<ChecklistItem>): NoteKind = when {
            checklist.isNotEmpty() && body.isNotBlank() -> MIXED
            checklist.isNotEmpty() -> CHECKLIST
            else -> NOTE
        }

        fun fromWire(raw: String?): NoteKind =
            entries.firstOrNull { it.wireName == raw } ?: NOTE
    }
}

enum class NoteSortOption(val key: String, val persianLabel: String) {
    UPDATED_DESC("UPDATED_DESC", "آخرین ویرایش"),
    CREATED_DESC("CREATED_DESC", "جدیدترین"),
    CREATED_ASC("CREATED_ASC", "قدیمی‌ترین"),
    TITLE_ASC("TITLE_ASC", "الفبا"),
    PROGRESS_DESC("PROGRESS_DESC", "پیشرفت کارها");

    companion object {
        fun fromKey(raw: String?): NoteSortOption =
            entries.firstOrNull { it.key == raw } ?: UPDATED_DESC
    }
}

@Keep
@IgnoreExtraProperties
data class ChecklistItem(
    val itemId: String = "",
    val text: String = "",
    val done: Boolean = false,
    val order: Long = 0L
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "itemId" to itemId.trim().take(64).ifBlank { "item_${System.nanoTime()}" },
        "text" to text.take(MAX_ITEM_TEXT_LENGTH),
        "done" to done,
        "order" to order
    )

    companion object {
        const val MAX_ITEM_TEXT_LENGTH = 300
    }
}

@Keep
@IgnoreExtraProperties
data class Note(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = NoteCategory.GENERAL.wireName,
    val colorKey: String = NoteColorKey.IVORY.wireName,
    val noteKind: String = NoteKind.NOTE.wireName,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val trashed: Boolean = false,
    val tags: List<String> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    @ServerTimestamp val trashedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: NoteCategory get() = NoteCategory.fromWire(category)
    val colorEnum: NoteColorKey get() = NoteColorKey.fromWire(colorKey)
    val kindEnum: NoteKind get() = NoteKind.fromWire(noteKind)

    val completedCount: Int get() = checklist.count { it.done }
    val totalTaskCount: Int get() = checklist.size
    val progressFraction: Float
        get() = if (checklist.isEmpty()) 0f else completedCount.toFloat() / checklist.size.toFloat()

    val wordCount: Int
        get() {
            val allText = buildString {
                append(title)
                append(' ')
                append(body)
                checklist.forEach {
                    append(' ')
                    append(it.text)
                }
            }.trim()
            return if (allText.isEmpty()) 0 else allText.split(Regex("\\s+")).size
        }

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_BODY_LENGTH = 15000
        const val MAX_TAGS = 10
        const val MAX_TAG_LENGTH = 32
        const val MAX_CHECKLIST_ITEMS = 100
    }
}

data class NoteDraft(
    val id: String? = null,
    val title: String = "",
    val body: String = "",
    val category: NoteCategory = NoteCategory.GENERAL,
    val colorKey: NoteColorKey = NoteColorKey.IVORY,
    val pinned: Boolean = false,
    val tags: List<String> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList()
) {
    val isEmpty: Boolean
        get() = title.isBlank() && body.isBlank() && checklist.none { it.text.isNotBlank() }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
