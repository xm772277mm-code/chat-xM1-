package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.operator.DeviceActionExecutor
import com.example.operator.MadarAccessibilityService
import com.example.operator.OperatorSafety
import com.example.operator.OperatorStepLog
import com.example.operator.VoiceManager
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnectedBg
import com.example.ui.theme.StatusConnectedInk
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusDangerInk
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingInk

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OperatorScreen(
    operatorViewModel: OperatorViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val voiceManager = remember(context) { VoiceManager(context) }
    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }

    val serviceConnected by MadarAccessibilityService.isConnected.collectAsStateWithLifecycle()
    var enabledInSettings by remember {
        mutableStateOf(MadarAccessibilityService.isEnabledInSettings(context))
    }
    var overlayPermissionGranted by remember {
        mutableStateOf(DeviceActionExecutor.canDrawOverlays(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabledInSettings = MadarAccessibilityService.isEnabledInSettings(context)
                overlayPermissionGranted = DeviceActionExecutor.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accessibilityActive = serviceConnected || enabledInSettings

    val isRunning by operatorViewModel.isRunning.collectAsStateWithLifecycle()
    val statusText by operatorViewModel.statusText.collectAsStateWithLifecycle()
    val steps by operatorViewModel.steps.collectAsStateWithLifecycle()
    val finalMessage by operatorViewModel.finalMessage.collectAsStateWithLifecycle()
    val opError by operatorViewModel.errorMessage.collectAsStateWithLifecycle()
    val speakReplies by operatorViewModel.speakReplies.collectAsStateWithLifecycle()
    val pendingConfirmation by operatorViewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val overlayRunning by operatorViewModel.overlayRunning.collectAsStateWithLifecycle()
    val lastLatencyMs by operatorViewModel.lastLatencyMs.collectAsStateWithLifecycle()
    val lastWasFast by operatorViewModel.lastWasLocalFastPath.collectAsStateWithLifecycle()

    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val partialText by voiceManager.partialText.collectAsStateWithLifecycle()
    val voiceError by voiceManager.errorMessage.collectAsStateWithLifecycle()

    var commandInput by remember { mutableStateOf("") }
    var showDisclosureDialog by remember { mutableStateOf(false) }
    var showOverlayDisclosureDialog by remember { mutableStateOf(false) }

    val startOverlayAction: () -> Unit = {
        val started = DeviceActionExecutor.startFloatingOverlay(context)
        if (started) {
            Toast.makeText(
                context,
                context.getString(R.string.operator_overlay_started_toast),
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                context,
                context.getString(R.string.operator_overlay_perm_needed),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Overlay still works via its foreground service; proceed cleanly either way
        startOverlayAction()
    }

    val handleToggleOverlay: () -> Unit = {
        if (overlayRunning) {
            DeviceActionExecutor.stopFloatingOverlay(context)
        } else if (!overlayPermissionGranted) {
            showOverlayDisclosureDialog = true
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startOverlayAction()
        }
    }

    val startVoiceCapture: () -> Unit = {
        focusManager.clearFocus()
        voiceManager.stopSpeaking()
        voiceManager.startListening { spoken ->
            commandInput = spoken
            operatorViewModel.executeCommand(context, spoken, voiceManager::speak)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            Toast.makeText(
                context,
                context.getString(R.string.operator_mic_permission_denied),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val handleMicClick: () -> Unit = {
        if (isListening) {
            voiceManager.stopListening()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startVoiceCapture()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val submitCommand: (String) -> Unit = { raw ->
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty() && !isRunning) {
            focusManager.clearFocus()
            voiceManager.stopListening()
            commandInput = trimmed
            operatorViewModel.executeCommand(context, trimmed, voiceManager::speak)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Accessibility Status & Controls Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (accessibilityActive) StatusConnected.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (accessibilityActive) StatusConnected else StatusPending
                                    )
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.operator_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        if (accessibilityActive) R.string.operator_status_enabled
                                        else R.string.operator_status_disabled
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (accessibilityActive) StatusConnectedInk else StatusPendingInk
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (speakReplies) voiceManager.stopSpeaking()
                                operatorViewModel.toggleSpeakReplies()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("operator_tts_toggle")
                        ) {
                            Icon(
                                imageVector = if (speakReplies) Icons.AutoMirrored.Rounded.VolumeUp
                                else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.operator_tts_toggle_cd),
                                tint = if (speakReplies) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!accessibilityActive) {
                            Button(
                                onClick = { showDisclosureDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("operator_enable_a11y_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccessibilityNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.operator_enable_a11y),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusConnectedBg,
                                border = BorderStroke(1.dp, StatusConnected.copy(alpha = 0.35f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = StatusConnectedInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.operator_active_badge),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StatusConnectedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showDisclosureDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("operator_a11y_settings_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.operator_manage_a11y),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.operator_transparency_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Floating Overlay & Lock-Screen Operator Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (overlayRunning) StatusConnected.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (overlayRunning) StatusConnected else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.operator_overlay_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    if (overlayRunning) R.string.operator_overlay_active
                                    else R.string.operator_overlay_inactive
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (overlayRunning) StatusConnectedInk else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = handleToggleOverlay,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (overlayRunning) StatusDangerBg else MaterialTheme.colorScheme.primary,
                                contentColor = if (overlayRunning) StatusDangerInk else MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("operator_overlay_toggle")
                        ) {
                            Text(
                                text = stringResource(
                                    when {
                                        overlayRunning -> R.string.operator_overlay_stop
                                        !overlayPermissionGranted -> R.string.operator_overlay_perm_btn
                                        else -> R.string.operator_overlay_start
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { DeviceActionExecutor.openLockScreenOperator(context, autoListen = false) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("operator_lock_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.operator_lock_open_btn),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Active Voice Listening Banner
            AnimatedVisibility(visible = isListening || !voiceError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isListening) StatusConnectedBg else StatusDangerBg,
                    border = BorderStroke(
                        1.dp,
                        if (isListening) StatusConnected.copy(alpha = 0.45f)
                        else StatusDanger.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (isListening) StatusConnectedInk else StatusDangerInk,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = when {
                                isListening && partialText.isNotBlank() -> partialText
                                isListening -> stringResource(R.string.operator_listening_hint)
                                else -> voiceError.orEmpty()
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isListening) StatusConnectedInk else StatusDangerInk,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Mission Shortcuts
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.operator_quick_missions),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OperatorSafety.quickMissions.forEachIndexed { idx, mission ->
                        Surface(
                            onClick = { submitCommand(mission.command) },
                            enabled = !isRunning,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("operator_quick_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = mission.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Live Execution Status
            AnimatedVisibility(visible = isRunning && statusText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { operatorViewModel.stopExecution() },
                            modifier = Modifier.testTag("operator_stop_inline")
                        ) {
                            Text(
                                text = stringResource(R.string.browser_agent_stop),
                                color = StatusDangerInk
                            )
                        }
                    }
                }
            }

            // Error Card
            if (!opError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusDangerBg,
                    border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = StatusDangerInk,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = opError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusDangerInk
                        )
                    }
                }
            }

            // Final Reply Card
            if (!finalMessage.isNullOrBlank()) {
                val replyText = finalMessage.orEmpty()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusConnected,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.operator_result_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (lastLatencyMs != null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (lastWasFast) StatusConnectedBg else MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            if (lastWasFast) StatusConnected.copy(alpha = 0.35f)
                                            else MaterialTheme.colorScheme.outline
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Speed,
                                                contentDescription = null,
                                                tint = if (lastWasFast) StatusConnectedInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = "${lastLatencyMs}ms",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                    color = if (lastWasFast) StatusConnectedInk else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = stringResource(
                                                    if (lastWasFast) R.string.operator_speed_fast
                                                    else R.string.operator_speed_cloud
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (lastWasFast) StatusConnectedInk else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { voiceManager.speak(replyText) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("operator_speak_reply")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = stringResource(R.string.operator_speak_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("operator_reply", replyText))
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.operator_copied),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("operator_copy_reply")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.vault_copy),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = replyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Live Step Timeline
            if (steps.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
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
                            Text(
                                text = stringResource(R.string.operator_log_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = { operatorViewModel.clearLogs() },
                                enabled = !isRunning,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("operator_clear_log")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.operator_clear_log_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        steps.forEach { step ->
                            OperatorStepRow(step)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Bottom Voice & Text Command Composer
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isListening) StatusConnected else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (isListening) StatusConnected else MaterialTheme.colorScheme.outline
                    )
                ) {
                    IconButton(
                        onClick = handleMicClick,
                        enabled = !isRunning,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("operator_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.operator_mic_cd),
                            tint = if (isListening) MaterialTheme.colorScheme.background
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.operator_command_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitCommand(commandInput) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("operator_command_input")
                )

                Surface(
                    shape = CircleShape,
                    color = if (isRunning) StatusDangerBg else MaterialTheme.colorScheme.primary
                ) {
                    IconButton(
                        onClick = {
                            if (isRunning) operatorViewModel.stopExecution()
                            else submitCommand(commandInput)
                        },
                        enabled = isRunning || commandInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("operator_send_button")
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                            contentDescription = stringResource(
                                if (isRunning) R.string.browser_agent_stop else R.string.chat_send_cd
                            ),
                            tint = if (isRunning) StatusDangerInk
                            else MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }

    // Prominent Disclosure Dialog for Android Accessibility Service (Play Policy compliant)
    if (showDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AccessibilityNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.operator_disclosure_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.operator_disclosure_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDisclosureDialog = false
                        DeviceActionExecutor.openAccessibilitySettings(context)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("operator_disclosure_agree")
                ) {
                    Text(stringResource(R.string.operator_disclosure_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDisclosureDialog = false },
                    modifier = Modifier.testTag("operator_disclosure_cancel")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Prominent Disclosure Dialog for Android Draw-Over-Other-Apps (SYSTEM_ALERT_WINDOW)
    if (showOverlayDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showOverlayDisclosureDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.operator_overlay_disclosure_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.operator_overlay_disclosure_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOverlayDisclosureDialog = false
                        DeviceActionExecutor.openOverlaySettings(context)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("operator_overlay_disclosure_agree")
                ) {
                    Text(stringResource(R.string.operator_overlay_disclosure_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showOverlayDisclosureDialog = false },
                    modifier = Modifier.testTag("operator_overlay_disclosure_cancel")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Human-in-the-loop Sensitive Action Gate
    pendingConfirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = { operatorViewModel.resolveConfirmation(false) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = StatusPending
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.operator_sensitive_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.operator_sensitive_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusPendingBg,
                        border = BorderStroke(1.dp, StatusPending.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = pending.description,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = StatusPendingInk,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { operatorViewModel.resolveConfirmation(true) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("operator_sensitive_confirm")
                ) {
                    Text(stringResource(R.string.operator_sensitive_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { operatorViewModel.resolveConfirmation(false) },
                    modifier = Modifier.testTag("operator_sensitive_cancel")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun OperatorStepRow(step: OperatorStepLog) {
    val bgColor = when {
        step.isError -> StatusDangerBg
        step.isSensitive -> StatusPendingBg
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = when {
        step.isError -> StatusDanger.copy(alpha = 0.35f)
        step.isSensitive -> StatusPending.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outline
    }
    val textColor = when {
        step.isError -> StatusDangerInk
        step.isSensitive -> StatusPendingInk
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = step.index.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = step.action.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor
                )
            }
        }
    }
}
