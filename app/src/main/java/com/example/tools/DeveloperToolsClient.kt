package com.example.tools

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket

data class ConnectionProbeResult(
    val reachable: Boolean,
    val latencyMs: Long,
    val banner: String,
    val message: String
)

data class ShizukuAdbStatus(
    val shizukuInstalled: Boolean,
    val developerOptionsEnabled: Boolean,
    val adbUsbEnabled: Boolean
)

/**
 * Honest real network probe & diagnostics helper for SSH, ADB Wireless Debugging, and Shizuku.
 * Does NOT spoof shells or bypass Android sandboxing/pairing requirements.
 */
object DeveloperToolsClient {

    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun inspectDeviceBridge(context: Context): ShizukuAdbStatus {
        val shizukuInstalled = try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
        val devOpts = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
        val adbUsb = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
        return ShizukuAdbStatus(
            shizukuInstalled = shizukuInstalled,
            developerOptionsEnabled = devOpts,
            adbUsbEnabled = adbUsb
        )
    }

    fun openDeveloperOptions(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        }
    }

    fun openShizukuApp(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return true
    }

    /**
     * Performs a real TCP handshake check (and reads SSH greeting banner if SSH port).
     */
    suspend fun probeEndpoint(hostRaw: String, port: Int, readBanner: Boolean): ConnectionProbeResult =
        withContext(Dispatchers.IO) {
            val host = hostRaw.trim()
            if (host.isEmpty() || port !in 1..65535) {
                return@withContext ConnectionProbeResult(false, 0L, "", "أدخل عنوان خادم ومنفذًا صحيحًا (1-65535).")
            }
            val start = System.currentTimeMillis()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), 4_000)
                    val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    var banner = ""
                    if (readBanner) {
                        socket.soTimeout = 2_000
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                        banner = reader.readLine()?.trim().orEmpty().take(120)
                    }
                    ConnectionProbeResult(
                        reachable = true,
                        latencyMs = latency,
                        banner = banner,
                        message = if (banner.isNotBlank()) "متصل ($latency ms) · $banner"
                        else "المنفذ $port مفتوح ويمكن الوصول إليه ($latency ms)."
                    )
                }
            } catch (e: Exception) {
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                ConnectionProbeResult(
                    reachable = false,
                    latencyMs = latency,
                    banner = "",
                    message = "تعذر الوصول إلى $host:$port (${e.localizedMessage ?: "مرفوض/انتهى الوقت"})."
                )
            }
        }

    fun buildSshCommand(user: String, host: String, port: Int, remoteCmd: String): String {
        val safeUser = user.trim().ifBlank { "root" }
        val safeHost = host.trim().ifBlank { "your-server.com" }
        val portFlag = if (port != 22 && port in 1..65535) "-p $port " else ""
        val cmdSuffix = if (remoteCmd.isNotBlank()) " \"${remoteCmd.trim()}\"" else ""
        return "ssh $portFlag$safeUser@$safeHost$cmdSuffix"
    }

    fun buildAdbCommand(host: String, port: Int, command: String): String {
        val safeHost = host.trim().ifBlank { "127.0.0.1" }
        val safePort = if (port in 1..65535) port else 5555
        val sub = command.trim().ifBlank { "shell getprop ro.product.model" }
        return "adb connect $safeHost:$safePort && adb -s $safeHost:$safePort $sub"
    }
}
