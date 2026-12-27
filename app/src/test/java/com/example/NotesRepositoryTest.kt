package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChecklistItem
import com.example.data.Note
import com.example.data.NoteDraft
import com.example.data.NotesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotesRepositoryTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun clearStoredNotes() {
        context.getSharedPreferences("notenest_local_notes", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun createUpdateAndReloadPreservesNoteContent() = runBlocking {
        clearStoredNotes()
        try {
            val repository = NotesRepository(context)
            val id = repository.createNote(
                NoteDraft(
                    title = "خرید خانه",
                    body = "نان و شیر",
                    tags = listOf("خرید"),
                    checklist = listOf(ChecklistItem(itemId = "one", text = "نان"))
                )
            ).getOrThrow()

            repository.updateNote(
                id,
                NoteDraft(
                    id = id,
                    title = "خرید هفتگی",
                    body = "نان، شیر و میوه",
                    tags = listOf("خانه", "خرید"),
                    checklist = listOf(
                        ChecklistItem(itemId = "one", text = "نان", done = true)
                    )
                )
            ).getOrThrow()

            val restored = NotesRepository(context).observeNotes().first().single()
            assertEquals(id, restored.id)
            assertEquals("خرید هفتگی", restored.title)
            assertEquals("نان، شیر و میوه", restored.body)
            assertEquals(listOf("خانه", "خرید"), restored.tags)
            assertTrue(restored.checklist.single().done)
        } finally {
            clearStoredNotes()
        }
    }

    @Test
    fun batchOperationsUpdateAllNotesAndDeleteInOneRepositoryOperation() = runBlocking {
        clearStoredNotes()
        try {
            val repository = NotesRepository(context)
            val first = repository.createNote(NoteDraft(title = "اول")).getOrThrow()
            val second = repository.createNote(NoteDraft(title = "دوم")).getOrThrow()
            val ids = setOf(first, second)

            repository.setPinned(ids, true).getOrThrow()
            assertTrue(repository.observeNotes().first().all { it.pinned })

            repository.setArchived(ids, true).getOrThrow()
            assertTrue(repository.observeNotes().first().all { it.archived && !it.pinned })

            repository.moveToTrash(ids).getOrThrow()
            assertTrue(repository.observeNotes().first().all { it.trashed && !it.archived })

            repository.restoreFromTrash(first).getOrThrow()
            val afterRestore = repository.observeNotes().first()
            assertFalse(afterRestore.single { it.id == first }.trashed)
            assertTrue(afterRestore.single { it.id == second }.trashed)

            repository.deletePermanently(ids).getOrThrow()
            assertTrue(repository.observeNotes().first().isEmpty())
        } finally {
            clearStoredNotes()
        }
    }

    @Test
    fun quickAddUsesLatestSavedChecklistInsteadOfStaleScreenSnapshot() = runBlocking {
        clearStoredNotes()
        try {
            val repository = NotesRepository(context)
            val id = repository.createNote(
                NoteDraft(
                    title = "کارها",
                    checklist = listOf(ChecklistItem(itemId = "existing", text = "قبلی"))
                )
            ).getOrThrow()
            val staleNote = repository.observeNotes().first().single()

            repository.addChecklistItem(id, ChecklistItem(itemId = "new-one", text = "اول")).getOrThrow()
            repository.addChecklistItem(id, ChecklistItem(itemId = "new-two", text = "دوم")).getOrThrow()

            val saved = repository.observeNotes().first().single()
            assertEquals(3, saved.checklist.size)
            assertTrue(saved.checklist.any { it.text == "اول" })
            assertTrue(saved.checklist.any { it.text == "دوم" })
            assertEquals(1, staleNote.checklist.size)
        } finally {
            clearStoredNotes()
        }
    }

    @Test
    fun rapidChecklistTogglesDoNotOverwritePreviousChanges() = runBlocking {
        clearStoredNotes()
        try {
            val repository = NotesRepository(context)
            val id = repository.createNote(
                NoteDraft(
                    title = "کارها",
                    checklist = listOf(
                        ChecklistItem(itemId = "one", text = "اول"),
                        ChecklistItem(itemId = "two", text = "دوم")
                    )
                )
            ).getOrThrow()

            repository.toggleChecklistItem(id, "one").getOrThrow()
            repository.toggleChecklistItem(id, "two").getOrThrow()

            val saved = repository.observeNotes().first().single()
            assertTrue(saved.checklist.all { it.done })
        } finally {
            clearStoredNotes()
        }
    }

    @Test
    fun wordCountDoesNotCountBlankSegmentsOrAllocateJoinedText() {
        val note = Note(
            title = "سلام دنیا",
            body = "یک\nدو   سه",
            checklist = listOf(
                ChecklistItem(text = "چهار پنج"),
                ChecklistItem(text = "   ")
            )
        )
        assertEquals(7, note.wordCount)
        assertEquals(0, Note(title = "  ", body = "\n\t").wordCount)
    }

    @Test
    fun malformedStoredJsonIsReportedInsteadOfSilentlyErasingNotes() = runBlocking {
        context.getSharedPreferences("notenest_local_notes", Context.MODE_PRIVATE)
            .edit()
            .putString("notes_json", "{broken")
            .commit()
        try {
            val error = runCatching { NotesRepository(context).observeNotes().first() }.exceptionOrNull()
            assertTrue(error != null)
        } finally {
            clearStoredNotes()
        }
    }
}
