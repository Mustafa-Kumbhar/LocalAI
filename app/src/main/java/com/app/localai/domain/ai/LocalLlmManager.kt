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

    suspend fun generateAnswer(contextText: String, userQuery: String): Result<LocalAnswer> = withContext(Dispatchers.Default) {
        runCatching {
            // Trim input context to ensure fast prefill while supporting detailed context
            val safeContextText = if (contextText.length > 3000) contextText.take(3000) + "\n..." else contextText
            val detectedKeywords = MedicalKeywords.findMedicalKeywords(userQuery)

            var llmError: String? = null
            if (isModelAvailable() && !initializeEngine()) {
                llmError = "The AI model could not be loaded."
            } else if (isModelAvailable()) {
                val keywordHint = if (detectedKeywords.isNotEmpty()) {
                    "\nIdentified Key Terms: ${detectedKeywords.joinToString(", ")}"
                } else ""

                // Qwen ChatML prompt instructing the model to fix spelling/OCR typos and provide clean English output
                val prompt = """
                    <|im_start|>system
                    You are an expert local AI knowledge assistant. Provide a clear, detailed, thorough, and accurate answer to the user's query based on the document and knowledge context provided below.
                    CRITICAL INSTRUCTION: Automatically correct any OCR typos, bad line breaks, or spelling mistakes present in the source context text. Output all answers with perfect English spelling, clean grammar, and correct terminology.<|im_end|>
                    <|im_start|>user
                    [DOCUMENT & KNOWLEDGE CONTEXT]
                    $safeContextText
                    [USER QUERY]$keywordHint
                    $userQuery<|im_end|>
                    <|im_start|>assistant
                """.trimIndent()

                val rawResponse = try {
                    llmInference?.generateResponse(prompt) ?: ""
                } catch (e: Throwable) {
                    e.printStackTrace()
                    llmError = "The AI model failed to generate an answer."
                    ""
                }

                val bullets = parseBullets(rawResponse)
                if (bullets.isNotEmpty()) return@runCatching LocalAnswer(bullets, usedLlm = true)
                llmError = llmError ?: "The AI model returned an empty answer."
            }

            LocalAnswer(
                bullets = extractRelevantContextBullets(contextText, userQuery, detectedKeywords),
                usedLlm = false,
                llmError = llmError
            )
        }
    }

    private fun parseBullets(rawText: String): List<String> {
        val cleanText = rawText
            .replace("<|im_end|>", "")
            .replace("<|im_start|>", "")
            .replace("\\n", "\n")
            .replace(Regex("(\\w+)-\\s*\\n\\s*(\\w+)"), "$1$2")
            .replace(Regex(" {2,}"), " ")
            .trim()

        return cleanText.split("\n")
            .map { line -> line.trim().replace(Regex("^[•\\-\\*\t\\d\\.\\s]+"), "").trim() }
            .filter { it.isNotBlank() && it.length >= 3 }
    }

    private fun extractRelevantContextBullets(
        contextText: String,
        question: String,
        medKeywords: List<String> = emptyList()
    ): List<String> {
        // Fallback local keyword matcher when LLM is unavailable
        val rawLines = contextText.lines().map { it.trim() }.filter { it.length >= 3 }
        val qTokens = question.lowercase().split(Regex("\\s+")).filter { it.length >= 3 }
        val searchTokens = (qTokens + medKeywords.map { it.lowercase() }).distinct()

        if (searchTokens.isNotEmpty() && rawLines.isNotEmpty()) {
            val matched = rawLines.filter { line ->
                val lineLower = line.lowercase()
                searchTokens.any { token -> lineLower.contains(token) }
            }
            if (matched.isNotEmpty()) {
                return matched.take(5).map { line ->
                    line.replace(Regex("(\\w+)-\\s+(\\w+)"), "$1$2")
                        .replace(Regex(" {2,}"), " ")
                }
            }
        }

        return if (rawLines.isNotEmpty()) {
            rawLines.take(5).map { line ->
                line.replace(Regex("(\\w+)-\\s+(\\w+)"), "$1$2")
                    .replace(Regex(" {2,}"), " ")
            }
        } else listOf("No matching document context detected.")
    }
}
