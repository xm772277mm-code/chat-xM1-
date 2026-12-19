package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.core.content.ContextCompat
import android.provider.OpenableColumns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppPreferences
import com.example.data.BrowserUrlHelper
import com.example.data.ChatMessage
import com.example.data.ChatModelTier
import com.example.data.ChatThread
import com.example.data.CitedSource
import com.example.data.MadarAiEngine
import com.example.data.StreamMetrics
import com.example.operator.VoiceManager
import com.example.tools.AgentWorkspaceManager
import com.example.tools.GeminiVoiceEngine
import com.example.tools.GeminiVoiceOption
import com.example.ui.theme.MetricStyle
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusPending
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: MadarViewModel,
    modifier: Modifier = Modifier,
    onOpenDrawer: () -> Unit = {},
    onOpenUrlInBrowser: (String) -> Unit = {},
    onBrowseWithAgent: (String) -> Unit = {},
    onRunPhoneOperator: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val voiceManager = remember(context) { VoiceManager(context) }
    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }
    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val partialSpeech by voiceManager.partialText.collectAsStateWithLifecycle()

    val threadsState by viewModel.threadsState.collectAsStateWithLifecycle()
    val activeThreadId by viewModel.activeThreadId.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val selectedTier by viewModel.selectedModelTier.collectAsStateWithLifecycle()
    val useWebSearch by viewModel.useWebSearch.collectAsStateWithLifecycle()
    val useKnowledgeBase by viewModel.useKnowledgeBase.collectAsStateWithLifecycle()
    val useGoogleContext by viewModel.useGoogleContext.collectAsStateWithLifecycle()
    val googleSnapshot by viewModel.googleSnapshot.collectAsStateWithLifecycle()
    val queuedMessages by viewModel.queuedMessages.collectAsStateWithLifecycle()

    val threads = (threadsState as? DataUiState.Success)?.data.orEmpty()
    val messages = (messagesState as? DataUiState.Success)?.data.orEmpty()

    var inputText by remember { mutableStateOf("") }
    var attachedItems by remember { mutableStateOf<List<MadarAiEngine.ChatAttachment>>(emptyList()) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var showThreadsSheet by remember { mutableStateOf(false) }
    var showContextSheet by remember { mutableStateOf(false) }
    var threadToDelete by remember { mutableStateOf<ChatThread?>(null) }

    val attachUri: (Uri) -> Unit = { uri ->
        runCatching {
            val cr = context.contentResolver
            val mime = cr.getType(uri) ?: "application/octet-stream"
            var displayName = "attachment"
            cr.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(idx).orEmpty().ifBlank { "attachment" }
                }
            }
            val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            require(bytes.isNotEmpty() && bytes.size <= 18 * 1024 * 1024) {
                "حجم المرفق يجب أن يكون أقل من 18 ميجابايت."
            }
            attachedItems = (attachedItems + MadarAiEngine.ChatAttachment(displayName, mime, bytes)).takeLast(4)
        }.onFailure { err ->
            Toast.makeText(context, err.message ?: "تعذر قراءة الملف.", Toast.LENGTH_SHORT).show()
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(attachUri) }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(attachUri) }

    val listState = rememberLazyListState()
    val isGenerating = generationState is GenerationState.MatchingKnowledge ||
        generationState is GenerationState.ReadingGoogle ||
        generationState is GenerationState.SearchingWeb ||
        generationState is GenerationState.Streaming

    LaunchedEffect(messages.size, generationState) {
        val total = messages.size + (if (generationState !is GenerationState.Idle) 1 else 0)
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    if (showThreadsSheet) {
        ThreadsSheet(
            threads = threads,
            activeThreadId = activeThreadId,
            onDismiss = { showThreadsSheet = false },
            onNewThread = {
                viewModel.startNewThread()
                showThreadsSheet = false
            },
            onSelectThread = { thread ->
                viewModel.selectThread(thread)
                showThreadsSheet = false
            },
            onDeleteThread = { thread -> threadToDelete = thread }
        )
    }

    if (showContextSheet) {
        ContextSettingsSheet(
            useWebSearch = useWebSearch,
            useKnowledgeBase = useKnowledgeBase,
            useGoogleContext = useGoogleContext,
            isGoogleConnected = googleSnapshot.isConnected,
            onToggleWeb = viewModel::toggleWebSearch,
            onToggleKb = viewModel::toggleKnowledgeBase,
            onToggleGoogle = viewModel::toggleGoogleContext,
            onDismiss = { showContextSheet = false }
        )
    }

    threadToDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { threadToDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.chat_delete_thread_title)) },
            text = { Text(stringResource(R.string.chat_delete_thread_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteThread(t.id)
                        threadToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_thread")
                ) {
                    Text(stringResource(R.string.confirm_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { threadToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 12.dp)
    ) {
        // Zero-UI Minimal Header: Threads button | Model switcher | Context controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.size(48.dp).testTag("open_threads_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.cd_threads_menu),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clickable { showModelMenu = true }
                        .testTag("model_selector_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = selectedTier.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = showModelMenu,
                    onDismissRequest = { showModelMenu = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    ChatModelTier.entries.forEach { tier ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = tier.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = tier.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            trailingIcon = {
                                if (tier == selectedTier) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            },
                            onClick = {
                                viewModel.selectModelTier(tier)
                                showModelMenu = false
                            }
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showContextSheet = true },
                    modifier = Modifier.testTag("context_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "إعدادات السياق",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = { viewModel.startNewThread() },
                    modifier = Modifier.testTag("new_thread_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.chat_new_thread),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))

        // Conversational canvas
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val state = messagesState) {
                is DataUiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is DataUiState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is DataUiState.Success -> {
                    if (state.data.isEmpty() && generationState is GenerationState.Idle) {
                        MinimalEmptyState(
                            onPromptClick = { prompt ->
                                viewModel.sendChatMessage(prompt)
                            }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            items(state.data, key = { it.id.ifBlank { "${it.role}_${it.hashCode()}" } }) { msg ->
                                WorkspaceMessageRow(message = msg, onOpenUrlInBrowser = onOpenUrlInBrowser)
                            }

                            when (val gen = generationState) {
                                is GenerationState.MatchingKnowledge -> item(key = "gen_kb") {
                                    QuietStatusLine(stringResource(R.string.chat_stage_kb))
                                }
                                is GenerationState.ReadingGoogle -> item(key = "gen_g") {
                                    QuietStatusLine(stringResource(R.string.chat_stage_google))
                                }
                                is GenerationState.SearchingWeb -> item(key = "gen_w") {
                                    QuietStatusLine(stringResource(R.string.chat_stage_web))
                                }
                                is GenerationState.Streaming -> item(key = "gen_stream") {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (gen.partialText.isEmpty()) {
                                            QuietStatusLine(stringResource(R.string.chat_stage_ai))
                                        } else {
                                            Text(
                                                text = gen.partialText,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (gen.metrics.durationMs > 0L) {
                                            QuietMetricsCaption(
                                                metrics = gen.metrics,
                                                sources = gen.sources,
                                                expandedDefault = false,
                                                onOpenUrlInBrowser = onOpenUrlInBrowser
                                            )
                                        }
                                    }
                                }
                                is GenerationState.Error -> item(key = "gen_err") {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = gen.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = { viewModel.sendChatMessage(gen.lastPrompt) }) {
                                                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(stringResource(R.string.chat_retry))
                                            }
                                        }
                                    }
                                }
                                is GenerationState.Idle -> {}
                            }
                        }
                    }
                }
            }
        }

        // Active context hint line (ultra-quiet)
        val activeLabels = buildList {
            if (useWebSearch) add("ويب حي")
            if (useKnowledgeBase) add("قاعدة معتمدة")
            if (useGoogleContext && googleSnapshot.isConnected) add("Google متصل")
        }
        if (activeLabels.isNotEmpty()) {
            Text(
                text = activeLabels.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        val startChatVoice: () -> Unit = {
            voiceManager.stopSpeaking()
            voiceManager.startListening { spoken ->
                if (spoken.isNotBlank()) {
                    inputText = spoken
                }
            }
        }
        val chatMicLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) startChatVoice()
            else Toast.makeText(
                context,
                context.getString(R.string.operator_mic_permission_denied),
                Toast.LENGTH_SHORT
            ).show()
        }

        LaunchedEffect(isListening, partialSpeech) {
            if (isListening && partialSpeech.isNotBlank()) {
                inputText = partialSpeech
            }
        }

        // One-tap handoff pills when user pastes a link, types a browse command, or wants phone action
        val wantsBrowser = remember(inputText) {
            inputText.contains("https://", ignoreCase = true) ||
                BrowserUrlHelper.looksLikeDirectBrowseRequest(inputText)
        }
        val wantsPhoneOp = remember(inputText) {
            val t = inputText.trim().lowercase()
            t.startsWith("افتح ") || t.startsWith("شغل ") || t.startsWith("اضبط ") ||
                t.startsWith("ارجع") || t.contains("منبه") || t.contains("الواي فاي") || t.contains("بلوتوث")
        }
        AnimatedVisibility(visible = (wantsBrowser || wantsPhoneOp) && !isGenerating) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                if (wantsBrowser) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clickable {
                                val goal = inputText.trim()
                                inputText = ""
                                onBrowseWithAgent(goal)
                            }
                            .testTag("chat_open_in_browser_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.browser_open_in_app),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (wantsPhoneOp) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clickable {
                                val cmd = inputText.trim()
                                inputText = ""
                                onRunPhoneOperator(cmd)
                            }
                            .testTag("chat_run_operator_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.chat_quick_operator),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Attached Media Preview Chips
        if (attachedItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                attachedItems.forEachIndexed { idx, att ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = att.displayName.take(18),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = { attachedItems = attachedItems.filterIndexed { i, _ -> i != idx } },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Queued Messages waiting for the model to finish its current turn
        if (queuedMessages.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, StatusPending.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("chat_queued_strip")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "رسائل معلّقة بانتظار انتهاء النموذج (${queuedMessages.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusPending
                        )
                        if (!isGenerating) {
                            TextButton(onClick = viewModel::sendNextQueuedIfIdle) {
                                Text("إرسال الآن", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    queuedMessages.forEach { q ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScheduleSend,
                                contentDescription = null,
                                tint = StatusPending,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = q.prompt + if (q.attachments.isNotEmpty()) " (+${q.attachments.size} مرفق)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.removeQueuedMessage(q.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إزالة الرسالة المعلّقة",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quiet floating matte composer with integrated Attachment Picker & Voice Mic
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(
                        onClick = {
                            if (!AppPreferences.agentPermissions.value.allowMediaAttachments) {
                                Toast.makeText(
                                    context,
                                    "صلاحية الوسائط والملفات معطّلة من قائمة الإعدادات ← الحساب والصلاحيات.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                showAttachMenu = true
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("chat_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = "إرفاق وسائط أو ملفات",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showAttachMenu,
                        onDismissRequest = { showAttachMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text("صورة أو فيديو") },
                            onClick = {
                                showAttachMenu = false
                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("صوت أو PDF أو مستند أو كود") },
                            onClick = {
                                showAttachMenu = false
                                docPicker.launch(arrayOf("*/*"))
                            }
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (isListening) {
                            voiceManager.stopListening()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) startChatVoice()
                            else chatMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (isListening) StatusConnected.copy(alpha = 0.2f) else Color.Transparent,
                            CircleShape
                        )
                        .testTag("chat_mic_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.chat_voice_cd),
                        tint = if (isListening) StatusConnected else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                val canSend = inputText.isNotBlank() || attachedItems.isNotEmpty()
                val dispatchComposer: () -> Unit = {
                    if (canSend) {
                        val p = inputText
                        val atts = attachedItems
                        inputText = ""
                        attachedItems = emptyList()
                        if (!isGenerating && atts.isEmpty() && BrowserUrlHelper.looksLikeDirectBrowseRequest(p)) {
                            onBrowseWithAgent(p)
                        } else {
                            viewModel.sendChatMessage(p, atts)
                        }
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = when {
                                isListening -> stringResource(R.string.chat_voice_hint)
                                isGenerating -> "اكتب رسالة لتُعلّق حتى ينتهي النموذج…"
                                else -> stringResource(R.string.chat_input_hint)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { dispatchComposer() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )

                if (isGenerating && canSend) {
                    IconButton(
                        onClick = dispatchComposer,
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .testTag("chat_queue_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScheduleSend,
                            contentDescription = "تعليق الرسالة لحين انتهاء النموذج",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }

                if (isGenerating) {
                    IconButton(
                        onClick = viewModel::stopGeneration,
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                            .testTag("chat_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.chat_stop),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = dispatchComposer,
                        enabled = canSend,
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                color = if (canSend) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = CircleShape
                            )
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = stringResource(R.string.chat_send_cd),
                            tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalEmptyState(onPromptClick: (String) -> Unit) {
    val prompts = listOf(
        stringResource(R.string.chat_prompt_1),
        stringResource(R.string.chat_prompt_2),
        stringResource(R.string.chat_prompt_3)
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.chat_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.chat_empty_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            prompts.forEachIndexed { idx, prompt ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPromptClick(prompt) }
                        .testTag("starter_prompt_$idx")
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkspaceMessageRow(
    message: ChatMessage,
    onOpenUrlInBrowser: (String) -> Unit
) {
    val isModel = message.role == "model"
    if (!isModel) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.widthIn(max = 440.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    } else {
        val sources = remember(message.sourceTitles, message.sourceUrls) {
            message.sourceTitles.zip(message.sourceUrls) { title, url ->
                val kind = when {
                    url.startsWith("kb://") -> "kb"
                    url.contains("mail.google.com") -> "google"
                    else -> "web"
                }
                CitedSource(title, url, kind)
            }
        }
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val playingPath by GeminiVoiceEngine.playingPath.collectAsStateWithLifecycle()
        var voiceNotePath by remember(message.id) { mutableStateOf<String?>(null) }
        var generatingVoice by remember(message.id) { mutableStateOf(false) }
        val isPlayingThis = voiceNotePath != null && playingPath == voiceNotePath

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Real Gemini Voice Note (gemini-3.1-flash-tts-preview) action row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        val existing = voiceNotePath
                        if (existing != null) {
                            GeminiVoiceEngine.playOrStop(context, existing) { err ->
                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                            }
                        } else if (!generatingVoice) {
                            generatingVoice = true
                            scope.launch {
                                val res = GeminiVoiceEngine.generateVoiceNote(
                                    context = context,
                                    text = message.text,
                                    voice = GeminiVoiceOption.KORE
                                )
                                generatingVoice = false
                                res.onSuccess { note ->
                                    voiceNotePath = note.relativePath
                                    GeminiVoiceEngine.playOrStop(context, note.relativePath)
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        "تعذر توليد صوت Gemini: ${err.localizedMessage.orEmpty()}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isPlayingThis) StatusConnected.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (generatingVoice) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.5.dp)
                        } else {
                            Icon(
                                imageVector = when {
                                    isPlayingThis -> Icons.Rounded.Stop
                                    voiceNotePath != null -> Icons.Rounded.PlayArrow
                                    else -> Icons.Rounded.GraphicEq
                                },
                                contentDescription = "فويس نوت بصوت Gemini",
                                tint = if (isPlayingThis) StatusConnected else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = when {
                                generatingVoice -> "جارٍ توليد صوت جمناي…"
                                isPlayingThis -> "إيقاف الصوت"
                                voiceNotePath != null -> "تشغيل الفويس نوت"
                                else -> "صوت جمناي"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                voiceNotePath?.let { relPath ->
                    IconButton(
                        onClick = { AgentWorkspaceManager.shareFile(context, relPath) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "مشاركة الفويس نوت",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (message.durationMs > 0L || sources.isNotEmpty()) {
                QuietMetricsCaption(
                    metrics = StreamMetrics(
                        modelUsed = message.modelUsed.ifBlank { ChatModelTier.XM1.displayName },
                        ttftMs = message.ttftMs,
                        durationMs = message.durationMs,
                        outputTokens = message.outputTokens,
                        promptTokens = message.promptTokens,
                        tokensPerSecond = message.tokensPerSecond,
                        exactTokenCount = message.exactTokenCount
                    ),
                    sources = sources,
                    expandedDefault = false,
                    onOpenUrlInBrowser = onOpenUrlInBrowser
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuietMetricsCaption(
    metrics: StreamMetrics,
    sources: List<CitedSource>,
    expandedDefault: Boolean,
    onOpenUrlInBrowser: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(expandedDefault) }
    val tokenPrefix = if (metrics.exactTokenCount) "" else "~"
    val speedStr = String.format(Locale.US, "%.1f", metrics.tokensPerSecond)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = buildString {
                    append(metrics.modelUsed.ifBlank { "chat xM1" })
                    if (metrics.durationMs > 0L) {
                        append(" · $speedStr tok/s · ${metrics.ttftMs}ms · $tokenPrefix${metrics.outputTokens} tok")
                    }
                    if (sources.isNotEmpty()) append(" · ${sources.size} مصادر")
                },
                style = MetricStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
            )
        }
        AnimatedVisibility(visible = expanded && sources.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sources.forEach { src ->
                    val openable = src.url.startsWith("https://")
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.then(
                            if (openable) Modifier.clickable {
                                onOpenUrlInBrowser(src.url)
                            } else Modifier
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = src.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 180.dp)
                            )
                            if (openable) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = stringResource(R.string.cd_open_link),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuietStatusLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 1.8.dp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThreadsSheet(
    threads: List<ChatThread>,
    activeThreadId: String?,
    onDismiss: () -> Unit,
    onNewThread: () -> Unit,
    onSelectThread: (ChatThread) -> Unit,
    onDeleteThread: (ChatThread) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.chat_threads_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onNewThread) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.chat_new_thread))
                }
            }
            if (threads.isEmpty()) {
                Text(
                    text = "لا توجد جلسات محفوظة بعد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(threads, key = { it.id }) { thread ->
                        val active = thread.id == activeThreadId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.surfaceContainerHighest
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.outlineVariant
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectThread(thread) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = thread.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${thread.parsedModelTier.displayName} · ${thread.messageCount} رسالة",
                                        style = MetricStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteThread(thread) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.confirm_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContextSettingsSheet(
    useWebSearch: Boolean,
    useKnowledgeBase: Boolean,
    useGoogleContext: Boolean,
    isGoogleConnected: Boolean,
    onToggleWeb: () -> Unit,
    onToggleKb: () -> Unit,
    onToggleGoogle: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "مصادر السياق لنموذج chat xM1",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            ContextToggleRow(stringResource(R.string.chat_toggle_web), "Wikipedia وDuckDuckGo وقراءة الروابط", useWebSearch, onToggleWeb)
            ContextToggleRow(stringResource(R.string.chat_toggle_kb), "دمج المعارف المعتمدة تلقائيًا", useKnowledgeBase, onToggleKb)
            ContextToggleRow(
                stringResource(R.string.chat_toggle_google),
                if (isGoogleConnected) "متصل بـ Gmail وCalendar وDrive" else "فعّل الربط من تبويب «الربط» أولًا",
                useGoogleContext && isGoogleConnected,
                onToggleGoogle
            )
        }
    }
}

@Composable
private fun ContextToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
