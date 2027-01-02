package com.samratvsn.sankalpa.data.repository

import com.samratvsn.sankalpa.data.local.card.CardEntity
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.domain.model.yearOf

internal fun CardEntity.toDomain(): Card = Card(
    id = id,
    title = title,
    body = body,
    kind = CardKind.entries.firstOrNull { it.name == kind } ?: CardKind.INTENTION,
    bucket = IntentionBucket.entries.firstOrNull { it.name == bucket } ?: IntentionBucket.DO,
    isCompleted = isCompleted,
    completedAt = completedAt,
    peopleMet = peopleMet,
    tags = tags,
    dueAt = dueAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    source = CardSource.entries.firstOrNull { it.name == source } ?: CardSource.MANUAL,
    syncStatus = SyncStatus.entries.firstOrNull { it.name == syncStatus } ?: SyncStatus.PENDING,
    isDeleted = isDeleted,
    priority = TodoPriority.entries.firstOrNull { it.name == priority } ?: TodoPriority.MEDIUM,
)

internal fun Card.toEntity(): CardEntity = CardEntity(
    id = id,
    title = title,
    body = body,
    kind = kind.name,
    bucket = bucket.name,
    isCompleted = isCompleted,
    completedAt = completedAt,
    peopleMet = peopleMet,
    tags = tags,
    dueAt = dueAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    year = yearOf(createdAt),
    source = source.name,
    syncStatus = syncStatus.name,
    isDeleted = isDeleted,
    syncedAt = if (syncStatus == SyncStatus.SYNCED) updatedAt else null,
    priority = priority.name,
)
