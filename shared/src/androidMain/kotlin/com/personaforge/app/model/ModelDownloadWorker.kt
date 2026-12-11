package com.personaforge.app.model

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.personaforge.core.model.ModelCatalog

class ModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_MODEL_ID) ?: return Result.failure()
        val spec = ModelCatalog.byId(id) ?: return Result.failure()
        val manager = ModelWorkerDependencies.manager ?: return Result.failure()
        setForeground(ModelNotifications.progress(applicationContext, spec.name, 0))
        return when (manager.install(spec)) {
            is InstallResult.Installed -> Result.success()
            is InstallResult.NotEnoughSpace -> Result.failure()
            is InstallResult.ChecksumMismatch -> Result.failure()
            is InstallResult.DownloadFailed -> Result.retry()
        }
    }

    companion object {
        const val KEY_MODEL_ID = "model-id"

        fun enqueue(context: Context, modelId: String) {
            val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
                .setInputData(workDataOf(KEY_MODEL_ID to modelId))
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("model-$modelId", ExistingWorkPolicy.KEEP, request)
        }
    }
}

object ModelWorkerDependencies {
    var manager: ModelManager? = null
}
