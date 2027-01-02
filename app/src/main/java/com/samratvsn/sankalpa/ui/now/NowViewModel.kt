package com.samratvsn.sankalpa.ui.now

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.usecase.CaptureCardUseCase
import com.samratvsn.sankalpa.domain.usecase.DeleteCardUseCase
import com.samratvsn.sankalpa.domain.usecase.ObserveActiveCardsUseCase
import com.samratvsn.sankalpa.domain.usecase.RestoreCardUseCase
import com.samratvsn.sankalpa.domain.usecase.ToggleCardCompletionUseCase
import com.samratvsn.sankalpa.domain.usecase.UpdateCardUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NowUiState(
    val cards: List<Card> = emptyList(),
    val isLoaded: Boolean = false,
)

sealed interface NowEvent {
    data class Deleted(val card: Card) : NowEvent
}

@HiltViewModel
class NowViewModel @Inject constructor(
    observeActiveCards: ObserveActiveCardsUseCase,
    private val captureCard: CaptureCardUseCase,
    private val deleteCard: DeleteCardUseCase,
    private val restoreCard: RestoreCardUseCase,
    private val updateCard: UpdateCardUseCase,
    private val toggleCardCompletion: ToggleCardCompletionUseCase,
) : ViewModel() {

    val uiState: StateFlow<NowUiState> = observeActiveCards()
        .map { cards ->
            NowUiState(
                cards = cards.filter { it.kind == CardKind.INTENTION },
                isLoaded = true,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowUiState())

    private val _events = Channel<NowEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun capture(text: String) {
        viewModelScope.launch { captureCard(text) }
    }

    fun delete(card: Card) {
        viewModelScope.launch {
            deleteCard(card)
            _events.send(NowEvent.Deleted(card))
        }
    }

    fun restore(card: Card) {
        viewModelScope.launch { restoreCard(card) }
    }

    /** Edits an intention's text in place (id, createdAt, source and bucket are preserved). */
    fun updateTask(card: Card, text: String) {
        viewModelScope.launch {
            updateCard(
                original = card,
                title = card.title,
                body = text,
                kind = CardKind.INTENTION,
            )
        }
    }

    fun toggleComplete(card: Card) {
        viewModelScope.launch { toggleCardCompletion(card) }
    }
}
