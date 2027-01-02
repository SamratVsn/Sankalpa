package com.samratvsn.sankalpa.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class SyncState {
    IDLE,
    QUEUED,
    RUNNING,
    SUCCEEDED,
    FAILED,
}

/** Enqueues and observes the Card-only [SyncCardsWorker]. Never references Vault classes. */
@Singleton
class SyncScheduler @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val context: Context = context

    fun requestSync(userId: String) {
        val request = OneTimeWorkRequestBuilder<SyncCardsWorker>()
            .setInputData(workDataOf(SyncCardsWorker.KEY_USER_ID to userId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    fun observeState(): Flow<SyncState> =
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(WORK_NAME)
            .map { infos -> infos.lastOrNull()?.state.toSyncState() }

    private fun WorkInfo.State?.toSyncState(): SyncState = when (this) {
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> SyncState.QUEUED
        WorkInfo.State.RUNNING -> SyncState.RUNNING
        WorkInfo.State.SUCCEEDED -> SyncState.SUCCEEDED
        WorkInfo.State.FAILED -> SyncState.FAILED
        WorkInfo.State.CANCELLED, null -> SyncState.IDLE
    }

    companion object {
        const val WORK_NAME = "sankalpa-card-sync"
    }
}
