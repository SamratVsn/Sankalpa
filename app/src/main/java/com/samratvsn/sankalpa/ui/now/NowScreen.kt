package com.samratvsn.sankalpa.ui.now

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.usecase.CaptureCardUseCase
import com.samratvsn.sankalpa.ui.components.NowTaskRow
import com.samratvsn.sankalpa.ui.share.ShareCardDialog
import com.samratvsn.sankalpa.ui.share.ShareTarget
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun NowScreen(viewModel: NowViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val cardDeletedMessage = stringResource(R.string.card_deleted)
    val undoLabel = stringResource(R.string.undo)
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var shareCardId by rememberSaveable { mutableStateOf<String?>(null) }
    val shareCard = shareCardId?.let { id -> uiState.cards.firstOrNull { it.id == id } }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is NowEvent.Deleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = cardDeletedMessage,
                        actionLabel = undoLabel,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.restore(event.card)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        ) {
            Text(
                text = LocalDate.now().format(
                    remember { DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()) },
                ),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.now_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uiState.isLoaded && uiState.cards.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.now_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uiState.cards, key = { it.id }) { card ->
                    NowTaskRow(
                        card = card,
                        expanded = expandedId == card.id,
                        onToggleExpand = {
                            expandedId = if (expandedId == card.id) null else card.id
                        },
                        onToggleComplete = { viewModel.toggleComplete(card) },
                        onUpdateText = { text -> viewModel.updateTask(card, text) },
                        onShare = { shareCardId = card.id },
                        onDelete = { viewModel.delete(card) },
                    )
                }
            }
        }
        // Snackbar sits above the capture bar so undo actions never cover the input.
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        CaptureBar(onCapture = viewModel::capture)
    }

    shareCard?.let { card ->
        ShareCardDialog(
            target = ShareTarget.CardShare(card),
            onDismiss = { shareCardId = null },
        )
    }
}

@Composable
private fun CaptureBar(onCapture: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val submit = {
        if (text.isNotBlank()) {
            onCapture(text)
            text = ""
            runCatching { focusRequester.requestFocus() }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { value ->
                    if (value.length <= CaptureCardUseCase.MAX_CAPTURE_LENGTH) text = value
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.capture_placeholder)) },
                shape = RoundedCornerShape(28.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                trailingIcon = {
                    IconButton(onClick = submit, enabled = text.isNotBlank()) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.save_intention),
                        )
                    }
                },
            )
        }
    }
}
