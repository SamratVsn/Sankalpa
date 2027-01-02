package com.samratvsn.sankalpa.ui.cards

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.ui.components.CardRow
import com.samratvsn.sankalpa.ui.components.TodoRow
import com.samratvsn.sankalpa.ui.components.displayLabel
import com.samratvsn.sankalpa.ui.share.ShareCardDialog
import com.samratvsn.sankalpa.ui.share.ShareTarget

private val CARD_KINDS = listOf(CardKind.YEARLY, CardKind.EVENT, CardKind.LEARNING)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardsScreen(
    viewModel: CardsViewModel = hiltViewModel(),
    onEditorActiveChanged: (Boolean) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val cardDeletedMessage = stringResource(R.string.card_deleted)
    val undoLabel = stringResource(R.string.undo)
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddCard by rememberSaveable { mutableStateOf(false) }
    var showAddTodo by rememberSaveable { mutableStateOf(false) }
    var editingCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingTodoId by rememberSaveable { mutableStateOf<String?>(null) }
    var shareCardId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingCard = editingCardId?.let { id ->
        uiState.cards.firstOrNull { it.id == id } ?: uiState.todos.firstOrNull { it.id == id }
    }
    val editingTodo = editingTodoId?.let { id -> uiState.todos.firstOrNull { it.id == id } }
    val shareCard = shareCardId?.let { id ->
        uiState.cards.firstOrNull { it.id == id } ?: uiState.todos.firstOrNull { it.id == id }
    }

    LaunchedEffect(uiState.isLoaded, editingCardId, editingTodoId) {
        if (uiState.isLoaded) {
            if (editingCardId != null && editingCard == null) editingCardId = null
            if (editingTodoId != null && editingTodo == null) editingTodoId = null
        }
    }

    val editorOpen = showAddCard || editingCard != null
    LaunchedEffect(editorOpen) { onEditorActiveChanged(editorOpen) }
    DisposableEffect(Unit) {
        onDispose { onEditorActiveChanged(false) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is CardsEvent.Deleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = cardDeletedMessage,
                        actionLabel = undoLabel,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.restore(event.card)
                }
            }
        }
    }

    fun showCardsFor(kind: CardKind) {
        viewModel.setSection(CardSection.CARDS)
        val activeFilter = uiState.filter
        if (activeFilter != CardFilter.ALL && activeFilter.kind != kind) {
            viewModel.setFilter(CardFilter.ALL)
        }
    }

    val initialNewKind = when (uiState.filter) {
        CardFilter.YEARLY -> CardKind.YEARLY
        CardFilter.EVENTS -> CardKind.EVENT
        CardFilter.LEARNING -> CardKind.LEARNING
        CardFilter.ALL -> CardKind.YEARLY
    }
    val activeEditor = editingCard
    if (showAddCard || activeEditor != null) {
        CardEditorScreen(
            initialCard = activeEditor,
            initialKind = initialNewKind,
            onClose = {
                editingCardId = null
                showAddCard = false
            },
            onSave = { payload ->
                if (activeEditor != null) {
                    viewModel.updateCard(
                        original = activeEditor,
                        title = payload.title,
                        body = payload.body,
                        bucket = payload.bucket,
                        peopleMet = payload.peopleMet,
                        dueAt = activeEditor.dueAt,
                        priority = activeEditor.priority,
                        kind = payload.kind,
                        tags = payload.tags,
                    )
                } else {
                    viewModel.createCard(
                        title = payload.title ?: "",
                        body = payload.body,
                        kind = payload.kind,
                        bucket = payload.bucket,
                        peopleMet = payload.peopleMet,
                        tags = payload.tags,
                    )
                }
                showCardsFor(payload.kind)
                editingCardId = null
                showAddCard = false
            },
            onDuplicate = { payload ->
                viewModel.createCard(
                    title = payload.title ?: "",
                    body = payload.body,
                    kind = payload.kind,
                    bucket = payload.bucket,
                    peopleMet = payload.peopleMet,
                    tags = payload.tags,
                )
                showCardsFor(payload.kind)
                editingCardId = null
                showAddCard = false
            },
            onDelete = { card ->
                if (card != null) viewModel.delete(card)
                editingCardId = null
                showAddCard = false
            },
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.section == CardSection.CARDS) {
                                stringResource(R.string.cards_title)
                            } else {
                                stringResource(R.string.section_todos_tab)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.cards_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = {
                            if (uiState.section == CardSection.CARDS) showAddCard = true else showAddTodo = true
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            stringResource(
                                if (uiState.section == CardSection.CARDS) R.string.new_note else R.string.new_todo,
                            ),
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    SectionTab(
                        label = stringResource(R.string.section_cards_tab),
                        selected = uiState.section == CardSection.CARDS,
                        onClick = { viewModel.setSection(CardSection.CARDS) },
                    )
                    SectionTab(
                        label = stringResource(R.string.section_todos_tab),
                        selected = uiState.section == CardSection.TODOS,
                        onClick = { viewModel.setSection(CardSection.TODOS) },
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

                when (uiState.section) {
                    CardSection.CARDS -> CardsList(
                        uiState = uiState,
                        expandedId = expandedId,
                        onExpand = { id -> expandedId = if (expandedId == id) null else id },
                        onToggle = viewModel::toggleComplete,
                        onEdit = { editingCardId = it.id },
                        onShare = { shareCardId = it.id },
                        onDelete = viewModel::delete,
                        onFilter = viewModel::setFilter,
                    )
                    CardSection.TODOS -> TodosList(
                        uiState = uiState,
                        onToggle = viewModel::toggleComplete,
                        onEdit = { editingTodoId = it.id },
                        onDelete = viewModel::delete,
                    )
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
            )
        }
    }

    if (showAddTodo) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddTodo = false },
            sheetState = sheetState,
        ) {
            TodoFormSheet(
                initial = null,
                defaultPriority = uiState.defaultTodoPriority,
                onSave = { title, body, priority, dueAt, bucket ->
                    viewModel.createTodo(title, body, priority, dueAt, bucket)
                    showAddTodo = false
                },
            )
        }
    }

    editingTodo?.let { todo ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingTodoId = null },
            sheetState = sheetState,
        ) {
            TodoFormSheet(
                initial = todo,
                defaultPriority = uiState.defaultTodoPriority,
                onSave = { title, body, priority, dueAt, bucket ->
                    viewModel.updateCard(
                        original = todo,
                        title = title,
                        body = body,
                        bucket = bucket,
                        peopleMet = emptyList(),
                        dueAt = dueAt,
                        priority = priority,
                    )
                    editingTodoId = null
                },
            )
        }
    }

    shareCard?.let { card ->
        ShareCardDialog(
            target = ShareTarget.CardShare(card),
            onDismiss = { shareCardId = null },
        )
    }
}

@Composable
private fun SectionTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(26.dp)
                .height(2.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}

@Composable
private fun CardsList(
    uiState: CardsUiState,
    expandedId: String?,
    onExpand: (String) -> Unit,
    onToggle: (Card) -> Unit,
    onEdit: (Card) -> Unit,
    onShare: (Card) -> Unit,
    onDelete: (Card) -> Unit,
    onFilter: (CardFilter) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CardFilter.entries.forEach { filter ->
                FilterChip(
                    selected = uiState.filter == filter,
                    onClick = { onFilter(filter) },
                    label = { Text(filter.labelText()) },
                )
            }
        }
        when {
            !uiState.isLoaded -> LoadingBox()
            uiState.cards.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (uiState.filter == CardFilter.ALL) {
                                R.string.cards_empty
                            } else {
                                R.string.cards_empty_filter
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(uiState.cards, key = { it.id }) { card ->
                        CardRow(
                            card = card,
                            expanded = expandedId == card.id,
                            onClick = { onExpand(card.id) },
                            onToggleComplete = if (card.kind == CardKind.LEARNING) {
                                { onToggle(card) }
                            } else {
                                null
                            },
                            onShare = { onShare(card) },
                            onDelete = { onDelete(card) },
                            onEdit = { onEdit(card) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardFilter.labelText(): String = when (this) {
    CardFilter.ALL -> stringResource(R.string.filter_all)
    CardFilter.YEARLY -> stringResource(R.string.filter_yearly)
    CardFilter.EVENTS -> stringResource(R.string.filter_events)
    CardFilter.LEARNING -> stringResource(R.string.filter_learning)
}

@Composable
private fun LoadingBox() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            strokeWidth = 2.dp,
        )
    }
}

@Composable
private fun TodosList(
    uiState: CardsUiState,
    onToggle: (Card) -> Unit,
    onEdit: (Card) -> Unit,
    onDelete: (Card) -> Unit,
) {
    when {
        !uiState.isLoaded -> LoadingBox()
        uiState.todos.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.todos_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uiState.todos, key = { it.id }) { todo ->
                    TodoRow(
                        todo = todo,
                        onToggleComplete = { onToggle(todo) },
                        onEdit = { onEdit(todo) },
                        onDelete = { onDelete(todo) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoFormSheet(
    initial: Card?,
    defaultPriority: TodoPriority,
    onSave: (String, String, TodoPriority, Long?, IntentionBucket) -> Unit,
) {
    var title by rememberSaveable(initial?.id) { mutableStateOf(initial?.title ?: "") }
    var body by rememberSaveable(initial?.id) {
        mutableStateOf(if (initial != null && initial.body != initial.title) initial.body else "")
    }
    var priority by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.priority ?: defaultPriority)
    }
    var bucket by rememberSaveable(initial?.id) { mutableStateOf(initial?.bucket ?: IntentionBucket.DO) }
    var dueText by rememberSaveable(initial?.id) {
        mutableStateOf(formatDueDateInput(initial?.dueAt))
    }
    val dueDateMillis = parseDueDateMillis(dueText)
    val dueDateInvalid = dueText.isNotBlank() && dueDateMillis == null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(if (initial == null) R.string.new_todo else R.string.edit_todo),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(120) },
            placeholder = { Text(stringResource(R.string.todo_title_placeholder)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = body,
            onValueChange = { body = it.take(2000) },
            placeholder = { Text(stringResource(R.string.todo_details_placeholder)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.priority_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TodoPriority.entries.forEach { option ->
                FilterChip(
                    selected = priority == option,
                    onClick = { priority = option },
                    label = {
                        Text(
                            stringResource(
                                when (option) {
                                    TodoPriority.LOW -> R.string.priority_low
                                    TodoPriority.MEDIUM -> R.string.priority_medium
                                    TodoPriority.HIGH -> R.string.priority_high
                                },
                            ),
                        )
                    },
                )
            }
        }
        OutlinedTextField(
            value = dueText,
            onValueChange = { dueText = it.take(10) },
            label = { Text(stringResource(R.string.due_date_optional)) },
            singleLine = true,
            isError = dueDateInvalid,
            supportingText = if (dueDateInvalid) {
                { Text(stringResource(R.string.due_date_invalid)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.bucket_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IntentionBucket.entries.forEach { option ->
                FilterChip(
                    selected = bucket == option,
                    onClick = { bucket = option },
                    label = { Text(option.displayLabel()) },
                )
            }
        }
        Button(
            onClick = { onSave(title, body, priority, dueDateMillis, bucket) },
            enabled = title.isNotBlank() && !dueDateInvalid,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.save))
        }
    }
}
