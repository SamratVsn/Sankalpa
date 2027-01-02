package com.samratvsn.sankalpa.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Wire shape of a row in Supabase `public.cards`. Timestamps are ISO-8601 (timestamptz). */
@Serializable
data class CardDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String? = null,
    val body: String,
    val kind: String,
    val bucket: String,
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("people_met") val peopleMet: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    @SerialName("due_at") val dueAt: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    val source: String = "MANUAL",
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    val priority: String = "MEDIUM",
)
