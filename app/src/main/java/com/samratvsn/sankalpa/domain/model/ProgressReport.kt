package com.samratvsn.sankalpa.domain.model

/** Completion progress for one kind of committed work. */
data class KindProgress(
    val committed: Int = 0,
    val completed: Int = 0,
) {
    val open: Int get() = (committed - completed).coerceAtLeast(0)
    val rate: Float get() = if (committed == 0) 0f else completed.toFloat() / committed.toFloat()
}

/** Completions on one local calendar day ([epochDay] is [java.time.LocalDate.toEpochDay]). */
data class DailyCompletion(
    val epochDay: Long,
    val count: Int,
)

/** A finished item shown in the "Recently finished" ledger. */
data class CompletedWorkItem(
    val id: String,
    val label: String,
    val kind: CardKind,
    val completedAt: Long,
)

data class ProgressReport(
    val committed: Int,
    val completed: Int,
    val completionRate: Double,
    val totalActive: Int,
    /** Only committed kinds (`INTENTION`, `TASK`, `LEARNING`) are populated meaningfully. */
    val kindBreakdown: Map<CardKind, KindProgress>,
    /** Seven entries, oldest first, ending with the current local day. */
    val dailyCompletions: List<DailyCompletion>,
    /** Newest completed items first, capped to a short preview. */
    val recentCompleted: List<CompletedWorkItem>,
    val completedLast7Days: Int,
    val generatedAt: Long,
) {
    val open: Int get() = (committed - completed).coerceAtLeast(0)
    val hasCommittedWork: Boolean get() = committed > 0

    companion object {
        val EMPTY = ProgressReport(
            committed = 0,
            completed = 0,
            completionRate = 0.0,
            totalActive = 0,
            kindBreakdown = CardKind.entries.associateWith { KindProgress() },
            dailyCompletions = emptyList(),
            recentCompleted = emptyList(),
            completedLast7Days = 0,
            generatedAt = 0L,
        )
    }
}
