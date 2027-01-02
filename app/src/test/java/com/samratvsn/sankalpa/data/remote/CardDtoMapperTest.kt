package com.samratvsn.sankalpa.data.remote

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class CardDtoMapperTest {

    @Test
    fun `card to dto and back preserves fields and marks synced`() {
        val card = Card(
            id = "7d1a2a2a-2f4d-4a0e-9a57-6e4a0f6d6f11",
            title = "Ship sync",
            body = "Wire Card sync only",
            kind = CardKind.TASK,
            bucket = IntentionBucket.FOLLOW_UP,
            isCompleted = true,
            completedAt = 1_767_254_400_000L,
            peopleMet = listOf("Priya", "Sam"),
            tags = listOf("work"),
            dueAt = 1_767_340_800_000L,
            createdAt = 1_767_211_200_000L,
            updatedAt = 1_767_254_400_000L,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.PENDING,
            isDeleted = false,
        )

        val dto = card.toDto("user-1")
        assertEquals("user-1", dto.userId)
        assertEquals("TASK", dto.kind)
        assertEquals(Instant.ofEpochMilli(card.createdAt).toString(), dto.createdAt)

        val roundTrip = dto.toDomain()
        assertEquals(card.copy(syncStatus = SyncStatus.SYNCED), roundTrip)
    }

    @Test
    fun `postgres offset timestamps parse to epoch millis`() {
        val dto = CardDto(
            id = "id-1",
            userId = "user-1",
            title = null,
            body = "From PostgREST",
            kind = "INTENTION",
            bucket = "DO",
            isCompleted = false,
            completedAt = null,
            peopleMet = emptyList(),
            tags = emptyList(),
            dueAt = "2027-01-05T00:00:00.123456+00:00",
            createdAt = "2027-01-01T10:15:30.654321+00:00",
            updatedAt = "2027-01-01T11:00:00+00:00",
            source = "MANUAL",
            isDeleted = false,
        )

        val card = dto.toDomain()
        assertEquals(Instant.parse("2027-01-01T10:15:30.654321Z").toEpochMilli(), card.createdAt)
        assertEquals(Instant.parse("2027-01-01T11:00:00Z").toEpochMilli(), card.updatedAt)
        assertEquals(Instant.parse("2027-01-05T00:00:00.123456Z").toEpochMilli(), card.dueAt)
        assertNull(card.completedAt)
        assertEquals(SyncStatus.SYNCED, card.syncStatus)
    }

    @Test
    fun `unknown enum values fall back safely`() {
        val dto = CardDto(
            id = "id-2",
            userId = "user-1",
            title = "Fallback",
            body = "Unknown kinds from a newer client",
            kind = "FUTURE_KIND",
            bucket = "FUTURE_BUCKET",
            isCompleted = false,
            completedAt = null,
            peopleMet = emptyList(),
            tags = emptyList(),
            dueAt = null,
            createdAt = "2027-01-01T00:00:00Z",
            updatedAt = "2027-01-01T00:00:00Z",
            source = "FUTURE_SOURCE",
            isDeleted = true,
        )

        val card = dto.toDomain()
        assertEquals(CardKind.INTENTION, card.kind)
        assertEquals(IntentionBucket.DO, card.bucket)
        assertEquals(CardSource.MANUAL, card.source)
        assertEquals(true, card.isDeleted)
    }
}
