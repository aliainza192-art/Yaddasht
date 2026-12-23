package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/** Fully offline repository. Notes are stored in the app's private SharedPreferences. */
class NotesRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("notenest_local_notes", Context.MODE_PRIVATE)
    private val notes = MutableStateFlow(loadNotes())

    fun observeNotes(userId: String = "local"): Flow<List<Note>> = notes.asStateFlow()

    private fun loadNotes(): List<Note> = runCatching {
        val array = JSONArray(prefs.getString(KEY_NOTES, "[]") ?: "[]")
        List(array.length()) { index -> array.getJSONObject(index).toNote() }
    }.getOrDefault(emptyList())

    private fun persist(updated: List<Note>) {
        notes.value = updated
        prefs.edit().putString(KEY_NOTES, JSONArray().apply {
            updated.forEach { put(it.toJson()) }
        }.toString()).apply()
    }

    private fun cleanChecklist(items: List<ChecklistItem>) = items
        .filter { it.text.isNotBlank() }
        .take(Note.MAX_CHECKLIST_ITEMS)
        .mapIndexed { index, item ->
            item.copy(
                itemId = item.itemId.ifBlank { "ci_${UUID.randomUUID().toString().take(8)}" }.take(64),
                text = item.text.trim().take(ChecklistItem.MAX_ITEM_TEXT_LENGTH),
                order = index.toLong()
            )
        }

    private fun cleanTags(tags: List<String>) = tags.map { it.trim().take(Note.MAX_TAG_LENGTH) }
        .filter { it.isNotBlank() }.distinct().take(Note.MAX_TAGS)

    suspend fun createNote(draft: NoteDraft): Result<String> = runCatching {
        val id = UUID.randomUUID().toString()
        val now = Timestamp(Date())
        val checklist = cleanChecklist(draft.checklist)
        val note = Note(
            id = id, title = draft.title.trim().take(Note.MAX_TITLE_LENGTH),
            body = draft.body.take(Note.MAX_BODY_LENGTH), category = draft.category.wireName,
            colorKey = draft.colorKey.wireName,
            noteKind = NoteKind.derive(draft.body, checklist).wireName,
            pinned = draft.pinned, tags = cleanTags(draft.tags), checklist = checklist,
            createdAt = now, updatedAt = now
        )
        persist(listOf(note) + notes.value)
        id
    }

    suspend fun updateNote(noteId: String, draft: NoteDraft): Result<Unit> = runCatching {
        val current = notes.value.firstOrNull { it.id == noteId } ?: error("یادداشت پیدا نشد")
        val checklist = cleanChecklist(draft.checklist)
        val updated = current.copy(
            title = draft.title.trim().take(Note.MAX_TITLE_LENGTH),
            body = draft.body.take(Note.MAX_BODY_LENGTH), category = draft.category.wireName,
            colorKey = draft.colorKey.wireName,
            noteKind = NoteKind.derive(draft.body, checklist).wireName,
            pinned = draft.pinned, tags = cleanTags(draft.tags), checklist = checklist,
            updatedAt = Timestamp(Date())
        )
        persist(notes.value.map { if (it.id == noteId) updated else it })
    }

    suspend fun updateChecklist(note: Note, updatedChecklist: List<ChecklistItem>): Result<Unit> =
        runCatching {
            val clean = cleanChecklist(updatedChecklist)
            persist(notes.value.map {
                if (it.id == note.id) it.copy(
                    checklist = clean,
                    noteKind = NoteKind.derive(it.body, clean).wireName,
                    updatedAt = Timestamp(Date())
                ) else it
            })
        }

    suspend fun setPinned(noteId: String, pinned: Boolean): Result<Unit> =
        updateNoteFields(noteId) { it.copy(pinned = pinned) }

    suspend fun setArchived(noteId: String, archived: Boolean): Result<Unit> =
        updateNoteFields(noteId) { it.copy(archived = archived, pinned = if (archived) false else it.pinned, trashed = false, trashedAt = null) }

    suspend fun moveToTrash(noteId: String): Result<Unit> =
        updateNoteFields(noteId) { it.copy(trashed = true, archived = false, pinned = false, trashedAt = Timestamp(Date())) }

    suspend fun restoreFromTrash(noteId: String): Result<Unit> =
        updateNoteFields(noteId) { it.copy(trashed = false, trashedAt = null) }

    private fun updateNoteFields(noteId: String, transform: (Note) -> Note): Result<Unit> = runCatching {
        var found = false
        val updated = notes.value.map {
            if (it.id == noteId) {
                found = true
                transform(it).copy(updatedAt = Timestamp(Date()))
            } else it
        }
        check(found) { "یادداشت پیدا نشد" }
        persist(updated)
    }

    suspend fun deletePermanently(noteId: String): Result<Unit> = runCatching {
        persist(notes.value.filterNot { it.id == noteId })
    }

    suspend fun duplicateNote(note: Note): Result<String> = createNote(
        NoteDraft(
            title = if (note.title.isBlank()) "کپی یادداشت" else "${note.title} (کپی)".take(Note.MAX_TITLE_LENGTH),
            body = note.body, category = note.categoryEnum, colorKey = note.colorEnum,
            tags = note.tags,
            checklist = note.checklist.map { it.copy(itemId = "ci_${UUID.randomUUID().toString().take(8)}") }
        )
    )

    private fun Note.toJson() = JSONObject().apply {
        put("id", id); put("title", title); put("body", body); put("category", category)
        put("colorKey", colorKey); put("noteKind", noteKind); put("pinned", pinned)
        put("archived", archived); put("trashed", trashed); put("tags", JSONArray(tags))
        put("checklist", JSONArray().apply { checklist.forEach { item ->
            put(JSONObject().put("itemId", item.itemId).put("text", item.text).put("done", item.done).put("order", item.order))
        } })
        put("trashedAt", trashedAt?.toDate()?.time ?: JSONObject.NULL)
        put("createdAt", createdAt?.toDate()?.time ?: JSONObject.NULL)
        put("updatedAt", updatedAt?.toDate()?.time ?: JSONObject.NULL)
    }

    private fun JSONObject.toNote(): Note {
        val tasks = optJSONArray("checklist") ?: JSONArray()
        val tagsArray = optJSONArray("tags") ?: JSONArray()
        return Note(
            id = optString("id"), title = optString("title"), body = optString("body"),
            category = optString("category", NoteCategory.GENERAL.wireName),
            colorKey = optString("colorKey", NoteColorKey.IVORY.wireName),
            noteKind = optString("noteKind", NoteKind.NOTE.wireName),
            pinned = optBoolean("pinned"), archived = optBoolean("archived"), trashed = optBoolean("trashed"),
            tags = List(tagsArray.length()) { tagsArray.optString(it) },
            checklist = List(tasks.length()) { i -> tasks.getJSONObject(i).let {
                ChecklistItem(it.optString("itemId"), it.optString("text"), it.optBoolean("done"), it.optLong("order"))
            } },
            trashedAt = optTimestamp("trashedAt"), createdAt = optTimestamp("createdAt"), updatedAt = optTimestamp("updatedAt")
        )
    }

    private fun JSONObject.optTimestamp(key: String): Timestamp? =
        if (isNull(key) || !has(key)) null else Timestamp(Date(optLong(key)))

    companion object { private const val KEY_NOTES = "notes_json" }
}
