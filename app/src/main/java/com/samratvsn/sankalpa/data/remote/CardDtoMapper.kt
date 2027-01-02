package com.samratvsn.sankalpa.data.remote

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TodoPriority
import java.time.Instant
import java.time.OffsetDateTime

fun CardDto.toDomain(): Card = Card(
    id = id,
    title = title,
    body = body,
    kind = CardKind.entries.firstOrNull { it.name == kind } ?: CardKind.INTENTION,
    bucket = IntentionBucket.entries.firstOrNull { it.name == bucket } ?: IntentionBucket.DO,
    isCompleted = isCompleted,
    completedAt = completedAt?.toEpochMillis(),
    peopleMet = peopleMet,
    tags = tags,
    dueAt = dueAt?.toEpochMillis(),
    createdAt = createdAt.toEpochMillis(),
    updatedAt = updatedAt.toEpochMillis(),
    source = CardSource.entries.firstOrNull { it.name == source } ?: CardSource.MANUAL,
    syncStatus = SyncStatus.SYNCED,
    isDeleted = isDeleted,
    priority = TodoPriority.entries.firstOrNull { it.name == priority } ?: TodoPriority.MEDIUM,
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
    priority = priority.name,
)

/**
 * Postgres timestamptz serializes as `2027-01-01T10:15:30.123456+00:00` (offset), not just `Z`.
 * OffsetDateTime parses both forms, unlike Instant.parse.
 */
private fun String.toEpochMillis(): Long =
    OffsetDateTime.parse(this).toInstant().toEpochMilli()
