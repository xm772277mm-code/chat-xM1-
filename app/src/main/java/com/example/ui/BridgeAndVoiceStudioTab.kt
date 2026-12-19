package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppPreferences
import com.example.tools.AgentWorkspaceManager
import com.example.tools.ConnectionProbeResult
import com.example.tools.DeveloperToolsClient
import com.example.tools.GeminiVoiceEngine
import com.example.tools.GeminiVoiceOption
import com.example.tools.GeneratedVoiceNote
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnectedBg
import com.example.ui.theme.StatusConnectedInk
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerInk
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingInk
import kotlinx.coroutines.launch

@Composable
fun BridgeAndVoiceStudioTab(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playingPath by GeminiVoiceEngine.playingPath.collectAsStateWithLifecycle()

    // SSH probe state
    var sshHost by remember { mutableStateOf("") }
    var sshPort by remember { mutableStateOf("22") }
    var sshUser by remember { mutableStateOf("root") }
    var sshCmd by remember { mutableStateOf("uname -a") }
    var sshProbing by remember { mutableStateOf(false) }
    var sshProbeResult by remember { mutableStateOf<ConnectionProbeResult?>(null) }

    // ADB / Shizuku state
    var statusRefreshTick by remember { mutableIntStateOf(0) }
    val bridgeStatus = remember(statusRefreshTick) { DeveloperToolsClient.inspectDeviceBridge(context) }
    var adbHost by remember { mutableStateOf("127.0.0.1") }
    var adbPort by remember { mutableStateOf("5555") }
    var adbProbing by remember { mutableStateOf(false) }
    var adbProbeResult by remember { mutableStateOf<ConnectionProbeResult?>(null) }

    // Gemini Voice Note Studio state
    var voiceText by remember { mutableStateOf("") }
    var selectedVoice by remember { mutableStateOf(GeminiVoiceOption.KORE) }
    var generatingVoice by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var lastVoiceNote by remember { mutableStateOf<GeneratedVoiceNote?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // 1. Gemini Natural Voice Notes Studio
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
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "استوديو الفويس نوتس بصوت Gemini الطبيعي",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "يولّد تسجيلات صوتية حقيقية بصوت Gemini السحابي (بدون صوت الجهاز الآلي)، ويحفظها كملف WAV قابل للتشغيل والمشاركة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GeminiVoiceOption.entries.forEach { option ->
                            val selected = selectedVoice == option
                            Surface(
                                onClick = { selectedVoice = option },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = option.arabicLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = voiceText,
                        onValueChange = { voiceText = it },
                        minLines = 2,
                        maxLines = 4,
                        label = { Text("النص المطلوب تحويله لفويس نوت") },
                        placeholder = { Text("أهلًا بك! تم تجهيز ملفات المشروع بنجاح…") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_studio_input")
                    )
                    Button(
                        onClick = {
                            if (voiceText.isBlank()) {
                                voiceError = "اكتب النص أولًا."
                                return@Button
                            }
                            generatingVoice = true
                            voiceError = null
                            scope.launch {
                                val res = GeminiVoiceEngine.generateVoiceNote(context, voiceText, selectedVoice)
                                generatingVoice = false
                                res.onSuccess { note ->
                                    lastVoiceNote = note
                                }.onFailure { e ->
                                    voiceError = e.message ?: "تعذر توليد الفويس نوت من Gemini."
                                }
                            }
                        },
                        enabled = !generatingVoice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("voice_studio_generate_button")
                    ) {
                        if (generatingVoice) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ توليد صوت Gemini…")
                        } else {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("توليد فويس نوت بصوت Gemini")
                        }
                    }
                    voiceError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = StatusDangerInk)
                    }
                    lastVoiceNote?.let { note ->
                        val isPlaying = playingPath == note.relativePath
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = StatusConnectedBg,
                            border = BorderStroke(1.dp, StatusConnected.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        GeminiVoiceEngine.playOrStop(context, note.relativePath) { err ->
                                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                                        tint = StatusConnected
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${note.voiceName} · ${AgentWorkspaceManager.formatBytes(note.sizeBytes)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StatusConnectedInk
                                    )
                                    Text(
                                        text = note.fileName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { AgentWorkspaceManager.shareFile(context, note.relativePath) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "مشاركة الصوت", tint = StatusConnectedInk)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. SSH Endpoint Probe & Script Builder
        item {
            val builtSsh = DeveloperToolsClient.buildSshCommand(
                user = sshUser,
                host = sshHost,
                port = sshPort.toIntOrNull() ?: 22,
                remoteCmd = sshCmd
            )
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
                        Icon(Icons.Rounded.Lan, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text("جسر SSH (فحص فعلي وتجهيز أوامر)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = sshHost,
                            onValueChange = { sshHost = it },
                            singleLine = true,
                            label = { Text("الخادم (IP/Domain)") },
                            modifier = Modifier
                                .weight(1.7f)
                                .testTag("ssh_host_input")
                        )
                        OutlinedTextField(
                            value = sshPort,
                            onValueChange = { sshPort = it.filter { ch -> ch.isDigit() }.take(5) },
                            singleLine = true,
                            label = { Text("المنفذ") },
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = sshUser,
                            onValueChange = { sshUser = it },
                            singleLine = true,
                            label = { Text("المستخدم") },
                            modifier = Modifier.weight(0.9f)
                        )
                        OutlinedTextField(
                            value = sshCmd,
                            onValueChange = { sshCmd = it },
                            singleLine = true,
                            label = { Text("الأمر (اختياري)") },
                            modifier = Modifier.weight(1.6f)
                        )
                    }
                    androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = builtSsh,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (!AppPreferences.agentPermissions.value.allowSshBridge) {
                                    sshProbeResult = ConnectionProbeResult(
                                        reachable = false,
                                        latencyMs = 0L,
                                        banner = "",
                                        message = "صلاحية SSH معطّلة من قائمة الإعدادات ← الحساب والصلاحيات."
                                    )
                                    return@Button
                                }
                                sshProbing = true
                                scope.launch {
                                    sshProbeResult = DeveloperToolsClient.probeEndpoint(
                                        hostRaw = sshHost,
                                        port = sshPort.toIntOrNull() ?: 22,
                                        readBanner = true
                                    )
                                    sshProbing = false
                                }
                            },
                            enabled = !sshProbing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ssh_probe_button")
                        ) {
                            if (sshProbing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            else Text("فحص الاتصال")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val name = "ssh_${System.currentTimeMillis()}.sh"
                                    AgentWorkspaceManager.saveTextFile(context, "tools/$name", "#!/usr/bin/env sh\n$builtSsh\n")
                                    Toast.makeText(context, "تم الحفظ في tools/$name", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "خطأ", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "حفظ سكربت", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = { copyToolText(context, "ssh", builtSsh) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ الأمر", modifier = Modifier.size(18.dp))
                        }
                    }
                    sshProbeResult?.let { probe ->
                        ProbeResultBadge(probe)
                    }
                }
            }
        }

        // 3. ADB Wireless Debugging & Shizuku Bridge Diagnostics
        item {
            val builtAdb = DeveloperToolsClient.buildAdbCommand(
                host = adbHost,
                port = adbPort.toIntOrNull() ?: 5555,
                command = "shell getprop ro.product.model"
            )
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
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DeveloperMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text("ADB اللاسلكي و Shizuku", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = { statusRefreshTick++ }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "تحديث الحالة")
                        }
                    }
                    StatusLine("تطبيق Shizuku", bridgeStatus.shizukuInstalled, "مثبّت", "غير مثبّت")
                    StatusLine("خيارات المطوّر", bridgeStatus.developerOptionsEnabled, "مفعّلة", "معطّلة")
                    StatusLine("تصحيح أخطاء USB (ADB)", bridgeStatus.adbUsbEnabled, "مفعّل", "معطّل")
                    Text(
                        text = "يلزم تفعيل Wireless Debugging يدويًا وإقران الكود أو تشغيل Shizuku من تطبيقه الرسمي لاحترام حماية Android.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { DeveloperToolsClient.openDeveloperOptions(context) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خيارات المطوّر")
                        }
                        if (bridgeStatus.shizukuInstalled) {
                            Button(
                                onClick = { DeveloperToolsClient.openShizukuApp(context) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("فتح Shizuku")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = adbHost,
                            onValueChange = { adbHost = it },
                            singleLine = true,
                            label = { Text("مضيف ADB") },
                            modifier = Modifier.weight(1.6f)
                        )
                        OutlinedTextField(
                            value = adbPort,
                            onValueChange = { adbPort = it.filter { ch -> ch.isDigit() }.take(5) },
                            singleLine = true,
                            label = { Text("المنفذ") },
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (!AppPreferences.agentPermissions.value.allowAdbShizukuBridge) {
                                    adbProbeResult = ConnectionProbeResult(
                                        reachable = false,
                                        latencyMs = 0L,
                                        banner = "",
                                        message = "صلاحية ADB/Shizuku معطّلة من قائمة الإعدادات ← الحساب والصلاحيات."
                                    )
                                    return@Button
                                }
                                adbProbing = true
                                scope.launch {
                                    adbProbeResult = DeveloperToolsClient.probeEndpoint(
                                        hostRaw = adbHost,
                                        port = adbPort.toIntOrNull() ?: 5555,
                                        readBanner = false
                                    )
                                    adbProbing = false
                                }
                            },
                            enabled = !adbProbing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("adb_probe_button")
                        ) {
                            if (adbProbing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            else Text("فحص منفذ ADB")
                        }
                        OutlinedButton(
                            onClick = { copyToolText(context, "adb", builtAdb) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ أمر ADB", modifier = Modifier.size(18.dp))
                        }
                    }
                    adbProbeResult?.let { probe ->
                        ProbeResultBadge(probe)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ProbeResultBadge(probe: ConnectionProbeResult) {
    val tint = if (probe.reachable) StatusConnected else StatusDanger
    val ink = if (probe.reachable) StatusConnectedInk else StatusDangerInk
    Surface(
        shape = MaterialTheme.shapes.small,
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (probe.reachable) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = probe.message,
                style = MaterialTheme.typography.bodySmall,
                color = ink
            )
        }
    }
}

@Composable
private fun StatusLine(label: String, active: Boolean, activeText: String, inactiveText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(
            text = if (active) activeText else inactiveText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (active) StatusConnectedInk else StatusPendingInk
        )
    }
}
