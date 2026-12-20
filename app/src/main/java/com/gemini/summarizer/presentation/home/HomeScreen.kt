package com.gemini.summarizer.presentation.home

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gemini.summarizer.core.media.AppMediaType
import com.gemini.summarizer.core.media.MediaHelper
import com.gemini.summarizer.core.util.MarkdownRenderer
import com.gemini.summarizer.domain.model.SummaryConfig

class DynamicCreateDocumentContract : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent {
        val (defaultName, mimeType) = input
        return Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mimeType)
            .putExtra(Intent.EXTRA_TITLE, defaultName)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (intent == null || resultCode != Activity.RESULT_OK) null else intent.data
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // Document Picker Launcher (PDF, DOCX, TXT)
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.processFileUri(it) }
    }

    // Media Picker Launcher (Audio & Video)
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.processFileUri(it) }
    }

    // Export File Launcher with exact MIME types to prevent accidental .txt suffixes
    var pendingExportFormat by remember { mutableStateOf("txt") }
    val dynamicExportLauncher = rememberLauncherForActivityResult(
        contract = DynamicCreateDocumentContract()
    ) { uri ->
        uri?.let { viewModel.exportSummary(it, pendingExportFormat) }
    }

    val wordCount = remember(uiState.inputText) {
        if (uiState.inputText.isBlank()) 0 else uiState.inputText.trim().split("\\s+".toRegex()).size
    }
    val charCount = uiState.inputText.length

    val isMediaInput = remember(uiState.selectedMediaType, uiState.inputText) {
        uiState.selectedMediaType == AppMediaType.AUDIO ||
                uiState.selectedMediaType == AppMediaType.VIDEO ||
                MediaHelper.isMediaUrlCandidate(uiState.inputText.trim())
    }

    var showTranscriptSection by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gemini Summarizer", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Document / Media Selection Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (uiState.selectedFileName != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (uiState.selectedFileName != null) {
                        val fileIcon = when (uiState.selectedMediaType) {
                            AppMediaType.AUDIO -> Icons.Default.Audiotrack
                            AppMediaType.VIDEO -> Icons.Default.Videocam
                            else -> Icons.Default.InsertDriveFile
                        }
                        val typeDescription = when (uiState.selectedMediaType) {
                            AppMediaType.AUDIO -> "Audio File • Cloudflare Whisper Speech-to-Text"
                            AppMediaType.VIDEO -> "Video File • Extract Audio & Cloudflare Whisper STT"
                            else -> "Document ready to summarize directly"
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                fileIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uiState.selectedFileName!!,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = typeDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.removeSelectedFile() }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Remove file",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Attach File or Media",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "PDF, DOCX, TXT, or Audio & Video (MP3, MP4, WAV, M4A...)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    documentPickerLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "text/*"
                                        )
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Doc", style = MaterialTheme.typography.labelMedium)
                            }

                            FilledTonalButton(
                                onClick = {
                                    mediaPickerLauncher.launch(
                                        arrayOf("audio/*", "video/*")
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Audio/Video", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Direct Text / Web / Media URL Input Field
            OutlinedTextField(
                value = uiState.inputText,
                onValueChange = { viewModel.onInputTextChanged(it) },
                label = {
                    Text(
                        if (uiState.selectedFileName != null) {
                            if (uiState.selectedMediaType == AppMediaType.AUDIO || uiState.selectedMediaType == AppMediaType.VIDEO) {
                                "Focus Directives / Questions on Audio/Video (Optional)"
                            } else {
                                "Additional Instructions / Notes (Optional)"
                            }
                        } else {
                            "Input Text, Web Page, or Audio/Video URL"
                        }
                    )
                },
                placeholder = {
                    Text(
                        if (uiState.selectedFileName != null) {
                            "Enter any specific questions or focus for the speech/document summary..."
                        } else {
                            "Type text, article URL, or media link (e.g. https://.../audio.mp3, video.mp4)"
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 240.dp),
                shape = MaterialTheme.shapes.medium
            )

            // Word and Char Counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Words: $wordCount | Characters: $charCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )

                if (uiState.inputText.isNotEmpty()) {
                    TextButton(onClick = { viewModel.onClearInput() }) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }

            // Target Language Configuration
            Text("Target Language", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val languages = listOf("Auto", "English", "Persian", "Arabic", "Turkish", "German", "French", "Spanish")
                languages.forEach { lang ->
                    FilterChip(
                        selected = uiState.targetLanguage.equals(lang, ignoreCase = true),
                        onClick = { viewModel.onLanguageSelected(lang) },
                        label = { Text(lang) }
                    )
                }
            }

            // Summarization Prompt Configuration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Summarization Prompt", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (uiState.customPrompt != SummaryConfig.DEFAULT_PROMPT) {
                    TextButton(
                        onClick = { viewModel.onResetPromptToDefault() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Default", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            OutlinedTextField(
                value = uiState.customPrompt,
                onValueChange = { viewModel.onCustomPromptChanged(it) },
                placeholder = {
                    Text("Enter custom instructions for summarizing your text...")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 130.dp, max = 260.dp),
                shape = MaterialTheme.shapes.medium
            )

            // Extracted Speech Transcript Preview Card (Whisper Result)
            uiState.extractedTranscript?.let { transcript ->
                val transcriptWords = remember(transcript) {
                    if (transcript.isBlank()) 0 else transcript.trim().split("\\s+".toRegex()).size
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Extracted Speech ($transcriptWords words)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText("Whisper Transcript", transcript)
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "Transcript copied to clipboard", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Transcript", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                IconButton(onClick = { showTranscriptSection = !showTranscriptSection }) {
                                    Icon(
                                        if (showTranscriptSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Toggle",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = showTranscriptSection) {
                            Column {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                SelectionContainer {
                                    Text(
                                        text = transcript,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 10,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Error Display
            if (uiState.errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = uiState.errorMessage ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Progress Indicator & Stop Button
            if (uiState.isLoading) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = uiState.progressMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.cancelSummarization() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop", tint = MaterialTheme.colorScheme.onError)
                            Spacer(Modifier.width(8.dp))
                            Text("Cancel / Stop Operation", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onError)
                        }
                    }
                }
            }

            // Live Diagnostic Activity Log
            if (uiState.liveLogs.isNotEmpty()) {
                val logScrollState = rememberScrollState()
                LaunchedEffect(uiState.liveLogs.size) {
                    logScrollState.animateScrollTo(logScrollState.maxValue)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Activity & Diagnostic Log",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (uiState.isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                }
                            }
                            TextButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("Diagnostic Logs", uiState.liveLogs.joinToString("\n"))
                                    )
                                    Toast.makeText(context, "Diagnostic logs copied", Toast.LENGTH_SHORT).show()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Logs", modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(logScrollState),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                uiState.liveLogs.forEach { logLine ->
                                    Text(
                                        text = logLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons
            if (!uiState.isLoading) {
                if (isMediaInput) {
                    // When media is attached or entered, give both "Extract Transcript" and "Summarize" options
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.extractTranscriptOnly() },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Transcript Only",
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }

                        Button(
                            onClick = { viewModel.startSummarization() },
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 56.dp),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Transcribe & Summarize",
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = { viewModel.startSummarization() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        enabled = uiState.inputText.isNotBlank() || uiState.selectedFileName != null,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (uiState.selectedFileName != null) "Summarize Document" else "Summarize with Gemini",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            // Results Section
            uiState.summaryResult?.let { result ->
                val isDark = isSystemInDarkTheme()
                val resultCardBg = if (isDark) Color(0xFF132238) else Color(0xFFEFF5FE)
                val resultCardBorder = if (isDark) Color(0xFF264066) else Color(0xFFCCE0FA)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, resultCardBorder),
                    colors = CardDefaults.cardColors(containerColor = resultCardBg)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Summary Result",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Gemini Summary", result.summaryText)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Summary copied to clipboard", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                            }
                        }

                        // Metadata Badges
                        Text(
                            text = "Model: ${result.modelUsed} | Key: ${result.accountUsed} | Stages: ${result.stepsCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (result.inputWords > 0) "Input: ${result.inputWords} words -> Output: ${result.outputWords} words" else "Output: ${result.outputWords} words",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        HorizontalDivider()

                        // Per-paragraph RTL or LTR aware display with rich Markdown rendering
                        val paragraphs = remember(result.summaryText) {
                            result.summaryText.split("\n\n").filter { it.isNotBlank() }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            paragraphs.forEach { paragraph ->
                                val isRtl = paragraph.count { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' } >
                                        paragraph.count { it in 'A'..'Z' || it in 'a'..'z' }
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides (if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
                                ) {
                                    SelectionContainer {
                                        Text(
                                            text = MarkdownRenderer.parse(paragraph),
                                            style = MaterialTheme.typography.bodyLarge,
                                            lineHeight = 26.sp,
                                            textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        // Export Options
                        Text("Export Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExportIconButton(
                                icon = Icons.Default.PictureAsPdf,
                                label = "PDF",
                                onClick = {
                                    pendingExportFormat = "pdf"
                                    dynamicExportLauncher.launch(Pair("Summary.pdf", "application/pdf"))
                                }
                            )
                            ExportIconButton(
                                icon = Icons.Default.Description,
                                label = "Word",
                                onClick = {
                                    pendingExportFormat = "docx"
                                    dynamicExportLauncher.launch(
                                        Pair("Summary.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                                    )
                                }
                            )
                            ExportIconButton(
                                icon = Icons.Default.Article,
                                label = "Markdown",
                                onClick = {
                                    pendingExportFormat = "md"
                                    dynamicExportLauncher.launch(Pair("Summary.md", "text/markdown"))
                                }
                            )
                            ExportIconButton(
                                icon = Icons.Default.TextSnippet,
                                label = "Text",
                                onClick = {
                                    pendingExportFormat = "txt"
                                    dynamicExportLauncher.launch(Pair("Summary.txt", "text/plain"))
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun ExportIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(4.dp)
    ) {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(50.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}
