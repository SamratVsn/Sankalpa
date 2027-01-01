package com.samratvsn.sankalpa.data.local

import androidx.room.Room
import com.samratvsn.sankalpa.data.local.vault.VaultDao
import com.samratvsn.sankalpa.data.local.vault.VaultItemEntity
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
class VaultDaoTest {

    private lateinit var db: SankalpaVaultDatabase
    private lateinit var dao: VaultDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), SankalpaVaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.vaultDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun item(id: String, updatedAt: Long) = VaultItemEntity(
        id = id,
        ciphertext = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17),
        iv = ByteArray(12) { it.toByte() },
        version = 1,
        createdAt = updatedAt,
        updatedAt = updatedAt,
        isDeleted = false,
    )

    @Test
    fun `upsert stores blob fields losslessly and orders newest first`() = runBlocking {
        dao.upsert(item("a", 100))
        dao.upsert(item("b", 200))
        val rows = dao.getActiveItems()
        assertEquals(listOf("b", "a"), rows.map { it.id })
        val stored = dao.getById("a")!!
        assertTrue(stored.ciphertext.contentEquals(item("a", 100).ciphertext))
        assertTrue(stored.iv.contentEquals(item("a", 100).iv))
        assertEquals(1, stored.version)
        assertEquals(2, dao.observeActiveItems().first().size)
    }

    @Test
    fun `delete tombstones then purge removes row`() = runBlocking {
        dao.upsert(item("a", 100))
        dao.softDelete("a", now = 300)
        assertTrue(dao.getActiveItems().isEmpty())
        assertEquals(300L, dao.getById("a")!!.updatedAt)
        dao.purgeDeleted()
        assertNull(dao.getById("a"))
    }
}
