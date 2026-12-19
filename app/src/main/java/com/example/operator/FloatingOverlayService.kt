package com.example.operator

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val OVERLAY_TAG = "FloatingOverlayService"
private const val CHANNEL_ID = "madar_operator_overlay_channel"
private const val NOTIF_ID = 4107

class FloatingOverlayService : Service() {

    companion object {
        const val ACTION_START = "com.example.operator.ACTION_START_OVERLAY"
        const val ACTION_STOP = "com.example.operator.ACTION_STOP_OVERLAY"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var voiceManager: VoiceManager

    private var bubbleView: View? = null
    private var menuView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var menuParams: WindowManager.LayoutParams? = null
    private var isMenuExpanded = false

    // Live UI references inside floating controls
    private var bubbleDot: View? = null
    private var menuStatusDot: View? = null
    private var menuStatusText: TextView? = null
    private var menuMicBtn: TextView? = null
    private var menuStopBtn: TextView? = null
    private var menuConfirmBox: LinearLayout? = null
    private var menuConfirmText: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        voiceManager = VoiceManager(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Log.w(OVERLAY_TAG, "Overlay permission missing; stopping service")
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely(includeMic = false)
        OperatorController.setOverlayRunning(true)

        if (bubbleView == null) {
            createBubbleView()
            createMenuView()
            observeState()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        voiceManager.release()
        removeOverlayViews()
        OperatorController.setOverlayRunning(false)
        super.onDestroy()
    }

    private fun stopSelfCleanly() {
        OperatorController.setOverlayRunning(false)
        voiceManager.stopListening()
        removeOverlayViews()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun startForegroundSafely(includeMic: Boolean) {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val hasMic = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val fgsType = if (includeMic && hasMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                startForeground(NOTIF_ID, notification, fgsType)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(OVERLAY_TAG, "startForeground fallback triggered", e)
            try {
                startForeground(NOTIF_ID, notification)
            } catch (_: Exception) {
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.operator_overlay_notif_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val lockIntent = Intent(this, LockScreenOperatorActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(LockScreenOperatorActivity.EXTRA_AUTO_LISTEN, true)
        }
        val lockPi = PendingIntent.getActivity(
            this,
            101,
            lockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.operator_overlay_notif_title))
            .setContentText(getString(R.string.operator_overlay_notif_text))
            .setContentIntent(lockPi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, getString(R.string.operator_overlay_notif_open_lock), lockPi)
            .addAction(0, getString(R.string.operator_overlay_notif_stop), stopPi)
            .build()
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    private fun roundedBg(fillHex: String, strokeHex: String? = null, radiusDp: Int = 16): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(fillHex))
            if (strokeHex != null) setStroke(dp(1), Color.parseColor(strokeHex))
        }

    private fun createBubbleView() {
        val sizePx = dp(56)
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - sizePx - dp(12)
            y = (resources.displayMetrics.heightPixels * 0.42f).toInt()
        }
        bubbleParams = params

        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#18181B"))
                setStroke(dp(1), Color.parseColor("#3F3F46"))
            }
            elevation = dp(8).toFloat()
            contentDescription = getString(R.string.operator_floating_title)
        }

        val icon = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_btn_speak_now)
            setColorFilter(Color.parseColor("#F4F4F5"))
            val p = dp(14)
            setPadding(p, p, p, p)
        }
        container.addView(icon, FrameLayout.LayoutParams(sizePx, sizePx, Gravity.CENTER))

        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22C55E"))
                setStroke(dp(1), Color.parseColor("#111113"))
            }
        }
        bubbleDot = dot
        val dotLp = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(6)
            marginEnd = dp(6)
        }
        container.addView(dot, dotLp)

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    params.x = (startX + dx).coerceIn(0, resources.displayMetrics.widthPixels - sizePx)
                    params.y = (startY + dy).coerceIn(dp(24), resources.displayMetrics.heightPixels - sizePx - dp(24))
                    try {
                        windowManager.updateViewLayout(container, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleMenu()
                    } else {
                        // Snap smoothly to nearest horizontal screen edge
                        val screenW = resources.displayMetrics.widthPixels
                        params.x = if (params.x + sizePx / 2 < screenW / 2) dp(10) else screenW - sizePx - dp(10)
                        try {
                            windowManager.updateViewLayout(container, params)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                else -> false
            }
        }

        bubbleView = container
        try {
            windowManager.addView(container, params)
        } catch (e: Exception) {
            Log.e(OVERLAY_TAG, "Failed adding bubble view", e)
            stopSelfCleanly()
        }
    }

    private fun createMenuView() {
        val widthPx = dp(276).coerceAtMost(resources.displayMetrics.widthPixels - dp(24))
        val params = WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        menuParams = params

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#141416", "#2E2E33", 18)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            elevation = dp(12).toFloat()
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // Header Row
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22C55E"))
            }
        }
        menuStatusDot = dot
        header.addView(dot, LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(8) })

        val title = TextView(this).apply {
            text = getString(R.string.operator_floating_title)
            setTextColor(Color.parseColor("#F4F4F5"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(title)

        val hideBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#A1A1AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            minimumWidth = dp(40)
            minimumHeight = dp(40)
            setOnClickListener { toggleMenu(forceOpen = false) }
        }
        header.addView(hideBtn)
        root.addView(header)

        // Status / Transcript / Latency Line
        val statusTv = TextView(this).apply {
            text = "جاهز للاستماع وتنفيذ الأوامر السريعة"
            setTextColor(Color.parseColor("#A1A1AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(8), 0, dp(10))
        }
        menuStatusText = statusTv
        root.addView(statusTv)

        // Sensitive Confirmation Strip (hidden unless paused on sensitive button)
        val confirmBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#29210B", "#EAB308", 12)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            visibility = View.GONE
        }
        val confirmTv = TextView(this).apply {
            setTextColor(Color.parseColor("#FEF08A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        menuConfirmText = confirmTv
        confirmBox.addView(confirmTv)

        val confirmRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val approveBtn = actionChip(getString(R.string.operator_sensitive_confirm), "#F4F4F5", "#111113") {
            OperatorController.resolveConfirmation(true)
        }
        val denyBtn = actionChip(getString(R.string.cancel), "#222226", "#F4F4F5") {
            OperatorController.resolveConfirmation(false)
        }
        confirmRow.addView(approveBtn, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) })
        confirmRow.addView(denyBtn, LinearLayout.LayoutParams(0, dp(42), 1f))
        confirmBox.addView(confirmRow)
        menuConfirmBox = confirmBox
        root.addView(confirmBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(10)
        })

        // Primary Voice Mic Button
        val micBtn = actionChip(getString(R.string.operator_floating_mic), "#F4F4F5", "#111113") {
            handleOverlayMicTap()
        }.apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
        }
        menuMicBtn = micBtn
        root.addView(micBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).apply {
            bottomMargin = dp(8)
        })

        // Instant Stop Button (shown while running)
        val stopBtn = actionChip(getString(R.string.browser_agent_stop), "#2C1415", "#FECACA") {
            voiceManager.stopListening()
            OperatorController.stopExecution()
        }.apply {
            visibility = View.GONE
        }
        menuStopBtn = stopBtn
        root.addView(stopBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
            bottomMargin = dp(8)
        })

        // Management Action Row
        val manageRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val openAppBtn = actionChip(getString(R.string.operator_floating_open_app), "#222226", "#F4F4F5") {
            toggleMenu(false)
            DeviceActionExecutor.openMainApp(this)
        }
        val lockBtn = actionChip(getString(R.string.operator_floating_lock_mode), "#222226", "#F4F4F5") {
            toggleMenu(false)
            DeviceActionExecutor.openLockScreenOperator(this, autoListen = false)
        }
        val closeBtn = actionChip(getString(R.string.operator_floating_close), "#222226", "#FECACA") {
            stopSelfCleanly()
        }
        manageRow.addView(openAppBtn, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) })
        manageRow.addView(lockBtn, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) })
        manageRow.addView(closeBtn, LinearLayout.LayoutParams(0, dp(42), 0.78f))
        root.addView(manageRow)

        menuView = root
    }

    private fun actionChip(label: String, bgHex: String, textHex: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(Color.parseColor(textHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            background = roundedBg(bgHex, "#3F3F46", 12)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setOnClickListener { onClick() }
        }

    private fun toggleMenu(forceOpen: Boolean? = null) {
        val next = forceOpen ?: !isMenuExpanded
        if (next == isMenuExpanded) return
        val mv = menuView ?: return
        val mp = menuParams ?: return
        isMenuExpanded = next
        try {
            if (next) {
                windowManager.addView(mv, mp)
            } else {
                windowManager.removeView(mv)
            }
        } catch (e: Exception) {
            Log.w(OVERLAY_TAG, "toggleMenu layout error", e)
        }
    }

    private fun handleOverlayMicTap() {
        val hasMic = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            toggleMenu(false)
            DeviceActionExecutor.openLockScreenOperator(this, autoListen = true)
            return
        }

        if (voiceManager.isListening.value) {
            voiceManager.stopListening()
            return
        }

        // Upgrade FGS type with microphone while capturing audio on Android 14+
        startForegroundSafely(includeMic = true)
        voiceManager.stopSpeaking()
        voiceManager.startListening { spoken ->
            startForegroundSafely(includeMic = false)
            if (spoken.isNotBlank()) {
                OperatorController.executeCommand(this, spoken, voiceManager::speak)
            }
        }
    }

    private fun observeState() {
        serviceScope.launch {
            combine(
                OperatorController.isRunning,
                OperatorController.statusText,
                OperatorController.finalMessage,
                OperatorController.lastLatencyMs,
                OperatorController.lastWasLocalFastPath
            ) { running, status, finalMsg, latency, isFast ->
                Triple(running, status, Triple(finalMsg, latency, isFast))
            }.collect { (running, status, meta) ->
                val (finalMsg, latency, isFast) = meta
                val listening = voiceManager.isListening.value
                val dotColor = when {
                    running || listening -> Color.parseColor("#EAB308")
                    MadarAccessibilityService.activeInstance() != null -> Color.parseColor("#22C55E")
                    else -> Color.parseColor("#71717A")
                }
                bubbleDot?.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(dotColor)
                    setStroke(dp(1), Color.parseColor("#111113"))
                }
                menuStatusDot?.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(dotColor)
                }
                menuStopBtn?.visibility = if (running) View.VISIBLE else View.GONE

                if (!listening) {
                    val speedBadge = if (latency != null) {
                        val mode = if (isFast) getString(R.string.operator_speed_fast) else getString(R.string.operator_speed_cloud)
                        " · $mode (${latency}ms)"
                    } else ""
                    menuStatusText?.text = when {
                        running && status.isNotBlank() -> status
                        !finalMsg.isNullOrBlank() -> "$finalMsg$speedBadge"
                        MadarAccessibilityService.activeInstance() != null -> "إمكانية الوصول مفعّلة — جاهز للأوامر"
                        else -> "جاهز للأوامر السريعة (فعّل إمكانية الوصول للتحكم الكامل)"
                    }
                }
            }
        }

        serviceScope.launch {
            combine(
                voiceManager.isListening,
                voiceManager.partialText,
                voiceManager.errorMessage
            ) { listening, partial, error -> Triple(listening, partial, error) }
                .collect { (listening, partial, error) ->
                    menuMicBtn?.text = if (listening) {
                        getString(R.string.operator_floating_listening)
                    } else {
                        getString(R.string.operator_floating_mic)
                    }
                    menuMicBtn?.background = roundedBg(
                        if (listening) "#22C55E" else "#F4F4F5",
                        null,
                        12
                    )
                    if (listening) {
                        menuStatusText?.text = partial.ifBlank { getString(R.string.operator_listening_hint) }
                    } else if (!error.isNullOrBlank()) {
                        menuStatusText?.text = error
                    }
                }
        }

        serviceScope.launch {
            OperatorController.pendingConfirmation.collect { pending ->
                if (pending != null) {
                    menuConfirmText?.text = pending.description
                    menuConfirmBox?.visibility = View.VISIBLE
                    toggleMenu(true)
                } else {
                    menuConfirmBox?.visibility = View.GONE
                }
            }
        }
    }

    private fun removeOverlayViews() {
        bubbleView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        bubbleView = null

        menuView?.let {
            if (isMenuExpanded) {
                try {
                    windowManager.removeView(it)
                } catch (_: Exception) {
                }
            }
        }
        menuView = null
        isMenuExpanded = false
    }
}
