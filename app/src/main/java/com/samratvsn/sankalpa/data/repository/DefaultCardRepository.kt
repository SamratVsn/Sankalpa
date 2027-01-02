package com.samratvsn.sankalpa.data.repository

import androidx.room.withTransaction
import com.samratvsn.sankalpa.data.local.SankalpaDatabase
import com.samratvsn.sankalpa.data.local.card.CardDao
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultCardRepository @Inject constructor(
    private val database: SankalpaDatabase,
    private val cardDao: CardDao,
    private val timeProvider: TimeProvider,
) : CardRepository {

    override fun observeActiveCards(): Flow<List<Card>> =
        cardDao.observeActiveCards().map { rows -> rows.map { it.toDomain() } }

    override fun observeCardsByKind(kind: CardKind): Flow<List<Card>> =
        cardDao.observeCardsByKind(kind.name).map { rows -> rows.map { it.toDomain() } }

    override fun observeCardsForYear(year: Int): Flow<List<Card>> =
        cardDao.observeCardsForYear(year).map { rows -> rows.map { it.toDomain() } }

    override fun observeAllActive(): Flow<List<Card>> =
        cardDao.observeAllActive().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getById(id: String): Card? = cardDao.getById(id)?.toDomain()

    override suspend fun upsert(card: Card) {
        cardDao.upsert(card.toEntity())
    }

    override suspend fun setCompleted(id: String, completed: Boolean) {
        val now = timeProvider.nowMillis()
        cardDao.setCompleted(
            id = id,
            completed = completed,
            completedAt = if (completed) now else null,
            now = now,
        )
    }

    override suspend fun toggleCompleted(id: String) {
        cardDao.toggleCompleted(id = id, now = timeProvider.nowMillis())
    }

    override suspend fun softDelete(id: String) {
        cardDao.softDelete(id = id, now = timeProvider.nowMillis(), markPending = true)
    }

    override suspend fun pendingForSync(limit: Int): List<Card> =
        cardDao.pendingForSync(limit).map { it.toDomain() }

    override suspend fun markSynced(snapshot: List<Card>): Int {
        val now = timeProvider.nowMillis()
        return database.withTransaction {
            snapshot.sumOf { card ->
                cardDao.markSynced(
                    id = card.id,
                    expectedUpdatedAt = card.updatedAt,
                    syncedAt = now,
                )
            }
        }
    }

    override suspend fun applyRemote(remote: List<Card>) {
        database.withTransaction {
            for (incoming in remote) {
                val local = cardDao.getById(incoming.id)
                val shouldApply = local == null ||
                    (local.syncStatus == SyncStatus.SYNCED.name && incoming.updatedAt > local.updatedAt)
                if (shouldApply) {
                    cardDao.upsert(incoming.copy(syncStatus = SyncStatus.SYNCED).toEntity())
                }
            }
        }
    }
}
