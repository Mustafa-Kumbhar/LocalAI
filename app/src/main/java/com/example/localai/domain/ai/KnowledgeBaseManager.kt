package com.example.localai.domain.ai

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
    @ApplicationContext private val context: Context,
    private val pdfTextExtractor: PdfTextExtractor
) {
    private val _items = MutableStateFlow<List<KnowledgeItem>>(emptyList())
    val items: StateFlow<List<KnowledgeItem>> = _items.asStateFlow()

    private val storageFile: File by lazy {
        val dir = File(context.filesDir, "knowledge_base").apply { if (!exists()) mkdirs() }
        File(dir, "knowledge_items.json")
    }

    init {
        loadFromDisk()
    }

    private fun loadFromDisk() {
        try {
            if (!storageFile.exists()) return
            val jsonStr = storageFile.readText()
            if (jsonStr.isBlank()) return

            val jsonArray = JSONArray(jsonStr)
            val list = mutableListOf<KnowledgeItem>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    KnowledgeItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        content = obj.getString("content"),
                        type = KnowledgeType.valueOf(obj.getString("type")),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
            _items.value = list
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun saveToDisk() {
        try {
            val jsonArray = JSONArray()
            _items.value.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("content", item.content)
                    put("type", item.type.name)
                    put("timestamp", item.timestamp)
                }
                jsonArray.put(obj)
            }
            storageFile.writeText(jsonArray.toString())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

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
            saveToDisk()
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
        saveToDisk()
        return item
    }

    fun removeItem(id: String) {
        _items.value = _items.value.filterNot { it.id == id }
        saveToDisk()
    }

    fun clearAll() {
        _items.value = emptyList()
        saveToDisk()
    }

    fun getCombinedKnowledgeText(): String {
        if (_items.value.isEmpty()) return ""
        return _items.value.joinToString("\n\n---\n\n") { item ->
            "=== [SOURCE: ${item.title} (${item.type.name})] ===\n${item.content}"
        }
    }
}
