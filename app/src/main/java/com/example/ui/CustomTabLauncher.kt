package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.BrowserUrlHelper

private const val CT_TAG = "CustomTabLauncher"

object CustomTabLauncher {

    fun openSecurely(context: Context, rawUrl: String): Boolean {
        if (!BrowserUrlHelper.isSafeWebUrl(rawUrl)) return false
        val uri = Uri.parse(rawUrl.trim())
        return try {
            val bgColor = android.graphics.Color.parseColor("#111113")
            val darkParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(bgColor)
                .setNavigationBarColor(bgColor)
                .setSecondaryToolbarColor(bgColor)
                .build()

            val intent = CustomTabsIntent.Builder()
                .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                .setColorSchemeParams(CustomTabsIntent.COLOR_SCHEME_DARK, darkParams)
                .setShowTitle(true)
                .setUrlBarHidingEnabled(false)
                .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                .build()
            intent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.launchUrl(context, uri)
            true
        } catch (e: Exception) {
            Log.w(CT_TAG, "Custom Tabs unavailable; falling back to ACTION_VIEW", e)
            try {
                val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            } catch (err: Exception) {
                Log.e(CT_TAG, "Unable to open URL in external browser: $rawUrl", err)
                false
            }
        }
    }
}
