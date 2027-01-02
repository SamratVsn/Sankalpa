package com.samratvsn.sankalpa.data.local

import androidx.room.Room
import com.samratvsn.sankalpa.data.local.card.CardDao
import com.samratvsn.sankalpa.data.local.card.CardEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CardDaoTest {

    private lateinit var db: SankalpaDatabase
    private lateinit var dao: CardDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), SankalpaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.cardDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun card(
        id: String,
        createdAt: Long,
        kind: String = "INTENTION",
        syncStatus: String = "PENDING",
        isDeleted: Boolean = false,
        peopleMet: List<String> = emptyList(),
        isCompleted: Boolean = false,
        updatedAt: Long = createdAt,
    ) = CardEntity(
        id = id,
        title = null,
        body = "body-$id",
        kind = kind,
        bucket = "DO",
        isCompleted = isCompleted,
        completedAt = null,
        peopleMet = peopleMet,
        tags = listOf("t1", "t2"),
        dueAt = null,
        createdAt = createdAt,
        updatedAt = updatedAt,
        year = 2027,
        source = "MANUAL",
        syncStatus = syncStatus,
        isDeleted = isDeleted,
        syncedAt = null,
    )

    @Test
    fun `observe active cards hides soft deleted and sorts newest first`() = runBlocking {
        dao.upsert(card("a", 100))
        dao.upsert(card("b", 300))
        dao.upsert(card("c", 200, isDeleted = true))
        val active = dao.observeActiveCards().first()
        assertEquals(listOf("b", "a"), active.map { it.id })
    }

    @Test
    fun `converters round trip peopleMet and tags`() = runBlocking {
        dao.upsert(card("a", 100, kind = "EVENT", peopleMet = listOf("Asha", "Ravi, Jr")))
        val stored = dao.getById("a")!!
        assertEquals(listOf("Asha", "Ravi, Jr"), stored.peopleMet)
        assertEquals(listOf("t1", "t2"), stored.tags)
    }

    @Test
    fun `kind year and completion queries behave`() = runBlocking {
        dao.upsert(card("a", 100, kind = "TASK"))
        dao.upsert(card("b", 200, kind = "TASK"))
        dao.upsert(card("c", 300, kind = "EVENT"))
        assertEquals(setOf("a", "b"), dao.observeCardsByKind("TASK").first().map { it.id }.toSet())
        assertEquals(setOf("a", "b", "c"), dao.observeCardsForYear(2027).first().map { it.id }.toSet())
        assertTrue(dao.observeCardsForYear(2026).first().isEmpty())
        assertEquals(3, dao.observeAllActive().first().size)

        dao.setCompleted("a", completed = true, completedAt = 555L, now = 555L)
        val updated = dao.getById("a")!!
        assertTrue(updated.isCompleted)
        assertEquals(555L, updated.completedAt)
        assertEquals(555L, updated.updatedAt)
        assertEquals("PENDING", updated.syncStatus)
    }

    @Test
    fun `toggleCompleted flips atomically and clears completedAt when reopening`() = runBlocking {
        dao.upsert(card("a", 100))
        dao.toggleCompleted("a", now = 500L)
        val completed = dao.getById("a")!!
        assertTrue(completed.isCompleted)
        assertEquals(500L, completed.completedAt)
        assertEquals(500L, completed.updatedAt)
        assertEquals("PENDING", completed.syncStatus)

        dao.toggleCompleted("a", now = 700L)
        val reopened = dao.getById("a")!!
        assertEquals(false, reopened.isCompleted)
        assertNull(reopened.completedAt)
        assertEquals(700L, reopened.updatedAt)
        assertEquals("PENDING", reopened.syncStatus)
    }

    @Test
    fun `soft delete marks pending delete and hides row`() = runBlocking {
        dao.upsert(card("a", 100))
        dao.softDelete("a", now = 400L, markPending = true)
        assertTrue(dao.observeActiveCards().first().isEmpty())
        val deleted = dao.getById("a")!!
        assertTrue(deleted.isDeleted)
        assertEquals("PENDING_DELETE", deleted.syncStatus)
    }

    @Test
    fun `upsert persists an intention text edit without changing its identity`() = runBlocking {
        val original = card("a", 100)
        dao.upsert(original)
        dao.upsert(original.copy(body = "Go home early", updatedAt = 700L, syncStatus = "PENDING"))
        val stored = dao.getById("a")!!
        assertEquals("Go home early", stored.body)
        assertEquals("a", stored.id)
        assertEquals(100L, stored.createdAt)
        assertEquals("INTENTION", stored.kind)
        assertEquals("DO", stored.bucket)
        assertEquals(700L, stored.updatedAt)
        assertEquals("PENDING", stored.syncStatus)
    }

    @Test
    fun `pending sync excludes synced rows and markSynced guards on updatedAt`() = runBlocking {
        dao.upsert(card("a", 100, syncStatus = "PENDING", updatedAt = 100))
        dao.upsert(card("b", 200, syncStatus = "SYNCED", updatedAt = 200))
        dao.upsert(card("c", 300, syncStatus = "PENDING_DELETE", updatedAt = 300, isDeleted = true))

        val pending = dao.pendingForSync(10)
        assertEquals(listOf("a", "c"), pending.map { it.id })

        // Snapshot token mismatch (row changed after snapshot was taken) must not mark it synced.
        assertEquals(0, dao.markSynced(id = "a", expectedUpdatedAt = 99, syncedAt = 500))
        assertEquals("PENDING", dao.getById("a")!!.syncStatus)

        assertEquals(1, dao.markSynced(id = "a", expectedUpdatedAt = 100, syncedAt = 500))
        assertEquals("SYNCED", dao.getById("a")!!.syncStatus)
        assertEquals(500L, dao.getById("a")!!.syncedAt)
        assertNull(dao.getById("missing"))
    }
}
