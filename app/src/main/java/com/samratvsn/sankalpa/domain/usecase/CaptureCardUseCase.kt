package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.classifier.IntentionClassifier
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.IdProvider
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.repository.CardRepository
import javax.inject.Inject

class CaptureCardUseCase @Inject constructor(
    private val classifier: IntentionClassifier,
    private val cardRepository: CardRepository,
    private val timeProvider: TimeProvider,
    private val idProvider: IdProvider,
) {
    /** Returns the saved Card, or null when the text is blank or too long. */
    suspend operator fun invoke(rawText: String): Card? {
        val text = rawText.trim()
        if (text.isEmpty() || text.length > MAX_CAPTURE_LENGTH) return null
        val now = timeProvider.nowMillis()
        val card = Card(
            id = idProvider.newId(),
            title = null,
            body = text,
            kind = CardKind.INTENTION,
            bucket = classifier.classify(text),
            isCompleted = false,
            completedAt = null,
            peopleMet = emptyList(),
            tags = emptyList(),
            dueAt = null,
            createdAt = now,
            updatedAt = now,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.PENDING,
            isDeleted = false,
        )
        cardRepository.upsert(card)
        return card
    }

    companion object {
        const val MAX_CAPTURE_LENGTH = 280
    }
}
