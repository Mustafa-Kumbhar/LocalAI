package com.app.localai.domain.ai

/**
 * Builds prompts in Qwen's ChatML format and turns its replies into bullet points.
 *
 * Keep the instructions short: the time to the first word grows in steps with prompt length. On a
 * mid-range phone it was about 10 s up to 90 tokens and 30 s from 120 tokens.
 */
object QwenChat {

    private const val MIN_LINE_LENGTH = 3

    // "- ", "## " or "2. " at the start of a line, but not numbers that belong to the answer.
    private val listMark = Regex("""^(?:[#•*\-\s]+|\d+[.)]\s+)+""")

    fun buildPrompt(contextText: String, question: String, keywords: List<String> = emptyList()): String {
        val keyTerms = if (keywords.isEmpty()) "" else "\nKey terms: ${keywords.joinToString(", ")}"
        return if (contextText.isBlank()) {
            chat("Give a clear, accurate and helpful answer in correct English.", question + keyTerms)
        } else {
            chat(
                "Give a clear, detailed and accurate answer to the question, based on the context. " +
                    "The context may contain OCR typos; write the answer in correct English.",
                "Context:\n$contextText\n\nQuestion: $question$keyTerms"
            )
        }
    }

    /** Splits a reply into lines, without list numbers, bullets or Markdown marks. */
    fun parseAnswer(rawText: String): List<String> {
        val cleanText = rawText
            .replace("<|im_end|>", "")
            .replace("<|im_start|>", "")
            .replace("**", "")
            .replace("\\n", "\n")
            .replace(Regex("(\\w+)-\\s*\\n\\s*(\\w+)"), "$1$2")
            .replace(Regex(" {2,}"), " ")
            .trim()

        return cleanText.split("\n")
            .map { line -> line.trim().replace(listMark, "").trim() }
            .filter { it.length >= MIN_LINE_LENGTH }
    }

    private fun chat(system: String, user: String) =
        "<|im_start|>system\n$system<|im_end|>\n<|im_start|>user\n$user<|im_end|>\n<|im_start|>assistant\n"
}
