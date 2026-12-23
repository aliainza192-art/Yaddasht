package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class NotesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("برای دسترسی به یادداشت‌ها باید وارد حساب گوگل شوید.")

    private fun userNotesCollection(uid: String) =
        db.collection("users").document(uid).collection("notes")

    fun observeNotes(userId: String): Flow<List<Note>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/notes"
        emitAll(
            userNotesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Note::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private fun sanitizeChecklist(items: List<ChecklistItem>): List<Map<String, Any>> =
        items
            .filter { it.text.isNotBlank() }
            .take(Note.MAX_CHECKLIST_ITEMS)
            .mapIndexed { idx, item ->
                val cleanId = item.itemId
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "")
                    .take(64)
                    .ifBlank { "ci_${idx}_${UUID.randomUUID().toString().take(8)}" }
                mapOf(
                    "itemId" to cleanId,
                    "text" to item.text.trim().take(ChecklistItem.MAX_ITEM_TEXT_LENGTH),
                    "done" to item.done,
                    "order" to idx.toLong()
                )
            }

    private fun sanitizeTags(tags: List<String>): List<String> =
        tags
            .map { it.trim().take(Note.MAX_TAG_LENGTH) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(Note.MAX_TAGS)

    suspend fun createNote(draft: NoteDraft): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
        return try {
            val uid = requireUserId()
            val cleanTitle = draft.title.trim().take(Note.MAX_TITLE_LENGTH)
            val cleanBody = draft.body.take(Note.MAX_BODY_LENGTH)
            val cleanChecklist = sanitizeChecklist(draft.checklist)
            val cleanTags = sanitizeTags(draft.tags)
            val derivedKind = NoteKind.derive(
                cleanBody,
                cleanChecklist.map {
                    ChecklistItem(
                        itemId = it["itemId"] as String,
                        text = it["text"] as String,
                        done = it["done"] as Boolean,
                        order = it["order"] as Long
                    )
                }
            )

            val docRef = userNotesCollection(uid).document()
            docPath = docRef.path
            val payload: Map<String, Any> = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "body" to cleanBody,
                "category" to draft.category.wireName,
                "colorKey" to draft.colorKey.wireName,
                "noteKind" to derivedKind.wireName,
                "pinned" to draft.pinned,
                "archived" to false,
                "trashed" to false,
                "tags" to cleanTags,
                "checklist" to cleanChecklist,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNote(noteId: String, draft: NoteDraft): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank" }
            val cleanTitle = draft.title.trim().take(Note.MAX_TITLE_LENGTH)
            val cleanBody = draft.body.take(Note.MAX_BODY_LENGTH)
            val cleanChecklist = sanitizeChecklist(draft.checklist)
            val cleanTags = sanitizeTags(draft.tags)
            val derivedKind = NoteKind.derive(
                cleanBody,
                cleanChecklist.map {
                    ChecklistItem(
                        itemId = it["itemId"] as String,
                        text = it["text"] as String,
                        done = it["done"] as Boolean,
                        order = it["order"] as Long
                    )
                }
            )

            val docRef = userNotesCollection(uid).document(noteId)
            docPath = docRef.path
            val payload: Map<String, Any> = mapOf(
                "title" to cleanTitle,
                "body" to cleanBody,
                "category" to draft.category.wireName,
                "colorKey" to draft.colorKey.wireName,
                "noteKind" to derivedKind.wireName,
                "pinned" to draft.pinned,
                "tags" to cleanTags,
                "checklist" to cleanChecklist,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateChecklist(note: Note, updatedChecklist: List<ChecklistItem>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/${note.id}"
        return try {
            val uid = requireUserId()
            require(note.id.isNotBlank()) { "Note ID must not be blank" }
            val cleanChecklist = sanitizeChecklist(updatedChecklist)
            val derivedKind = NoteKind.derive(
                note.body,
                cleanChecklist.map {
                    ChecklistItem(
                        itemId = it["itemId"] as String,
                        text = it["text"] as String,
                        done = it["done"] as Boolean,
                        order = it["order"] as Long
                    )
                }
            )
            val docRef = userNotesCollection(uid).document(note.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "checklist" to cleanChecklist,
                    "noteKind" to derivedKind.wireName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setPinned(noteId: String, pinned: Boolean): Result<Unit> =
        updateFlags(noteId, mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp()))

    suspend fun setArchived(noteId: String, archived: Boolean): Result<Unit> =
        updateFlags(
            noteId,
            mapOf(
                "archived" to archived,
                "pinned" to false,
                "trashed" to false,
                "trashedAt" to FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun moveToTrash(noteId: String): Result<Unit> =
        updateFlags(
            noteId,
            mapOf(
                "trashed" to true,
                "archived" to false,
                "pinned" to false,
                "trashedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun restoreFromTrash(noteId: String): Result<Unit> =
        updateFlags(
            noteId,
            mapOf(
                "trashed" to false,
                "trashedAt" to FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    private suspend fun updateFlags(noteId: String, fields: Map<String, Any>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank" }
            val docRef = userNotesCollection(uid).document(noteId)
            docPath = docRef.path
            docRef.update(fields).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePermanently(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank" }
            val docRef = userNotesCollection(uid).document(noteId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun duplicateNote(note: Note): Result<String> = createNote(
        NoteDraft(
            title = if (note.title.isBlank()) "کپی یادداشت" else "${note.title} (کپی)".take(Note.MAX_TITLE_LENGTH),
            body = note.body,
            category = note.categoryEnum,
            colorKey = note.colorEnum,
            pinned = false,
            tags = note.tags,
            checklist = note.checklist.mapIndexed { idx, item ->
                item.copy(
                    itemId = "ci_${idx}_${UUID.randomUUID().toString().take(8)}",
                    order = idx.toLong()
                )
            }
        )
    )
}
