package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Note
import com.example.ui.AggregatedTask
import com.example.ui.TasksFilter
import com.example.ui.components.EmptyStateView
import com.example.util.PersianUtils

@Composable
fun TasksHubScreen(
    activeNotes: List<Note>,
    filter: TasksFilter,
    onFilterChange: (TasksFilter) -> Unit,
    onToggleTask: (Note, String) -> Unit,
    onQuickAddTask: (String, Note?) -> Unit,
    onOpenNote: (Note) -> Unit,
    onExportTasksTxt: (List<Note>) -> Unit,
    modifier: Modifier = Modifier
) {
    val allTasks = remember(activeNotes) {
        activeNotes.flatMap { note ->
            note.checklist.sortedBy { it.order }.map { item -> AggregatedTask(note, item) }
        }
    }
    val completedCount = remember(allTasks) { allTasks.count { it.item.done } }
    val pendingCount = allTasks.size - completedCount
    val progress = if (allTasks.isEmpty()) 0f else completedCount.toFloat() / allTasks.size.toFloat()

    val filteredTasks = remember(allTasks, filter) {
        when (filter) {
            TasksFilter.ALL -> allTasks.sortedBy { it.item.done }
            TasksFilter.PENDING -> allTasks.filter { !it.item.done }
            TasksFilter.DONE -> allTasks.filter { it.item.done }
        }
    }

    val checklistNotes = remember(activeNotes) { activeNotes.filter { it.checklist.isNotEmpty() } }
    var targetNoteId by remember(checklistNotes) { mutableStateOf(checklistNotes.firstOrNull()?.id) }
    val selectedTargetNote = checklistNotes.firstOrNull { it.id == targetNoteId }
    var quickTaskText by remember { mutableStateOf("") }
    var showTargetMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.tab_tasks),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${PersianUtils.toPersianDigits(pendingCount)} کار مانده از ${PersianUtils.toPersianDigits(allTasks.size)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (checklistNotes.isNotEmpty()) {
                IconButton(
                    onClick = { onExportTasksTxt(checklistNotes) },
                    modifier = Modifier.testTag("export_tasks_txt_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = stringResource(R.string.action_export_txt),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Progress hero card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(18.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tasks_progress_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (allTasks.isEmpty()) {
                            "هنوز کاری ثبت نشده است"
                        } else {
                            "${PersianUtils.toPersianDigits(completedCount)} انجام‌شده • ${PersianUtils.toPersianDigits(pendingCount)} باقی‌مانده"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
                    CircularProgressIndicator(
                        progress = { progress },
                        strokeWidth = 6.dp,
                        strokeCap = StrokeCap.Round,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "${PersianUtils.toPersianDigits((progress * 100).toInt())}٪",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Quick-add task row with target note selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = quickTaskText,
                    onValueChange = { quickTaskText = it.take(300) },
                    placeholder = { Text(stringResource(R.string.tasks_quick_add_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (quickTaskText.isNotBlank()) {
                            onQuickAddTask(quickTaskText, selectedTargetNote)
                            quickTaskText = ""
                        }
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_task_input")
                )
                FilledIconButton(
                    onClick = {
                        if (quickTaskText.isNotBlank()) {
                            onQuickAddTask(quickTaskText, selectedTargetNote)
                            quickTaskText = ""
                        }
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("quick_task_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "افزودن کار")
                }
            }
            if (checklistNotes.isNotEmpty()) {
                Box {
                    TextButton(onClick = { showTargetMenu = true }) {
                        Text(
                            text = "افزودن به: ${selectedTargetNote?.title?.ifBlank { "بدون عنوان" } ?: "فهرست جدید"}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    DropdownMenu(
                        expanded = showTargetMenu,
                        onDismissRequest = { showTargetMenu = false }
                    ) {
                        checklistNotes.forEach { note ->
                            DropdownMenuItem(
                                text = { Text(note.title.ifBlank { "بدون عنوان" }) },
                                onClick = {
                                    targetNoteId = note.id
                                    showTargetMenu = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("+ فهرست کارهای جدید") },
                            onClick = {
                                targetNoteId = null
                                showTargetMenu = false
                            }
                        )
                    }
                }
            }
        }

        // Filter chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            TasksFilter.entries.forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { onFilterChange(f) },
                    label = { Text(f.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier.testTag("tasks_filter_${f.name.lowercase()}")
                )
            }
        }

        if (filteredTasks.isEmpty()) {
            EmptyStateView(
                title = stringResource(R.string.empty_tasks_title),
                subtitle = stringResource(R.string.empty_tasks_subtitle),
                showIllustration = false
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = filteredTasks,
                    key = { "${it.note.id}_${it.item.itemId}" }
                ) { entry ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleTask(entry.note, entry.item.itemId) }
                            .testTag("hub_task_${entry.item.itemId}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            IconButton(onClick = { onToggleTask(entry.note, entry.item.itemId) }) {
                                Icon(
                                    imageVector = if (entry.item.done) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                    contentDescription = if (entry.item.done) "تیک‌خورده" else "مانده",
                                    tint = if (entry.item.done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.item.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (entry.item.done) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    textDecoration = if (entry.item.done) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.note.title.ifBlank { "بدون عنوان" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onOpenNote(entry.note) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = "باز کردن یادداشت",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
