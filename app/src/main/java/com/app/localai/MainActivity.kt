package com.app.localai

import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.localai.domain.ai.KnowledgeItem
import com.app.localai.domain.ai.KnowledgeType
import com.app.localai.modeldownload.ModelDownloadManager
import com.app.localai.ui.LocalCopilotUiState
import com.app.localai.ui.MainViewModel
import com.app.localai.ui.theme.LocalAITheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var modelDownloadManager: ModelDownloadManager

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        modelDownloadManager.getDownloadWorkInfoLiveData().observe(this) { workInfoList ->
            viewModel.updateWorkInfo(workInfoList)
        }

        setContent {
            LocalAITheme {
                Scaffold(
                    topBar = {
                        OptInTopAppBar()
                    }
                ) { innerPadding ->
                    LocalAiAssistantScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptInTopAppBar() {
    TopAppBar(
        title = {
            Column {
                Text("Universal Local AI Copilot", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("Qwen 2.5 1.5B On-Device AI Engine", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    )
}

@Composable
fun LocalAiAssistantScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val isAnswering by viewModel.isAnswering.collectAsState()
    val downloadState by viewModel.downloadState.collectAsState()
    val knowledgeItems by viewModel.knowledgeItems.collectAsState()

    var userQuery by remember { mutableStateOf("") }
    var customTitle by remember { mutableStateOf("") }
    var customContent by remember { mutableStateOf("") }
    var showAddCustomDialog by remember { mutableStateOf(false) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            val fileName = getFileName(context, it)
            viewModel.uploadPdfDocument(it, fileName)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Model Status & Downloader Card
        item {
            ModelStatusCard(
                downloadState = downloadState,
                onDownloadClick = { viewModel.startModelDownload(requireWifi = false) }
            )
        }

        // Action Buttons: Upload PDF / Add Custom Knowledge
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("1. Ingest Knowledge Base Context", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Upload PDFs/documents or enter custom text notes to index into your local AI model.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload PDF")
                        }

                        OutlinedButton(
                            onClick = { showAddCustomDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Custom Text")
                        }
                    }
                }
            }
        }

        // Active Knowledge Base Items List
        if (knowledgeItems.isNotEmpty()) {
            item {
                Text("Active Knowledge Items (${knowledgeItems.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            items(knowledgeItems, key = { it.id }) { item ->
                KnowledgeItemRow(item = item, onDelete = { viewModel.removeKnowledgeItem(item.id) })
            }
        }

        // Query Input Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("2. Ask Any Question / Query", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = userQuery,
                        onValueChange = { userQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { if (it.isFocused) viewModel.prepareModel() },
                        placeholder = { Text("e.g. Ask any question or request key takeaways from your documents...") },
                        maxLines = 3,
                        trailingIcon = {
                            IconButton(
                                enabled = !isAnswering,
                                onClick = {
                                    if (userQuery.isNotBlank()) {
                                        viewModel.queryCopilot(userQuery)
                                    }
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Submit")
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (userQuery.isNotBlank()) {
                                viewModel.queryCopilot(userQuery)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = userQuery.isNotBlank() && !isAnswering
                    ) {
                        Text("Generate Local AI Answer")
                    }
                }
            }
        }

        // Results Section
        item {
            when (val state = uiState) {
                is LocalCopilotUiState.Idle -> {
                    Text(
                        "Ready. Ingest context and submit a query to generate answers.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is LocalCopilotUiState.Loading -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(state.message, fontSize = 14.sp)
                        }
                    }
                }
                is LocalCopilotUiState.Success -> {
                    ResultsCard(state = state)
                }
                is LocalCopilotUiState.Error -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        }
    }

    // Dialog for custom text knowledge input
    if (showAddCustomDialog) {
        AlertDialog(
            onDismissRequest = { showAddCustomDialog = false },
            title = { Text("Add Custom Knowledge Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Title (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customContent,
                        onValueChange = { customContent = it },
                        label = { Text("Knowledge Text Content") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (customContent.isNotBlank()) {
                            viewModel.addCustomKnowledge(customTitle, customContent)
                            customTitle = ""
                            customContent = ""
                            showAddCustomDialog = false
                        }
                    }
                ) {
                    Text("Save & Ingest")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCustomDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ModelStatusCard(
    downloadState: com.app.localai.ui.ModelDownloadUiState,
    onDownloadClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (downloadState.isAvailable) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (downloadState.isAvailable) Icons.Default.CheckCircle else Icons.Default.Download,
                    contentDescription = null,
                    tint = if (downloadState.isAvailable) Color(0xFF2E7D32) else Color(0xFFE65100)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (downloadState.isAvailable) "100% On-Device Qwen 2.5 LLM Active" else "Qwen 2.5 1.5B Model Not Downloaded",
                    fontWeight = FontWeight.Bold,
                    color = if (downloadState.isAvailable) Color(0xFF2E7D32) else Color(0xFFE65100)
                )
            }

            if (!downloadState.isAvailable) {
                Spacer(modifier = Modifier.height(8.dp))
                if (downloadState.isDownloading) {
                    Text(
                        "Downloading Qwen2.5-1.5B model: ${downloadState.progressPercent}%",
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { downloadState.progressPercent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text("Model will run offline via Smart Matcher until Qwen 2.5 1.5B .task file is downloaded.", fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onDownloadClick) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Model Now (1.6 GB)")
                    }
                }
            }
        }
    }
}

@Composable
fun KnowledgeItemRow(item: KnowledgeItem, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (item.type == KnowledgeType.PDF_DOCUMENT) Icons.Default.Description else Icons.AutoMirrored.Filled.Notes,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("${item.content.length} chars indexed", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun ResultsCard(state: LocalCopilotUiState.Success) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = if (state.isLocalLlmActive) Color(0xFFE8F5E9) else Color(0xFFE3F2FD),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (state.isLocalLlmActive) "100% On-Device Qwen LLM" else "Offline Smart Matcher",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isLocalLlmActive) Color(0xFF2E7D32) else Color(0xFF1565C0),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (state.isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
                state.elapsedMs?.let { elapsedMs ->
                    Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "%.1f s".format(elapsedMs / DateUtils.SECOND_IN_MILLIS.toDouble()),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            state.llmError?.let { error ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "$error Showing offline matcher results instead.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("Generated Key Takeaways:", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(8.dp))

            state.bullets.forEach { bullet ->
                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text("• ", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(bullet, fontSize = 14.sp)
                }
            }
        }
    }
}

private fun getFileName(context: android.content.Context, uri: Uri): String {
    var result: String? = null
    if (uri.scheme == "content") {
        val cursor: Cursor? = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index != -1) result = it.getString(index)
            }
        }
    }
    if (result == null) {
        result = uri.path
        val cut = result?.lastIndexOf('/') ?: -1
        if (cut != -1) {
            result = result?.substring(cut + 1)
        }
    }
    return result ?: "document.pdf"
}