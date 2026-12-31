package com.app.localai.ui

import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.app.localai.domain.ai.KnowledgeBaseManager
import com.app.localai.domain.ai.KnowledgeItem
import com.app.localai.domain.ai.LocalLlmManager
import com.app.localai.domain.ai.PdfTextExtractor
import com.app.localai.modeldownload.ModelDownloadManager
import com.app.localai.modeldownload.ModelDownloadWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface LocalCopilotUiState {
    data object Idle : LocalCopilotUiState
    data class Loading(val message: String) : LocalCopilotUiState
    data class Success(
        val bullets: List<String>,
        val isLocalLlmActive: Boolean,
        val sourceContextUsed: String,
        val elapsedMs: Long? = null,
        val llmError: String? = null,
        val isGenerating: Boolean = false
    ) : LocalCopilotUiState
    data class Error(val message: String) : LocalCopilotUiState
}

data class ModelDownloadUiState(
    val isAvailable: Boolean = false,
    val isDownloading: Boolean = false,
    val progressPercent: Int = 0,
    val downloadedMb: Long = 0,
    val totalMb: Long = 0,
    val error: String? = null
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val modelDownloadManager: ModelDownloadManager,
    private val llmManager: LocalLlmManager,
    private val pdfTextExtractor: PdfTextExtractor,
    private val knowledgeBaseManager: KnowledgeBaseManager
) : ViewModel() {

    private val _uiState = MutableStateFlow<LocalCopilotUiState>(LocalCopilotUiState.Idle)
    val uiState: StateFlow<LocalCopilotUiState> = _uiState.asStateFlow()

    // The model can only work on one question at a time.
    private val _isAnswering = MutableStateFlow(false)
    val isAnswering: StateFlow<Boolean> = _isAnswering.asStateFlow()

    private val _downloadState = MutableStateFlow(ModelDownloadUiState(isAvailable = llmManager.isModelAvailable()))
    val downloadState: StateFlow<ModelDownloadUiState> = _downloadState.asStateFlow()

    val knowledgeItems: StateFlow<List<KnowledgeItem>> = knowledgeBaseManager.items
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        checkModelStatus()
    }

    fun checkModelStatus() {
        _downloadState.value = _downloadState.value.copy(
            isAvailable = llmManager.isModelAvailable()
        )
    }

    fun startModelDownload(requireWifi: Boolean = true) {
        modelDownloadManager.ensureModelDownloaded(requireWifi = requireWifi)
    }

    fun updateWorkInfo(workInfoList: List<WorkInfo>?) {
        if (workInfoList.isNullOrEmpty()) return
        val workInfo = workInfoList.firstOrNull() ?: return

        when (workInfo.state) {
            WorkInfo.State.RUNNING -> {
                val progress = workInfo.progress.getInt(ModelDownloadWorker.KEY_PROGRESS, 0)
                val downloaded = workInfo.progress.getLong(ModelDownloadWorker.KEY_DOWNLOADED_MB, 0)
                val total = workInfo.progress.getLong(ModelDownloadWorker.KEY_TOTAL_MB, 0)
                _downloadState.value = _downloadState.value.copy(
                    isDownloading = true,
                    progressPercent = progress,
                    downloadedMb = downloaded,
                    totalMb = total,
                    error = null
                )
            }
            WorkInfo.State.SUCCEEDED -> {
                _downloadState.value = ModelDownloadUiState(
                    isAvailable = llmManager.isModelAvailable(),
                    isDownloading = false,
                    progressPercent = 100
                )
            }
            WorkInfo.State.FAILED -> {
                val errorMsg = workInfo.outputData.getString(ModelDownloadWorker.KEY_ERROR) ?: "Download failed"
                _downloadState.value = _downloadState.value.copy(
                    isDownloading = false,
                    error = errorMsg
                )
            }
            else -> {}
        }
    }

    fun uploadPdfDocument(uri: Uri, fileName: String) {
        viewModelScope.launch {
            _uiState.value = LocalCopilotUiState.Loading("Extracting text and slide OCR from $fileName...")
            val result = knowledgeBaseManager.addPdfDocument(uri, fileName)
            result.onSuccess { item ->
                _uiState.value = LocalCopilotUiState.Success(
                    bullets = listOf("Uploaded and indexed ${item.title}", "Extracted ${item.content.length} characters of slide text."),
                    isLocalLlmActive = llmManager.isModelAvailable(),
                    sourceContextUsed = item.title
                )
            }.onFailure { ex ->
                _uiState.value = LocalCopilotUiState.Error(ex.message ?: "Failed to extract PDF")
            }
        }
    }

    fun addCustomKnowledge(title: String, content: String) {
        if (content.isBlank()) return
        val item = knowledgeBaseManager.addCustomText(title, content)
        _uiState.value = LocalCopilotUiState.Success(
            bullets = listOf("Added custom knowledge: ${item.title}", "Ingested ${content.length} characters into active context."),
            isLocalLlmActive = llmManager.isModelAvailable(),
            sourceContextUsed = item.title
        )
    }

    fun removeKnowledgeItem(id: String) {
        knowledgeBaseManager.removeItem(id)
    }

    /** Loads the model ahead of the first question, which otherwise waits for it. */
    fun prepareModel() {
        viewModelScope.launch(Dispatchers.Default) { llmManager.initializeEngine() }
    }

    fun queryCopilot(question: String) {
        if (question.isBlank() || _isAnswering.value) return
        _isAnswering.value = true
        viewModelScope.launch {
            _uiState.value = LocalCopilotUiState.Loading("Generating answer…")
            val combinedText = knowledgeBaseManager.getCombinedKnowledgeText()
            val safeContext = pdfTextExtractor.selectRelevantPages(combinedText, question)

            val startMs = SystemClock.elapsedRealtime()
            val llmResult = llmManager.generateAnswer(safeContext, question) { partialBullets ->
                _uiState.value = LocalCopilotUiState.Success(
                    bullets = partialBullets,
                    isLocalLlmActive = true,
                    sourceContextUsed = safeContext.take(100) + "...",
                    isGenerating = true
                )
            }
            llmResult.onSuccess { answer ->
                _uiState.value = LocalCopilotUiState.Success(
                    bullets = answer.bullets,
                    isLocalLlmActive = answer.usedLlm,
                    sourceContextUsed = safeContext.take(100) + "...",
                    elapsedMs = SystemClock.elapsedRealtime() - startMs,
                    llmError = answer.llmError
                )
            }.onFailure { error ->
                _uiState.value = LocalCopilotUiState.Error(error.message ?: "Inference error")
            }
            _isAnswering.value = false
        }
    }
}
