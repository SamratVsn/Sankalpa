package com.samratvsn.sankalpa.domain.model

data class ProgressReport(
    val committed: Int,
    val completed: Int,
    val completionRate: Double,
    val totalActive: Int,
    val bucketCounts: Map<IntentionBucket, Int>,
    val completedLast7Days: Int,
    val generatedAt: Long,
) {
    companion object {
        val EMPTY = ProgressReport(
            committed = 0,
            completed = 0,
            completionRate = 0.0,
            totalActive = 0,
            bucketCounts = IntentionBucket.entries.associateWith { 0 },
            completedLast7Days = 0,
            generatedAt = 0L,
        )
    }
}
