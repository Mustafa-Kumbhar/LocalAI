package com.app.localai

import com.app.localai.domain.ai.OfflineMatcher
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineMatcherTest {

    private val context = """
        === [SOURCE: falcon launch.pdf (PDF_DOCUMENT)] ===
        [Page 1]
        Project Falcon launch date is 14 March
        The budget owner is the Karachi office

        ---

        === [SOURCE: Custom Note (1) (CUSTOM_TEXT)] ===
        The warehouse code is BLUE42
    """.trimIndent()

    @Test
    fun returnsMatchingLinesWithoutInternalMarkers() {
        assertEquals(
            listOf("Project Falcon launch date is 14 March"),
            OfflineMatcher.findBullets(context, "falcon launch")
        )
    }

    @Test
    fun hidesMarkersWhenNothingMatches() {
        assertEquals(
            listOf(
                "Project Falcon launch date is 14 March",
                "The budget owner is the Karachi office",
                "The warehouse code is BLUE42"
            ),
            OfflineMatcher.findBullets(context, "zzz")
        )
    }

    @Test
    fun explainsWhatToDoWithoutDocuments() {
        assertEquals(listOf(OfflineMatcher.NO_DOCUMENTS_MESSAGE), OfflineMatcher.findBullets("", "capital of France"))
    }
}
