package com.samratvsn.sankalpa.data.remote

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.SyncStatus
import java.time.Instant

fun CardDto.toDomain(): Card = Card(
    id = id,
    title = title,
    body = body,
    kind = CardKind.entries.firstOrNull { it.name == kind } ?: CardKind.INTENTION,
    bucket = IntentionBucket.entries.firstOrNull { it.name == bucket } ?: IntentionBucket.DO,
    isCompleted = isCompleted,
    completedAt = completedAt?.let { Instant.parse(it).toEpochMilli() },
    peopleMet = peopleMet,
    tags = tags,
    dueAt = dueAt?.let { Instant.parse(it).toEpochMilli() },
    createdAt = Instant.parse(createdAt).toEpochMilli(),
    updatedAt = Instant.parse(updatedAt).toEpochMilli(),
    source = CardSource.entries.firstOrNull { it.name == source } ?: CardSource.MANUAL,
    syncStatus = SyncStatus.SYNCED,
    isDeleted = isDeleted,
)

fun Card.toDto(userId: String): CardDto = CardDto(
    id = id,
    userId = userId,
    title = title,
    body = body,
    kind = kind.name,
    bucket = bucket.name,
    isCompleted = isCompleted,
    completedAt = completedAt?.let { Instant.ofEpochMilli(it).toString() },
    peopleMet = peopleMet,
    tags = tags,
    dueAt = dueAt?.let { Instant.ofEpochMilli(it).toString() },
    createdAt = Instant.ofEpochMilli(createdAt).toString(),
    updatedAt = Instant.ofEpochMilli(updatedAt).toString(),
    source = source.name,
    isDeleted = isDeleted,
)
