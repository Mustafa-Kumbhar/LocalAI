package com.app.localai.domain.ai

/** Keyword search over the user's own documents, used when the AI model is unavailable. */
object OfflineMatcher {

    const val NO_DOCUMENTS_MESSAGE =
        "Add a PDF or a note first. Without the AI model, answers come only from your own documents."

    private const val MAX_RESULTS = 5
    private const val MIN_LENGTH = 3

    // Separators the app adds between documents and pages; they are not document content.
    private val internalMarker = Regex("""=== \[SOURCE: .*] ===|-{3,}|\[Page \d+]""")

    fun findBullets(
        contextText: String,
        question: String,
        extraKeywords: List<String> = emptyList()
    ): List<String> {
        val lines = contextText.lines()
            .map { it.trim() }
            .filter { it.length >= MIN_LENGTH && !internalMarker.matches(it) }
        if (lines.isEmpty()) return listOf(NO_DOCUMENTS_MESSAGE)

        val searchTokens = question.lowercase().split(Regex("\\s+")).filter { it.length >= MIN_LENGTH } +
            extraKeywords.map { it.lowercase() }
        val matched = lines.filter { line ->
            val lineLower = line.lowercase()
            searchTokens.any { token -> lineLower.contains(token) }
        }

        return matched.ifEmpty { lines }.take(MAX_RESULTS).map { line ->
            line.replace(Regex("(\\w+)-\\s+(\\w+)"), "$1$2").replace(Regex(" {2,}"), " ")
        }
    }
}
