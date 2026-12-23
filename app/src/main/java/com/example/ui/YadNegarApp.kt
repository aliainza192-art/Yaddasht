package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOutUser
import com.example.data.ChecklistItem
import com.example.data.Note
import com.example.data.NoteCategory
import com.example.data.NoteColorKey
import com.example.data.NoteDraft
import com.example.data.UiState
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.TasksHubScreen
import com.example.ui.screens.VaultScreen
import com.example.util.TxtExporter
import java.util.UUID

@Composable
fun YadNegarApp(
    viewModel: NotesViewModel,
    userDisplayName: String?,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val isGridView by viewModel.isGridView.collectAsStateWithLifecycle()
    val moveDoneToBottom by viewModel.moveDoneToBottom.collectAsStateWithLifecycle()
    val selectedNoteIds by viewModel.selectedNoteIds.collectAsStateWithLifecycle()
    val tasksFilter by viewModel.tasksFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var currentTab by remember { mutableIntStateOf(0) } // 0=Notes, 1=Tasks, 2=Vault
    var activeEditorDraft by remember { mutableStateOf<NoteDraft?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showFabMenu by remember { mutableStateOf(false) }
    var pendingSaveContent by remember { mutableStateOf<String?>(null) }

    val saveTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val content = pendingSaveContent
        pendingSaveContent = null
        if (uri != null && content != null) {
            TxtExporter.writeToUri(context, uri, content)
                .onSuccess { viewModel.notifyMessage(context.getString(R.string.msg_txt_saved)) }
                .onFailure { viewModel.notifyMessage(it.localizedMessage ?: context.getString(R.string.msg_txt_error)) }
        }
    }

    val importTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            TxtExporter.readFromUri(context, uri)
                .onSuccess { (name, content) ->
                    val draft = TxtExporter.parseImportedText(content, name)
                    viewModel.openImportedDraft(draft)
                    viewModel.notifyMessage(context.getString(R.string.msg_txt_imported))
                }
                .onFailure {
                    viewModel.notifyMessage(it.localizedMessage ?: context.getString(R.string.msg_txt_error))
                }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AppEvent.ShowMessage -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.undoAction != null) event.undoLabel else null,
                        duration = if (event.undoAction != null) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        event.undoAction?.invoke()
                    }
                }
                is AppEvent.OpenEditor -> {
                    activeEditorDraft = event.draft
                }
                is AppEvent.RequestSaveTxt -> {
                    pendingSaveContent = event.content
                    saveTxtLauncher.launch(event.suggestedFileName)
                }
            }
        }
    }

    fun requestSaveSingleTxt(note: Note) {
        val text = TxtExporter.formatSingleNote(note)
        pendingSaveContent = text
        saveTxtLauncher.launch(TxtExporter.suggestedFileName(note))
    }

    fun requestSaveMultipleTxt(notes: List<Note>) {
        if (notes.isEmpty()) {
            viewModel.notifyMessage(context.getString(R.string.msg_empty_export))
            return
        }
        val text = TxtExporter.formatMultipleNotes(notes)
        pendingSaveContent = text
        saveTxtLauncher.launch(TxtExporter.suggestedBundleFileName(notes.size))
    }

    fun shareSingleTxt(note: Note) {
        val text = TxtExporter.formatSingleNote(note)
        TxtExporter.shareTxtFile(
            context = context,
            fileName = TxtExporter.suggestedFileName(note),
            content = text,
            chooserTitle = context.getString(R.string.action_share_txt)
        ).onFailure {
            viewModel.notifyMessage(it.localizedMessage ?: context.getString(R.string.msg_txt_error))
        }
    }

    fun shareMultipleTxt(notes: List<Note>) {
        if (notes.isEmpty()) {
            viewModel.notifyMessage(context.getString(R.string.msg_empty_export))
            return
        }
        val text = TxtExporter.formatMultipleNotes(notes)
        TxtExporter.shareTxtFile(
            context = context,
            fileName = TxtExporter.suggestedBundleFileName(notes.size),
            content = text,
            chooserTitle = context.getString(R.string.action_share_all)
        ).onFailure {
            viewModel.notifyMessage(it.localizedMessage ?: context.getString(R.string.msg_txt_error))
        }
    }

    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val activeNotes = remember(allNotes, searchQuery, selectedCategory, sortOption) {
        viewModel.filterAndSortActiveNotes(allNotes, searchQuery, selectedCategory, sortOption)
    }
    val allActiveUnfiltered = remember(allNotes, sortOption) {
        viewModel.sortNotes(allNotes.filter { !it.archived && !it.trashed }, sortOption)
    }
    val archivedNotes = remember(allNotes, sortOption) {
        viewModel.sortNotes(allNotes.filter { it.archived && !it.trashed }, sortOption)
    }
    val trashedNotes = remember(allNotes, sortOption) {
        viewModel.sortNotes(allNotes.filter { it.trashed }, sortOption)
    }

    // If editor is open, render full-screen editor cleanly with its own BackHandler
    val editorDraft = activeEditorDraft
    if (editorDraft != null) {
        NoteEditorScreen(
            initialDraft = editorDraft,
            isSaving = isSaving,
            moveDoneToBottom = moveDoneToBottom,
            onSave = { updated ->
                viewModel.saveDraft(updated) {
                    activeEditorDraft = null
                }
            },
            onDismiss = { activeEditorDraft = null },
            onExportTxt = ::requestSaveSingleTxt,
            onShareTxt = ::shareSingleTxt,
            onSharePlainText = { note ->
                TxtExporter.sharePlainText(
                    context = context,
                    subject = note.title.ifBlank { "یادداشت یادنگار" },
                    content = TxtExporter.formatSingleNote(note, includeBom = false)
                )
            },
            onCopyText = { note ->
                TxtExporter.copyToClipboard(
                    context = context,
                    label = note.title.ifBlank { "یادداشت" },
                    content = TxtExporter.formatSingleNote(note, includeBom = false)
                )
                viewModel.notifyMessage(context.getString(R.string.msg_note_copied))
            },
            onDuplicate = { note ->
                viewModel.duplicateNote(note)
                activeEditorDraft = null
            },
            onArchive = { note ->
                viewModel.archiveNote(note)
                activeEditorDraft = null
            },
            onMoveToTrash = { note ->
                viewModel.trashNote(note)
                activeEditorDraft = null
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = currentTab == 0,
                            onClick = { currentTab = 0 },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == 0) Icons.Filled.Description else Icons.Outlined.Description,
                                    contentDescription = stringResource(R.string.tab_notes)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_notes)) },
                            modifier = Modifier.testTag("nav_tab_notes")
                        )
                        NavigationBarItem(
                            selected = currentTab == 1,
                            onClick = { currentTab = 1 },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == 1) Icons.Filled.Checklist else Icons.Outlined.Checklist,
                                    contentDescription = stringResource(R.string.tab_tasks)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_tasks)) },
                            modifier = Modifier.testTag("nav_tab_tasks")
                        )
                        NavigationBarItem(
                            selected = currentTab == 2,
                            onClick = { currentTab = 2 },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == 2) Icons.Filled.Archive else Icons.Outlined.Archive,
                                    contentDescription = stringResource(R.string.tab_vault)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_vault)) },
                            modifier = Modifier.testTag("nav_tab_vault")
                        )
                    }
                }
            },
            floatingActionButton = {
                if (currentTab == 0 && selectedNoteIds.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(visible = showFabMenu) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.new_checklist),
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                    SmallFloatingActionButton(
                                        onClick = {
                                            showFabMenu = false
                                            activeEditorDraft = NoteDraft(
                                                colorKey = NoteColorKey.SKY,
                                                checklist = listOf(
                                                    ChecklistItem(
                                                        itemId = "ci_${UUID.randomUUID().toString().take(8)}",
                                                        text = "",
                                                        done = false,
                                                        order = 0L
                                                    )
                                                )
                                            )
                                        },
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.testTag("fab_new_checklist")
                                    ) {
                                        Icon(Icons.Filled.Checklist, contentDescription = stringResource(R.string.new_checklist))
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.new_note),
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                    SmallFloatingActionButton(
                                        onClick = {
                                            showFabMenu = false
                                            activeEditorDraft = NoteDraft(category = selectedCategory ?: NoteCategory.GENERAL)
                                        },
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.testTag("fab_new_note")
                                    ) {
                                        Icon(Icons.Filled.Description, contentDescription = stringResource(R.string.new_note))
                                    }
                                }
                            }
                        }
                        if (isExpanded) {
                            ExtendedFloatingActionButton(
                                onClick = { showFabMenu = !showFabMenu },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.testTag("fab_create")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.new_note))
                            }
                        } else {
                            FloatingActionButton(
                                onClick = { showFabMenu = !showFabMenu },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.testTag("fab_create")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_note))
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavigationRailItem(
                            selected = currentTab == 0,
                            onClick = { currentTab = 0 },
                            icon = {
                                Icon(
                                    if (currentTab == 0) Icons.Filled.Description else Icons.Outlined.Description,
                                    contentDescription = stringResource(R.string.tab_notes)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_notes)) }
                        )
                        NavigationRailItem(
                            selected = currentTab == 1,
                            onClick = { currentTab = 1 },
                            icon = {
                                Icon(
                                    if (currentTab == 1) Icons.Filled.Checklist else Icons.Outlined.Checklist,
                                    contentDescription = stringResource(R.string.tab_tasks)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_tasks)) }
                        )
                        NavigationRailItem(
                            selected = currentTab == 2,
                            onClick = { currentTab = 2 },
                            icon = {
                                Icon(
                                    if (currentTab == 2) Icons.Filled.Archive else Icons.Outlined.Archive,
                                    contentDescription = stringResource(R.string.tab_vault)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_vault)) }
                        )
                    }
                }

                when (currentTab) {
                    0 -> NotesListScreen(
                        notesState = notesState,
                        activeNotes = activeNotes,
                        searchQuery = searchQuery,
                        selectedCategory = selectedCategory,
                        sortOption = sortOption,
                        isGridView = isGridView,
                        moveDoneToBottom = moveDoneToBottom,
                        selectedNoteIds = selectedNoteIds,
                        onSearchChange = viewModel::setSearchQuery,
                        onSelectCategory = viewModel::selectCategory,
                        onToggleViewMode = viewModel::toggleViewMode,
                        onOpenSettings = { showSettingsSheet = true },
                        onOpenNote = { note ->
                            activeEditorDraft = NoteDraft(
                                id = note.id,
                                title = note.title,
                                body = note.body,
                                category = note.categoryEnum,
                                colorKey = note.colorEnum,
                                pinned = note.pinned,
                                tags = note.tags,
                                checklist = note.checklist
                            )
                        },
                        onCreateNote = {
                            activeEditorDraft = NoteDraft(category = selectedCategory ?: NoteCategory.GENERAL)
                        },
                        onImportTxt = { importTxtLauncher.launch(arrayOf("text/plain")) },
                        onToggleChecklistItem = viewModel::toggleChecklistItem,
                        onQuickShareTxt = ::shareSingleTxt,
                        onToggleSelection = viewModel::toggleSelection,
                        onClearSelection = viewModel::clearSelection,
                        onSelectAll = viewModel::selectAll,
                        onBatchPin = viewModel::batchPin,
                        onBatchArchive = viewModel::batchArchive,
                        onBatchTrash = viewModel::batchTrash,
                        onBatchExportTxt = ::requestSaveMultipleTxt,
                        onBatchShareTxt = ::shareMultipleTxt
                    )
                    1 -> TasksHubScreen(
                        activeNotes = allActiveUnfiltered,
                        filter = tasksFilter,
                        onFilterChange = viewModel::setTasksFilter,
                        onToggleTask = viewModel::toggleChecklistItem,
                        onQuickAddTask = viewModel::quickAddTask,
                        onOpenNote = { note ->
                            activeEditorDraft = NoteDraft(
                                id = note.id,
                                title = note.title,
                                body = note.body,
                                category = note.categoryEnum,
                                colorKey = note.colorEnum,
                                pinned = note.pinned,
                                tags = note.tags,
                                checklist = note.checklist
                            )
                        },
                        onExportTasksTxt = ::requestSaveMultipleTxt
                    )
                    2 -> VaultScreen(
                        archivedNotes = archivedNotes,
                        trashedNotes = trashedNotes,
                        onUnarchive = viewModel::unarchiveNote,
                        onMoveToTrash = viewModel::trashNote,
                        onRestore = viewModel::restoreNote,
                        onDeleteForever = viewModel::deletePermanently,
                        onEmptyTrash = viewModel::emptyTrash,
                        onOpenNote = { note ->
                            activeEditorDraft = NoteDraft(
                                id = note.id,
                                title = note.title,
                                body = note.body,
                                category = note.categoryEnum,
                                colorKey = note.colorEnum,
                                pinned = note.pinned,
                                tags = note.tags,
                                checklist = note.checklist
                            )
                        }
                    )
                }
            }
        }
    }

    if (showSettingsSheet) {
        SettingsSheet(
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            sortOption = sortOption,
            isGridView = isGridView,
            moveDoneToBottom = moveDoneToBottom,
            onDismiss = { showSettingsSheet = false },
            onSelectSort = viewModel::setSortOption,
            onSetGridView = viewModel::setGridView,
            onSetMoveDoneToBottom = viewModel::setMoveDoneToBottom,
            onExportAllTxt = { requestSaveMultipleTxt(allActiveUnfiltered) },
            onShareAllTxt = { shareMultipleTxt(allActiveUnfiltered) },
            onImportTxt = { importTxtLauncher.launch(arrayOf("text/plain")) },
            onSignOut = {
                signOutUser(credentialManager = credentialManager, scope = scope)
            }
        )
    }
}
