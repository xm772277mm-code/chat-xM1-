package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tools.AgentWorkspaceManager
import com.example.tools.GeminiVoiceEngine
import com.example.tools.GeneratedProjectResult
import com.example.tools.ProjectGenerator
import com.example.tools.WorkspaceItem
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnectedBg
import com.example.ui.theme.StatusConnectedInk
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerInk
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingInk
import kotlinx.coroutines.launch

@Composable
fun ToolsWorkspaceScreen(
    modifier: Modifier = Modifier
) {
    var innerTab by remember { mutableIntStateOf(0) } // 0 = Workspace/Shell, 1 = Projects/Cloud IDEs, 2 = SSH/ADB/Voice

    DisposableEffect(Unit) {
        onDispose { GeminiVoiceEngine.stopPlayback() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Calm matte inner segment switcher
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "المساحة والطرفية", Icons.Rounded.Folder),
                    Triple(1, "توليد المشاريع", Icons.Rounded.Code),
                    Triple(2, "SSH / ADB / صوت", Icons.Rounded.Terminal)
                )
                tabs.forEach { (idx, label, icon) ->
                    val selected = innerTab == idx
                    Surface(
                        onClick = { innerTab = idx },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("tools_inner_tab_$idx")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (innerTab) {
                0 -> WorkspaceAndShellTab(modifier = Modifier.widthIn(max = 720.dp))
                1 -> CloudProjectGeneratorTab(modifier = Modifier.widthIn(max = 720.dp))
                else -> BridgeAndVoiceStudioTab(modifier = Modifier.widthIn(max = 720.dp))
            }
        }
    }
}

@Composable
private fun WorkspaceAndShellTab(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playingPath by GeminiVoiceEngine.playingPath.collectAsStateWithLifecycle()

    var currentSubPath by remember { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }
    val items = remember(currentSubPath, refreshTick) {
        AgentWorkspaceManager.listItems(context, currentSubPath)
    }

    var downloadUrl by remember { mutableStateOf("") }
    var pendingConsentUrl by remember { mutableStateOf<String?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }

    var previewItem by remember { mutableStateOf<WorkspaceItem?>(null) }
    var previewContent by remember { mutableStateOf("") }

    var shellCommand by remember { mutableStateOf("") }
    var shellHistory by remember {
        mutableStateOf(
            listOf(
                "$ help",
                AgentWorkspaceManager.runSandboxedShell(context, "help")
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // Consent-gated safe HTTPS downloader
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = StatusConnected,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "مساحة الوكيل المعزولة وتحميل الأدوات",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "يُخزَّن كل ما يحمّله الوكيل داخل مجلد خاص معزول بعد موافقتك الصريحة. تُحظر الملفات التنفيذية (.apk / .dex / .so / .jar / .exe) لحماية جهازك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = downloadUrl,
                        onValueChange = { downloadUrl = it },
                        singleLine = true,
                        label = { Text("رابط أداة أو بيانات (https://)") },
                        placeholder = { Text("https://example.com/script.py") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workspace_download_url_input")
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val trimmed = downloadUrl.trim()
                                if (trimmed.isBlank()) {
                                    statusMessage = "أدخل رابط https:// أولًا."
                                    isErrorStatus = true
                                } else {
                                    pendingConsentUrl = trimmed
                                }
                            },
                            enabled = !downloading,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("workspace_download_consent_button")
                        ) {
                            if (downloading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("طلب تحميل بموافقة")
                            }
                        }
                        OutlinedButton(
                            onClick = { refreshTick++ },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("workspace_refresh_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", modifier = Modifier.size(18.dp))
                        }
                    }
                    statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isErrorStatus) StatusDangerInk else StatusConnectedInk
                        )
                    }
                }
            }
        }

        // Workspace breadcrumb header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (currentSubPath.isNotBlank()) {
                        IconButton(
                            onClick = {
                                currentSubPath = if ('/' in currentSubPath) {
                                    currentSubPath.substringBeforeLast('/')
                                } else {
                                    ""
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("workspace_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "رجوع"
                            )
                        }
                    }
                    Text(
                        text = if (currentSubPath.isBlank()) "/agent_workspace" else "/agent_workspace/$currentSubPath",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${items.size} عنصر",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (items.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "هذا المجلد فارغ حاليًا.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(items, key = { it.relativePath }) { item ->
                val isAudio = item.mimeType.startsWith("audio/")
                val isPlaying = playingPath == item.relativePath
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isPlaying) StatusConnected.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (item.isDirectory) {
                                currentSubPath = item.relativePath
                            } else if (isAudio) {
                                GeminiVoiceEngine.playOrStop(context, item.relativePath) { err ->
                                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                previewContent = runCatching {
                                    AgentWorkspaceManager.readTextPreview(context, item.relativePath)
                                }.getOrDefault("تعذر عرض معاينة نصية لهذا الملف.")
                                previewItem = item
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                item.isDirectory -> Icons.Rounded.Folder
                                isAudio -> Icons.Rounded.GraphicEq
                                else -> Icons.Rounded.Description
                            },
                            contentDescription = null,
                            tint = when {
                                isPlaying -> StatusConnected
                                item.isDirectory -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (item.isDirectory) "${item.sizeBytes} عنصر" else AgentWorkspaceManager.formatBytes(item.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!item.isDirectory) {
                            if (isAudio) {
                                IconButton(
                                    onClick = {
                                        GeminiVoiceEngine.playOrStop(context, item.relativePath) { err ->
                                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                                        tint = if (isPlaying) StatusConnected else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { AgentWorkspaceManager.shareFile(context, item.relativePath) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "مشاركة الملف",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (AgentWorkspaceManager.deleteItem(context, item.relativePath)) {
                                    refreshTick++
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "حذف",
                                tint = StatusDanger
                            )
                        }
                    }
                }
            }
        }

        // Sandboxed Local Shell Terminal
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "الطرفية المعزولة لمساحة الوكيل",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "طرفية آمنة محصورة داخل مجلد الوكيل (ليست root). للتحكم في خوادم أو أجهزة أخرى استخدم تبويب SSH / ADB.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = Color(0xFF0D0F12),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                shellHistory.takeLast(14).forEach { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (line.startsWith("$ ")) Color(0xFF93C5FD) else Color(0xFFE5E7EB)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = shellCommand,
                            onValueChange = { shellCommand = it },
                            singleLine = true,
                            placeholder = { Text("ls tools | pwd | mkdir demo | date") },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("workspace_shell_input")
                        )
                        Button(
                            onClick = {
                                val cmd = shellCommand.trim()
                                if (cmd.isNotEmpty()) {
                                    val out = AgentWorkspaceManager.runSandboxedShell(context, cmd)
                                    shellHistory = (shellHistory + "$ $cmd" + out).takeLast(30)
                                    shellCommand = ""
                                    refreshTick++
                                }
                            },
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("workspace_shell_run_button")
                        ) {
                            Text("تنفيذ")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Explicit User Consent Dialog before downloading any file
    pendingConsentUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { pendingConsentUrl = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("موافقة قبل التحميل") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("يريد الوكيل تحميل هذا الملف وحفظه داخل مساحة العمل المعزولة (tools/):")
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "الحد الأقصى 12 MB. تُرفض تلقائيًا الملفات التنفيذية (.apk/.dex/.so/.jar/.exe) وأي روابط غير مشفرة.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConsentUrl = null
                        downloading = true
                        statusMessage = null
                        scope.launch {
                            val res = AgentWorkspaceManager.downloadSafeFileWithConsent(context, url, "tools")
                            downloading = false
                            res.onSuccess { file ->
                                statusMessage = "تم الحفظ بنجاح في tools/${file.name}"
                                isErrorStatus = false
                                downloadUrl = ""
                                currentSubPath = "tools"
                                refreshTick++
                            }.onFailure { e ->
                                statusMessage = e.message ?: "تعذر التحميل."
                                isErrorStatus = true
                            }
                        }
                    }
                ) {
                    Text("أوافق، احفظ الملف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConsentUrl = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Text Preview Dialog
    previewItem?.let { item ->
        AlertDialog(
            onDismissRequest = { previewItem = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = item.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = previewContent.ifBlank { "(ملف فارغ)" },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { AgentWorkspaceManager.shareFile(context, item.relativePath) }) {
                    Text("مشاركة")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewItem = null }) {
                    Text("إغلاق")
                }
            }
        )
    }
}

@Composable
private fun CloudProjectGeneratorTab(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var projectPrompt by remember { mutableStateOf("") }
    var generating by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<GeneratedProjectResult?>(null) }
    var previewFile by remember { mutableStateOf<Pair<String, String>?>(null) }

    val cloudIdes = remember {
        listOf(
            Triple("Google Cloud Shell", "طرفية سحابية مجانية لتشغيل المشاريع", "https://shell.cloud.google.com"),
            Triple("Firebase Studio (IDX)", "بيئة برمجية سحابية كاملة من Google", "https://idx.google.com"),
            Triple("Firebase Console", "إدارة قواعد البيانات والنشر والمصادقة", "https://console.firebase.google.com"),
            Triple("Google Colab", "دفاتر Python والذكاء الاصطناعي السحابية", "https://colab.research.google.com")
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "مولّد المشاريع البرمجية (chat xM1)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "يولّد ملفات مشروع كاملة حقيقية ويحفظها داخل /agent_workspace/projects/ مع إمكانية مشاركتها أو فتحها داخل بيئة Google السحابية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = projectPrompt,
                        onValueChange = { projectPrompt = it },
                        minLines = 3,
                        maxLines = 5,
                        label = { Text("صف المشروع المطلوب") },
                        placeholder = { Text("مثال: واجهة API بسيطة بلغة Python FastAPI لإدارة المهام مع README وملف Dockerfile") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("project_generator_input")
                    )
                    Button(
                        onClick = {
                            if (projectPrompt.trim().length < 6) {
                                errorMsg = "اكتب وصفًا أوضح للمشروع (6 أحرف على الأقل)."
                                return@Button
                            }
                            generating = true
                            errorMsg = null
                            scope.launch {
                                val res = ProjectGenerator.generateAndSaveProject(context, projectPrompt)
                                generating = false
                                res.onSuccess { generated ->
                                    result = generated
                                }.onFailure { e ->
                                    errorMsg = e.message ?: "تعذر توليد المشروع."
                                }
                            }
                        },
                        enabled = !generating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("project_generator_button")
                    ) {
                        if (generating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ توليد الملفات وحفظها…")
                        } else {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("توليد وحفظ المشروع")
                        }
                    }
                    errorMsg?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusDangerInk
                        )
                    }
                }
            }
        }

        result?.let { generated ->
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = StatusConnectedBg,
                    border = BorderStroke(1.dp, StatusConnected.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusConnected, modifier = Modifier.size(20.dp))
                            Text(
                                text = "تم حفظ المشروع: ${generated.projectName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusConnectedInk
                            )
                        }
                        Text(
                            text = generated.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "/agent_workspace/${generated.folderRelativePath}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        generated.files.forEach { file ->
                            val fullRel = "${generated.folderRelativePath}/${file.path}"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { previewFile = file.path to file.content }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = file.path,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { copyToolText(context, file.path, file.content) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { AgentWorkspaceManager.shareFile(context, fullRel) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "مشاركة", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Google Cloud IDEs handoff section
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudQueue,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "البيئات السحابية الرسمية من Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "لا يمنح Firebase AI Logic صلاحية طرفية VM مباشرة، لذا يمكنك فتح بيئة Google السحابية الآمنة مباشرة لتشغيل أو رفع المشاريع المولّدة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    cloudIdes.forEach { (title, subtitle, url) ->
                        Surface(
                            onClick = { CustomTabLauncher.openSecurely(context, url) },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "فتح",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    previewFile?.let { (name, body) ->
        AlertDialog(
            onDismissRequest = { previewFile = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { copyToolText(context, name, body) }) {
                    Text("نسخ الكود")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewFile = null }) {
                    Text("إغلاق")
                }
            }
        )
    }
}

internal fun copyToolText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
}
