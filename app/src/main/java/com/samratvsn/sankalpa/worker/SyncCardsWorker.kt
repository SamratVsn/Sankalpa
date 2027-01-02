package com.samratvsn.sankalpa.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.samratvsn.sankalpa.BuildConfig
import com.samratvsn.sankalpa.data.local.settings.ThemePreferences
import com.samratvsn.sankalpa.data.remote.CardRemoteDataSource
import com.samratvsn.sankalpa.data.remote.toDomain
import com.samratvsn.sankalpa.data.remote.toDto
import com.samratvsn.sankalpa.domain.repository.CardRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CancellationException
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
        fun themePreferences(): ThemePreferences
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!BuildConfig.SYNC_ENABLED) return@withContext Result.success()

        val userId = inputData.getString(KEY_USER_ID) ?: return@withContext Result.failure(
            workDataOf(KEY_ERROR to "missing_user_id"),
        )
        val entryPoint = EntryPointAccessors.fromApplication(applicationContext, SyncEntryPoint::class.java)
        val repository = entryPoint.cardRepository()
        val remote = entryPoint.cardRemoteDataSource()
        val preferences = entryPoint.themePreferences()
        val lastPulledAt = maxOf(
            inputData.getLong(KEY_LAST_PULLED_AT, 0L),
            preferences.syncLastPulledAt(userId),
        )

        try {
            // Push: upload pending pages; mark SYNCED only when updatedAt still matches each snapshot.
            var pagesPushed = 0
            while (pagesPushed < MAX_PUSH_PAGES) {
                val pending = repository.pendingForSync(PUSH_LIMIT)
                if (pending.isEmpty()) break
                remote.pushCards(userId, pending.map { it.toDto(userId) })
                val marked = repository.markSynced(pending)
                pagesPushed++
                if (marked == 0) break
            }
            // Pull: LWW merge that preserves unsynced local edits, then persist the per-user cursor.
            val remoteKeys = remote.pullCards(userId, lastPulledAt)
            if (remoteKeys.isNotEmpty()) {
                val remoteCards = remoteKeys.map { it.toDomain() }
                repository.applyRemote(remoteCards)
                val newestRemote = remoteCards.maxOf { it.updatedAt }
                if (newestRemote > lastPulledAt) {
                    preferences.setSyncLastPulledAt(userId, newestRemote)
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ClientRequestException) {
            val status = e.response.status.value
            if (status == 401 || status == 403) {
                // Auth failures will not recover on retry; stop and let the user sign in again.
                Result.failure(workDataOf(KEY_ERROR to ERROR_AUTH))
            } else {
                retryOrFail(e)
            }
        } catch (e: Exception) {
            retryOrFail(e)
        }
    }

    private fun retryOrFail(e: Exception): Result = when {
        e is CancellationException -> throw e
        runAttemptCount >= MAX_RETRIES -> Result.failure()
        else -> Result.retry()
    }

    companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_LAST_PULLED_AT = "last_pulled_at"
        const val KEY_ERROR = "error"
        const val ERROR_AUTH = "auth"
        private const val PUSH_LIMIT = 100
        private const val MAX_PUSH_PAGES = 50
        private const val MAX_RETRIES = 5
    }
}
