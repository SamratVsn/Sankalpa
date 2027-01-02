package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardDocumentCodec
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CompletedWorkItem
import com.samratvsn.sankalpa.domain.model.DailyCompletion
import com.samratvsn.sankalpa.domain.model.KindProgress
import com.samratvsn.sankalpa.domain.model.ProgressReport
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.model.isCommittedWork
import com.samratvsn.sankalpa.domain.repository.CardRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** Reactively derives the Progress report from cards. No Progress table exists. */
class ObserveProgressReportUseCase @Inject constructor(
    private val cardRepository: CardRepository,
    private val timeProvider: TimeProvider,
) {
    operator fun invoke(): Flow<ProgressReport> =
        cardRepository.observeAllActive().combine(dayTicker()) { cards, _ ->
            buildReport(cards)
        }

    /** Re-emits at local midnight so "today", the 7-day window, and dates stay current. */
    private fun dayTicker(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(millisUntilNextLocalDay(timeProvider.nowMillis(), ZoneId.systemDefault()))
        }
    }

    private fun buildReport(cards: List<Card>): ProgressReport {
        val now = timeProvider.nowMillis()
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

        val committedCards = cards.filter { it.isCommittedWork }
        val completedCards = committedCards.filter { it.isCompleted }

        val kindBreakdown = COMMITTED_KINDS.associateWith { kind ->
            val ofKind = committedCards.filter { it.kind == kind }
            KindProgress(
                committed = ofKind.size,
                completed = ofKind.count { it.isCompleted },
            )
        }

        val completedPerDay = completedCards
            .mapNotNull { it.completedAt }
            .groupingBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            .eachCount()

        val lastSevenDays = (6L downTo 0L).map { offset -> today.minusDays(offset) }
        val dailyCompletions = lastSevenDays.map { day ->
            DailyCompletion(epochDay = day.toEpochDay(), count = completedPerDay[day] ?: 0)
        }

        val weekStart = today.minusDays(6)
        val completedInWindow = completedCards.count { card ->
            val completedAt = card.completedAt ?: return@count false
            val day = Instant.ofEpochMilli(completedAt).atZone(zone).toLocalDate()
            !day.isBefore(weekStart) && !day.isAfter(today)
        }

        val recentCompleted = completedCards
            .filter { it.completedAt != null }
            .sortedByDescending { it.completedAt }
            .take(RECENT_LIMIT)
            .map { card ->
                CompletedWorkItem(
                    id = card.id,
                    label = workItemLabel(card),
                    kind = card.kind,
                    completedAt = card.completedAt ?: 0L,
                )
            }

        val completed = completedCards.size
        return ProgressReport(
            committed = committedCards.size,
            completed = completed,
            completionRate = if (committedCards.isEmpty()) 0.0 else completed.toDouble() / committedCards.size,
            totalActive = cards.size,
            kindBreakdown = kindBreakdown,
            dailyCompletions = dailyCompletions,
            recentCompleted = recentCompleted,
            completedLast7Days = completedInWindow,
            generatedAt = now,
        )
    }

    private fun workItemLabel(card: Card): String {
        val title = card.title?.trim().orEmpty()
        if (title.isNotEmpty()) return title
        val document = CardDocumentCodec.decodeOrLegacy(card.body)
        val blockText = document.blocks.firstOrNull { it.text.isNotBlank() }?.text?.trim().orEmpty()
        if (blockText.isNotEmpty()) return blockText
        val tableText = document.blocks
            .firstOrNull { block -> block.rows.any { row -> row.any { it.isNotBlank() } } }
            ?.rows
            ?.firstOrNull { row -> row.any { it.isNotBlank() } }
            ?.joinToString(" ") { it.trim() }
            .orEmpty()
        return tableText.ifBlank { "Untitled" }
    }

    private companion object {
        const val RECENT_LIMIT = 6
        val COMMITTED_KINDS = listOf(CardKind.INTENTION, CardKind.TASK, CardKind.LEARNING)
    }
}

internal fun millisUntilNextLocalDay(nowMillis: Long, zone: ZoneId): Long {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val nextDayStart = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return (nextDayStart - nowMillis).coerceAtLeast(1L)
}
