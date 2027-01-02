package com.samratvsn.sankalpa.ui.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samratvsn.sankalpa.data.local.settings.ThemePreferences
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardDocumentCodec
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.domain.usecase.CreateStructuredCardUseCase
import com.samratvsn.sankalpa.domain.usecase.DeleteCardUseCase
import com.samratvsn.sankalpa.domain.usecase.ObserveActiveCardsUseCase
import com.samratvsn.sankalpa.domain.usecase.RestoreCardUseCase
import com.samratvsn.sankalpa.domain.usecase.ToggleCardCompletionUseCase
import com.samratvsn.sankalpa.domain.usecase.UpdateCardUseCase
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

enum class CardSection { CARDS, TODOS }

enum class CardFilter(val kind: CardKind?) {
    ALL(null),
    YEARLY(CardKind.YEARLY),
    EVENTS(CardKind.EVENT),
    LEARNING(CardKind.LEARNING),
}

data class CardsUiState(
    val section: CardSection = CardSection.CARDS,
    val cards: List<Card> = emptyList(),
    val todos: List<Card> = emptyList(),
    val filter: CardFilter = CardFilter.ALL,
    val defaultTodoPriority: TodoPriority = TodoPriority.MEDIUM,
    val isLoaded: Boolean = false,
)

sealed interface CardsEvent {
    data class Deleted(val card: Card) : CardsEvent
}

@HiltViewModel
class CardsViewModel @Inject constructor(
    observeActiveCards: ObserveActiveCardsUseCase,
    private val createStructuredCard: CreateStructuredCardUseCase,
    private val updateCardUseCase: UpdateCardUseCase,
    private val toggleCardCompletion: ToggleCardCompletionUseCase,
    private val deleteCard: DeleteCardUseCase,
    private val restoreCard: RestoreCardUseCase,
    preferences: ThemePreferences,
) : ViewModel() {

    private val section = MutableStateFlow(CardSection.CARDS)
    private val filter = MutableStateFlow(CardFilter.ALL)

    val uiState: StateFlow<CardsUiState> = combine(
        observeActiveCards(),
        section,
        filter,
        preferences.defaultTaskPriority,
    ) { allCards, activeSection, activeFilter, defaultPriority ->
        val cards = allCards
            .filter { it.kind != CardKind.TASK && it.kind != CardKind.INTENTION }
            .filter { activeFilter.kind == null || it.kind == activeFilter.kind }
            .sortedWith(
                compareByDescending<Card> { CardDocumentCodec.decodeOrLegacy(it.body).metadata.pinned }
                    .thenByDescending { it.createdAt },
            )
        val todos = allCards
            .filter { it.kind == CardKind.TASK }
            .sortedWith(
                compareBy<Card> { it.isCompleted }
                    .thenByDescending { priorityRank(it.priority) }
                    .thenBy { it.dueAt ?: Long.MAX_VALUE }
                    .thenByDescending { it.updatedAt },
            )
        CardsUiState(
            section = activeSection,
            cards = cards,
            todos = todos,
            filter = activeFilter,
            defaultTodoPriority = defaultPriority,
            isLoaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CardsUiState(isLoaded = false))

    private val _events = Channel<CardsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setSection(value: CardSection) {
        section.value = value
    }

    fun setFilter(value: CardFilter) {
        filter.value = value
    }

    fun createCard(
        title: String,
        body: String,
        kind: CardKind,
        bucket: IntentionBucket,
        peopleMet: List<String>,
        tags: List<String> = emptyList(),
    ) {
        viewModelScope.launch {
            createStructuredCard(
                title = title,
                body = body,
                kind = kind,
                bucket = bucket,
                peopleMet = peopleMet,
                tags = tags,
            )
        }
    }

    fun createTodo(
        title: String,
        body: String,
        priority: TodoPriority,
        dueAt: Long?,
        bucket: IntentionBucket,
    ) {
        viewModelScope.launch {
            createStructuredCard(
                title = title,
                body = body,
                kind = CardKind.TASK,
                bucket = bucket,
                dueAt = dueAt,
                priority = priority,
            )
        }
    }

    fun updateCard(
        original: Card,
        title: String?,
        body: String,
        bucket: IntentionBucket,
        peopleMet: List<String>,
        dueAt: Long?,
        priority: TodoPriority,
        kind: CardKind = original.kind,
        tags: List<String> = original.tags,
    ) {
        viewModelScope.launch {
            updateCardUseCase(
                original = original,
                title = title,
                body = body,
                bucket = bucket,
                peopleMet = peopleMet,
                dueAt = dueAt,
                priority = priority,
                kind = kind,
                tags = tags,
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

    private fun priorityRank(priority: TodoPriority): Int = when (priority) {
        TodoPriority.LOW -> 0
        TodoPriority.MEDIUM -> 1
        TodoPriority.HIGH -> 2
    }
}
