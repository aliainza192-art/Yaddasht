package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChecklistItem
import com.example.data.Note
import com.example.data.NoteCategory
import com.example.data.NoteColorKey
import com.example.data.NoteDraft
import com.example.data.NoteSortOption
import com.example.data.NotesRepository
import com.example.data.UiState
import com.example.data.UserPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AppEvent {
    data class ShowMessage(
        val message: String,
        val undoAction: (() -> Unit)? = null,
        val undoLabel: String = "بازگردانی"
    ) : AppEvent

    data class OpenEditor(val draft: NoteDraft) : AppEvent
    data class RequestSaveTxt(val suggestedFileName: String, val content: String) : AppEvent
}

enum class TasksFilter(val label: String) {
    ALL("همه"),
    PENDING("مانده"),
    DONE("انجام‌شده")
}

data class AggregatedTask(
    val note: Note,
    val item: ChecklistItem
)

class NotesViewModel(
    private val repository: NotesRepository,
    private val prefs: UserPrefs,
    private val currentUserId: String
) : ViewModel() {

    val notesState: StateFlow<UiState<List<Note>>> = repository.observeNotes(currentUserId)
        .map<List<Note>, UiState<List<Note>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.localizedMessage ?: "خطا در دریافت یادداشت‌ها"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<NoteCategory?>(null)
    val selectedCategory: StateFlow<NoteCategory?> = _selectedCategory.asStateFlow()

    private val _sortOption = MutableStateFlow(prefs.getSortOption())
    val sortOption: StateFlow<NoteSortOption> = _sortOption.asStateFlow()

    private val _isGridView = MutableStateFlow(prefs.isGridView())
    val isGridView: StateFlow<Boolean> = _isGridView.asStateFlow()

    private val _moveDoneToBottom = MutableStateFlow(prefs.isMoveDoneToBottom())
    val moveDoneToBottom: StateFlow<Boolean> = _moveDoneToBottom.asStateFlow()

    private val _selectedNoteIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedNoteIds: StateFlow<Set<String>> = _selectedNoteIds.asStateFlow()

    private val _tasksFilter = MutableStateFlow(TasksFilter.ALL)
    val tasksFilter: StateFlow<TasksFilter> = _tasksFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<AppEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: NoteCategory?) {
        _selectedCategory.value = category
    }

    fun setSortOption(option: NoteSortOption) {
        _sortOption.value = option
        prefs.setSortOption(option)
    }

    fun toggleViewMode() {
        val next = !_isGridView.value
        _isGridView.value = next
        prefs.setGridView(next)
    }

    fun setGridView(grid: Boolean) {
        _isGridView.value = grid
        prefs.setGridView(grid)
    }

    fun setMoveDoneToBottom(enabled: Boolean) {
        _moveDoneToBottom.value = enabled
        prefs.setMoveDoneToBottom(enabled)
    }

    fun setTasksFilter(filter: TasksFilter) {
        _tasksFilter.value = filter
    }

    fun toggleSelection(noteId: String) {
        val current = _selectedNoteIds.value
        _selectedNoteIds.value = if (noteId in current) current - noteId else current + noteId
    }

    fun clearSelection() {
        _selectedNoteIds.value = emptySet()
    }

    fun selectAll(ids: Collection<String>) {
        _selectedNoteIds.value = ids.toSet()
    }

    fun filterAndSortActiveNotes(
        notes: List<Note>,
        query: String,
        category: NoteCategory?,
        sortOption: NoteSortOption
    ): List<Note> {
        val q = query.trim()
        val filtered = notes.filter { note ->
            if (note.archived || note.trashed) return@filter false
            if (category != null && note.categoryEnum != category) return@filter false
            if (q.isEmpty()) return@filter true
            note.title.contains(q, ignoreCase = true) ||
                note.body.contains(q, ignoreCase = true) ||
                note.tags.any { it.contains(q, ignoreCase = true) } ||
                note.checklist.any { it.text.contains(q, ignoreCase = true) }
        }
        return sortNotes(filtered, sortOption)
    }

    fun sortNotes(notes: List<Note>, sortOption: NoteSortOption): List<Note> {
        val comparator: Comparator<Note> = when (sortOption) {
            NoteSortOption.UPDATED_DESC -> compareByDescending<Note> {
                it.updatedAt?.time ?: it.createdAt?.time ?: 0L
            }
            NoteSortOption.CREATED_DESC -> compareByDescending<Note> {
                it.createdAt?.time ?: 0L
            }
            NoteSortOption.CREATED_ASC -> compareBy<Note> {
                it.createdAt?.time ?: 0L
            }
            NoteSortOption.TITLE_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) {
                it.title.ifBlank { "ی" }
            }
            NoteSortOption.PROGRESS_DESC -> compareByDescending<Note> {
                if (it.checklist.isEmpty()) -1f else it.progressFraction
            }.thenByDescending { (it.updatedAt ?: java.util.Date(0)).time }
        }
        return notes.sortedWith(comparator)
    }

    fun saveDraft(draft: NoteDraft, onSuccess: (String) -> Unit = {}) {
        if (draft.isEmpty) {
            _events.tryEmit(AppEvent.ShowMessage("یادداشت خالی ذخیره نمی‌شود"))
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (draft.id.isNullOrBlank()) {
                repository.createNote(draft)
            } else {
                repository.updateNote(draft.id, draft).map { draft.id }
            }
            _isSaving.value = false
            result.onSuccess { id ->
                _events.tryEmit(AppEvent.ShowMessage("یادداشت ذخیره شد"))
                onSuccess(id)
            }.onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در ذخیره یادداشت"))
            }
        }
    }

    fun toggleChecklistItem(note: Note, itemId: String) {
        viewModelScope.launch {
            val updated = note.checklist.map { item ->
                if (item.itemId == itemId) item.copy(done = !item.done) else item
            }
            repository.updateChecklist(note, updated).onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در به‌روزرسانی کار"))
            }
        }
    }

    fun quickAddTask(text: String, targetNote: Note?) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val newItem = ChecklistItem(
                itemId = "t_${UUID.randomUUID().toString().take(8)}",
                text = clean.take(ChecklistItem.MAX_ITEM_TEXT_LENGTH),
                done = false,
                order = (targetNote?.checklist?.size ?: 0).toLong()
            )
            val result = if (targetNote != null) {
                repository.updateChecklist(targetNote, targetNote.checklist + newItem).map { targetNote.id }
            } else {
                repository.createNote(
                    NoteDraft(
                        title = "فهرست کارهای روزانه",
                        category = NoteCategory.PERSONAL,
                        colorKey = NoteColorKey.SKY,
                        checklist = listOf(newItem)
                    )
                )
            }
            result.onSuccess {
                _events.tryEmit(AppEvent.ShowMessage("کار جدید اضافه شد"))
            }.onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در افزودن کار"))
            }
        }
    }

    fun togglePin(note: Note) {
        viewModelScope.launch {
            repository.setPinned(note.id, !note.pinned).onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در تغییر سنجاق"))
            }
        }
    }

    fun archiveNote(note: Note) {
        viewModelScope.launch {
            repository.setArchived(note.id, true).onSuccess {
                _events.tryEmit(
                    AppEvent.ShowMessage(
                        message = "به بایگانی منتقل شد",
                        undoAction = { unarchiveNote(note.id) }
                    )
                )
            }.onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در بایگانی کردن"))
            }
        }
    }

    fun unarchiveNote(noteId: String) {
        viewModelScope.launch {
            repository.setArchived(noteId, false).onSuccess {
                _events.tryEmit(AppEvent.ShowMessage("از بایگانی خارج شد"))
            }.onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در خروج از بایگانی"))
            }
        }
    }

    fun trashNote(note: Note) {
        viewModelScope.launch {
            repository.moveToTrash(note.id).onSuccess {
                _events.tryEmit(
                    AppEvent.ShowMessage(
                        message = "به سطل زباله منتقل شد",
                        undoAction = { restoreNote(note.id) }
                    )
                )
            }.onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در حذف یادداشت"))
            }
        }
    }

    fun restoreNote(noteId: String) {
        viewModelScope.launch {
            repository.restoreFromTrash(noteId).onSuccess {
                _events.tryEmit(AppEvent.ShowMessage("یادداشت بازیابی شد"))
            }.onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در بازیابی یادداشت"))
            }
        }
    }

    fun deletePermanently(noteId: String) {
        viewModelScope.launch {
            repository.deletePermanently(noteId).onSuccess {
                _events.tryEmit(AppEvent.ShowMessage("یادداشت برای همیشه حذف شد"))
            }.onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در حذف دائمی"))
            }
        }
    }

    fun duplicateNote(note: Note) {
        viewModelScope.launch {
            repository.duplicateNote(note).onSuccess {
                _events.tryEmit(AppEvent.ShowMessage("کپی جدید ایجاد شد"))
            }.onFailure { err ->
                _events.tryEmit(AppEvent.ShowMessage(err.localizedMessage ?: "خطا در ایجاد کپی"))
            }
        }
    }

    fun batchPin(notes: List<Note>, pin: Boolean) {
        viewModelScope.launch {
            repository.setPinned(notes.mapTo(mutableSetOf()) { it.id }, pin)
                .onSuccess {
                    clearSelection()
                    _events.tryEmit(AppEvent.ShowMessage(if (pin) "یادداشت‌ها سنجاق شدند" else "سنجاق برداشته شد"))
                }
                .onFailure { error ->
                    _events.tryEmit(AppEvent.ShowMessage(error.localizedMessage ?: "خطا در تغییر سنجاق"))
                }
        }
    }

    fun batchArchive(notes: List<Note>) {
        viewModelScope.launch {
            repository.setArchived(notes.mapTo(mutableSetOf()) { it.id }, true)
                .onSuccess {
                    clearSelection()
                    _events.tryEmit(AppEvent.ShowMessage("یادداشت‌های انتخاب‌شده بایگانی شدند"))
                }
                .onFailure { error ->
                    _events.tryEmit(AppEvent.ShowMessage(error.localizedMessage ?: "خطا در بایگانی کردن"))
                }
        }
    }

    fun batchTrash(notes: List<Note>) {
        viewModelScope.launch {
            repository.moveToTrash(notes.mapTo(mutableSetOf()) { it.id })
                .onSuccess {
                    clearSelection()
                    _events.tryEmit(AppEvent.ShowMessage("یادداشت‌های انتخاب‌شده به سطل منتقل شدند"))
                }
                .onFailure { error ->
                    _events.tryEmit(AppEvent.ShowMessage(error.localizedMessage ?: "خطا در انتقال به سطل"))
                }
        }
    }

    fun emptyTrash(trashedNotes: List<Note>) {
        viewModelScope.launch {
            repository.deletePermanently(trashedNotes.mapTo(mutableSetOf()) { it.id })
                .onSuccess { _events.tryEmit(AppEvent.ShowMessage("سطل زباله خالی شد")) }
                .onFailure { error ->
                    _events.tryEmit(AppEvent.ShowMessage(error.localizedMessage ?: "خطا در خالی کردن سطل"))
                }
        }
    }

    fun notifyMessage(msg: String) {
        _events.tryEmit(AppEvent.ShowMessage(msg))
    }

    fun openImportedDraft(draft: NoteDraft) {
        _events.tryEmit(AppEvent.OpenEditor(draft))
    }

    private companion object {
        const val TAG = "NotesVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
