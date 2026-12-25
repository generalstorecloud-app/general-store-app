package com.example.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.remote.FirestoreSyncClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val user = Firebase.auth.currentUser ?: return Result.success()
        val dao = AppDatabase.getInstance(applicationContext).storeDao()
        val syncClient = FirestoreSyncClient(applicationContext)
        val prefs = AppPreferences(applicationContext)

        val pending = dao.getPendingSyncItems(user.uid)
        if (pending.isEmpty()) return Result.success()

        var anyFailed = false
        for (item in pending) {
            val res = syncClient.pushQueuedChange(
                userId = item.userId,
                entityType = item.entityType,
                entityId = item.entityId,
                operation = item.operation,
                payloadJson = item.payloadJson
            )
            if (res.isSuccess) {
                dao.deleteSyncItem(item.id)
            } else {
                anyFailed = true
                val nextRetries = item.retryCount + 1
                dao.updateSyncItem(
                    item.copy(
                        status = if (nextRetries >= 5) "FAILED" else "PENDING",
                        retryCount = nextRetries,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                Log.w("SyncWorker", "Deferred sync for ${item.entityType}/${item.entityId}, retry=$nextRetries")
            }
        }

        prefs.setLastSyncAt(System.currentTimeMillis())
        return if (anyFailed && runAttemptCount < 3) Result.retry() else Result.success()
    }
}

object SyncScheduler {
    private const val ONE_TIME_WORK = "general_store_sync_once"
    private const val PERIODIC_WORK = "general_store_sync_periodic"

    private fun networkConstraints() = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun enqueueImmediate(context: Context) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(networkConstraints())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(ONE_TIME_WORK, ExistingWorkPolicy.KEEP, request)
    }

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(networkConstraints())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
