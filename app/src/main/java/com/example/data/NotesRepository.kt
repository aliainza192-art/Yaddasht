package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/** Fully offline repository. JSON work and disk I/O stay off the main thread. */
class NotesRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "notenest_local_notes",
        Context.MODE_PRIVATE
    )
    private val notes = MutableStateFlow<List<Note>>(emptyList())
    private val mutex = Mutex()

    @Volatile
    private var loaded = false

    fun observeNotes(userId: String = "local"): Flow<List<Note>> = flow {
        ensureLoaded()
        emitAll(notes.asStateFlow())
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (!loaded) {
                val restored = withContext(Dispatchers.IO) { loadNotes() }
                notes.value = restored
                loaded = true
            }
        }
    }

    private fun loadNotes(): List<Note> {
        val raw = prefs.getString(KEY_NOTES, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            List(array.length()) { index -> array.getJSONObject(index).toNote() }
        } catch (error: Exception) {
            // Never silently replace a damaged notes file with an empty list.
            throw IllegalStateException("خواندن یادداشت‌های ذخیره‌شده ممکن نیست.", error)
        }
    }

    /** Must be called while holding [mutex]. State is published only after disk commit succeeds. */
    private suspend fun persist(updated: List<Note>) {
        withContext(Dispatchers.IO) {
            val serialized = JSONArray().apply {
                updated.forEach { put(it.toJson()) }
            }.toString()
            check(prefs.edit().putString(KEY_NOTES, serialized).commit()) {
                "ذخیره یادداشت‌ها روی حافظه انجام نشد."
            }
        }
        notes.value = updated
    }

    private fun cleanChecklist(items: List<ChecklistItem>) = items
        .asSequence()
        .filter { it.text.isNotBlank() }
        .take(Note.MAX_CHECKLIST_ITEMS)
        .mapIndexed { index, item ->
            item.copy(
                itemId = item.itemId.ifBlank { "ci_${UUID.randomUUID().toString().take(8)}" }.take(64),
                text = item.text.trim().take(ChecklistItem.MAX_ITEM_TEXT_LENGTH),
                order = index.toLong()
            )
        }
        .toList()

    private fun cleanTags(tags: List<String>) = tags.asSequence()
        .map { it.trim().take(Note.MAX_TAG_LENGTH) }
        .filter { it.isNotBlank() }
        .distinct()
        .take(Note.MAX_TAGS)
        .toList()

    suspend fun createNote(draft: NoteDraft): Result<String> = runCatching {
        ensureLoaded()
        mutex.withLock {
            val id = UUID.randomUUID().toString()
            val now = Date()
            val checklist = cleanChecklist(draft.checklist)
            val note = Note(
                id = id,
                title = draft.title.trim().take(Note.MAX_TITLE_LENGTH),
                body = draft.body.take(Note.MAX_BODY_LENGTH),
                category = draft.category.wireName,
                colorKey = draft.colorKey.wireName,
                noteKind = NoteKind.derive(draft.body, checklist).wireName,
                pinned = draft.pinned,
                tags = cleanTags(draft.tags),
                checklist = checklist,
                createdAt = now,
                updatedAt = now
            )
            persist(listOf(note) + notes.value)
            id
        }
    }

    suspend fun updateNote(noteId: String, draft: NoteDraft): Result<Unit> = runCatching {
        ensureLoaded()
        mutex.withLock {
            val current = notes.value.firstOrNull { it.id == noteId } ?: error("یادداشت پیدا نشد")
            val checklist = cleanChecklist(draft.checklist)
            val updated = current.copy(
                title = draft.title.trim().take(Note.MAX_TITLE_LENGTH),
                body = draft.body.take(Note.MAX_BODY_LENGTH),
                category = draft.category.wireName,
                colorKey = draft.colorKey.wireName,
                noteKind = NoteKind.derive(draft.body, checklist).wireName,
                pinned = draft.pinned,
                tags = cleanTags(draft.tags),
                checklist = checklist,
                updatedAt = Date()
            )
            persist(notes.value.map { if (it.id == noteId) updated else it })
        }
    }

    suspend fun updateChecklist(note: Note, updatedChecklist: List<ChecklistItem>): Result<Unit> =
        runCatching {
            ensureLoaded()
            mutex.withLock {
                val current = notes.value.firstOrNull { it.id == note.id } ?: error("یادداشت پیدا نشد")
                val clean = cleanChecklist(updatedChecklist)
                val updated = current.copy(
                    checklist = clean,
                    noteKind = NoteKind.derive(current.body, clean).wireName,
                    updatedAt = Date()
                )
                persist(notes.value.map { if (it.id == note.id) updated else it })
            }
        }

    suspend fun addChecklistItem(noteId: String, item: ChecklistItem): Result<Unit> =
        runCatching {
            ensureLoaded()
            mutex.withLock {
                val current = notes.value.firstOrNull { it.id == noteId } ?: error("یادداشت پیدا نشد")
                check(current.checklist.size < Note.MAX_CHECKLIST_ITEMS) { "تعداد کارهای این فهرست به حداکثر رسیده است." }
                val cleanItem = cleanChecklist(current.checklist + item).last()
                val updatedChecklist = current.checklist + cleanItem.copy(order = current.checklist.size.toLong())
                val updated = current.copy(
                    checklist = updatedChecklist,
                    noteKind = NoteKind.derive(current.body, updatedChecklist).wireName,
                    updatedAt = Date()
                )
                persist(notes.value.map { if (it.id == noteId) updated else it })
            }
        }

    suspend fun toggleChecklistItem(noteId: String, itemId: String): Result<Unit> =
        runCatching {
            ensureLoaded()
            mutex.withLock {
                val current = notes.value.firstOrNull { it.id == noteId } ?: error("یادداشت پیدا نشد")
                var found = false
                val updatedChecklist = current.checklist.map { item ->
                    if (item.itemId == itemId) {
                        found = true
                        item.copy(done = !item.done)
                    } else {
                        item
                    }
                }
                check(found) { "کار موردنظر پیدا نشد" }
                val updated = current.copy(
                    checklist = updatedChecklist,
                    noteKind = NoteKind.derive(current.body, updatedChecklist).wireName,
                    updatedAt = Date()
                )
                persist(notes.value.map { if (it.id == noteId) updated else it })
            }
        }

    suspend fun setPinned(noteId: String, pinned: Boolean): Result<Unit> =
        updateNoteFields(noteId) { it.copy(pinned = pinned) }

    suspend fun setPinned(noteIds: Set<String>, pinned: Boolean): Result<Unit> =
        updateNotesFields(noteIds) { it.copy(pinned = pinned) }

    suspend fun setArchived(noteId: String, archived: Boolean): Result<Unit> =
        updateNoteFields(noteId) {
            it.copy(
                archived = archived,
                pinned = if (archived) false else it.pinned,
                trashed = false,
                trashedAt = null
            )
        }

    suspend fun setArchived(noteIds: Set<String>, archived: Boolean): Result<Unit> =
        updateNotesFields(noteIds) {
            it.copy(
                archived = archived,
                pinned = if (archived) false else it.pinned,
                trashed = false,
                trashedAt = null
            )
        }

    suspend fun moveToTrash(noteId: String): Result<Unit> =
        updateNoteFields(noteId) {
            it.copy(trashed = true, archived = false, pinned = false, trashedAt = Date())
        }

    suspend fun moveToTrash(noteIds: Set<String>): Result<Unit> =
        updateNotesFields(noteIds) {
            it.copy(trashed = true, archived = false, pinned = false, trashedAt = Date())
        }

    suspend fun restoreFromTrash(noteId: String): Result<Unit> =
        updateNoteFields(noteId) { it.copy(trashed = false, trashedAt = null) }

    private suspend fun updateNoteFields(
        noteId: String,
        transform: (Note) -> Note
    ): Result<Unit> = runCatching {
        ensureLoaded()
        mutex.withLock {
            val current = notes.value
            check(current.any { it.id == noteId }) { "یادداشت پیدا نشد" }
            val now = Date()
            persist(current.map { note ->
                if (note.id == noteId) transform(note).copy(updatedAt = now) else note
            })
        }
    }

    private suspend fun updateNotesFields(
        noteIds: Set<String>,
        transform: (Note) -> Note
    ): Result<Unit> = runCatching {
        if (noteIds.isEmpty()) return@runCatching
        ensureLoaded()
        mutex.withLock {
            val now = Date()
            val updated = notes.value.map { note ->
                if (note.id in noteIds) transform(note).copy(updatedAt = now) else note
            }
            persist(updated)
        }
    }

    suspend fun deletePermanently(noteId: String): Result<Unit> =
        deletePermanently(setOf(noteId))

    suspend fun deletePermanently(noteIds: Set<String>): Result<Unit> = runCatching {
        if (noteIds.isEmpty()) return@runCatching
        ensureLoaded()
        mutex.withLock {
            persist(notes.value.filterNot { it.id in noteIds })
        }
    }

    suspend fun duplicateNote(note: Note): Result<String> = createNote(
        NoteDraft(
            title = if (note.title.isBlank()) "کپی یادداشت" else "${note.title} (کپی)".take(Note.MAX_TITLE_LENGTH),
            body = note.body,
            category = note.categoryEnum,
            colorKey = note.colorEnum,
            tags = note.tags,
            checklist = note.checklist.map {
                it.copy(itemId = "ci_${UUID.randomUUID().toString().take(8)}")
            }
        )
    )

    private fun Note.toJson() = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("body", body)
        put("category", category)
        put("colorKey", colorKey)
        put("noteKind", noteKind)
        put("pinned", pinned)
        put("archived", archived)
        put("trashed", trashed)
        put("tags", JSONArray(tags))
        put("checklist", JSONArray().apply {
            checklist.forEach { item ->
                put(
                    JSONObject()
                        .put("itemId", item.itemId)
                        .put("text", item.text)
                        .put("done", item.done)
                        .put("order", item.order)
                )
            }
        })
        put("trashedAt", trashedAt?.time ?: JSONObject.NULL)
        put("createdAt", createdAt?.time ?: JSONObject.NULL)
        put("updatedAt", updatedAt?.time ?: JSONObject.NULL)
    }

    private fun JSONObject.toNote(): Note {
        val tasks = optJSONArray("checklist") ?: JSONArray()
        val tagsArray = optJSONArray("tags") ?: JSONArray()
        return Note(
            id = optString("id"),
            title = optString("title"),
            body = optString("body"),
            category = optString("category", NoteCategory.GENERAL.wireName),
            colorKey = optString("colorKey", NoteColorKey.IVORY.wireName),
            noteKind = optString("noteKind", NoteKind.NOTE.wireName),
            pinned = optBoolean("pinned"),
            archived = optBoolean("archived"),
            trashed = optBoolean("trashed"),
            tags = List(tagsArray.length()) { tagsArray.optString(it) },
            checklist = List(tasks.length()) { index ->
                tasks.getJSONObject(index).let {
                    ChecklistItem(
                        it.optString("itemId"),
                        it.optString("text"),
                        it.optBoolean("done"),
                        it.optLong("order")
                    )
                }
            },
            trashedAt = optTimestamp("trashedAt"),
            createdAt = optTimestamp("createdAt"),
            updatedAt = optTimestamp("updatedAt")
        )
    }

    private fun JSONObject.optTimestamp(key: String): Date? =
        if (isNull(key) || !has(key)) null else Date(optLong(key))

    companion object {
        private const val KEY_NOTES = "notes_json"
    }
}
