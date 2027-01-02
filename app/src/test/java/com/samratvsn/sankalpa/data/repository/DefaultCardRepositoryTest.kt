package com.samratvsn.sankalpa.data.repository

import androidx.room.Room
import com.samratvsn.sankalpa.data.local.SankalpaDatabase
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.SyncStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DefaultCardRepositoryTest {

    private lateinit var db: SankalpaDatabase
    private lateinit var repository: DefaultCardRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), SankalpaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DefaultCardRepository(db, db.cardDao()) { FAKE_NOW }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun card(
        id: String,
        updatedAt: Long,
        syncStatus: SyncStatus = SyncStatus.PENDING,
        isDeleted: Boolean = false,
        body: String = "body-$id",
    ) = Card(
        id = id,
        title = null,
        body = body,
        kind = CardKind.INTENTION,
        bucket = IntentionBucket.DO,
        isCompleted = false,
        completedAt = null,
        peopleMet = emptyList(),
        tags = emptyList(),
        dueAt = null,
        createdAt = updatedAt,
        updatedAt = updatedAt,
        source = CardSource.MANUAL,
        syncStatus = syncStatus,
        isDeleted = isDeleted,
    )

    @Test
    fun `markSynced only updates rows whose updatedAt still matches snapshot`() = runBlocking {
        repository.upsert(card("a", 100))
        repository.upsert(card("b", 100))
        // Row "b" is edited after the snapshot was taken.
        repository.upsert(card("b", 150, body = "newer-edit"))

        val snapshot = listOf(card("a", 100), card("b", 100))
        val marked = repository.markSynced(snapshot)
        assertEquals(1, marked)
        assertEquals(SyncStatus.SYNCED, repository.getById("a")!!.syncStatus)
        assertEquals(SyncStatus.PENDING, repository.getById("b")!!.syncStatus)
    }

    @Test
    fun `applyRemote merges LWW but preserves unsynced local edits and newer local synced rows`() = runBlocking {
        repository.upsert(card("local-pending", 100, syncStatus = SyncStatus.PENDING, body = "local"))
        repository.upsert(card("local-newer", 300, syncStatus = SyncStatus.SYNCED, body = "local-newer"))
        repository.upsert(card("local-older", 100, syncStatus = SyncStatus.SYNCED, body = "local-older"))

        repository.applyRemote(
            listOf(
                card("local-pending", 500, syncStatus = SyncStatus.SYNCED, body = "remote"),
                card("local-newer", 200, syncStatus = SyncStatus.SYNCED, body = "remote"),
                card("local-older", 400, syncStatus = SyncStatus.SYNCED, body = "remote"),
                card("remote-only", 250, syncStatus = SyncStatus.SYNCED, body = "remote-only"),
            ),
        )

        assertEquals("local", repository.getById("local-pending")!!.body)
        assertEquals("local-newer", repository.getById("local-newer")!!.body)
        assertEquals("remote", repository.getById("local-older")!!.body)
        assertEquals(SyncStatus.SYNCED, repository.getById("local-older")!!.syncStatus)
        assertEquals("remote-only", repository.getById("remote-only")!!.body)
    }

    @Test
    fun `setCompleted bumps updatedAt marks pending and soft delete is tombstoned`() = runBlocking {
        repository.upsert(card("a", 100))
        repository.setCompleted("a", true)
        val completed = repository.getById("a")!!
        assertEquals(true, completed.isCompleted)
        assertEquals(FAKE_NOW, completed.completedAt)
        assertEquals(FAKE_NOW, completed.updatedAt)
        assertEquals(SyncStatus.PENDING, completed.syncStatus)

        repository.softDelete("a")
        assertEquals(SyncStatus.PENDING_DELETE, repository.getById("a")!!.syncStatus)
        assertEquals(emptyList<Card>(), repository.observeActiveCards().first())
    }

    @Test
    fun `toggleCompleted flips the stored row without needing a snapshot`() = runBlocking {
        repository.upsert(card("a", 100))
        repository.toggleCompleted("a")
        val completed = repository.getById("a")!!
        assertEquals(true, completed.isCompleted)
        assertEquals(FAKE_NOW, completed.completedAt)
        assertEquals(FAKE_NOW, completed.updatedAt)
        assertEquals(SyncStatus.PENDING, completed.syncStatus)

        repository.toggleCompleted("a")
        val reopened = repository.getById("a")!!
        assertEquals(false, reopened.isCompleted)
        assertEquals(null, reopened.completedAt)
        assertEquals(FAKE_NOW, reopened.updatedAt)
    }

    private companion object {
        const val FAKE_NOW = 1_000L
    }
}
