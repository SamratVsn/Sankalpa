package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.ProgressReport
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.model.isCommittedWork
import com.samratvsn.sankalpa.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Reactively derives the Progress report from cards. No Progress table exists. */
class ObserveProgressReportUseCase @Inject constructor(
    private val cardRepository: CardRepository,
    private val timeProvider: TimeProvider,
) {
    operator fun invoke(): Flow<ProgressReport> =
        cardRepository.observeAllActive().map { cards -> buildReport(cards) }

    private fun buildReport(cards: List<Card>): ProgressReport {
        val now = timeProvider.nowMillis()
        val committedCards = cards.filter { it.isCommittedWork }
        val completed = committedCards.count { it.isCompleted }
        val weekAgo = now - SEVEN_DAYS_MILLIS
        val bucketCounts = IntentionBucket.entries.associateWith { bucket ->
            cards.count { it.bucket == bucket }
        }
        return ProgressReport(
            committed = committedCards.size,
            completed = completed,
            completionRate = if (committedCards.isEmpty()) 0.0 else completed.toDouble() / committedCards.size,
            totalActive = cards.size,
            bucketCounts = bucketCounts,
            completedLast7Days = committedCards.count {
                it.isCompleted && it.completedAt != null && it.completedAt >= weekAgo
            },
            generatedAt = now,
        )
    }

    private companion object {
        const val SEVEN_DAYS_MILLIS = 7L * 24 * 60 * 60 * 1000
    }
}
