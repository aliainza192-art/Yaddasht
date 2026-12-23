package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Note
import com.example.data.NoteCategory
import com.example.data.NoteSortOption
import com.example.data.UiState
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.NoteCard
import com.example.util.PersianUtils

@Composable
fun NotesListScreen(
    notesState: UiState<List<Note>>,
    activeNotes: List<Note>,
    searchQuery: String,
    selectedCategory: NoteCategory?,
    sortOption: NoteSortOption,
    isGridView: Boolean,
    moveDoneToBottom: Boolean,
    selectedNoteIds: Set<String>,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (NoteCategory?) -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNote: (Note) -> Unit,
    onCreateNote: () -> Unit,
    onImportTxt: () -> Unit,
    onToggleChecklistItem: (Note, String) -> Unit,
    onQuickShareTxt: (Note) -> Unit,
    onToggleSelection: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: (List<String>) -> Unit,
    onBatchPin: (List<Note>, Boolean) -> Unit,
    onBatchArchive: (List<Note>) -> Unit,
    onBatchTrash: (List<Note>) -> Unit,
    onBatchExportTxt: (List<Note>) -> Unit,
    onBatchShareTxt: (List<Note>) -> Unit,
    modifier: Modifier = Modifier
) {
    val isSelectionMode = selectedNoteIds.isNotEmpty()
    val selectedNotes = remember(activeNotes, selectedNoteIds) {
        activeNotes.filter { it.id in selectedNoteIds }
    }
    val pinnedNotes = remember(activeNotes) { activeNotes.filter { it.pinned } }
    val unpinnedNotes = remember(activeNotes) { activeNotes.filter { !it.pinned } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Contextual multi-select toolbar OR standard editorial header
        if (isSelectionMode) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                        }
                        Text(
                            text = "${PersianUtils.toPersianDigits(selectedNoteIds.size)} انتخاب‌شده",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onSelectAll(activeNotes.map { it.id }) }) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "انتخاب همه")
                        }
                        IconButton(onClick = {
                            val shouldPin = selectedNotes.any { !it.pinned }
                            onBatchPin(selectedNotes, shouldPin)
                        }) {
                            Icon(
                                if (selectedNotes.any { !it.pinned }) Icons.Outlined.PushPin else Icons.Filled.PushPin,
                                contentDescription = stringResource(R.string.action_pin)
                            )
                        }
                        IconButton(onClick = { onBatchExportTxt(selectedNotes) }) {
                            Icon(Icons.Outlined.Description, contentDescription = stringResource(R.string.action_export_txt))
                        }
                        IconButton(onClick = { onBatchShareTxt(selectedNotes) }) {
                            Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share_txt))
                        }
                        IconButton(onClick = { onBatchArchive(selectedNotes) }) {
                            Icon(Icons.Outlined.Archive, contentDescription = stringResource(R.string.action_archive))
                        }
                        IconButton(onClick = { onBatchTrash(selectedNotes) }) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.action_move_trash),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${PersianUtils.toPersianDigits(activeNotes.size)} یادداشت • ${sortOption.persianLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onImportTxt,
                        modifier = Modifier.testTag("import_txt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = stringResource(R.string.action_import_txt),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onToggleViewMode,
                        modifier = Modifier.testTag("toggle_view_button")
                    ) {
                        Icon(
                            imageVector = if (isGridView) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                            contentDescription = stringResource(R.string.cd_toggle_view),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Search field
        AnimatedVisibility(visible = !isSelectionMode) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.clear_search)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("search_input")
            )
        }

        // Category chips
        CategoryFilterRow(
            selectedCategory = selectedCategory,
            onSelect = onSelectCategory,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        Spacer(Modifier.height(4.dp))

        when (notesState) {
            is UiState.Loading -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                EmptyStateView(
                    title = "خطا در بارگذاری",
                    subtitle = notesState.message,
                    showIllustration = false
                )
            }
            is UiState.Success -> {
                if (activeNotes.isEmpty()) {
                    val isFiltering = searchQuery.isNotBlank() || selectedCategory != null
                    EmptyStateView(
                        title = stringResource(
                            if (isFiltering) R.string.empty_search_title else R.string.empty_notes_title
                        ),
                        subtitle = stringResource(
                            if (isFiltering) R.string.empty_search_subtitle else R.string.empty_notes_subtitle
                        ),
                        showIllustration = !isFiltering,
                        action = {
                            if (isFiltering) {
                                TextButton(onClick = {
                                    onSearchChange("")
                                    onSelectCategory(null)
                                }) {
                                    Text("نمایش همه یادداشت‌ها")
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = onCreateNote) {
                                        Text(stringResource(R.string.new_note))
                                    }
                                    TextButton(onClick = onImportTxt) {
                                        Text(stringResource(R.string.action_import_txt))
                                    }
                                }
                            }
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (pinnedNotes.isNotEmpty()) {
                            item(key = "header_pinned") {
                                SectionLabel(
                                    text = stringResource(R.string.pinned_section),
                                    count = pinnedNotes.size,
                                    isPinned = true
                                )
                            }
                            if (isGridView) {
                                items(
                                    items = pinnedNotes.chunked(2),
                                    key = { row -> "p_row_${row.joinToString("_") { it.id }}" }
                                ) { rowNotes ->
                                    NoteGridRow(
                                        notes = rowNotes,
                                        selectedNoteIds = selectedNoteIds,
                                        isSelectionMode = isSelectionMode,
                                        moveDoneToBottom = moveDoneToBottom,
                                        onOpenNote = onOpenNote,
                                        onToggleSelection = onToggleSelection,
                                        onToggleChecklistItem = onToggleChecklistItem,
                                        onQuickShareTxt = onQuickShareTxt
                                    )
                                }
                            } else {
                                items(items = pinnedNotes, key = { "p_${it.id}" }) { note ->
                                    NoteCard(
                                        note = note,
                                        isSelected = note.id in selectedNoteIds,
                                        isSelectionMode = isSelectionMode,
                                        isCompactGrid = false,
                                        moveDoneToBottom = moveDoneToBottom,
                                        onClick = {
                                            if (isSelectionMode) onToggleSelection(note.id) else onOpenNote(note)
                                        },
                                        onLongClick = { onToggleSelection(note.id) },
                                        onToggleChecklistItem = { itemId -> onToggleChecklistItem(note, itemId) },
                                        onQuickShareTxt = { onQuickShareTxt(note) }
                                    )
                                }
                            }
                        }

                        if (unpinnedNotes.isNotEmpty()) {
                            if (pinnedNotes.isNotEmpty()) {
                                item(key = "header_others") {
                                    SectionLabel(
                                        text = stringResource(R.string.other_notes_section),
                                        count = unpinnedNotes.size,
                                        isPinned = false
                                    )
                                }
                            }
                            if (isGridView) {
                                items(
                                    items = unpinnedNotes.chunked(2),
                                    key = { row -> "u_row_${row.joinToString("_") { it.id }}" }
                                ) { rowNotes ->
                                    NoteGridRow(
                                        notes = rowNotes,
                                        selectedNoteIds = selectedNoteIds,
                                        isSelectionMode = isSelectionMode,
                                        moveDoneToBottom = moveDoneToBottom,
                                        onOpenNote = onOpenNote,
                                        onToggleSelection = onToggleSelection,
                                        onToggleChecklistItem = onToggleChecklistItem,
                                        onQuickShareTxt = onQuickShareTxt
                                    )
                                }
                            } else {
                                items(items = unpinnedNotes, key = { "u_${it.id}" }) { note ->
                                    NoteCard(
                                        note = note,
                                        isSelected = note.id in selectedNoteIds,
                                        isSelectionMode = isSelectionMode,
                                        isCompactGrid = false,
                                        moveDoneToBottom = moveDoneToBottom,
                                        onClick = {
                                            if (isSelectionMode) onToggleSelection(note.id) else onOpenNote(note)
                                        },
                                        onLongClick = { onToggleSelection(note.id) },
                                        onToggleChecklistItem = { itemId -> onToggleChecklistItem(note, itemId) },
                                        onQuickShareTxt = { onQuickShareTxt(note) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, count: Int, isPinned: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        if (isPinned) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = "$text (${PersianUtils.toPersianDigits(count)})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun NoteGridRow(
    notes: List<Note>,
    selectedNoteIds: Set<String>,
    isSelectionMode: Boolean,
    moveDoneToBottom: Boolean,
    onOpenNote: (Note) -> Unit,
    onToggleSelection: (String) -> Unit,
    onToggleChecklistItem: (Note, String) -> Unit,
    onQuickShareTxt: (Note) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        notes.forEach { note ->
            NoteCard(
                note = note,
                isSelected = note.id in selectedNoteIds,
                isSelectionMode = isSelectionMode,
                isCompactGrid = true,
                moveDoneToBottom = moveDoneToBottom,
                onClick = {
                    if (isSelectionMode) onToggleSelection(note.id) else onOpenNote(note)
                },
                onLongClick = { onToggleSelection(note.id) },
                onToggleChecklistItem = { itemId -> onToggleChecklistItem(note, itemId) },
                onQuickShareTxt = { onQuickShareTxt(note) },
                modifier = Modifier.weight(1f)
            )
        }
        if (notes.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}
