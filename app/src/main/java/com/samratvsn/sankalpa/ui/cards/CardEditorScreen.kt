package com.samratvsn.sankalpa.ui.cards

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardDocument
import com.samratvsn.sankalpa.domain.model.CardDocumentCodec
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.DocumentBlock
import com.samratvsn.sankalpa.domain.model.DocumentBlockType
import com.samratvsn.sankalpa.domain.model.DocumentMetadata
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.usecase.CreateStructuredCardUseCase
import com.samratvsn.sankalpa.ui.components.RichFormat
import com.samratvsn.sankalpa.ui.components.TagChip
import com.samratvsn.sankalpa.ui.components.applyInlineFormat
import com.samratvsn.sankalpa.ui.components.displayLabel

data class CardEditorPayload(
    val title: String?,
    val body: String,
    val kind: CardKind,
    val bucket: IntentionBucket,
    val peopleMet: List<String>,
    val tags: List<String>,
)

private val EDITOR_CARD_KINDS = listOf(CardKind.YEARLY, CardKind.EVENT, CardKind.LEARNING)

private val ICON_CHOICES = listOf("🎯", "🌱", "📚", "✨", "🧭", "🔭", "🌿", "🔥")

private val COVER_CHOICES = listOf("espresso", "moss", "clay", "sand", "dusk")

private val StringListSaver = listSaver<List<String>, String>(
    save = { it },
    restore = { it },
)

private data class EditorBlock(
    val id: Long,
    val type: DocumentBlockType,
    val value: TextFieldValue = TextFieldValue(""),
    val checked: Boolean = false,
    val rows: List<List<String>> = emptyList(),
)

private fun defaultTableRows(): List<List<String>> =
    listOf(listOf("Header 1", "Header 2"), listOf("", ""))

private fun DocumentBlock.toEditorBlock(id: Long): EditorBlock = EditorBlock(
    id = id,
    type = type,
    value = TextFieldValue(text),
    checked = checked,
    rows = if (type == DocumentBlockType.TABLE) rows.ifEmpty { defaultTableRows() } else emptyList(),
)

private fun editorBlocksHaveContent(editorBlocks: List<EditorBlock>): Boolean = editorBlocks.any { block ->
    when (block.type) {
        DocumentBlockType.DIVIDER -> true
        DocumentBlockType.TABLE -> block.rows.any { row -> row.any { it.isNotBlank() } }
        else -> block.value.text.isNotBlank()
    }
}

private fun applyBlockTextChange(
    blocks: List<EditorBlock>,
    index: Int,
    newValue: TextFieldValue,
    newId: () -> Long,
): Pair<List<EditorBlock>, Long?> {
    val current = blocks.getOrNull(index) ?: return blocks to null
    val newText = newValue.text
    if (!newText.contains('\n')) {
        val updated = blocks.toMutableList()
        updated[index] = current.copy(value = newValue)
        return updated to null
    }

    val lines = newText.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val continuationType = when (current.type) {
        DocumentBlockType.H1, DocumentBlockType.H2 -> DocumentBlockType.PARAGRAPH
        DocumentBlockType.CHECKLIST, DocumentBlockType.BULLET,
        DocumentBlockType.NUMBERED, DocumentBlockType.QUOTE -> current.type
        else -> DocumentBlockType.PARAGRAPH
    }

    val updated = blocks.toMutableList()
    val firstLine = lines.first()
    val firstNewline = newText.indexOf('\n')
    val cursor = newValue.selection.min.coerceIn(0, newText.length)
    val firstLineCursor = if (cursor <= firstNewline) cursor.coerceIn(0, firstLine.length) else firstLine.length
    updated[index] = current.copy(
        value = TextFieldValue(firstLine, TextRange(firstLineCursor)),
        checked = if (current.type == DocumentBlockType.CHECKLIST) current.checked else false,
    )

    var insertAt = index + 1
    var focusId: Long? = null
    val continuationCursor = if (cursor > firstNewline) {
        (cursor - firstNewline - 1).coerceIn(0, lines.getOrElse(1) { "" }.length)
    } else {
        0
    }
    lines.drop(1).forEachIndexed { lineIndex, line ->
        val id = newId()
        val selectionOffset = if (lineIndex == 0) continuationCursor else 0
        val newBlock = EditorBlock(
            id = id,
            type = continuationType,
            value = TextFieldValue(line, TextRange(selectionOffset.coerceIn(0, line.length))),
            checked = false,
        )
        updated.add(insertAt++, newBlock)
        if (focusId == null) focusId = id
    }
    return updated to focusId
}

private fun numberedIndexFor(blocks: List<EditorBlock>, index: Int): Int {
    var count = 1
    var cursor = index - 1
    while (cursor >= 0 && blocks[cursor].type == DocumentBlockType.NUMBERED) {
        count++
        cursor--
    }
    return count
}

private fun countWords(title: String, blocks: List<EditorBlock>): Int {
    val builder = StringBuilder(title)
    blocks.forEach { block ->
        builder.append(' ').append(block.value.text)
        block.rows.forEach { row ->
            row.forEach { cell -> builder.append(' ').append(cell) }
        }
    }
    val text = builder.toString().trim()
    if (text.isEmpty()) return 0
    return text.split(Regex("\\s+")).count { it.isNotEmpty() }
}

private fun parsePeople(text: String): List<String> =
    text.split(',').map { it.trim() }.filter { it.isNotEmpty() }

private fun coverColor(key: String?): Color = when (key) {
    "espresso" -> Color(0xFF3B2F25)
    "moss" -> Color(0xFF4C5B3A)
    "clay" -> Color(0xFF6B4131)
    "sand" -> Color(0xFF8A7457)
    "dusk" -> Color(0xFF3F4658)
    else -> Color(0xFF5A4326)
}

@Composable
private fun updatedLabel(updatedAt: Long?, now: Long): String {
    if (updatedAt == null) return stringResource(R.string.editor_not_saved)
    val diff = (now - updatedAt).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> stringResource(R.string.editor_updated_just_now)
        diff < 3_600_000L -> stringResource(R.string.editor_updated_minutes, diff / 60_000L)
        diff < 86_400_000L -> stringResource(R.string.editor_updated_hours, diff / 3_600_000L)
        else -> stringResource(R.string.editor_updated_days, diff / 86_400_000L)
    }
}

@Composable
fun CardEditorScreen(
    initialCard: Card?,
    initialKind: CardKind,
    onClose: () -> Unit,
    onSave: (CardEditorPayload) -> Unit,
    onDuplicate: (CardEditorPayload) -> Unit,
    onDelete: (Card?) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val editorKey = initialCard?.id ?: "new-card"
    // The encoded document snapshot survives rotation/process death; blocks rebuild from it on restore.
    var documentSnapshot by rememberSaveable(editorKey) {
        mutableStateOf(initialCard?.body ?: "")
    }
    val initialDocument = remember(editorKey) {
        CardDocumentCodec.decodeOrLegacy(documentSnapshot)
    }
    val initialBlocks = remember(editorKey) {
        val source = initialDocument.blocks.ifEmpty { listOf(DocumentBlock(type = DocumentBlockType.PARAGRAPH)) }
        source.mapIndexed { index, block -> block.toEditorBlock(index.toLong()) }
    }
    val blocks = remember(editorKey) {
        mutableStateListOf<EditorBlock>().also { it.addAll(initialBlocks) }
    }
    var nextBlockId by rememberSaveable(editorKey) { mutableStateOf(initialBlocks.size.toLong()) }

    var title by rememberSaveable(editorKey) { mutableStateOf(initialCard?.title ?: "") }
    var kind by rememberSaveable(editorKey) {
        mutableStateOf(
            if (initialCard != null && initialCard.kind in EDITOR_CARD_KINDS) initialCard.kind else initialKind,
        )
    }
    var bucket by rememberSaveable(editorKey) { mutableStateOf(initialCard?.bucket ?: IntentionBucket.DO) }
    var tags by rememberSaveable(editorKey, stateSaver = StringListSaver) {
        mutableStateOf(initialCard?.tags ?: emptyList())
    }
    var peopleText by rememberSaveable(editorKey) {
        mutableStateOf(initialCard?.peopleMet?.joinToString(", ") ?: "")
    }
    var icon by rememberSaveable(editorKey) { mutableStateOf(initialDocument.metadata.icon) }
    var cover by rememberSaveable(editorKey) { mutableStateOf(initialDocument.metadata.cover) }
    var pinned by rememberSaveable(editorKey) { mutableStateOf(initialDocument.metadata.pinned) }
    var showIcon by rememberSaveable(editorKey) { mutableStateOf(initialDocument.metadata.showIcon) }
    var showCover by rememberSaveable(editorKey) { mutableStateOf(initialDocument.metadata.showCover) }
    var isDirty by rememberSaveable(editorKey) { mutableStateOf(false) }
    var limitReached by rememberSaveable(editorKey) { mutableStateOf(false) }
    var showEmptyError by rememberSaveable(editorKey) { mutableStateOf(false) }
    var activeBlockId by rememberSaveable(editorKey) { mutableStateOf(initialBlocks.first().id) }
    var pendingFocusId by rememberSaveable(editorKey) { mutableStateOf<Long?>(null) }

    var kindMenuExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var headingMenuExpanded by remember { mutableStateOf(false) }
    var insertMenuExpanded by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var tagInput by remember { mutableStateOf("") }
    var showIconDialog by remember { mutableStateOf(false) }
    var showCoverDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkInput by remember { mutableStateOf("") }

    val referenceNow = remember(editorKey) { System.currentTimeMillis() }
    val activeIndex = blocks.indexOfFirst { it.id == activeBlockId }.let { if (it >= 0) it else 0 }
    val wordCount = countWords(title, blocks)

    fun currentMetadata(): DocumentMetadata = DocumentMetadata(
        icon = icon?.takeIf { it.isNotBlank() },
        cover = cover,
        pinned = pinned,
        showIcon = showIcon,
        showCover = showCover,
    )

    fun documentFrom(editorBlocks: List<EditorBlock>, metadata: DocumentMetadata): CardDocument {
        val docBlocks = editorBlocks.mapNotNull { block ->
            when (block.type) {
                DocumentBlockType.DIVIDER -> DocumentBlock(type = DocumentBlockType.DIVIDER)
                DocumentBlockType.TABLE -> {
                    val rows = block.rows.map { row -> row.map { it.trim() } }
                    if (rows.any { row -> row.any { it.isNotEmpty() } }) {
                        DocumentBlock(type = DocumentBlockType.TABLE, rows = rows)
                    } else {
                        null
                    }
                }
                else -> {
                    val text = block.value.text
                    if (text.isBlank()) {
                        null
                    } else {
                        DocumentBlock(
                            type = block.type,
                            text = text,
                            checked = block.type == DocumentBlockType.CHECKLIST && block.checked,
                        )
                    }
                }
            }
        }
        return CardDocument(version = 1, metadata = metadata, blocks = docBlocks)
    }

    fun newBlockId(): Long {
        val id = nextBlockId
        nextBlockId = id + 1
        return id
    }

    fun commitBlocks(candidate: List<EditorBlock>) {
        val encoded = CardDocumentCodec.encode(documentFrom(candidate, currentMetadata()))
        if (encoded.length > CreateStructuredCardUseCase.MAX_BODY_LENGTH) {
            limitReached = true
            return
        }
        blocks.clear()
        blocks.addAll(candidate)
        documentSnapshot = encoded
        limitReached = false
        showEmptyError = false
        isDirty = true
    }

    fun applyInline(format: RichFormat) {
        val current = blocks.getOrNull(activeIndex) ?: return
        if (current.type == DocumentBlockType.DIVIDER || current.type == DocumentBlockType.TABLE) return
        val updatedValue = applyInlineFormat(current.value, format)
        val candidate = blocks.toMutableList()
        candidate[activeIndex] = current.copy(value = updatedValue)
        commitBlocks(candidate)
    }

    fun insertBlock(type: DocumentBlockType) {
        val current = blocks.getOrNull(activeIndex)
        val newBlock = EditorBlock(
            id = newBlockId(),
            type = type,
            value = TextFieldValue(""),
            checked = false,
            rows = if (type == DocumentBlockType.TABLE) defaultTableRows() else emptyList(),
        )
        val candidate = blocks.toMutableList()
        val insertedIndex: Int
        if (current != null && current.type == DocumentBlockType.PARAGRAPH && current.value.text.isBlank()) {
            candidate[activeIndex] = newBlock
            insertedIndex = activeIndex
        } else {
            insertedIndex = (activeIndex + 1).coerceIn(0, candidate.size)
            candidate.add(insertedIndex, newBlock)
        }
        var focusId: Long? = newBlock.id
        if (type == DocumentBlockType.DIVIDER || type == DocumentBlockType.TABLE) {
            if (insertedIndex == candidate.lastIndex) {
                val trailing = EditorBlock(id = newBlockId(), type = DocumentBlockType.PARAGRAPH)
                candidate.add(trailing)
                focusId = trailing.id
            } else {
                focusId = candidate.getOrNull(insertedIndex + 1)?.id ?: newBlock.id
            }
        }
        commitBlocks(candidate)
        pendingFocusId = focusId
        if (focusId != null) activeBlockId = focusId
    }

    fun convertOrInsertBlock(type: DocumentBlockType, insertIfSameNonEmpty: Boolean) {
        val current = blocks.getOrNull(activeIndex) ?: return
        if (current.type == DocumentBlockType.DIVIDER || current.type == DocumentBlockType.TABLE) {
            insertBlock(type)
            return
        }
        if (insertIfSameNonEmpty && current.type == type && current.value.text.isNotBlank()) {
            insertBlock(type)
            return
        }
        val converted = current.copy(
            type = type,
            checked = if (type == DocumentBlockType.CHECKLIST) current.checked else false,
            rows = if (type == DocumentBlockType.TABLE) defaultTableRows() else emptyList(),
            value = if (type == DocumentBlockType.DIVIDER) TextFieldValue("") else current.value,
        )
        commitBlocks(blocks.toMutableList().apply { this[activeIndex] = converted })
        activeBlockId = converted.id
        pendingFocusId = converted.id
    }

    fun removeBlock(index: Int) {
        if (index !in blocks.indices) return
        val candidate = blocks.toMutableList()
        candidate.removeAt(index)
        if (candidate.isEmpty()) {
            candidate.add(EditorBlock(id = newBlockId(), type = DocumentBlockType.PARAGRAPH))
        }
        commitBlocks(candidate)
        val next = candidate.getOrNull(index.coerceAtMost(candidate.lastIndex))
        if (next != null) {
            activeBlockId = next.id
            pendingFocusId = next.id
        }
    }

    fun updateBlockText(index: Int, newValue: TextFieldValue) {
        val (candidate, focusId) = applyBlockTextChange(blocks.toList(), index, newValue, ::newBlockId)
        commitBlocks(candidate)
        if (focusId != null && blocks.any { it.id == focusId }) {
            pendingFocusId = focusId
            activeBlockId = focusId
        }
    }

    fun updateTableRows(blockId: Long, rows: List<List<String>>) {
        val index = blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return
        val candidate = blocks.toMutableList()
        candidate[index] = candidate[index].copy(rows = rows)
        commitBlocks(candidate)
    }

    fun insertLink(url: String) {
        val current = blocks.getOrNull(activeIndex) ?: return
        if (current.type == DocumentBlockType.DIVIDER || current.type == DocumentBlockType.TABLE) return
        val value = current.value
        val start = value.selection.min.coerceIn(0, value.text.length)
        val end = value.selection.max.coerceIn(0, value.text.length)
        val selected = value.text.substring(start, end).ifBlank { "link" }
        val insertion = "[$selected]($url)"
        val newText = value.text.replaceRange(start, end, insertion)
        val updatedValue = TextFieldValue(newText, TextRange(start + insertion.length))
        val candidate = blocks.toMutableList()
        candidate[activeIndex] = current.copy(value = updatedValue)
        commitBlocks(candidate)
        pendingFocusId = current.id
        activeBlockId = current.id
    }

    fun buildPayload(): CardEditorPayload? {
        val body = CardDocumentCodec.encode(documentFrom(blocks.toList(), currentMetadata()))
        if (body.length > CreateStructuredCardUseCase.MAX_BODY_LENGTH) {
            limitReached = true
            return null
        }
        return CardEditorPayload(
            title = title.trim().ifEmpty { null },
            body = body,
            kind = kind,
            bucket = bucket,
            peopleMet = if (kind == CardKind.EVENT) parsePeople(peopleText) else emptyList(),
            tags = tags.map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct(),
        )
    }

    fun editorIsEmpty(): Boolean = title.isBlank() && !editorBlocksHaveContent(blocks)

    fun saveAndClose() {
        if (editorIsEmpty()) {
            // Never silently discard an existing card when its content was cleared.
            if (initialCard != null) {
                showEmptyError = true
            } else {
                onClose()
            }
            return
        }
        showEmptyError = false
        val payload = buildPayload() ?: return
        onSave(payload)
    }

    fun handleBack() {
        // Back always exits an empty draft; non-empty drafts keep the existing save-on-back behavior.
        if (editorIsEmpty()) {
            onClose()
        } else {
            saveAndClose()
        }
    }

    fun duplicateCurrent() {
        if (editorIsEmpty()) return
        val payload = buildPayload() ?: return
        onDuplicate(payload)
    }

    BackHandler { handleBack() }

    val saveState = when {
        limitReached -> stringResource(R.string.editor_limit_reached)
        initialCard == null && !isDirty -> stringResource(R.string.editor_draft)
        isDirty -> stringResource(R.string.editor_unsaved)
        else -> stringResource(R.string.editor_saved)
    }
    val updatedState = when {
        initialCard == null -> stringResource(R.string.editor_not_saved)
        isDirty -> stringResource(R.string.editor_updated_just_now)
        else -> updatedLabel(initialCard.updatedAt, referenceNow)
    }
    val wordLabel = stringResource(
        if (wordCount == 1) R.string.editor_word_singular else R.string.editor_word_plural,
    )
    val backDescription = stringResource(R.string.editor_back)
    val showEmptyWarning = showEmptyError && editorIsEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding(),
    ) {
        // Top document bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { handleBack() },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier
                    .widthIn(min = 36.dp)
                    .semantics { contentDescription = backDescription },
            ) {
                Text(
                    text = "←",
                    style = MaterialTheme.typography.titleLarge,
                    color = colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = stringResource(R.string.tab_cards),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title.ifBlank { stringResource(R.string.editor_new_card) },
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                Surface(
                    onClick = { kindMenuExpanded = true },
                    shape = RoundedCornerShape(999.dp),
                    color = colorScheme.secondaryContainer,
                    contentColor = colorScheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = kind.displayLabel(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(text = "▾", style = MaterialTheme.typography.labelSmall)
                    }
                }
                DropdownMenu(
                    expanded = kindMenuExpanded,
                    onDismissRequest = { kindMenuExpanded = false },
                ) {
                    EDITOR_CARD_KINDS.forEach { option ->
                        val optionLabel = option.displayLabel()
                        DropdownMenuItem(
                            text = { Text(if (option == kind) "✓ $optionLabel" else optionLabel) },
                            onClick = {
                                kind = option
                                isDirty = true
                                kindMenuExpanded = false
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                onClick = { saveAndClose() },
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
            ) {
                Text(
                    text = stringResource(R.string.editor_done),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
            Box {
                TextButton(
                    onClick = { overflowMenuExpanded = true },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    modifier = Modifier.widthIn(min = 34.dp),
                ) {
                    Text(
                        text = "•••",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = overflowMenuExpanded,
                    onDismissRequest = { overflowMenuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (pinned) R.string.editor_unpin else R.string.editor_pin,
                                ),
                            )
                        },
                        onClick = {
                            pinned = !pinned
                            isDirty = true
                            overflowMenuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.editor_duplicate)) },
                        enabled = !editorIsEmpty(),
                        onClick = {
                            overflowMenuExpanded = false
                            duplicateCurrent()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (showIcon) R.string.editor_hide_icon else R.string.editor_show_icon,
                                ),
                            )
                        },
                        enabled = icon != null,
                        onClick = {
                            showIcon = !showIcon
                            isDirty = true
                            overflowMenuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (showCover) R.string.editor_hide_cover else R.string.editor_show_cover,
                                ),
                            )
                        },
                        enabled = cover != null,
                        onClick = {
                            showCover = !showCover
                            isDirty = true
                            overflowMenuExpanded = false
                        },
                    )
                    if (initialCard != null) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_card), color = colorScheme.error) },
                            onClick = {
                                overflowMenuExpanded = false
                                onDelete(initialCard)
                            },
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            // Document header and metadata
            val coverActive = showCover && cover != null
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .then(
                        if (coverActive) {
                            Modifier
                                .background(coverColor(cover).copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        } else {
                            Modifier.padding(horizontal = 8.dp)
                        },
                    ),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorChip(
                        text = stringResource(
                            if (icon == null) R.string.editor_add_icon else R.string.editor_change_icon,
                        ),
                        onClick = { showIconDialog = true },
                    )
                    EditorChip(
                        text = stringResource(
                            if (cover == null) R.string.editor_add_cover else R.string.editor_change_cover,
                        ),
                        onClick = { showCoverDialog = true },
                    )
                }
                if (icon != null && showIcon) {
                    Spacer(Modifier.height(6.dp))
                    Text(text = icon ?: "", fontSize = 32.sp)
                }
                Spacer(Modifier.height(4.dp))
                BasicTextField(
                    value = title,
                    onValueChange = {
                        title = it.replace('\n', ' ').take(CreateStructuredCardUseCase.MAX_TITLE_LENGTH)
                        showEmptyError = false
                        isDirty = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        color = colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                    ),
                    cursorBrush = SolidColor(colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (title.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.editor_untitled),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 30.sp,
                                        lineHeight = 36.sp,
                                        color = colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "$saveState • $wordCount $wordLabel • $updatedState",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
                if (showEmptyWarning) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.editor_empty_existing),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.error,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TagChip(
                        text = kind.displayLabel(),
                        containerColor = colorScheme.secondaryContainer,
                        contentColor = colorScheme.onSecondaryContainer,
                    )
                    tags.forEach { tag ->
                        Surface(
                            onClick = {
                                tags = tags.toMutableList().also { it.remove(tag) }
                                isDirty = true
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = colorScheme.primaryContainer.copy(alpha = 0.65f),
                            contentColor = colorScheme.onPrimaryContainer,
                        ) {
                            Text(
                                text = "$tag ×",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            tagInput = ""
                            showTagDialog = true
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        contentColor = colorScheme.onSurfaceVariant,
                        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_add_tag),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                if (kind == CardKind.EVENT) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = peopleText,
                        onValueChange = {
                            peopleText = it
                            isDirty = true
                        },
                        label = { Text(stringResource(R.string.field_people)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.2f))

            // Block canvas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val showPlaceholder = blocks.size == 1 &&
                    blocks.first().type == DocumentBlockType.PARAGRAPH &&
                    blocks.first().value.text.isEmpty()
                blocks.forEachIndexed { index, block ->
                    key(block.id) {
                        DocumentBlockItem(
                            block = block,
                            listNumber = if (block.type == DocumentBlockType.NUMBERED) {
                                numberedIndexFor(blocks.toList(), index)
                            } else {
                                0
                            },
                            showPlaceholder = showPlaceholder && index == 0,
                            pendingFocusId = pendingFocusId,
                            onFocusRequestHandled = { id ->
                                if (pendingFocusId == id) pendingFocusId = null
                            },
                            onFocusGained = {
                                activeBlockId = block.id
                                pendingFocusId = null
                            },
                            onValueChange = { newValue -> updateBlockText(index, newValue) },
                            onCheckedChange = { checked ->
                                if (block.type == DocumentBlockType.CHECKLIST) {
                                    val candidate = blocks.toMutableList()
                                    candidate[index] = block.copy(checked = checked)
                                    commitBlocks(candidate)
                                }
                            },
                            onTableRowsChange = { rows -> updateTableRows(block.id, rows) },
                        )
                    }
                }
                Spacer(Modifier.height(120.dp))
            }
        }

        // Word count strip + keyboard-docked formatting ribbon
        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.18f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            Text(
                text = "$wordCount $wordLabel",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RibbonButton(
                    label = "B",
                    description = stringResource(R.string.editor_format_bold),
                    labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                ) { applyInline(RichFormat.BOLD) }
                RibbonButton(
                    label = "I",
                    description = stringResource(R.string.editor_format_italic),
                    labelStyle = MaterialTheme.typography.labelLarge.copy(fontStyle = FontStyle.Italic),
                ) { applyInline(RichFormat.ITALIC) }
                RibbonButton(
                    label = "U",
                    description = stringResource(R.string.editor_format_underline),
                    labelStyle = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
                ) { applyInline(RichFormat.UNDERLINE) }
                RibbonButton(
                    label = "S",
                    description = stringResource(R.string.editor_format_strike),
                    labelStyle = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.LineThrough),
                ) { applyInline(RichFormat.STRIKE) }
                Box {
                    RibbonButton(
                        label = "Aa",
                        description = stringResource(R.string.editor_text_style),
                    ) { headingMenuExpanded = true }
                    DropdownMenu(
                        expanded = headingMenuExpanded,
                        onDismissRequest = { headingMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_heading_1)) },
                            onClick = {
                                convertOrInsertBlock(DocumentBlockType.H1, insertIfSameNonEmpty = false)
                                headingMenuExpanded = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_heading_2)) },
                            onClick = {
                                convertOrInsertBlock(DocumentBlockType.H2, insertIfSameNonEmpty = false)
                                headingMenuExpanded = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_body_style)) },
                            onClick = {
                                convertOrInsertBlock(DocumentBlockType.PARAGRAPH, insertIfSameNonEmpty = false)
                                headingMenuExpanded = false
                            },
                        )
                    }
                }
                RibbonButton(
                    label = "☑",
                    description = stringResource(R.string.editor_checklist),
                ) { convertOrInsertBlock(DocumentBlockType.CHECKLIST, insertIfSameNonEmpty = true) }
                RibbonButton(
                    label = "•",
                    description = stringResource(R.string.editor_bulleted_list),
                ) { convertOrInsertBlock(DocumentBlockType.BULLET, insertIfSameNonEmpty = true) }
                RibbonButton(
                    label = "1.",
                    description = stringResource(R.string.editor_numbered_list),
                ) { convertOrInsertBlock(DocumentBlockType.NUMBERED, insertIfSameNonEmpty = true) }
                RibbonButton(
                    label = "❝",
                    description = stringResource(R.string.editor_quote),
                ) { convertOrInsertBlock(DocumentBlockType.QUOTE, insertIfSameNonEmpty = true) }
                RibbonButton(
                    label = "—",
                    description = stringResource(R.string.editor_divider),
                ) { insertBlock(DocumentBlockType.DIVIDER) }
                RibbonButton(
                    label = "🔗",
                    description = stringResource(R.string.editor_link),
                    labelStyle = MaterialTheme.typography.bodyMedium,
                ) {
                    linkInput = ""
                    showLinkDialog = true
                }
                RibbonButton(
                    label = "🖼",
                    description = stringResource(R.string.editor_cover_image),
                    labelStyle = MaterialTheme.typography.bodyMedium,
                ) { showCoverDialog = true }
                RibbonButton(
                    label = "▦",
                    description = stringResource(R.string.editor_table),
                    labelStyle = MaterialTheme.typography.bodyMedium,
                ) { insertBlock(DocumentBlockType.TABLE) }
                Box {
                    RibbonButton(
                        label = "＋",
                        description = stringResource(R.string.editor_insert_block),
                        labelStyle = MaterialTheme.typography.titleMedium,
                    ) { insertMenuExpanded = true }
                    DropdownMenu(
                        expanded = insertMenuExpanded,
                        onDismissRequest = { insertMenuExpanded = false },
                    ) {
                        listOf(
                            DocumentBlockType.PARAGRAPH to R.string.editor_paragraph,
                            DocumentBlockType.H1 to R.string.editor_heading_1,
                            DocumentBlockType.H2 to R.string.editor_heading_2,
                            DocumentBlockType.CHECKLIST to R.string.editor_checklist,
                            DocumentBlockType.BULLET to R.string.editor_bullet,
                            DocumentBlockType.NUMBERED to R.string.editor_numbered_list,
                            DocumentBlockType.QUOTE to R.string.editor_quote,
                            DocumentBlockType.DIVIDER to R.string.editor_divider,
                            DocumentBlockType.TABLE to R.string.editor_table,
                        ).forEach { (type, labelRes) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(labelRes)) },
                                onClick = {
                                    insertBlock(type)
                                    insertMenuExpanded = false
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_remove_current_block)) },
                            onClick = {
                                removeBlock(activeIndex)
                                insertMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }
    }

    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text(stringResource(R.string.editor_tag_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it.take(120) },
                    placeholder = { Text(stringResource(R.string.editor_tag_dialog_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val additions = tagInput.split(',')
                            .map { it.trim().removePrefix("#") }
                            .filter { it.isNotEmpty() }
                        if (additions.isNotEmpty()) {
                            tags = (tags + additions).distinct()
                            isDirty = true
                        }
                        tagInput = ""
                        showTagDialog = false
                    },
                ) { Text(stringResource(R.string.editor_add)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    tagInput = ""
                    showTagDialog = false
                }) { Text(stringResource(R.string.close)) }
            },
        )
    }

    if (showIconDialog) {
        AlertDialog(
            onDismissRequest = { showIconDialog = false },
            title = { Text(stringResource(R.string.editor_icon_dialog_title)) },
            text = {
                Column {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ICON_CHOICES.forEach { choice ->
                            Surface(
                                onClick = {
                                    icon = choice
                                    showIcon = true
                                    isDirty = true
                                    showIconDialog = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            ) {
                                Text(
                                    text = choice,
                                    fontSize = 26.sp,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                    }
                    if (icon != null) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = {
                            icon = null
                            showIcon = true
                            isDirty = true
                            showIconDialog = false
                        }) { Text(stringResource(R.string.editor_remove_icon)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showIconDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    if (showCoverDialog) {
        AlertDialog(
            onDismissRequest = { showCoverDialog = false },
            title = { Text(stringResource(R.string.editor_cover_dialog_title)) },
            text = {
                Column {
                    COVER_CHOICES.forEach { choice ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    cover = choice
                                    showCover = true
                                    isDirty = true
                                    showCoverDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .background(coverColor(choice), RoundedCornerShape(4.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = choice.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.onSurface,
                            )
                        }
                    }
                    if (cover != null) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = {
                            cover = null
                            showCover = true
                            isDirty = true
                            showCoverDialog = false
                        }) { Text(stringResource(R.string.editor_remove_cover)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCoverDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text(stringResource(R.string.editor_link_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = { linkInput = it },
                    placeholder = { Text(stringResource(R.string.editor_link_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val url = linkInput.trim()
                        if (url.isNotEmpty()) insertLink(url)
                        linkInput = ""
                        showLinkDialog = false
                    },
                ) { Text(stringResource(R.string.editor_add)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    linkInput = ""
                    showLinkDialog = false
                }) { Text(stringResource(R.string.close)) }
            },
        )
    }
}

@Composable
private fun EditorChip(
    text: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun RibbonButton(
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.labelLarge,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .widthIn(min = 36.dp)
            .height(42.dp)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = labelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

@Composable
private fun DocumentBlockItem(
    block: EditorBlock,
    listNumber: Int,
    showPlaceholder: Boolean,
    pendingFocusId: Long?,
    onFocusRequestHandled: (Long) -> Unit,
    onFocusGained: () -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onCheckedChange: (Boolean) -> Unit,
    onTableRowsChange: (List<List<String>>) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val placeholder = stringResource(R.string.editor_body_placeholder)
    val focusRequester = remember(block.id) { FocusRequester() }

    LaunchedEffect(pendingFocusId, block.id) {
        if (pendingFocusId == block.id &&
            block.type != DocumentBlockType.DIVIDER &&
            block.type != DocumentBlockType.TABLE
        ) {
            runCatching { focusRequester.requestFocus() }
            onFocusRequestHandled(block.id)
        }
    }

    val focusModifier = Modifier
        .focusRequester(focusRequester)
        .onFocusChanged { if (it.isFocused) onFocusGained() }

    when (block.type) {
        DocumentBlockType.DIVIDER -> {
            HorizontalDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                color = colorScheme.outline.copy(alpha = 0.55f),
            )
        }
        DocumentBlockType.TABLE -> {
            TableBlockEditor(block = block, onRowsChange = onTableRowsChange)
        }
        DocumentBlockType.CHECKLIST -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = block.checked,
                    onCheckedChange = onCheckedChange,
                )
                Spacer(Modifier.width(4.dp))
                BlockTextField(
                    value = block.value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).then(focusModifier),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = if (block.checked) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                        textDecoration = if (block.checked) TextDecoration.LineThrough else null,
                        lineHeight = 24.sp,
                    ),
                    placeholder = if (showPlaceholder) placeholder else null,
                )
            }
        }
        DocumentBlockType.BULLET -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colorScheme.primary,
                    modifier = Modifier.width(22.dp).padding(top = 1.dp),
                )
                BlockTextField(
                    value = block.value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).then(focusModifier),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = colorScheme.onSurface,
                        lineHeight = 24.sp,
                    ),
                    placeholder = if (showPlaceholder) placeholder else null,
                )
            }
        }
        DocumentBlockType.NUMBERED -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "$listNumber.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(28.dp).padding(top = 1.dp),
                )
                BlockTextField(
                    value = block.value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).then(focusModifier),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = colorScheme.onSurface,
                        lineHeight = 24.sp,
                    ),
                    placeholder = if (showPlaceholder) placeholder else null,
                )
            }
        }
        DocumentBlockType.QUOTE -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            color = colorScheme.primary.copy(alpha = 0.65f),
                            topLeft = Offset.Zero,
                            size = Size(3.dp.toPx(), size.height),
                        )
                    }
                    .padding(start = 14.dp, top = 4.dp, bottom = 4.dp),
            ) {
                BlockTextField(
                    value = block.value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth().then(focusModifier),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontStyle = FontStyle.Italic,
                        color = colorScheme.onSurfaceVariant,
                        lineHeight = 24.sp,
                    ),
                    placeholder = if (showPlaceholder) placeholder else null,
                )
            }
        }
        DocumentBlockType.H1 -> {
            BlockTextField(
                value = block.value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().then(focusModifier),
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    color = colorScheme.onBackground,
                ),
                placeholder = if (showPlaceholder) placeholder else null,
            )
        }
        DocumentBlockType.H2 -> {
            BlockTextField(
                value = block.value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().then(focusModifier),
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                    color = colorScheme.onBackground,
                ),
                placeholder = if (showPlaceholder) placeholder else null,
            )
        }
        else -> {
            BlockTextField(
                value = block.value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().then(focusModifier),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = colorScheme.onSurface,
                    lineHeight = 24.sp,
                ),
                placeholder = if (showPlaceholder) placeholder else null,
            )
        }
    }
}

@Composable
private fun BlockTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = textStyle,
        cursorBrush = SolidColor(colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(
            onNext = {
                val cursor = value.selection.max.coerceIn(0, value.text.length)
                val newText = value.text.substring(0, cursor) + "\n" + value.text.substring(cursor)
                onValueChange(TextFieldValue(newText, TextRange(cursor + 1)))
            },
        ),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.text.isEmpty() && placeholder != null) {
                    Text(
                        text = placeholder,
                        style = textStyle.copy(
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        ),
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
private fun TableBlockEditor(
    block: EditorBlock,
    onRowsChange: (List<List<String>>) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rows = block.rows.ifEmpty { defaultTableRows() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .border(1.dp, colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(6.dp),
    ) {
        rows.forEachIndexed { rowIndex, row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEachIndexed { colIndex, cell ->
                    BasicTextField(
                        value = cell,
                        onValueChange = { newCell ->
                            val updated = rows.mapIndexed { r, rowValues ->
                                if (r == rowIndex) {
                                    rowValues.mapIndexed { c, oldValue ->
                                        if (c == colIndex) newCell else oldValue
                                    }
                                } else {
                                    rowValues
                                }
                            }
                            onRowsChange(updated)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(3.dp)
                            .border(1.dp, colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                        cursorBrush = SolidColor(colorScheme.primary),
                        singleLine = true,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = {
                    val columnCount = rows.firstOrNull()?.size ?: 2
                    onRowsChange(rows + listOf(List(columnCount) { "" }))
                },
            ) { Text("+ Row") }
            TextButton(
                onClick = { onRowsChange(rows.map { it + "" }) },
            ) { Text("+ Column") }
        }
    }
}
