package com.example.localai.modeldownload

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

@HiltWorker
class ModelDownloadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_PROGRESS = "progress_percent"
        const val KEY_DOWNLOADED_MB = "downloaded_mb"
        const val KEY_TOTAL_MB = "total_mb"
        const val KEY_ERROR = "error"

        const val MODEL_DOWNLOAD_URL = "https://huggingface.co/litert-community/Qwen3.5-2B-Instruct/resolve/main/Qwen3.5-2B-Instruct.task"
        const val MODEL_FILE_NAME = "Qwen3.5-2B-Instruct.task"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val modelsDir = File(applicationContext.filesDir, "models").apply { mkdirs() }
        val finalFile = File(modelsDir, MODEL_FILE_NAME)
        val partFile = File(modelsDir, "$MODEL_FILE_NAME.part")

        if (finalFile.exists() && finalFile.length() > 0) {
            return@withContext Result.success()
        }

        try {
            downloadWithResume(partFile)
            if (partFile.renameTo(finalFile)) {
                Result.success()
            } else {
                Result.failure(workDataOf(KEY_ERROR to "Failed to finalize downloaded model file"))
            }
        } catch (e: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Download failed")))
        }
    }

    private suspend fun downloadWithResume(partFile: File) {
        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val requestBuilder = Request.Builder().url(MODEL_DOWNLOAD_URL)
        if (existingBytes > 0) requestBuilder.header("Range", "bytes=$existingBytes-")

        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Server returned ${response.code}")
            val body = response.body ?: throw IllegalStateException("Empty body")

            val isResumed = response.code == 206
            val startOffset = if (isResumed) existingBytes else 0L

            if (!isResumed && partFile.exists()) partFile.delete()

            val contentLength = body.contentLength()
            val totalBytes = if (contentLength > 0) startOffset + contentLength else -1L

            RandomAccessFile(partFile, "rw").use { raf ->
                raf.seek(startOffset)
                body.byteStream().use { input ->
                    val buffer = ByteArray(8192)
                    var downloaded = startOffset
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            val percent = ((downloaded * 100) / totalBytes).toInt()
                            setProgress(
                                workDataOf(
                                    KEY_PROGRESS to percent,
                                    KEY_DOWNLOADED_MB to downloaded / (1024 * 1024),
                                    KEY_TOTAL_MB to totalBytes / (1024 * 1024)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
