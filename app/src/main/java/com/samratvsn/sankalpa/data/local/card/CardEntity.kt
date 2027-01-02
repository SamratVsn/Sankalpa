package com.samratvsn.sankalpa.data.local.card

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cards",
    indices = [
        Index("year"),
        Index("kind"),
        Index("bucket"),
        Index("syncStatus"),
        Index("updatedAt"),
    ],
)
data class CardEntity(
    @PrimaryKey val id: String,
    val title: String?,
    val body: String,
    val kind: String,
    val bucket: String,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val peopleMet: List<String>,
    val tags: List<String>,
    val dueAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val year: Int,
    val source: String,
    val syncStatus: String,
    val isDeleted: Boolean,
    val syncedAt: Long?,
    @ColumnInfo(defaultValue = "MEDIUM")
    val priority: String = "MEDIUM",
)
