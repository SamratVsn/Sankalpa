package com.samratvsn.sankalpa.ui.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.usecase.CreateStructuredCardUseCase
import com.samratvsn.sankalpa.domain.usecase.DeleteCardUseCase
import com.samratvsn.sankalpa.domain.usecase.ObserveActiveCardsUseCase
import com.samratvsn.sankalpa.domain.usecase.RestoreCardUseCase
import com.samratvsn.sankalpa.domain.usecase.ToggleCardCompletionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CardFilter(val label: String, val kind: CardKind?) {
    ALL("All", null),
    YEARLY("Yearly", CardKind.YEARLY),
    EVENTS("Events", CardKind.EVENT),
    TASKS("Tasks", CardKind.TASK),
    LEARNING("Learning", CardKind.LEARNING),
}

data class CardsUiState(
    val cards: List<Card> = emptyList(),
    val filter: CardFilter = CardFilter.ALL,
)

sealed interface CardsEvent {
    data class Deleted(val card: Card) : CardsEvent
}

@HiltViewModel
class CardsViewModel @Inject constructor(
    observeActiveCards: ObserveActiveCardsUseCase,
    private val createStructuredCard: CreateStructuredCardUseCase,
    private val toggleCardCompletion: ToggleCardCompletionUseCase,
    private val deleteCard: DeleteCardUseCase,
    private val restoreCard: RestoreCardUseCase,
) : ViewModel() {

    private val filter = MutableStateFlow(CardFilter.ALL)

    val uiState: StateFlow<CardsUiState> = combine(observeActiveCards(), filter) { cards, activeFilter ->
        CardsUiState(
            cards = cards.filter { card -> activeFilter.kind == null || card.kind == activeFilter.kind },
            filter = activeFilter,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CardsUiState())

    private val _events = Channel<CardsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setFilter(value: CardFilter) {
        filter.value = value
    }

    fun createCard(
        title: String,
        body: String,
        kind: CardKind,
        bucket: IntentionBucket,
        peopleMet: List<String>,
        dueAt: Long?,
    ) {
        viewModelScope.launch {
            createStructuredCard(
                title = title,
                body = body,
                kind = kind,
                bucket = bucket,
                peopleMet = peopleMet,
                dueAt = dueAt,
            )
        }
    }

    fun toggleComplete(card: Card) {
        viewModelScope.launch { toggleCardCompletion(card) }
    }

    fun delete(card: Card) {
        viewModelScope.launch {
            deleteCard(card)
            _events.send(CardsEvent.Deleted(card))
        }
    }

    fun restore(card: Card) {
        viewModelScope.launch { restoreCard(card) }
    }
}
