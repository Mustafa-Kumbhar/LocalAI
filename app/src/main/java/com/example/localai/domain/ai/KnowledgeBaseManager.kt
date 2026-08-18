package com.example.localai.domain.ai

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class KnowledgeItem(
    val id: String,
    val title: String,
    val content: String,
    val type: KnowledgeType,
    val timestamp: Long = System.currentTimeMillis()
)

enum class KnowledgeType {
    PDF_DOCUMENT,
    CUSTOM_TEXT
}

@Singleton
class KnowledgeBaseManager @Inject constructor(
    private val pdfTextExtractor: PdfTextExtractor
) {
    private val _items = MutableStateFlow<List<KnowledgeItem>>(emptyList())
    val items: StateFlow<List<KnowledgeItem>> = _items.asStateFlow()

    suspend fun addPdfDocument(uri: Uri, fileName: String): Result<KnowledgeItem> {
        return runCatching {
            val extractedText = pdfTextExtractor.extractPdfFromUri(uri)
            if (extractedText.isBlank()) {
                throw IllegalStateException("No readable text or slide content extracted from PDF.")
            }
            val item = KnowledgeItem(
                id = "pdf_${System.currentTimeMillis()}",
                title = fileName,
                content = extractedText,
                type = KnowledgeType.PDF_DOCUMENT
            )
            _items.value = _items.value + item
            item
        }
    }

    fun addCustomText(title: String, content: String): KnowledgeItem {
        val item = KnowledgeItem(
            id = "custom_${System.currentTimeMillis()}",
            title = title.ifBlank { "Custom Note (${_items.value.size + 1})" },
            content = content,
            type = KnowledgeType.CUSTOM_TEXT
        )
        _items.value = _items.value + item
        return item
    }

    fun removeItem(id: String) {
        _items.value = _items.value.filterNot { it.id == id }
    }

    fun clearAll() {
        _items.value = emptyList()
    }

    fun getCombinedKnowledgeText(): String {
        if (_items.value.isEmpty()) return ""
        return _items.value.joinToString("\n\n---\n\n") { item ->
            "=== [SOURCE: ${item.title} (${item.type})] ===\n${item.content}"
        }
    }
}
