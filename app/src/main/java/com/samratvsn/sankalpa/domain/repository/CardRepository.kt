package com.samratvsn.sankalpa.domain.repository

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import kotlinx.coroutines.flow.Flow

interface CardRepository {
    fun observeActiveCards(): Flow<List<Card>>
    fun observeCardsByKind(kind: CardKind): Flow<List<Card>>
    fun observeCardsForYear(year: Int): Flow<List<Card>>
    fun observeAllActive(): Flow<List<Card>>
    suspend fun getById(id: String): Card?
    suspend fun upsert(card: Card)

    suspend fun setCompleted(id: String, completed: Boolean)

    /** Atomically flips completion and bumps updatedAt/syncStatus in one write. */
    suspend fun toggleCompleted(id: String)
    suspend fun softDelete(id: String)
    suspend fun pendingForSync(limit: Int): List<Card>

    /**
     * Marks a snapshot SYNCED only where the row's updatedAt still equals the snapshot's.
     * Returns the number of rows marked.
     */
    suspend fun markSynced(snapshot: List<Card>): Int

    /** LWW merge: never overwrites an unsynced local edit. */
    suspend fun applyRemote(remote: List<Card>)
}
