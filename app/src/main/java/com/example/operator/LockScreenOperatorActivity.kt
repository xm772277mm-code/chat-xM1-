package com.example.operator

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.MadarTheme
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnectedBg
import com.example.ui.theme.StatusConnectedInk
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusDangerInk
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingInk

/**
 * Lock-screen-ready voice & operator console using official Android APIs
 * (showWhenLocked / turnScreenOn / requestDismissKeyguard).
 */
class LockScreenOperatorActivity : ComponentActivity() {

    companion object {
        const val EXTRA_AUTO_LISTEN = "extra_auto_listen"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLockScreenDisplay()

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val autoListen = intent?.getBooleanExtra(EXTRA_AUTO_LISTEN, false) == true

        setContent {
            MadarTheme {
                LockScreenOperatorContent(
                    autoListen = autoListen,
                    onUnlockAndOpenApp = { requestUnlockAndOpenMain() },
                    onClose = { finish() }
                )
            }
        }
    }

    private fun enableLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    private fun requestUnlockAndOpenMain() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            if (km.isKeyguardLocked) {
                km.requestDismissKeyguard(
                    this,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() {
                            DeviceActionExecutor.openMainApp(this@LockScreenOperatorActivity)
                            finish()
                        }
                    }
                )
                return
            }
        }
        DeviceActionExecutor.openMainApp(this)
        finish()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockScreenOperatorContent(
    autoListen: Boolean,
    onUnlockAndOpenApp: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val voiceManager = remember(context) { VoiceManager(context) }
    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }

    val isRunning by OperatorController.isRunning.collectAsStateWithLifecycle()
    val statusText by OperatorController.statusText.collectAsStateWithLifecycle()
    val finalMessage by OperatorController.finalMessage.collectAsStateWithLifecycle()
    val lastLatencyMs by OperatorController.lastLatencyMs.collectAsStateWithLifecycle()
    val lastWasFast by OperatorController.lastWasLocalFastPath.collectAsStateWithLifecycle()
    val pendingConfirmation by OperatorController.pendingConfirmation.collectAsStateWithLifecycle()

    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val partialText by voiceManager.partialText.collectAsStateWithLifecycle()
    val voiceError by voiceManager.errorMessage.collectAsStateWithLifecycle()

    val startVoice: () -> Unit = {
        voiceManager.stopSpeaking()
        voiceManager.startListening { spoken ->
            OperatorController.executeCommand(context, spoken, voiceManager::speak)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoice()
        else Toast.makeText(
            context,
            context.getString(R.string.operator_mic_permission_denied),
            Toast.LENGTH_SHORT
        ).show()
    }

    LaunchedEffect(autoListen) {
        if (autoListen) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) startVoice()
            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isListening || isRunning -> StatusPending
                                MadarAccessibilityService.activeInstance() != null -> StatusConnected
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                )
                Text(
                    text = stringResource(R.string.operator_lock_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("lock_operator_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.operator_lock_close_btn),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Hero Pulsing Mic Button
            Surface(
                onClick = {
                    when {
                        isRunning -> OperatorController.stopExecution()
                        isListening -> voiceManager.stopListening()
                        ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED -> startVoice()
                        else -> micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                shape = CircleShape,
                color = when {
                    isRunning -> StatusDangerBg
                    isListening -> StatusConnected
                    else -> MaterialTheme.colorScheme.primary
                },
                border = BorderStroke(
                    2.dp,
                    when {
                        isRunning -> StatusDanger.copy(alpha = 0.6f)
                        isListening -> StatusConnectedInk
                        else -> MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier
                    .size(116.dp)
                    .testTag("lock_operator_mic_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            isRunning -> Icons.Rounded.Stop
                            isListening -> Icons.Rounded.GraphicEq
                            else -> Icons.Rounded.Mic
                        },
                        contentDescription = stringResource(R.string.operator_mic_cd),
                        tint = when {
                            isRunning -> StatusDangerInk
                            isListening -> MaterialTheme.colorScheme.background
                            else -> MaterialTheme.colorScheme.onPrimary
                        },
                        modifier = Modifier.size(46.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = when {
                    isListening && partialText.isNotBlank() -> partialText
                    isListening -> stringResource(R.string.operator_listening_hint)
                    isRunning && statusText.isNotBlank() -> statusText
                    else -> stringResource(R.string.operator_lock_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (isListening) StatusConnectedInk else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            AnimatedVisibility(visible = isRunning) {
                PaddingRowLoading()
            }

            if (!voiceError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusDangerBg,
                    border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = voiceError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusDangerInk,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (!finalMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                Text(
                                    text = "${if (lastWasFast) stringResource(R.string.operator_speed_fast) else stringResource(R.string.operator_speed_cloud)} · ${lastLatencyMs}ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusConnectedInk
                                )
                            }
                        }
                        Text(
                            text = finalMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OperatorSafety.quickMissions.take(4).forEachIndexed { idx, mission ->
                    Surface(
                        onClick = { OperatorController.executeCommand(context, mission.command, voiceManager::speak) },
                        enabled = !isRunning,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("lock_quick_$idx")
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
                                modifier = Modifier.size(15.dp)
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

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Bottom Unlock & Transparency Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedButton(
                onClick = onUnlockAndOpenApp,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("lock_operator_unlock")
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.operator_lock_unlock_btn))
            }
            Text(
                text = stringResource(R.string.operator_lock_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }

    pendingConfirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = { OperatorController.resolveConfirmation(false) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = StatusPending
                )
            },
            title = { Text(stringResource(R.string.operator_sensitive_title)) },
            text = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusPendingBg,
                    border = BorderStroke(1.dp, StatusPending.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = pending.description,
                        color = StatusPendingInk,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { OperatorController.resolveConfirmation(true) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) { Text(stringResource(R.string.operator_sensitive_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { OperatorController.resolveConfirmation(false) }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun PaddingRowLoading() {
    Row(
        modifier = Modifier.padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "جارٍ التنفيذ…",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
