package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CardSource
import com.samratvsn.sankalpa.domain.model.IdProvider
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.SyncStatus
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardUseCasesTest {

    private class FakeCardRepository : CardRepository {
        val saved = mutableListOf<Card>()
        override fun observeActiveCards(): Flow<List<Card>> = emptyFlow()
        override fun observeCardsByKind(kind: CardKind): Flow<List<Card>> = emptyFlow()
        override fun observeCardsForYear(year: Int): Flow<List<Card>> = emptyFlow()
        override fun observeAllActive(): Flow<List<Card>> = emptyFlow()
        override suspend fun getById(id: String): Card? = saved.firstOrNull { it.id == id }
        override suspend fun upsert(card: Card) {
            saved.removeAll { it.id == card.id }
            saved.add(card)
        }
        override suspend fun setCompleted(id: String, completed: Boolean) = Unit
        override suspend fun toggleCompleted(id: String) {
            val index = saved.indexOfFirst { it.id == id }
            if (index >= 0) {
                val current = saved[index]
                saved[index] = current.copy(
                    isCompleted = !current.isCompleted,
                    completedAt = if (current.isCompleted) null else 900L,
                    updatedAt = 900L,
                    syncStatus = SyncStatus.PENDING,
                )
            }
        }
        override suspend fun softDelete(id: String) = Unit
        override suspend fun pendingForSync(limit: Int): List<Card> = emptyList()
        override suspend fun markSynced(snapshot: List<Card>): Int = 0
        override suspend fun applyRemote(remote: List<Card>) = Unit
    }

    private val repository = FakeCardRepository()
    private val create = CreateStructuredCardUseCase(
        cardRepository = repository,
        timeProvider = TimeProvider { 1_000L },
        idProvider = IdProvider { "card-1" },
    )
    private val update = UpdateCardUseCase(
        cardRepository = repository,
        timeProvider = TimeProvider { 2_000L },
    )

    @Test
    fun `todo requires title and stores title as body when details are empty`() = runBlocking {
        val missingTitle = create(title = "  ", body = "", kind = CardKind.TASK)
        assertNull(missingTitle)

        val todo = create(
            title = "Pay rent",
            body = "",
            kind = CardKind.TASK,
            dueAt = 123_456L,
            priority = TodoPriority.HIGH,
        )
        assertEquals("card-1", todo?.id)
        assertEquals("Pay rent", todo?.title)
        assertEquals("Pay rent", todo?.body)
        assertEquals(TodoPriority.HIGH, todo?.priority)
        assertEquals(123_456L, todo?.dueAt)
        assertEquals(1, repository.saved.size)
    }

    @Test
    fun `card requires body and ignores task-only fields`() = runBlocking {
        assertNull(create(title = "Title only", body = " ", kind = CardKind.LEARNING))

        val card = create(
            title = "",
            body = "A learning note",
            kind = CardKind.LEARNING,
            dueAt = 999L,
            priority = TodoPriority.HIGH,
        )
        assertNull(card?.title)
        assertEquals("A learning note", card?.body)
        assertEquals(TodoPriority.MEDIUM, card?.priority)
        assertNull(card?.dueAt)
    }

    @Test
    fun `restore undeletes and bumps updated time for sync`() = runBlocking {
        val deleted = Card(
            id = "deleted-1",
            title = null,
            body = "Bring back",
            kind = CardKind.INTENTION,
            bucket = IntentionBucket.DO,
            isCompleted = false,
            completedAt = null,
            peopleMet = emptyList(),
            tags = emptyList(),
            dueAt = null,
            createdAt = 100L,
            updatedAt = 200L,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.PENDING_DELETE,
            isDeleted = true,
        )

        RestoreCardUseCase(repository, TimeProvider { 5_000L })(deleted)

        val restored = repository.saved.single()
        assertEquals(false, restored.isDeleted)
        assertEquals(SyncStatus.PENDING, restored.syncStatus)
        assertEquals(5_000L, restored.updatedAt)
        assertEquals(100L, restored.createdAt)
    }

    @Test
    fun `toggle completion flips the current card state`() = runBlocking {
        val open = Card(
            id = "todo-1",
            title = "Pay rent",
            body = "Pay rent",
            kind = CardKind.TASK,
            bucket = IntentionBucket.DO,
            isCompleted = false,
            completedAt = null,
            peopleMet = emptyList(),
            tags = emptyList(),
            dueAt = null,
            createdAt = 100L,
            updatedAt = 100L,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.SYNCED,
            isDeleted = false,
        )
        repository.upsert(open)

        ToggleCardCompletionUseCase(repository)(open)
        val completed = repository.saved.single()
        assertEquals(true, completed.isCompleted)
        assertEquals(900L, completed.completedAt)
        assertEquals(SyncStatus.PENDING, completed.syncStatus)

        ToggleCardCompletionUseCase(repository)(completed)
        val reopened = repository.saved.single()
        assertEquals(false, reopened.isCompleted)
        assertNull(reopened.completedAt)
        assertEquals(SyncStatus.PENDING, reopened.syncStatus)
    }

    @Test
    fun `intention cannot be created through structured card use case`() = runBlocking {
        assertNull(create(title = "x", body = "y", kind = CardKind.INTENTION))
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun `update todo preserves identity and bumps updated time and sync status`() = runBlocking {
        val original = Card(
            id = "todo-1",
            title = "Old",
            body = "Old",
            kind = CardKind.TASK,
            bucket = IntentionBucket.DO,
            isCompleted = false,
            completedAt = null,
            peopleMet = emptyList(),
            tags = listOf("home"),
            dueAt = null,
            createdAt = 500L,
            updatedAt = 600L,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.SYNCED,
            isDeleted = false,
            priority = TodoPriority.LOW,
        )

        val updated = update(
            original = original,
            title = "New",
            body = "",
            bucket = IntentionBucket.FOLLOW_UP,
            dueAt = 9_000L,
            priority = TodoPriority.HIGH,
        )
        assertEquals("todo-1", updated?.id)
        assertEquals(CardKind.TASK, updated?.kind)
        assertEquals(500L, updated?.createdAt)
        assertEquals(2_000L, updated?.updatedAt)
        assertEquals(SyncStatus.PENDING, updated?.syncStatus)
        assertEquals("New", updated?.title)
        assertEquals("New", updated?.body)
        assertEquals(TodoPriority.HIGH, updated?.priority)
        assertEquals(IntentionBucket.FOLLOW_UP, updated?.bucket)
        assertEquals(9_000L, updated?.dueAt)
        assertEquals(updated, repository.saved.single())
    }

    @Test
    fun `update card rejects blank body and clears due and priority`() = runBlocking {
        val original = Card(
            id = "card-1",
            title = "Note",
            body = "Body",
            kind = CardKind.EVENT,
            bucket = IntentionBucket.REMEMBER,
            isCompleted = false,
            completedAt = null,
            peopleMet = listOf("Asha"),
            tags = emptyList(),
            dueAt = 4_000L,
            createdAt = 100L,
            updatedAt = 200L,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.PENDING,
            isDeleted = false,
            priority = TodoPriority.HIGH,
        )

        assertNull(update(original = original, title = "Note", body = "  "))

        val updated = update(
            original = original,
            title = null,
            body = "Updated body",
            peopleMet = listOf(" Asha ", "", "Ravi"),
            dueAt = 4_000L,
            priority = TodoPriority.HIGH,
        )
        assertNull(updated?.title)
        assertEquals("Updated body", updated?.body)
        assertEquals(listOf("Asha", "Ravi"), updated?.peopleMet)
        assertNull(updated?.dueAt)
        assertEquals(TodoPriority.MEDIUM, updated?.priority)
        assertEquals(original.id, updated?.id)
    }

    @Test
    fun `update card can change kind and tags while preserving identity`() = runBlocking {
        val original = Card(
            id = "card-1",
            title = "Meetup",
            body = "Notes",
            kind = CardKind.EVENT,
            bucket = IntentionBucket.DO,
            isCompleted = false,
            completedAt = null,
            peopleMet = listOf("Asha"),
            tags = listOf("old"),
            dueAt = null,
            createdAt = 100L,
            updatedAt = 200L,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.SYNCED,
            isDeleted = false,
        )

        val updated = update(
            original = original,
            title = "Learning note",
            body = "What I learned",
            kind = CardKind.LEARNING,
            tags = listOf(" focus ", "", "focus"),
        )
        assertEquals("card-1", updated?.id)
        assertEquals(100L, updated?.createdAt)
        assertEquals(CardSource.MANUAL, updated?.source)
        assertEquals(CardKind.LEARNING, updated?.kind)
        assertEquals(listOf("focus"), updated?.tags)
        assertTrue(updated?.peopleMet.orEmpty().isEmpty())
        assertEquals(SyncStatus.PENDING, updated?.syncStatus)
    }

    @Test
    fun `update intention edits body and preserves identity bucket and source`() = runBlocking {
        val original = Card(
            id = "intention-1",
            title = null,
            body = "Go home",
            kind = CardKind.INTENTION,
            bucket = IntentionBucket.REMEMBER,
            isCompleted = false,
            completedAt = null,
            peopleMet = emptyList(),
            tags = listOf("home"),
            dueAt = null,
            createdAt = 100L,
            updatedAt = 200L,
            source = CardSource.MANUAL,
            syncStatus = SyncStatus.SYNCED,
            isDeleted = false,
        )

        val updated = update(
            original = original,
            title = original.title,
            body = "  Go home early  ",
            kind = CardKind.INTENTION,
        )
        assertEquals("intention-1", updated?.id)
        assertEquals(CardKind.INTENTION, updated?.kind)
        assertNull(updated?.title)
        assertEquals("Go home early", updated?.body)
        assertEquals(IntentionBucket.REMEMBER, updated?.bucket)
        assertEquals(listOf("home"), updated?.tags)
        assertEquals(100L, updated?.createdAt)
        assertEquals(2_000L, updated?.updatedAt)
        assertEquals(CardSource.MANUAL, updated?.source)
        assertEquals(SyncStatus.PENDING, updated?.syncStatus)
        assertEquals(updated, repository.saved.single())
    }
}
