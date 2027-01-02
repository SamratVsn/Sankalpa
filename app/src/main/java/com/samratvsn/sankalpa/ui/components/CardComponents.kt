package com.samratvsn.sankalpa.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardDocumentCodec
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.domain.usecase.CaptureCardUseCase
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun IntentionBucket.label(): String = when (this) {
    IntentionBucket.DO -> "Do"
    IntentionBucket.FOLLOW_UP -> "Follow up"
    IntentionBucket.EXPLORE -> "Explore"
    IntentionBucket.REMEMBER -> "Remember"
}

fun CardKind.label(): String = when (this) {
    CardKind.INTENTION -> "Intention"
    CardKind.YEARLY -> "Yearly"
    CardKind.EVENT -> "Event"
    CardKind.TASK -> "Todo"
    CardKind.LEARNING -> "Learning"
}

@Composable
fun IntentionBucket.displayLabel(): String = stringResource(
    when (this) {
        IntentionBucket.DO -> R.string.bucket_do
        IntentionBucket.FOLLOW_UP -> R.string.bucket_follow_up
        IntentionBucket.EXPLORE -> R.string.bucket_explore
        IntentionBucket.REMEMBER -> R.string.bucket_remember
    },
)

@Composable
fun CardKind.displayLabel(): String = stringResource(
    when (this) {
        CardKind.INTENTION -> R.string.kind_intention
        CardKind.YEARLY -> R.string.kind_yearly
        CardKind.EVENT -> R.string.kind_event
        CardKind.TASK -> R.string.kind_todo
        CardKind.LEARNING -> R.string.kind_learning
    },
)

@Composable
fun CardKind.progressLabel(): String = when (this) {
    CardKind.INTENTION -> stringResource(R.string.progress_kind_intention)
    CardKind.TASK -> stringResource(R.string.progress_kind_todo)
    CardKind.LEARNING -> stringResource(R.string.progress_kind_learning)
    else -> displayLabel()
}

fun TodoPriority.label(): String = when (this) {
    TodoPriority.LOW -> "Low"
    TodoPriority.MEDIUM -> "Medium"
    TodoPriority.HIGH -> "High"
}

@Composable
fun TodoPriority.displayLabel(): String = stringResource(
    when (this) {
        TodoPriority.LOW -> R.string.priority_low
        TodoPriority.MEDIUM -> R.string.priority_medium
        TodoPriority.HIGH -> R.string.priority_high
    },
)

@Composable
fun priorityColor(priority: TodoPriority): Color = when (priority) {
    TodoPriority.HIGH -> MaterialTheme.colorScheme.error
    TodoPriority.MEDIUM -> MaterialTheme.colorScheme.tertiary
    TodoPriority.LOW -> MaterialTheme.colorScheme.secondary
}

fun formatDueDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

fun isOverdue(epochMillis: Long): Boolean =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .isBefore(LocalDate.now())

@Composable
fun TagChip(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun CardRow(
    card: Card,
    expanded: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleComplete: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
) {
    val documentMeta = remember(card.body) {
        CardDocumentCodec.decodeDocument(card.body)?.metadata
    }
    val parsedBody = remember(card.body) { parseRichText(card.body) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            // Thin notebook margin rule; gives notes a paper-like anchor.
            Surface(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
            ) {}
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleComplete != null) {
                        Checkbox(
                            checked = card.isCompleted,
                            onCheckedChange = { onToggleComplete() },
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        if (documentMeta?.showIcon == true && !documentMeta.icon.isNullOrBlank()) {
                            Text(
                                text = documentMeta.icon,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        if (!card.title.isNullOrBlank()) {
                            Text(
                                text = card.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (card.isCompleted) TextDecoration.LineThrough else null,
                                maxLines = if (expanded) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                        }
                        Text(
                            text = parsedBody,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (expanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (card.isCompleted) TextDecoration.LineThrough else null,
                        )
                    }
                }
                val pinned = documentMeta?.pinned == true
                if (card.kind != CardKind.INTENTION || pinned ||
                    card.tags.isNotEmpty() || card.peopleMet.isNotEmpty()
                ) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (card.kind != CardKind.INTENTION) {
                            TagChip(
                                text = card.kind.displayLabel(),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        if (pinned) {
                            TagChip(
                                text = stringResource(R.string.pinned),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        card.tags.forEach { tag ->
                            TagChip(
                                text = "#$tag",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        if (card.peopleMet.isNotEmpty()) {
                            TagChip(
                                text = card.peopleMet.joinToString(", "),
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (expanded) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onEdit != null) {
                            TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
                        }
                        if (onShare != null) {
                            IconButton(onClick = onShare) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = stringResource(R.string.share_card),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete_card),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TodoRow(
    todo: Card,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val parsedBody = remember(todo.body) { parseRichText(todo.body) }
    val priorityTint = priorityColor(todo.priority)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = todo.isCompleted,
                onCheckedChange = { onToggleComplete() },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = todo.title ?: todo.body.take(60),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val supportsNote = todo.title != null && todo.body.isNotBlank() && todo.body != todo.title
                if (supportsNote) {
                    Text(
                        text = parsedBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TagChip(
                        text = todo.priority.displayLabel(),
                        containerColor = priorityTint.copy(alpha = 0.14f),
                        contentColor = priorityTint,
                    )
                    todo.dueAt?.let { due ->
                        val overdue = !todo.isCompleted && isOverdue(due)
                        val dueLabel = stringResource(
                            if (overdue) R.string.overdue_on else R.string.due_on,
                            formatDueDate(due),
                        )
                        Text(
                            text = dueLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (overdue) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
            TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete_todo),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * Compact Now-screen row for an INTENTION card.
 * Collapsed: ~52dp pill with completion checkbox, task text and optional bucket label.
 * Expanded: Edit / Share / Delete strip; Edit turns into an inline field
 * (ImeAction.Done saves, Esc / Close / system back discards).
 */
@Composable
fun NowTaskRow(
    card: Card,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleComplete: () -> Unit,
    onUpdateText: (String) -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val parsedBody = remember(card.body) { parseRichText(card.body) }
    var editing by rememberSaveable(card.id) { mutableStateOf(false) }
    var draft by rememberSaveable(card.id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(card.body, TextRange(card.body.length)))
    }
    val focusRequester = remember(card.id) { FocusRequester() }

    LaunchedEffect(expanded) {
        if (!expanded) editing = false
    }
    LaunchedEffect(editing) {
        if (editing) runCatching { focusRequester.requestFocus() }
    }

    fun resetDraft() {
        draft = TextFieldValue(card.body, TextRange(card.body.length))
    }

    fun cancelEdit() {
        resetDraft()
        editing = false
    }

    fun commitEdit() {
        val trimmed = draft.text.trim()
        if (trimmed.isNotEmpty()) onUpdateText(trimmed)
        editing = false
    }

    BackHandler(enabled = editing) { cancelEdit() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(enabled = !editing, onClick = onToggleExpand)
                    .padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = card.isCompleted,
                    onCheckedChange = { onToggleComplete() },
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp),
                ) {
                    Text(
                        text = parsedBody,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (card.isCompleted) {
                            colorScheme.onSurfaceVariant
                        } else {
                            colorScheme.onSurface
                        },
                        textDecoration = if (card.isCompleted) TextDecoration.LineThrough else null,
                        maxLines = if (expanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (card.bucket != IntentionBucket.DO) {
                        Text(
                            text = card.bucket.displayLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (expanded) {
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.15f))
                if (editing) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { newValue ->
                                if (!newValue.text.contains('\n') &&
                                    newValue.text.length <= CaptureCardUseCase.MAX_CAPTURE_LENGTH
                                ) {
                                    draft = newValue
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                                        cancelEdit()
                                        true
                                    } else {
                                        false
                                    }
                                },
                            label = { Text(stringResource(R.string.now_edit_label)) },
                            textStyle = MaterialTheme.typography.bodyLarge,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitEdit() }),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { cancelEdit() }) {
                                Text(stringResource(R.string.cancel))
                            }
                            TextButton(
                                onClick = { commitEdit() },
                                enabled = draft.text.isNotBlank(),
                            ) {
                                Text(stringResource(R.string.save))
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TaskActionButton(
                            icon = Icons.Filled.Edit,
                            label = stringResource(R.string.edit),
                            onClick = {
                                resetDraft()
                                editing = true
                            },
                        )
                        TaskActionButton(
                            icon = Icons.Filled.Share,
                            label = stringResource(R.string.share),
                            onClick = onShare,
                        )
                        Spacer(Modifier.weight(1f))
                        TaskActionButton(
                            icon = Icons.Filled.Delete,
                            label = stringResource(R.string.delete),
                            tint = colorScheme.error,
                            onClick = onDelete,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 36.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}
