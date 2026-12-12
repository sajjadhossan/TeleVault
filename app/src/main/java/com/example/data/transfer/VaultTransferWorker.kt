package com.example.data.transfer

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf

/**
 * WorkManager worker ensuring opportunistic or deferred background transfer queues execute
 * even when the application process has been killed.
 */
class VaultTransferWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val UNIQUE_WORK_NAME = "televault_background_transfer_worker"
        const val KEY_TASK_ID = "task_id"

        fun enqueue(context: Context, taskId: String? = null) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val requestBuilder = OneTimeWorkRequestBuilder<VaultTransferWorker>()
                .setConstraints(constraints)

            if (taskId != null) {
                requestBuilder.setInputData(workDataOf(KEY_TASK_ID to taskId))
            }

            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                requestBuilder.build()
            )
        }
    }

    override suspend fun doWork(): Result {
        val targetTaskId = inputData.getString(KEY_TASK_ID)
        val transferManager = TransferManager.getInstance(applicationContext)

        return try {
            if (targetTaskId != null) {
                transferManager.processTaskDirectly(targetTaskId)
            } else {
                transferManager.processPendingQueue()
            }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }
}
