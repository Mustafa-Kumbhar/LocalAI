package com.app.localai.domain.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.app.localai.medical.MedicalKeywords
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfTextExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ocrEngine: LocalSlideOcrEngine
) {
    private companion object {
        const val OCR_LONG_SIDE_PX = 2000f
        const val MAX_OCR_SCALE = 4f
    }

    private val pdfTextCache = HashMap<String, String>()

    suspend fun extractFullPdfText(pdfFile: File, maxPagesToScan: Int = 10): String = withContext(Dispatchers.Default) {
        val cacheKey = "${pdfFile.absolutePath}_${pdfFile.lastModified()}"
        pdfTextCache[cacheKey]?.let { return@withContext it }
        if (!pdfFile.exists() || pdfFile.length() == 0L) return@withContext ""

        try {
            val fileDescriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(fileDescriptor)
            val totalPages = renderer.pageCount.coerceAtMost(maxPagesToScan)
            val fullTextBuilder = StringBuilder()

            for (i in 0 until totalPages) {
                val page = renderer.openPage(i)
                // Page sizes are in points (72 dpi), too coarse for OCR to read body text reliably.
                val scale = (OCR_LONG_SIDE_PX / maxOf(page.width, page.height)).coerceIn(1f, MAX_OCR_SCALE)
                val bitmap = Bitmap.createBitmap(
                    (page.width * scale).toInt(),
                    (page.height * scale).toInt(),
                    Bitmap.Config.ARGB_8888
                )
                // Most PDFs have no page background; without this, black text is lost on transparency.
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()

                val pageText = ocrEngine.extractSlideText(bitmap)
                bitmap.recycle()

                if (pageText.isNotBlank()) {
                    fullTextBuilder.append("[Page ${i + 1}]\n$pageText\n\n")
                }
            }
            renderer.close()
            fileDescriptor.close()

            val extracted = fullTextBuilder.toString().trim()
            if (extracted.isNotBlank()) pdfTextCache[cacheKey] = extracted
            extracted
        } catch (e: Exception) {
            ""
        }
    }

    suspend fun extractPdfFromUri(uri: Uri, maxPagesToScan: Int = 10): String = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheBufferDir(), "temp_upload_${System.currentTimeMillis()}.pdf")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            extractFullPdfText(tempFile, maxPagesToScan)
        } catch (e: Exception) {
            ""
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private fun Context.cacheBufferDir(): File {
        return File(cacheDir, "pdf_uploads").apply { mkdirs() }
    }

    fun selectRelevantPages(fullPdfText: String, userQuery: String, maxLength: Int = 3500): String {
        if (fullPdfText.isBlank() || fullPdfText.length <= maxLength) return fullPdfText

        val pages = fullPdfText.split(Regex("(?=\\[Page \\d+\\])")).map { it.trim() }.filter { it.isNotBlank() }
        val qTokens = userQuery.lowercase().split(Regex("[\\s,;\\?\\.\\-]+")).filter { it.length >= 2 }
        val medKeywords = MedicalKeywords.findMedicalKeywords(userQuery)

        if (qTokens.isEmpty() && medKeywords.isEmpty()) return fullPdfText.take(maxLength)

        val scoredPages = pages.map { page ->
            val pageLower = page.lowercase()
            var score = 0
            for (token in qTokens) {
                if (pageLower.contains(token)) score += if (token.length > 3) 3 else 1
            }
            for (kw in medKeywords) {
                if (pageLower.contains(kw)) score += 5
            }
            page to score
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }

        if (scoredPages.isNotEmpty()) {
            val sb = StringBuilder()
            for (page in scoredPages) {
                if (sb.length + page.length > maxLength) break
                if (sb.isNotEmpty()) sb.append("\n\n")
                sb.append(page)
            }
            if (sb.isNotBlank()) return sb.toString()
        }
        return fullPdfText.take(maxLength)
    }
}
