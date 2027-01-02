package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.domain.repository.CardRepository
import javax.inject.Inject

/** Edits an existing Card or Todo in place while preserving id, createdAt, and source. */
class UpdateCardUseCase @Inject constructor(
    private val cardRepository: CardRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        original: Card,
        title: String?,
        body: String,
        bucket: IntentionBucket = original.bucket,
        peopleMet: List<String> = original.peopleMet,
        dueAt: Long? = original.dueAt,
        priority: TodoPriority = original.priority,
        kind: CardKind = original.kind,
        tags: List<String> = original.tags,
    ): Card? {
        if (kind == CardKind.INTENTION && original.kind != CardKind.INTENTION) return null
        if (original.kind == CardKind.TASK && kind != CardKind.TASK) return null
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
        val cleanBody = body.trim()
        val titleRequired = kind == CardKind.TASK
        if (titleRequired && cleanTitle == null) return null
        if ((cleanTitle?.length ?: 0) > CreateStructuredCardUseCase.MAX_TITLE_LENGTH) return null
        if (cleanBody.length > CreateStructuredCardUseCase.MAX_BODY_LENGTH) return null
        if (!titleRequired && cleanBody.isEmpty()) return null
        val storedBody = cleanBody.ifEmpty { cleanTitle ?: "" }

        val updated = original.copy(
            title = cleanTitle,
            body = storedBody,
            kind = kind,
            tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            bucket = bucket,
            peopleMet = if (kind == CardKind.EVENT) {
                peopleMet.map { it.trim() }.filter { it.isNotEmpty() }
            } else {
                emptyList()
            },
            dueAt = if (kind == CardKind.TASK) dueAt else null,
            priority = if (kind == CardKind.TASK) priority else TodoPriority.MEDIUM,
            updatedAt = timeProvider.nowMillis(),
            syncStatus = SyncStatus.PENDING,
        )
        cardRepository.upsert(updated)
        return updated
    }
}
