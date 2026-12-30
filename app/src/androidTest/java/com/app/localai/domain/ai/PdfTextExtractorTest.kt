package com.app.localai.domain.ai

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfTextExtractorTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Most PDFs don't paint a page background, so the page itself is transparent. */
    @Test
    fun readsBodyTextFromPdfWithoutBackground() {
        val file = File(context.cacheDir, "no_background.pdf")
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val paint = Paint().apply { textSize = 11f }
        page.canvas.drawText("Project Falcon launch date is 14 March.", 60f, 100f, paint)
        page.canvas.drawText("The budget owner is the Karachi office.", 60f, 116f, paint)
        document.finishPage(page)
        file.outputStream().use { document.writeTo(it) }
        document.close()

        try {
            val text = runBlocking {
                PdfTextExtractor(context, LocalSlideOcrEngine()).extractFullPdfText(file)
            }
            assertTrue("Extracted: <$text>", text.contains("Project Falcon launch date is 14 March"))
            assertTrue("Extracted: <$text>", text.contains("budget owner is the Karachi office"))
        } finally {
            file.delete()
        }
    }
}
