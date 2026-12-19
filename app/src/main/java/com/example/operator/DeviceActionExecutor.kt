package com.example.operator

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.BrowserUrlHelper
import com.example.ui.CustomTabLauncher

private const val EXEC_TAG = "DeviceActionExecutor"

object DeviceActionExecutor {

    private val APP_PACKAGE_MAP = mapOf(
        "youtube" to "com.google.android.youtube",
        "يوتيوب" to "com.google.android.youtube",
        "chrome" to "com.android.chrome",
        "كروم" to "com.android.chrome",
        "gmail" to "com.google.android.gm",
        "جيميل" to "com.google.android.gm",
        "maps" to "com.google.android.apps.maps",
        "خرائط" to "com.google.android.apps.maps",
        "خرائط جوجل" to "com.google.android.apps.maps",
        "calendar" to "com.google.android.calendar",
        "تقويم" to "com.google.android.calendar",
        "التقويم" to "com.google.android.calendar",
        "drive" to "com.google.android.apps.docs",
        "درايف" to "com.google.android.apps.docs",
        "whatsapp" to "com.whatsapp",
        "واتساب" to "com.whatsapp",
        "telegram" to "org.telegram.messenger",
        "تيليجرام" to "org.telegram.messenger"
    )

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun openOverlaySettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(EXEC_TAG, "Unable to open overlay settings", e)
            openSystemSetting(context, "settings")
        }
    }

    fun startFloatingOverlay(context: Context): Boolean {
        if (!canDrawOverlays(context)) return false
        return try {
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
            true
        } catch (e: Exception) {
            Log.e(EXEC_TAG, "Unable to start FloatingOverlayService", e)
            false
        }
    }

    fun stopFloatingOverlay(context: Context) {
        try {
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_STOP
            }
            context.startService(intent)
        } catch (e: Exception) {
            Log.w(EXEC_TAG, "Unable to stop FloatingOverlayService", e)
        }
    }

    fun openLockScreenOperator(context: Context, autoListen: Boolean = false) {
        try {
            val intent = Intent(context, LockScreenOperatorActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(LockScreenOperatorActivity.EXTRA_AUTO_LISTEN, autoListen)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(EXEC_TAG, "Unable to open LockScreenOperatorActivity", e)
        }
    }

    fun openMainApp(context: Context) {
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(EXEC_TAG, "Unable to open MainActivity", e)
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w(EXEC_TAG, "Direct battery optimization prompt failed; opening list", e)
            try {
                val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (e2: Exception) {
                Log.e(EXEC_TAG, "Unable to open battery settings", e2)
                openSystemSetting(context, "battery")
            }
        }
    }

    fun openSystemSetting(context: Context, targetRaw: String): Pair<Boolean, String> {
        val t = targetRaw.trim().lowercase()
        val action = when {
            "wifi" in t || "واي فاي" in t || "وايفاي" in t || "شبكة" in t -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" in t || "بلوتوث" in t -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" in t || "شاشة" in t || "سطوع" in t -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" in t || "صوت" in t -> Settings.ACTION_SOUND_SETTINGS
            "battery" in t || "بطارية" in t -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "accessibility" in t || "وصول" in t -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "location" in t || "موقع" in t -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "app" in t || "تطبيقات" in t -> Settings.ACTION_APPLICATION_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            true to "تم فتح الإعدادات"
        } catch (e: Exception) {
            Log.w(EXEC_TAG, "Failed to open setting $action", e)
            false to "تعذر فتح شاشة الإعدادات"
        }
    }

    fun openAccessibilitySettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(EXEC_TAG, "Unable to open accessibility settings", e)
        }
    }

    fun openApp(context: Context, targetRaw: String): Pair<Boolean, String> {
        val key = targetRaw.trim().lowercase()
        if ("setting" in key || "إعدادات" in key || "اعدادات" in key) {
            return openSystemSetting(context, targetRaw)
        }
        val pkg = APP_PACKAGE_MAP.entries.firstOrNull { key.contains(it.key) }?.value
        if (pkg != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return true to "تم فتح $targetRaw"
            }
        }
        // Safe fallback for well-known Google web apps
        val webFallback = when {
            "youtube" in key || "يوتيوب" in key -> "https://m.youtube.com"
            "gmail" in key || "جيميل" in key -> "https://mail.google.com"
            "maps" in key || "خرائط" in key -> "https://maps.google.com"
            "drive" in key || "درايف" in key -> "https://drive.google.com"
            "calendar" in key || "تقويم" in key -> "https://calendar.google.com"
            else -> null
        }
        if (webFallback != null) {
            val ok = CustomTabLauncher.openSecurely(context, webFallback)
            return ok to "تم فتح نسخة الويب الآمنة"
        }
        return false to "التطبيق «$targetRaw» غير مثبت أو غير مصرح بالوصول إليه"
    }

    fun setAlarm(context: Context, hour: Int, minute: Int, label: String): Pair<Boolean, String> {
        if (hour !in 0..23 || minute !in 0..59) {
            return false to "وقت المنبه غير صالح"
        }
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                if (label.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label.take(60))
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true to String.format("تم تجهيز منبه %02d:%02d", hour, minute)
        } catch (e: Exception) {
            Log.w(EXEC_TAG, "setAlarm failed", e)
            false to "تعذر ضبط المنبه على هذا الجهاز"
        }
    }

    fun openUrl(context: Context, rawUrl: String): Pair<Boolean, String> {
        val normalized = BrowserUrlHelper.normalizeInputToUrl(rawUrl)
        if (!BrowserUrlHelper.isSafeWebUrl(normalized)) return false to "رابط غير آمن"
        val ok = CustomTabLauncher.openSecurely(context, normalized)
        return ok to if (ok) "تم الفتح في Chrome الآمن" else "تعذر فتح الرابط"
    }

    fun dialPhone(context: Context, number: String): Pair<Boolean, String> {
        val clean = number.filter { it.isDigit() || it == '+' }
        if (clean.isEmpty()) return false to "رقم غير صالح"
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true to "تم فتح لوحة الاتصال"
        } catch (_: Exception) {
            false to "تعذر فتح الاتصال"
        }
    }
}
