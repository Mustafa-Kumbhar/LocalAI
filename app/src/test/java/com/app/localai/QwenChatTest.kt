package com.app.localai

import com.app.localai.domain.ai.QwenChat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QwenChatTest {

    @Test
    fun questionWithoutDocumentsStaysShort() {
        val prompt = QwenChat.buildPrompt("", "What is the capital of Turkey")

        assertFalse(prompt.contains("Context:"))
        // Longer instructions push short questions into the slower prompt size.
        assertTrue("Prompt has ${prompt.length} characters", prompt.length < 220)
    }

    @Test
    fun includesContextQuestionAndKeyTerms() {
        val prompt = QwenChat.buildPrompt(
            contextText = "Launch is 14 March\nOwner: Karachi",
            question = "When is the launch",
            keywords = listOf("launch", "owner")
        )

        assertTrue(prompt.contains("Context:\nLaunch is 14 March\nOwner: Karachi\n\n"))
        assertTrue(prompt.contains("Question: When is the launch\nKey terms: launch, owner<|im_end|>"))
        assertEquals("<|im_start|>assistant", prompt.trim().lines().last())
    }

    @Test
    fun removesMarkdownAndListMarks() {
        val reply = "### Sleep tips\n\n**Tip 1:** Keep a routine\n- Avoid **screens**\n2. Stay cool<|im_end|>"

        assertEquals(
            listOf("Sleep tips", "Tip 1: Keep a routine", "Avoid screens", "Stay cool"),
            QwenChat.parseAnswer(reply)
        )
    }

    @Test
    fun keepsNumbersThatStartAnAnswer() {
        assertEquals(
            listOf("14 March is the launch date", "3.5 litres"),
            QwenChat.parseAnswer("14 March is the launch date\n1. 3.5 litres")
        )
    }
}
