package com.app.localai.modeldownload

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.app.localai.domain.ai.LocalLlmManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ModelDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val llmManager: LocalLlmManager
) {
    private val workManager = WorkManager.getInstance(context)

    companion object {
        const val UNIQUE_WORK_NAME = "qwen_model_download"
    }

    fun ensureModelDownloaded(requireWifi: Boolean = true) {
        if (llmManager.isModelAvailable()) return

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (requireWifi) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresStorageNotLow(true)
            .build()

        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(constraints)
            .build()

        // The user chose to download on any network, so replace a request still waiting for Wi-Fi.
        // A partly downloaded file is resumed.
        val policy = if (requireWifi) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE
        workManager.enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
    }

    fun getDownloadWorkInfoLiveData(): LiveData<List<WorkInfo>> {
        return workManager.getWorkInfosForUniqueWorkLiveData(UNIQUE_WORK_NAME)
    }
}
