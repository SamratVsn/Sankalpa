package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.IdProvider
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.domain.repository.CardRepository
import javax.inject.Inject

class CreateStructuredCardUseCase @Inject constructor(
    private val cardRepository: CardRepository,
    private val timeProvider: TimeProvider,
    private val idProvider: IdProvider,
) {
    /** Returns the saved Card, or null on validation failure. */
    suspend operator fun invoke(
        title: String,
        body: String,
        kind: CardKind,
        bucket: IntentionBucket = IntentionBucket.DO,
        peopleMet: List<String> = emptyList(),
        tags: List<String> = emptyList(),
        dueAt: Long? = null,
        priority: TodoPriority = TodoPriority.MEDIUM,
    ): Card? {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (kind == CardKind.INTENTION) return null
        val titleRequired = kind == CardKind.TASK
        if ((titleRequired && cleanTitle.isEmpty()) || cleanTitle.length > MAX_TITLE_LENGTH) return null
        if (cleanBody.length > MAX_BODY_LENGTH) return null
        if (kind != CardKind.TASK && cleanBody.isEmpty()) return null
        val storedBody = cleanBody.ifEmpty { cleanTitle }
        val now = timeProvider.nowMillis()
        val card = Card(
            id = idProvider.newId(),
            title = cleanTitle.ifEmpty { null },
            body = storedBody,
            kind = kind,
            bucket = bucket,
            isCompleted = false,
            completedAt = null,
            peopleMet = if (kind == CardKind.EVENT) peopleMet.map { it.trim() }.filter { it.isNotEmpty() } else emptyList(),
            tags = tags.map { it.trim() }.filter { it.isNotEmpty() },
            dueAt = if (kind == CardKind.TASK) dueAt else null,
            createdAt = now,
            updatedAt = now,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.PENDING,
            isDeleted = false,
            priority = if (kind == CardKind.TASK) priority else TodoPriority.MEDIUM,
        )
        cardRepository.upsert(card)
        return card
    }

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_BODY_LENGTH = 2000
    }
}
