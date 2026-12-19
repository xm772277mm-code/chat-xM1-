package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.operator.OperatorController
import com.example.operator.OperatorStepLog
import com.example.operator.PendingSensitiveConfirmation
import kotlinx.coroutines.flow.StateFlow

/**
 * Thin ViewModel facade over shared OperatorController so OperatorScreen,
 * FloatingOverlayService, and LockScreenOperatorActivity stay synchronized.
 */
class OperatorViewModel : ViewModel() {

    val isRunning: StateFlow<Boolean> = OperatorController.isRunning
    val statusText: StateFlow<String> = OperatorController.statusText
    val steps: StateFlow<List<OperatorStepLog>> = OperatorController.steps
    val finalMessage: StateFlow<String?> = OperatorController.finalMessage
    val errorMessage: StateFlow<String?> = OperatorController.errorMessage
    val speakReplies: StateFlow<Boolean> = OperatorController.speakReplies
    val pendingConfirmation: StateFlow<PendingSensitiveConfirmation?> = OperatorController.pendingConfirmation
    val overlayRunning: StateFlow<Boolean> = OperatorController.overlayRunning
    val lastLatencyMs: StateFlow<Long?> = OperatorController.lastLatencyMs
    val lastWasLocalFastPath: StateFlow<Boolean> = OperatorController.lastWasLocalFastPath

    fun toggleSpeakReplies() = OperatorController.toggleSpeakReplies()

    fun clearLogs() = OperatorController.clearLogs()

    fun resolveConfirmation(approved: Boolean) = OperatorController.resolveConfirmation(approved)

    fun stopExecution() = OperatorController.stopExecution()

    fun executeCommand(
        context: Context,
        rawCommand: String,
        onSpeak: (String) -> Unit
    ) = OperatorController.executeCommand(context, rawCommand, onSpeak)
}
