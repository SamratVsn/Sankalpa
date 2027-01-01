package com.samratvsn.sankalpa.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.samratvsn.sankalpa.BuildConfig
import com.samratvsn.sankalpa.data.remote.CardRemoteDataSource
import com.samratvsn.sankalpa.data.remote.toDomain
import com.samratvsn.sankalpa.data.remote.toDto
import com.samratvsn.sankalpa.domain.repository.CardRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Card-only sync worker. Never references vault classes.
 * In Beta, BuildConfig.SYNC_ENABLED = false, so the worker completes immediately and is never enqueued.
 */
class SyncCardsWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SyncEntryPoint {
        fun cardRepository(): CardRepository
        fun cardRemoteDataSource(): CardRemoteDataSource
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!BuildConfig.SYNC_ENABLED) return@withContext Result.success()

        val userId = inputData.getString(KEY_USER_ID) ?: return@withContext Result.failure(
            workDataOf(KEY_ERROR to "missing_user_id"),
        )
        val entryPoint = EntryPointAccessors.fromApplication(applicationContext, SyncEntryPoint::class.java)
        val repository = entryPoint.cardRepository()
        val remote = entryPoint.cardRemoteDataSource()
        val lastPulledAt = inputData.getLong(KEY_LAST_PULLED_AT, 0L)

        try {
            // Push: snapshot -> upload -> mark SYNCED only when updatedAt still matches the snapshot.
            val pending = repository.pendingForSync(PUSH_LIMIT)
            if (pending.isNotEmpty()) {
                remote.pushCards(userId, pending.map { it.toDto(userId) })
                repository.markSynced(pending)
            }
            // Pull: LWW merge that preserves unsynced local edits.
            val remoteRows = remote.pullCards(userId, lastPulledAt)
            if (remoteRows.isNotEmpty()) {
                repository.applyRemote(remoteRows.map { it.toDomain() })
            }
            Result.success()
        } catch (e: Exception) {
            // Network/transient errors retry with WorkManager backoff; auth errors should stop retrying.
            if (runAttemptCount >= MAX_RETRIES) Result.failure() else Result.retry()
        }
    }

    companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_LAST_PULLED_AT = "last_pulled_at"
        const val KEY_ERROR = "error"
        private const val PUSH_LIMIT = 100
        private const val MAX_RETRIES = 5
    }
}
