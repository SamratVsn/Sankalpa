package com.samratvsn.sankalpa.data.local.card

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM cards WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeActiveCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE isDeleted = 0 AND kind = :kind ORDER BY createdAt DESC")
    fun observeCardsByKind(kind: String): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE isDeleted = 0 AND year = :year ORDER BY createdAt DESC")
    fun observeCardsForYear(year: Int): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE isDeleted = 0")
    fun observeAllActive(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun getById(id: String): CardEntity?

    @Upsert
    suspend fun upsert(card: CardEntity)

    @Upsert
    suspend fun upsertAll(cards: List<CardEntity>)

    @Query(
        "UPDATE cards SET isCompleted = :completed, completedAt = :completedAt, " +
            "updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id",
    )
    suspend fun setCompleted(id: String, completed: Boolean, completedAt: Long?, now: Long)

    /** Flips completion atomically from the current row value to avoid stale-snapshot races. */
    @Query(
        "UPDATE cards SET isCompleted = CASE WHEN isCompleted = 1 THEN 0 ELSE 1 END, " +
            "completedAt = CASE WHEN isCompleted = 1 THEN NULL ELSE :now END, " +
            "updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id",
    )
    suspend fun toggleCompleted(id: String, now: Long)

    @Query(
        "UPDATE cards SET isDeleted = 1, updatedAt = :now, " +
            "syncStatus = CASE WHEN :markPending THEN 'PENDING_DELETE' ELSE syncStatus END WHERE id = :id",
    )
    suspend fun softDelete(id: String, now: Long, markPending: Boolean)

    @Query("SELECT * FROM cards WHERE syncStatus != 'SYNCED' ORDER BY updatedAt ASC LIMIT :limit")
    suspend fun pendingForSync(limit: Int): List<CardEntity>

    /** Returns rows updated (0 if the row changed since the snapshot was taken). */
    @Query(
        "UPDATE cards SET syncStatus = 'SYNCED', syncedAt = :syncedAt " +
            "WHERE id = :id AND updatedAt = :expectedUpdatedAt",
    )
    suspend fun markSynced(id: String, expectedUpdatedAt: Long, syncedAt: Long): Int

    @Query("DELETE FROM cards WHERE isDeleted = 1 AND updatedAt < :cutoff")
    suspend fun purgeTombstonesBefore(cutoff: Long)
}
