package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChecklistItem
import com.example.data.Note
import com.example.data.NoteCategory
import com.example.data.NoteDraft
import com.example.data.NoteKind
import com.example.ui.components.NoteColorPicker
import com.example.ui.components.noteCardColors
import com.example.util.PersianUtils
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    initialDraft: NoteDraft,
    isSaving: Boolean,
    moveDoneToBottom: Boolean,
    onSave: (NoteDraft) -> Unit,
    onDismiss: () -> Unit,
    onExportTxt: (Note) -> Unit,
    onShareTxt: (Note) -> Unit,
    onSharePlainText: (Note) -> Unit,
    onCopyText: (Note) -> Unit,
    onDuplicate: (Note) -> Unit,
    onArchive: (Note) -> Unit,
    onMoveToTrash: (Note) -> Unit,
    modifier: Modifier = Modifier
) {
    var title by remember(initialDraft) { mutableStateOf(initialDraft.title) }
    var body by remember(initialDraft) { mutableStateOf(initialDraft.body) }
    var category by remember(initialDraft) { mutableStateOf(initialDraft.category) }
    var colorKey by remember(initialDraft) { mutableStateOf(initialDraft.colorKey) }
    var pinned by remember(initialDraft) { mutableStateOf(initialDraft.pinned) }
    var tags by remember(initialDraft) { mutableStateOf(initialDraft.tags) }
    var checklist by remember(initialDraft) { mutableStateOf(initialDraft.checklist.sortedBy { it.order }) }

    var newTaskText by remember { mutableStateOf("") }
    var newTagText by remember { mutableStateOf("") }
    var showChecklistSection by remember(initialDraft) { mutableStateOf(initialDraft.checklist.isNotEmpty()) }
    var showMenu by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showStyleSheet by remember { mutableStateOf(false) }

    val currentDraft = NoteDraft(
        id = initialDraft.id,
        title = title,
        body = body,
        category = category,
        colorKey = colorKey,
        pinned = pinned,
        tags = tags,
        checklist = checklist.mapIndexed { idx, item -> item.copy(order = idx.toLong()) }
    )

    val isDirty = currentDraft != initialDraft.copy(
        checklist = initialDraft.checklist.sortedBy { it.order }.mapIndexed { idx, item -> item.copy(order = idx.toLong()) }
    )

    fun toPreviewNote(): Note = Note(
        id = initialDraft.id.orEmpty(),
        title = title,
        body = body,
        category = category.wireName,
        colorKey = colorKey.wireName,
        noteKind = NoteKind.derive(body, checklist).wireName,
        pinned = pinned,
        tags = tags,
        checklist = checklist.mapIndexed { idx, item -> item.copy(order = idx.toLong()) }
    )

    fun handleBack() {
        if (isDirty && !currentDraft.isEmpty) {
            showUnsavedDialog = true
        } else {
            onDismiss()
        }
    }

    fun addChecklistItem() {
        val clean = newTaskText.trim()
        if (clean.isEmpty() || checklist.size >= Note.MAX_CHECKLIST_ITEMS) return
        checklist = checklist + ChecklistItem(
            itemId = "ci_${UUID.randomUUID().toString().take(8)}",
            text = clean.take(ChecklistItem.MAX_ITEM_TEXT_LENGTH),
            done = false,
            order = checklist.size.toLong()
        )
        newTaskText = ""
    }

    fun moveItem(index: Int, delta: Int) {
        val target = index + delta
        if (target !in checklist.indices) return
        val mutable = checklist.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(target, moved)
        checklist = mutable.mapIndexed { idx, item -> item.copy(order = idx.toLong()) }
    }

    BackHandler(onBack = ::handleBack)

    val (bgColor, _) = noteCardColors(colorKey)
    val completedCount = remember(checklist) { checklist.count { it.done } }
    val previewNote = remember(initialDraft.id, title, body, category, colorKey, pinned, tags, checklist) {
        toPreviewNote()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .safeDrawingPadding()
            .imePadding()
    ) {
        // Editor Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = ::handleBack,
                modifier = Modifier.testTag("editor_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { pinned = !pinned },
                    modifier = Modifier.testTag("editor_pin_button")
                ) {
                    Icon(
                        imageVector = if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(if (pinned) R.string.action_unpin else R.string.action_pin),
                        tint = if (pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onExportTxt(previewNote) },
                    modifier = Modifier.testTag("editor_export_txt_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = stringResource(R.string.action_export_txt)
                    )
                }
                IconButton(
                    onClick = { onShareTxt(previewNote) },
                    modifier = Modifier.testTag("editor_share_txt_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.action_share_txt)
                    )
                }
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.testTag("editor_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options)
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_share_text)) },
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            onClick = {
                                showMenu = false
                                onSharePlainText(previewNote)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_copy)) },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                            onClick = {
                                showMenu = false
                                onCopyText(previewNote)
                            }
                        )
                        if (!initialDraft.id.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_duplicate)) },
                                leadingIcon = { Icon(Icons.Outlined.FileCopy, null) },
                                onClick = {
                                    showMenu = false
                                    onDuplicate(previewNote)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_archive)) },
                                leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                                onClick = {
                                    showMenu = false
                                    onArchive(previewNote)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_move_trash), color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMenu = false
                                    onMoveToTrash(previewNote)
                                }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { onSave(currentDraft) },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("editor_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.editor_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Scrollable editor body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            TextField(
                value = title,
                onValueChange = { title = it.take(Note.MAX_TITLE_LENGTH) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.editor_title_hint),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                },
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                singleLine = false,
                maxLines = 3,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input")
            )

            // Quick toggle pills: Category + Style + Add Checklist
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                AssistChip(
                    onClick = { showStyleSheet = !showStyleSheet },
                    label = { Text("${category.persianLabel} • ${colorKey.persianLabel}") }
                )
                FilterChip(
                    selected = showChecklistSection,
                    onClick = { showChecklistSection = !showChecklistSection },
                    leadingIcon = { Icon(Icons.Outlined.Checklist, null, modifier = Modifier.size(18.dp)) },
                    label = { Text("چک‌لیست (${PersianUtils.toPersianDigits(checklist.size)})") },
                    modifier = Modifier.testTag("editor_toggle_checklist")
                )
            }

            if (showStyleSheet) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("رنگ برگه", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        NoteColorPicker(selectedColor = colorKey, onSelect = { colorKey = it })
                        Spacer(Modifier.height(12.dp))
                        Text("دسته‌بندی", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NoteCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat.persianLabel) }
                                )
                            }
                        }
                    }
                }
            }

            TextField(
                value = body,
                onValueChange = { body = it.take(Note.MAX_BODY_LENGTH) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.editor_body_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                minLines = if (showChecklistSection) 3 else 8,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_body_input")
            )

            // Checklist editor section
            if (showChecklistSection) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "کارها (${PersianUtils.toPersianDigits(completedCount)} از ${PersianUtils.toPersianDigits(checklist.size)})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (checklist.isNotEmpty()) {
                        Row {
                            val allDone = completedCount == checklist.size
                            TextButton(onClick = {
                                checklist = checklist.map { it.copy(done = !allDone) }
                            }) {
                                Text(
                                    text = stringResource(if (allDone) R.string.action_uncheck_all else R.string.action_check_all),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (completedCount > 0) {
                                TextButton(onClick = {
                                    checklist = checklist.filter { !it.done }
                                }) {
                                    Text(
                                        text = stringResource(R.string.action_clear_done),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                if (checklist.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { if (checklist.isEmpty()) 0f else completedCount.toFloat() / checklist.size },
                        strokeCap = StrokeCap.Round,
                        color = if (completedCount == checklist.size) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                }

                val displayList = remember(checklist, moveDoneToBottom) {
                    if (moveDoneToBottom) {
                        checklist.withIndex().sortedWith(
                            compareBy<IndexedValue<ChecklistItem>> { it.value.done }.thenBy { it.index }
                        )
                    } else {
                        checklist.withIndex().toList()
                    }
                }

                displayList.forEach { (realIdx, item) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        IconButton(onClick = {
                            checklist = checklist.mapIndexed { i, old ->
                                if (i == realIdx) old.copy(done = !old.done) else old
                            }
                        }) {
                            Icon(
                                imageVector = if (item.done) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                contentDescription = if (item.done) "انجام شده" else "انجام نشده",
                                tint = if (item.done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextField(
                            value = item.text,
                            onValueChange = { updatedText ->
                                checklist = checklist.mapIndexed { i, old ->
                                    if (i == realIdx) old.copy(text = updatedText.take(ChecklistItem.MAX_ITEM_TEXT_LENGTH)) else old
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        if (!moveDoneToBottom) {
                            IconButton(onClick = { moveItem(realIdx, -1) }, enabled = realIdx > 0) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "بالا", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { moveItem(realIdx, 1) }, enabled = realIdx < checklist.lastIndex) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "پایین", modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = {
                            checklist = checklist.filterIndexed { i, _ -> i != realIdx }
                        }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "حذف کار",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newTaskText,
                        onValueChange = { newTaskText = it.take(ChecklistItem.MAX_ITEM_TEXT_LENGTH) },
                        placeholder = { Text(stringResource(R.string.editor_add_task_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { addChecklistItem() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_new_task_input")
                    )
                    IconButton(
                        onClick = ::addChecklistItem,
                        modifier = Modifier.testTag("editor_add_task_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "افزودن کار",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Tags section
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tags.forEach { tag ->
                        InputChip(
                            selected = false,
                            onClick = { tags = tags - tag },
                            label = { Text("#$tag") },
                            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "حذف برچسب", modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            if (tags.size < Note.MAX_TAGS) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newTagText,
                        onValueChange = { newTagText = it.take(Note.MAX_TAG_LENGTH) },
                        placeholder = { Text(stringResource(R.string.editor_add_tag_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val clean = newTagText.trim().removePrefix("#")
                            if (clean.isNotEmpty() && clean !in tags && tags.size < Note.MAX_TAGS) {
                                tags = tags + clean
                                newTagText = ""
                            }
                        }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        val clean = newTagText.trim().removePrefix("#")
                        if (clean.isNotEmpty() && clean !in tags && tags.size < Note.MAX_TAGS) {
                            tags = tags + clean
                            newTagText = ""
                        }
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = "افزودن برچسب")
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }

        // Subtle status footer bar
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "${PersianUtils.toPersianDigits(previewNote.wordCount)} کلمه • ${PersianUtils.toPersianDigits(body.length)}/${PersianUtils.toPersianDigits(Note.MAX_BODY_LENGTH)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        isSaving -> stringResource(R.string.editor_saving)
                        isDirty -> "ذخیره‌نشده"
                        else -> stringResource(R.string.editor_saved)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDirty) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text(stringResource(R.string.editor_unsaved_title)) },
            text = { Text(stringResource(R.string.editor_unsaved_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showUnsavedDialog = false
                    onSave(currentDraft)
                }) {
                    Text(stringResource(R.string.action_save_exit))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showUnsavedDialog = false
                    onDismiss()
                }) {
                    Text(stringResource(R.string.action_discard), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}
