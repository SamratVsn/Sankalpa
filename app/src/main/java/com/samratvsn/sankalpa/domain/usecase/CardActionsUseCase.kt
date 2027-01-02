package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.repository.CardRepository
import javax.inject.Inject

class DeleteCardUseCase @Inject constructor(
    private val cardRepository: CardRepository,
) {
    suspend operator fun invoke(card: Card) = cardRepository.softDelete(card.id)
}

class RestoreCardUseCase @Inject constructor(
    private val cardRepository: CardRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(card: Card) {
        cardRepository.upsert(
            card.copy(
                isDeleted = false,
                syncStatus = SyncStatus.PENDING,
                updatedAt = timeProvider.nowMillis(),
            ),
        )
    }
}

class ToggleCardCompletionUseCase @Inject constructor(
    private val cardRepository: CardRepository,
) {
    suspend operator fun invoke(card: Card) = cardRepository.toggleCompleted(card.id)
}
