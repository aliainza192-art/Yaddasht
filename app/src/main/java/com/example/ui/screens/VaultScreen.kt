package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Note
import com.example.ui.components.EmptyStateView
import com.example.ui.components.noteCardColors
import com.example.util.PersianUtils

@Composable
fun VaultScreen(
    archivedNotes: List<Note>,
    trashedNotes: List<Note>,
    onUnarchive: (String) -> Unit,
    onMoveToTrash: (Note) -> Unit,
    onRestore: (String) -> Unit,
    onDeleteForever: (String) -> Unit,
    onEmptyTrash: (List<Note>) -> Unit,
    onOpenNote: (Note) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableIntStateOf(0) } // 0 = Archive, 1 = Trash
    var pendingDeleteNote by remember { mutableStateOf<Note?>(null) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }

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
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.tab_vault),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (selectedSegment == 1 && trashedNotes.isNotEmpty()) {
                IconButton(
                    onClick = { showEmptyTrashDialog = true },
                    modifier = Modifier.testTag("empty_trash_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(R.string.action_empty_trash),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            SegmentedButton(
                selected = selectedSegment == 0,
                onClick = { selectedSegment = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("vault_tab_archive")
            ) {
                Text("${stringResource(R.string.vault_archived)} (${PersianUtils.toPersianDigits(archivedNotes.size)})")
            }
            SegmentedButton(
                selected = selectedSegment == 1,
                onClick = { selectedSegment = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("vault_tab_trash")
            ) {
                Text("${stringResource(R.string.vault_trash)} (${PersianUtils.toPersianDigits(trashedNotes.size)})")
            }
        }

        Spacer(Modifier.height(6.dp))

        val list = if (selectedSegment == 0) archivedNotes else trashedNotes
        if (list.isEmpty()) {
            EmptyStateView(
                title = stringResource(if (selectedSegment == 0) R.string.empty_archive_title else R.string.empty_trash_title),
                subtitle = stringResource(if (selectedSegment == 0) R.string.empty_archive_subtitle else R.string.empty_trash_subtitle),
                showIllustration = false
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items = list, key = { it.id }) { note ->
                    val (bg, border) = noteCardColors(note.colorEnum)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bg,
                        border = BorderStroke(1.dp, border),
                        onClick = { if (selectedSegment == 0) onOpenNote(note) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = note.title.ifBlank { "بدون عنوان" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    if (selectedSegment == 0) {
                                        IconButton(onClick = { onUnarchive(note.id) }) {
                                            Icon(
                                                Icons.Outlined.Unarchive,
                                                contentDescription = stringResource(R.string.action_unarchive),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onMoveToTrash(note) }) {
                                            Icon(
                                                Icons.Outlined.DeleteForever,
                                                contentDescription = stringResource(R.string.action_move_trash),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    } else {
                                        IconButton(onClick = { onRestore(note.id) }) {
                                            Icon(
                                                Icons.Outlined.RestoreFromTrash,
                                                contentDescription = stringResource(R.string.action_restore),
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        IconButton(onClick = { pendingDeleteNote = note }) {
                                            Icon(
                                                Icons.Outlined.DeleteForever,
                                                contentDescription = stringResource(R.string.action_delete_forever),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                            if (note.body.isNotBlank()) {
                                Text(
                                    text = note.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (note.checklist.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${PersianUtils.toPersianDigits(note.completedCount)} از ${PersianUtils.toPersianDigits(note.totalTaskCount)} کار انجام‌شده",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteNote?.let { noteToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteNote = null },
            title = { Text(stringResource(R.string.dialog_delete_title)) },
            text = { Text(stringResource(R.string.dialog_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteForever(noteToDelete.id)
                    pendingDeleteNote = null
                }) {
                    Text(stringResource(R.string.action_delete_forever), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteNote = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            title = { Text(stringResource(R.string.dialog_empty_trash_title)) },
            text = { Text(stringResource(R.string.dialog_empty_trash_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onEmptyTrash(trashedNotes)
                    showEmptyTrashDialog = false
                }) {
                    Text(stringResource(R.string.action_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
