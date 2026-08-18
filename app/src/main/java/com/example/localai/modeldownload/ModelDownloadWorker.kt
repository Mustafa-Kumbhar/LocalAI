package com.example.localai.modeldownload

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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

        const val MODEL_DOWNLOAD_URL =
            "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task"

        const val MODEL_FILE_NAME =
            "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task"

        private const val BUFFER_SIZE = 1024 * 1024 // 1 MB
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {

        val modelsDir = File(applicationContext.filesDir, "models").apply {
            if (!exists()) mkdirs()
        }

        val finalFile = File(modelsDir, MODEL_FILE_NAME)
        val partFile = File(modelsDir, "$MODEL_FILE_NAME.part")

        // Already downloaded
        if (finalFile.exists() && finalFile.length() > 0) {
            setProgress(
                workDataOf(
                    KEY_PROGRESS to 100,
                    KEY_DOWNLOADED_MB to finalFile.length() / (1024 * 1024),
                    KEY_TOTAL_MB to finalFile.length() / (1024 * 1024)
                )
            )

            return@withContext Result.success()
        }

        try {

            downloadWithResume(partFile)

            // Make sure the partial file exists
            if (!partFile.exists() || partFile.length() <= 0) {
                throw IllegalStateException("Downloaded model file is empty")
            }

            // Rename .part -> final
            if (!partFile.renameTo(finalFile)) {
                throw IllegalStateException(
                    "Failed to finalize downloaded model file"
                )
            }

            // Final validation
            if (!finalFile.exists() || finalFile.length() <= 0) {
                throw IllegalStateException(
                    "Final model file validation failed"
                )
            }

            setProgress(
                workDataOf(
                    KEY_PROGRESS to 100,
                    KEY_DOWNLOADED_MB to finalFile.length() / (1024 * 1024),
                    KEY_TOTAL_MB to finalFile.length() / (1024 * 1024)
                )
            )

            Result.success()

        } catch (e: Exception) {

            if (isStopped) {
                return@withContext Result.failure(
                    workDataOf(
                        KEY_ERROR to "Download cancelled"
                    )
                )
            }

            if (runAttemptCount < 5) {
                Result.retry()
            } else {
                Result.failure(
                    workDataOf(
                        KEY_ERROR to (
                                e.message ?: "Model download failed"
                                )
                    )
                )
            }
        }
    }

    private suspend fun downloadWithResume(partFile: File) {

        val existingBytes =
            if (partFile.exists()) partFile.length() else 0L

        val requestBuilder = Request.Builder()
            .url(MODEL_DOWNLOAD_URL)
            .get()

        // Resume download
        if (existingBytes > 0) {
            requestBuilder.header(
                "Range",
                "bytes=$existingBytes-"
            )
        }

        client.newCall(requestBuilder.build()).execute().use { response ->

            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "Server returned HTTP ${response.code}"
                )
            }

            val body = response.body
                ?: throw IllegalStateException("Empty response body")

            val isResumed = response.code == 206

            /*
             * If server doesn't support Range and returns 200,
             * start the download again from zero.
             */
            val startOffset =
                if (isResumed) existingBytes else 0L

            if (!isResumed && existingBytes > 0) {
                partFile.delete()
            }

            val contentLength = body.contentLength()

            val totalBytes =
                if (contentLength > 0) {
                    startOffset + contentLength
                } else {
                    -1L
                }

            RandomAccessFile(partFile, "rw").use { raf ->

                raf.seek(startOffset)

                body.byteStream().use { input ->

                    val buffer = ByteArray(BUFFER_SIZE)

                    var downloaded = startOffset

                    while (true) {

                        // Allow WorkManager cancellation
                        currentCoroutineContext().ensureActive()

                        val read = input.read(buffer)

                        if (read == -1) {
                            break
                        }

                        raf.write(buffer, 0, read)

                        downloaded += read

                        if (totalBytes > 0) {

                            val percent =
                                ((downloaded * 100) / totalBytes)
                                    .toInt()
                                    .coerceIn(0, 100)

                            setProgress(
                                workDataOf(
                                    KEY_PROGRESS to percent,
                                    KEY_DOWNLOADED_MB to
                                            downloaded / (1024 * 1024),
                                    KEY_TOTAL_MB to
                                            totalBytes / (1024 * 1024)
                                )
                            )
                        }
                    }
                }
            }

            // Validate downloaded size when server supplied Content-Length
            if (totalBytes > 0 && partFile.length() != totalBytes) {

                throw IllegalStateException(
                    "Incomplete download. Expected " +
                            "$totalBytes bytes but received " +
                            "${partFile.length()} bytes"
                )
            }
        }
    }
}