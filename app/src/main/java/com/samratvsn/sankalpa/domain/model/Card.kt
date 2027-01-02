package com.samratvsn.sankalpa.domain.model

enum class CardKind { INTENTION, YEARLY, EVENT, TASK, LEARNING }

enum class IntentionBucket { DO, FOLLOW_UP, EXPLORE, REMEMBER }

enum class CardSource { MANUAL, IMPORTED, AI, MCP }

enum class SyncStatus { PENDING, SYNCED, PENDING_DELETE }

/** Priority applies to TASK (Todo) items only; Cards ignore it. */
enum class TodoPriority { LOW, MEDIUM, HIGH }

data class Card(
    val id: String,
    val title: String?,
    val body: String,
    val kind: CardKind,
    val bucket: IntentionBucket,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val peopleMet: List<String>,
    val tags: List<String>,
    val dueAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val source: CardSource,
    val syncStatus: SyncStatus,
    val isDeleted: Boolean,
    val priority: TodoPriority = TodoPriority.MEDIUM,
) {
    val year: Int get() = yearOf(createdAt)
    val isTodo: Boolean get() = kind == CardKind.TASK
}

/** Domains accepted as "committed" work in the Progress report. EVENTS/YEARLY are reference cards. */
val Card.isCommittedWork: Boolean
    get() = kind == CardKind.INTENTION || kind == CardKind.TASK || kind == CardKind.LEARNING
