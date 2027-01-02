package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardDocument
import com.samratvsn.sankalpa.domain.model.CardDocumentCodec
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.DocumentBlock
import com.samratvsn.sankalpa.domain.model.DocumentBlockType
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.KindProgress
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ObserveProgressReportUseCaseTest {

    private class FakeCardRepository(private val cards: List<Card>) : CardRepository {
        override fun observeActiveCards(): Flow<List<Card>> = flowOf(cards)
        override fun observeCardsByKind(kind: CardKind): Flow<List<Card>> = flowOf(cards.filter { it.kind == kind })
        override fun observeCardsForYear(year: Int): Flow<List<Card>> = emptyFlow()
        override fun observeAllActive(): Flow<List<Card>> = flowOf(cards)
        override suspend fun getById(id: String): Card? = cards.firstOrNull { it.id == id }
        override suspend fun upsert(card: Card) = Unit
        override suspend fun setCompleted(id: String, completed: Boolean) = Unit
        override suspend fun toggleCompleted(id: String) = Unit
        override suspend fun softDelete(id: String) = Unit
        override suspend fun pendingForSync(limit: Int): List<Card> = emptyList()
        override suspend fun markSynced(snapshot: List<Card>): Int = 0
        override suspend fun applyRemote(remote: List<Card>) = Unit
    }

    private val zone: ZoneId = ZoneId.systemDefault()

    private fun millis(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun card(
        id: String,
        kind: CardKind,
        completed: Boolean = false,
        completedAt: Long? = null,
        title: String? = null,
        body: String = id,
    ) = Card(
        id = id,
        title = title,
        body = body,
        kind = kind,
        bucket = IntentionBucket.DO,
        isCompleted = completed,
        completedAt = completedAt,
        peopleMet = emptyList(),
        tags = emptyList(),
        dueAt = null,
        createdAt = 1L,
        updatedAt = 1L,
        source = CardSource.MANUAL,
        syncStatus = SyncStatus.SYNCED,
        isDeleted = false,
    )

    private suspend fun reportFor(cards: List<Card>, now: Long) =
        ObserveProgressReportUseCase(
            cardRepository = FakeCardRepository(cards),
            timeProvider = TimeProvider { now },
        )().first()

    @Test
    fun `report counts only committed kinds and breaks down by kind`() = runBlocking {
        val today = LocalDate.of(2026, 5, 10)
        val now = millis(today, 18)
        val cards = listOf(
            card("i1", CardKind.INTENTION, completed = true, completedAt = millis(today, 9)),
            card("i2", CardKind.INTENTION),
            card("t1", CardKind.TASK, completed = true, completedAt = millis(today, 10)),
            card("l1", CardKind.LEARNING),
            card("y1", CardKind.YEARLY, completed = true, completedAt = millis(today, 11)),
            card("e1", CardKind.EVENT),
        )

        val report = reportFor(cards, now)

        assertEquals(4, report.committed)
        assertEquals(2, report.completed)
        assertEquals(2, report.open)
        assertEquals(0.5, report.completionRate, 0.0001)
        assertEquals(6, report.totalActive)
        assertTrue(report.hasCommittedWork)
        assertEquals(KindProgress(2, 1), report.kindBreakdown[CardKind.INTENTION])
        assertEquals(KindProgress(1, 1), report.kindBreakdown[CardKind.TASK])
        assertEquals(KindProgress(1, 0), report.kindBreakdown[CardKind.LEARNING])
        assertNull(report.kindBreakdown[CardKind.YEARLY])
        assertNull(report.kindBreakdown[CardKind.EVENT])
        assertEquals(2, report.completedLast7Days)
        assertEquals(now, report.generatedAt)
    }

    @Test
    fun `midnight ticker delay lands on the next local day`() {
        val zone = ZoneId.of("Asia/Kathmandu")
        val now = java.time.Instant.parse("2026-05-10T12:00:00Z").toEpochMilli()
        val delay = millisUntilNextLocalDay(now, zone)
        val nextLocal = java.time.Instant.ofEpochMilli(now + delay).atZone(zone)
        assertEquals(LocalDate.of(2026, 5, 11), nextLocal.toLocalDate())
        assertEquals(0, nextLocal.toLocalTime().hour)
        assertEquals(0, nextLocal.toLocalTime().minute)
        assertTrue(delay > 0L)
    }

    @Test
    fun `empty repository yields no committed work`() = runBlocking {
        val now = millis(LocalDate.of(2026, 5, 10), 12)

        val report = reportFor(emptyList(), now)

        assertEquals(0, report.committed)
        assertEquals(0, report.completed)
        assertEquals(0, report.open)
        assertFalse(report.hasCommittedWork)
        assertEquals(0.0, report.completionRate, 0.0)
        assertEquals(7, report.dailyCompletions.size)
        assertTrue(report.dailyCompletions.all { it.count == 0 })
        assertEquals(0, report.completedLast7Days)
        assertTrue(report.recentCompleted.isEmpty())
        assertEquals(now, report.generatedAt)
    }

    @Test
    fun `daily completions cover the last seven local days and recent list is newest first`() = runBlocking {
        val today = LocalDate.of(2026, 5, 10)
        val now = millis(today, 18)
        val cards = listOf(
            card("today", CardKind.INTENTION, completed = true, completedAt = millis(today, 9), body = "Go home"),
            card("yesterday", CardKind.TASK, completed = true, completedAt = millis(today.minusDays(1), 9), title = "Pay rent"),
            card("sixdays", CardKind.LEARNING, completed = true, completedAt = millis(today.minusDays(6), 9)),
            card("seventh", CardKind.INTENTION, completed = true, completedAt = millis(today.minusDays(7), 9)),
            card("nodate", CardKind.TASK, completed = true, completedAt = null),
            card("open", CardKind.TASK),
        )

        val report = reportFor(cards, now)

        assertEquals(6, report.committed)
        assertEquals(5, report.completed)
        assertEquals(1, report.open)
        assertEquals(7, report.dailyCompletions.size)
        assertEquals(today.minusDays(6).toEpochDay(), report.dailyCompletions.first().epochDay)
        assertEquals(today.toEpochDay(), report.dailyCompletions.last().epochDay)
        val counts = report.dailyCompletions.associate { it.epochDay to it.count }
        assertEquals(1, counts[today.toEpochDay()])
        assertEquals(1, counts[today.minusDays(1).toEpochDay()])
        assertEquals(1, counts[today.minusDays(6).toEpochDay()])
        assertEquals(3, report.dailyCompletions.sumOf { it.count })
        assertEquals(3, report.completedLast7Days)

        assertEquals(listOf("today", "yesterday", "sixdays", "seventh"), report.recentCompleted.map { it.id })
        assertEquals("Go home", report.recentCompleted[0].label)
        assertEquals("Pay rent", report.recentCompleted[1].label)
        assertEquals(CardKind.INTENTION, report.recentCompleted[0].kind)
        assertTrue(report.recentCompleted.zipWithNext().all { (a, b) -> a.completedAt >= b.completedAt })
    }

    @Test
    fun `recent labels use title then document text then table text then untitled and cap at six`() = runBlocking {
        val today = LocalDate.of(2026, 5, 10)
        val now = millis(today, 18)
        val documentBody = CardDocumentCodec.encode(
            CardDocument(
                blocks = listOf(
                    DocumentBlock(type = DocumentBlockType.PARAGRAPH, text = "First document paragraph"),
                ),
            ),
        )
        val tableBody = CardDocumentCodec.encode(
            CardDocument(
                blocks = listOf(
                    DocumentBlock(
                        type = DocumentBlockType.TABLE,
                        rows = listOf(listOf("Cell A", "Cell B")),
                    ),
                ),
            ),
        )
        val cards = listOf(
            card("title", CardKind.TASK, completed = true, completedAt = now - 1_000, title = " Title wins ", body = "Body loses"),
            card("doc", CardKind.LEARNING, completed = true, completedAt = now - 2_000, body = documentBody),
            card("table", CardKind.LEARNING, completed = true, completedAt = now - 3_000, body = tableBody),
            card("blank", CardKind.INTENTION, completed = true, completedAt = now - 4_000, body = ""),
            card("legacy", CardKind.INTENTION, completed = true, completedAt = now - 5_000, body = "# Heading\nSome text"),
            card("extra1", CardKind.TASK, completed = true, completedAt = now - 6_000, body = "Extra one"),
            card("extra2", CardKind.TASK, completed = true, completedAt = now - 7_000, body = "Extra two"),
        )

        val report = reportFor(cards, now)

        assertEquals(6, report.recentCompleted.size)
        assertEquals(listOf("title", "doc", "table", "blank", "legacy", "extra1"), report.recentCompleted.map { it.id })
        assertEquals("Title wins", report.recentCompleted[0].label)
        assertEquals("First document paragraph", report.recentCompleted[1].label)
        assertEquals("Cell A Cell B", report.recentCompleted[2].label)
        assertEquals("Untitled", report.recentCompleted[3].label)
        assertEquals("Heading", report.recentCompleted[4].label)
        assertEquals(CardKind.TASK, report.recentCompleted[0].kind)
        assertTrue(report.completedLast7Days >= 6)
    }
}
