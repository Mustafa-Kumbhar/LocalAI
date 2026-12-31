package com.app.localai.domain.ai

import android.content.Context
import com.app.localai.medical.MedicalKeywords
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** [llmError] is set when the model is installed but failed, so [bullets] came from the offline matcher. */
data class LocalAnswer(
    val bullets: List<String>,
    val usedLlm: Boolean,
    val llmError: String? = null
)

@Singleton
class LocalLlmManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var llmInference: LlmInference? = null
    private val defaultModelFileName =
        "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task"

    fun getModelFile(): File {
        val modelsDir = File(context.filesDir, "models").apply { if (!exists()) mkdirs() }
        return File(modelsDir, defaultModelFileName)
    }

    fun isModelAvailable(): Boolean {
        val file = getModelFile()
        return file.exists() && file.length() > 0
    }

    @Synchronized
    fun initializeEngine(): Boolean {
        if (llmInference != null) return true
        val modelFile = getModelFile()
        if (!modelFile.exists() || modelFile.length() == 0L) return false

        return try {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelFile.absolutePath)
                .setMaxTokens(2048) // Increased sequence buffer to allow thorough, detailed answers
                .build()
            llmInference = LlmInference.createFromOptions(context, options)
            true
        } catch (e: Throwable) {
            e.printStackTrace()
            llmInference = null
            false
        }
    }

    /** [onPartial] receives the answer so far each time the model adds to it, on a background thread. */
    suspend fun generateAnswer(
        contextText: String,
        userQuery: String,
        onPartial: (List<String>) -> Unit = {}
    ): Result<LocalAnswer> = withContext(Dispatchers.Default) {
        runCatching {
            // Trim input context to ensure fast prefill while supporting detailed context
            val safeContextText = if (contextText.length > 3000) contextText.take(3000) + "\n..." else contextText
            val detectedKeywords = MedicalKeywords.findMedicalKeywords(userQuery)

            var llmError: String? = null
            if (isModelAvailable() && !initializeEngine()) {
                llmError = "The AI model could not be loaded."
            } else if (isModelAvailable()) {
                val prompt = QwenChat.buildPrompt(safeContextText, userQuery, detectedKeywords)

                val rawResponse = try {
                    val answerSoFar = StringBuilder()
                    llmInference?.generateResponseAsync(prompt) { newText, done ->
                        answerSoFar.append(newText)
                        // The complete answer is returned below, so a late last update can't overwrite it.
                        val bulletsSoFar = QwenChat.parseAnswer(answerSoFar.toString())
                        if (!done && bulletsSoFar.isNotEmpty()) onPartial(bulletsSoFar)
                    }?.get() ?: ""
                } catch (e: Throwable) {
                    e.printStackTrace()
                    llmError = "The AI model failed to generate an answer."
                    ""
                }

                val bullets = QwenChat.parseAnswer(rawResponse)
                if (bullets.isNotEmpty()) return@runCatching LocalAnswer(bullets, usedLlm = true)
                llmError = llmError ?: "The AI model returned an empty answer."
            }

            LocalAnswer(
                bullets = OfflineMatcher.findBullets(contextText, userQuery, detectedKeywords),
                usedLlm = false,
                llmError = llmError
            )
        }
    }
}
