package com.example.localai.domain.ai

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalLlmManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var llmInference: LlmInference? = null
    private val defaultModelFileName = "Qwen3.5-2B-Instruct.task"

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
        if (!modelFile.exists()) return false

        return try {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelFile.absolutePath)
                .setMaxTokens(1536) // Optimized sequence buffer for fast GPU execution & avoiding C++ OUT_OF_RANGE crashes
                .build()
            llmInference = LlmInference.createFromOptions(context, options)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun generateAnswer(slideText: String, doctorQuestion: String): Result<List<String>> = withContext(Dispatchers.Default) {
        runCatching {
            // Trim input context to ensure fast prefill (<2s) on mobile GPU
            val safeSlideText = if (slideText.length > 1500) slideText.take(1500) + "\n..." else slideText

            if (isModelAvailable() && initializeEngine()) {
                // Qwen 2.5 / 3.5 ChatML format
                val prompt = """
                    <|im_start|>system
                    You are a clinical sales copilot. Answer the doctor's query concisely based ONLY on the slide text below. Return 2 short bullet points (max 40 words total).<|im_end|>
                    <|im_start|>user
                    [SLIDE TEXT]
                    $safeSlideText
                    [DOCTOR QUESTION]
                    $doctorQuestion<|im_end|>
                    <|im_start|>assistant
                """.trimIndent()

                val rawResponse = try {
                    llmInference?.generateResponse(prompt) ?: ""
                } catch (e: Throwable) {
                    e.printStackTrace()
                    ""
                }

                val bullets = parseBullets(rawResponse)
                if (bullets.isNotEmpty()) return@runCatching bullets
            }

            extractRelevantSlideBullets(slideText, doctorQuestion)
        }
    }

    private fun parseBullets(rawText: String): List<String> {
        val cleanText = rawText
            .replace("<|im_end|>", "")
            .replace("<|im_start|>", "")
            .replace("\\n", "\n")
            .trim()

        return cleanText.split("\n")
            .map { line -> line.trim().replace(Regex("^[•\\-\\*\t\\d\\.\\s]+"), "").trim() }
            .filter { it.isNotBlank() && it.length >= 3 }
    }

    private fun extractRelevantSlideBullets(slideText: String, question: String): List<String> {
        // Fallback local keyword matcher when LLM is unavailable
        val rawLines = slideText.lines().map { it.trim() }.filter { it.length >= 3 }
        val qTokens = question.lowercase().split(Regex("\\s+")).filter { it.length >= 3 }

        if (qTokens.isNotEmpty() && rawLines.isNotEmpty()) {
            val matched = rawLines.filter { line ->
                val lineLower = line.lowercase()
                qTokens.any { token -> lineLower.contains(token) }
            }
            if (matched.isNotEmpty()) return matched.take(2)
        }

        return if (rawLines.isNotEmpty()) rawLines.take(2) else listOf("No matching slide context detected.")
    }
}
