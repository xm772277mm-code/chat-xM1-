package com.example.ui

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Environment
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.BrowserAgentActionType
import com.example.data.BrowserAgentDecision
import com.example.data.BrowserAgentStep
import com.example.data.BrowserLink
import com.example.data.BrowserPageSnapshot
import com.example.data.BrowserProtectionDetector
import com.example.data.BrowserSecuritySettings
import com.example.data.BrowserTab
import com.example.data.BrowserUrlHelper
import com.example.data.KnowledgeCategory
import com.example.data.PendingDownloadPrompt
import com.example.data.SecurityBlockEvent
import com.example.data.SecurityBlockType
import com.example.ui.theme.MetricStyle
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusPending
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.coroutines.resume

private const val DOM_EXTRACT_JS = """
(function() {
  try {
    var title = document.title || "";
    var url = location.href || "";
    var bodyText = (document.body && document.body.innerText) ? document.body.innerText : "";
    bodyText = bodyText.replace(/\s+/g, " ").trim().slice(0, 11000);
    var anchors = Array.prototype.slice.call(document.querySelectorAll("a[href]"));
    var links = [];
    var seen = {};
    for (var i = 0; i < anchors.length && links.length < 36; i++) {
      var a = anchors[i];
      var href = a.href || "";
      if (!href.startsWith("http://") && !href.startsWith("https://")) continue;
      if (seen[href]) continue;
      var label = (a.innerText || a.getAttribute("aria-label") || "").replace(/\s+/g, " ").trim().slice(0, 90);
      if (!label) continue;
      seen[href] = true;
      links.push({ index: links.length, text: label, url: href });
    }
    return JSON.stringify({ url: url, title: title, text: bodyText, links: links });
  } catch (e) {
    return JSON.stringify({ url: location.href || "", title: document.title || "", text: "", links: [] });
  }
})();
"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    browserViewModel: BrowserViewModel,
    madarViewModel: MadarViewModel,
    isActiveTab: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val tabs by browserViewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by browserViewModel.activeTabId.collectAsStateWithLifecycle()
    val pendingLoad by browserViewModel.pendingLoad.collectAsStateWithLifecycle()
    val pendingGoal by browserViewModel.pendingAgentGoal.collectAsStateWithLifecycle()
    val openAgentSignal by browserViewModel.openAgentSheetSignal.collectAsStateWithLifecycle()
    val autoChromeHandoff by browserViewModel.autoChromeHandoffUrl.collectAsStateWithLifecycle()

    val securitySettings by browserViewModel.securitySettings.collectAsStateWithLifecycle()
    val securityEvent by browserViewModel.securityEvent.collectAsStateWithLifecycle()
    val pendingDownload by browserViewModel.pendingDownload.collectAsStateWithLifecycle()

    val agentRunning by browserViewModel.agentRunning.collectAsStateWithLifecycle()
    val agentStatusText by browserViewModel.agentStatusText.collectAsStateWithLifecycle()
    val currentStepNumber by browserViewModel.currentStepNumber.collectAsStateWithLifecycle()
    val currentActionType by browserViewModel.currentActionType.collectAsStateWithLifecycle()
    val activeGoal by browserViewModel.activeGoal.collectAsStateWithLifecycle()
    val queuedGoals by browserViewModel.queuedGoals.collectAsStateWithLifecycle()
    val agentSteps by browserViewModel.agentSteps.collectAsStateWithLifecycle()
    val agentFinalAnswer by browserViewModel.agentFinalAnswer.collectAsStateWithLifecycle()
    val agentError by browserViewModel.agentError.collectAsStateWithLifecycle()

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val webViews = remember { mutableStateMapOf<String, WebView>() }
    var pendingPermissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }

    var commandInput by remember { mutableStateOf("") }
    var showSecuritySheet by remember { mutableStateOf(false) }
    var showTraceSheet by remember { mutableStateOf(false) }
    var liveFeedExpanded by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        onDispose {
            pendingPermissionRequest?.deny()
            pendingPermissionRequest = null
            webViews.values.forEach { wv ->
                wv.stopLoading()
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
            webViews.clear()
        }
    }

    LaunchedEffect(tabs) {
        val validIds = tabs.map { it.id }.toSet()
        webViews.keys.filter { it !in validIds }.forEach { id ->
            webViews.remove(id)?.let { wv ->
                wv.stopLoading()
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
        }
    }

    // Apply third-party cookie setting live to all active WebViews
    LaunchedEffect(securitySettings.thirdPartyCookiesEnabled) {
        val cm = CookieManager.getInstance()
        webViews.values.forEach { wv ->
            cm.setAcceptThirdPartyCookies(wv, securitySettings.thirdPartyCookiesEnabled)
        }
        cm.flush()
    }

    // Automatic Chrome Custom Tabs handoff when login/anti-bot rejection is detected
    LaunchedEffect(autoChromeHandoff) {
        val (url, nonce) = autoChromeHandoff ?: return@LaunchedEffect
        val opened = CustomTabLauncher.openSecurely(context, url)
        if (!opened) {
            Toast.makeText(context, "تعذر فتح Chrome الآمن على هذا الجهاز.", Toast.LENGTH_SHORT).show()
        }
        browserViewModel.consumeAutoChromeHandoff(nonce)
    }

    LaunchedEffect(openAgentSignal) {
        // Keep the live WebView visible so the user can watch the AI act in real time!
        if (openAgentSignal > 0L) liveFeedExpanded = true
    }

    fun getOrCreateWebView(tab: BrowserTab): WebView {
        webViews[tab.id]?.let { return it }
        return createHardenedAgentWebView(
            context = context,
            tabId = tab.id,
            thirdPartyCookies = securitySettings.thirdPartyCookiesEnabled,
            onUpdateTab = { id, transform -> browserViewModel.updateTabState(id, transform) },
            onSecurityBlock = { event -> browserViewModel.handleSecurityBlock(event) },
            onDownloadRequest = { prompt -> browserViewModel.requestDownload(prompt) },
            onPermissionRequested = { request ->
                pendingPermissionRequest?.deny()
                pendingPermissionRequest = request
            },
            onOpenNewTab = { url -> browserViewModel.openUrlInActiveOrNewTab(url, forceNewTab = false) }
        ).also { webViews[tab.id] = it }
    }

    LaunchedEffect(pendingLoad, activeTabId) {
        val load = pendingLoad ?: return@LaunchedEffect
        val targetTab = tabs.firstOrNull { it.id == load.tabId } ?: return@LaunchedEffect
        val wv = getOrCreateWebView(targetTab)
        wv.loadUrl(load.url)
        browserViewModel.consumePendingLoad(load.nonce)
    }

    suspend fun readCurrentPageSnapshot(): BrowserPageSnapshot {
        val tab = browserViewModel.activeTab()
        val wv = webViews[tab.id] ?: return BrowserPageSnapshot(url = tab.url, title = tab.title)
        if (tab.url.isBlank()) return BrowserPageSnapshot()
        var waited = 0
        while (browserViewModel.activeTab().isLoading && waited < 6) {
            delay(350L)
            waited++
        }
        return evaluatePageSnapshot(wv, fallbackUrl = tab.url, fallbackTitle = tab.title)
    }

    suspend fun executeAgentDecision(decision: BrowserAgentDecision, snapshot: BrowserPageSnapshot): String {
        val tab = browserViewModel.activeTab()
        val wv = getOrCreateWebView(tab)
        return when (decision.action) {
            BrowserAgentActionType.SEARCH -> {
                val url = BrowserUrlHelper.buildSearchUrl(decision.query.ifBlank { "Google" })
                browserViewModel.updateTabState(tab.id) {
                    it.copy(url = url, title = decision.query, errorMessage = null)
                }
                wv.loadUrl(url)
                "بحث Google"
            }
            BrowserAgentActionType.NAVIGATE -> {
                val normalized = BrowserUrlHelper.normalizeInputToUrl(decision.url)
                if (!BrowserUrlHelper.isSafeWebUrl(normalized)) return "رابط غير آمن"
                browserViewModel.updateTabState(tab.id) {
                    it.copy(url = normalized, title = BrowserUrlHelper.displayHost(normalized), errorMessage = null)
                }
                wv.loadUrl(normalized)
                BrowserUrlHelper.displayHost(normalized)
            }
            BrowserAgentActionType.CLICK_LINK -> {
                val target: BrowserLink? = snapshot.links.firstOrNull { it.index == decision.linkIndex }
                    ?: snapshot.links.firstOrNull { decision.url.isNotBlank() && it.url == decision.url }
                if (target != null && BrowserUrlHelper.isSafeWebUrl(target.url)) {
                    browserViewModel.updateTabState(tab.id) {
                        it.copy(url = target.url, title = target.text.take(60), errorMessage = null)
                    }
                    wv.loadUrl(target.url)
                    target.text.take(30)
                } else "لم يُعثر على الرابط"
            }
            BrowserAgentActionType.SCROLL -> {
                val js = when (decision.direction) {
                    "up" -> "window.scrollBy({top: -window.innerHeight * 0.85, behavior: 'smooth'});"
                    "top" -> "window.scrollTo({top: 0, behavior: 'smooth'});"
                    "bottom" -> "window.scrollTo({top: document.body.scrollHeight, behavior: 'smooth'});"
                    else -> "window.scrollBy({top: window.innerHeight * 0.85, behavior: 'smooth'});"
                }
                wv.evaluateJavascript(js, null)
                decision.direction
            }
            BrowserAgentActionType.BACK -> {
                if (wv.canGoBack()) { wv.goBack(); "تم الرجوع" } else "لا توجد صفحة سابقة"
            }
            BrowserAgentActionType.FORWARD -> {
                if (wv.canGoForward()) { wv.goForward(); "تم التقدم" } else "لا توجد صفحة تالية"
            }
            BrowserAgentActionType.RELOAD -> {
                wv.reload()
                "تحديث"
            }
            BrowserAgentActionType.ANSWER -> ""
        }
    }

    LaunchedEffect(pendingGoal) {
        val goal = browserViewModel.consumePendingAgentGoal() ?: return@LaunchedEffect
        browserViewModel.runBrowserAgent(
            rawGoal = goal,
            readSnapshot = { readCurrentPageSnapshot() },
            executeAction = { decision, snapshot -> executeAgentDecision(decision, snapshot) }
        )
    }

    val activeWebView = webViews[activeTab.id]
    BackHandler(enabled = isActiveTab && activeTab.canGoBack && activeTab.url.isNotBlank()) {
        activeWebView?.goBack()
    }

    // Download Confirmation Dialog
    pendingDownload?.let { dl ->
        AlertDialog(
            onDismissRequest = browserViewModel::dismissDownload,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Download, null, tint = StatusPending)
                    Text("تأكيد تحميل ملف")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "يطلب الموقع تحميل الملف التالي:\n${dl.fileName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${BrowserUrlHelper.displayHost(dl.url)}${if (dl.contentLength > 0) " · ${dl.contentLength / 1024} KB" else ""}",
                            style = MetricStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "لن يبدأ أي تحميل دون موافقتك الصريحة.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        enqueueSafeDownload(context, dl)
                        browserViewModel.dismissDownload()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("confirm_download_button")
                ) { Text("تحميل") }
            },
            dismissButton = {
                TextButton(onClick = browserViewModel::dismissDownload) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // WebView Permission Request Confirmation Dialog
    pendingPermissionRequest?.let { req ->
        val labels = req.resources.map { res ->
            when (res) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> "الكاميرا"
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> "الميكروفون"
                PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> "معرّف الوسائط المحمية"
                else -> res
            }
        }.joinToString(" · ")
        AlertDialog(
            onDismissRequest = {
                req.deny()
                pendingPermissionRequest = null
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Security, null, tint = StatusPending)
                    Text("طلب إذن من موقع")
                }
            },
            text = {
                Text(
                    text = "يطلب الموقع (${req.origin?.host ?: "غير معروف"}) الوصول إلى: $labels.\nهل تسمح بذلك؟",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        req.grant(req.resources)
                        pendingPermissionRequest = null
                    },
                    modifier = Modifier.testTag("confirm_webview_permission_button")
                ) { Text("سماح") }
            },
            dismissButton = {
                TextButton(onClick = {
                    req.deny()
                    pendingPermissionRequest = null
                }) { Text("رفض", color = StatusDanger) }
            }
        )
    }

    if (showSecuritySheet) {
        AgentSecuritySheet(
            settings = securitySettings,
            currentUrl = activeTab.url,
            onToggleAutoChrome = browserViewModel::toggleAutoOpenCustomTab,
            onToggleThirdPartyCookies = browserViewModel::toggleThirdPartyCookies,
            onClearData = {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                webViews.values.forEach { it.clearCache(true) }
                Toast.makeText(context, "تم مسح الكاش وملفات الارتباط.", Toast.LENGTH_SHORT).show()
            },
            onOpenInChrome = {
                if (BrowserUrlHelper.isSafeWebUrl(activeTab.url)) {
                    CustomTabLauncher.openSecurely(context, activeTab.url)
                }
            },
            onResetSession = {
                browserViewModel.resetWorkspace()
                showSecuritySheet = false
            },
            onDismiss = { showSecuritySheet = false }
        )
    }

    if (showTraceSheet) {
        AgentTraceSheet(
            currentUrl = activeTab.url,
            currentTitle = activeTab.title,
            isRunning = agentRunning,
            statusText = agentStatusText,
            steps = agentSteps,
            finalAnswer = agentFinalAnswer,
            error = agentError,
            onStop = browserViewModel::stopAgent,
            onClear = browserViewModel::clearAgentOutput,
            onSaveToKb = { answer ->
                madarViewModel.submitKnowledgeEntry(
                    title = activeTab.title.ifBlank { "ملخص بحث chat xM1" }.take(120),
                    content = answer.take(1900),
                    category = KnowledgeCategory.TECH,
                    sourceUrl = activeTab.url.takeIf { it.startsWith("https://") }.orEmpty(),
                    onSuccess = {}
                )
            },
            onOpenChrome = { url ->
                if (BrowserUrlHelper.isSafeWebUrl(url)) {
                    CustomTabLauncher.openSecurely(context, url)
                }
            },
            onDismiss = { showTraceSheet = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Calm Matte Agent Browser Header (Security Posture + Host + Controls)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Live security indicator icon
                val isBlocked = securityEvent != null
                val isHttps = activeTab.url.startsWith("https://")
                val isHttp = activeTab.url.startsWith("http://")
                IconButton(
                    onClick = { showSecuritySheet = true },
                    modifier = Modifier.testTag("browser_security_button")
                ) {
                    Icon(
                        imageVector = when {
                            isBlocked && securityEvent?.type?.allowChromeHandoff == false -> Icons.Rounded.GppBad
                            isBlocked || isHttp -> Icons.Rounded.WarningAmber
                            isHttps -> Icons.Rounded.Lock
                            else -> Icons.Rounded.VerifiedUser
                        },
                        contentDescription = stringResource(R.string.browser_security_title),
                        tint = when {
                            isBlocked && securityEvent?.type?.allowChromeHandoff == false -> StatusDanger
                            isBlocked || isHttp -> StatusPending
                            else -> StatusConnected
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Observed host / state label
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (activeTab.url.isBlank()) stringResource(R.string.browser_start_title)
                        else activeTab.title.ifBlank { BrowserUrlHelper.displayHost(activeTab.url) },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = if (activeTab.url.isBlank()) "Safe Browsing · TLS Strict · Auto Chrome"
                            else BrowserUrlHelper.displayHost(activeTab.url),
                            style = MetricStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // One-tap open in official Chrome Custom Tabs
                if (BrowserUrlHelper.isSafeWebUrl(activeTab.url)) {
                    IconButton(
                        onClick = { CustomTabLauncher.openSecurely(context, activeTab.url) },
                        modifier = Modifier.testTag("browser_open_chrome_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.browser_open_chrome),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Live step trace button
                IconButton(
                    onClick = { showTraceSheet = true },
                    modifier = Modifier.testTag("browser_trace_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = stringResource(R.string.browser_agent_title),
                        tint = if (agentRunning || agentFinalAnswer != null) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (activeTab.isLoading && activeTab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { activeTab.progress / 100f },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth().height(2.dp)
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }

        // Security Block / Automatic Chrome Handoff Banner
        androidx.compose.animation.AnimatedVisibility(visible = securityEvent != null) {
            securityEvent?.let { evt ->
                val isCritical = !evt.type.allowChromeHandoff
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (isCritical) StatusDanger else StatusPending),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isCritical) Icons.Rounded.GppBad else Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (isCritical) StatusDanger else StatusPending,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = evt.type.arabicTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCritical) StatusDanger else StatusPending
                                )
                            }
                            IconButton(
                                onClick = browserViewModel::clearSecurityEvent,
                                modifier = Modifier.testTag("dismiss_security_banner")
                            ) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = evt.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (evt.type.allowChromeHandoff && BrowserUrlHelper.isSafeWebUrl(evt.url)) {
                            Button(
                                onClick = { CustomTabLauncher.openSecurely(context, evt.url) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("handoff_chrome_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (evt.handedOffToChrome) "إعادة الفتح في Chrome الآمن"
                                    else stringResource(R.string.browser_open_chrome)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Main Viewport: Ready Agent Console OR Live Observed Hardened WebView
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(
                    if (agentRunning) Modifier.border(2.dp, MaterialTheme.colorScheme.primary)
                    else Modifier
                )
        ) {
            if (activeTab.url.isBlank()) {
                AgentBrowserEmptyConsole(
                    onMissionClick = { goal ->
                        browserViewModel.runBrowserAgent(
                            rawGoal = goal,
                            readSnapshot = { readCurrentPageSnapshot() },
                            executeAction = { decision, snapshot -> executeAgentDecision(decision, snapshot) }
                        )
                    }
                )
            } else {
                key(activeTab.id) {
                    AndroidView(
                        factory = {
                            getOrCreateWebView(activeTab).also { wv ->
                                (wv.parent as? ViewGroup)?.removeView(wv)
                                if (wv.url.isNullOrBlank() && activeTab.url.isNotBlank()) {
                                    wv.loadUrl(activeTab.url)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                activeTab.errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(12.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusDanger,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { activeWebView?.reload() }) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.chat_retry))
                            }
                        }
                    }
                }
            }

            // Live Floating AI Action HUD over the Browser Viewport
            androidx.compose.animation.AnimatedVisibility(
                visible = agentRunning,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("browser_live_hud")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = when (currentActionType) {
                                BrowserAgentActionType.SEARCH -> Icons.Rounded.Search
                                BrowserAgentActionType.NAVIGATE -> Icons.Rounded.Public
                                BrowserAgentActionType.CLICK_LINK -> Icons.Rounded.TouchApp
                                BrowserAgentActionType.SCROLL -> Icons.Rounded.SwapVert
                                else -> Icons.Rounded.VerifiedUser
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مباشر · خطوة ${currentStepNumber.coerceAtLeast(1)}/${browserViewModel.maxAgentSteps}" +
                                    if (activeGoal.isNotBlank()) " · ${activeGoal.take(28)}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = agentStatusText.ifBlank { stringResource(R.string.browser_agent_working) },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Live Expandable Agent Step Feed (watch every action without leaving the WebView)
        androidx.compose.animation.AnimatedVisibility(
            visible = agentRunning || agentSteps.isNotEmpty() || agentFinalAnswer != null || agentError != null
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (agentRunning) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { liveFeedExpanded = !liveFeedExpanded }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (agentRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = if (agentError != null) Icons.Rounded.WarningAmber else Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = if (agentError != null) StatusDanger else StatusConnected,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = when {
                                agentRunning -> agentStatusText.ifBlank { stringResource(R.string.browser_agent_working) }
                                agentError != null -> agentError.orEmpty()
                                else -> agentFinalAnswer.orEmpty().lineSequence().firstOrNull()
                                    ?: "سجل الخطوات (${agentSteps.size})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showTraceSheet = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = stringResource(R.string.browser_agent_button),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Icon(
                            imageVector = if (liveFeedExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (liveFeedExpanded && agentSteps.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            agentSteps.takeLast(3).forEach { step ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${step.index}",
                                        style = MetricStyle,
                                        color = if (step.isWarning) StatusPending else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = step.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Queued Browser Commands waiting for the current AI task to finish
        androidx.compose.animation.AnimatedVisibility(visible = queuedGoals.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, StatusPending.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("browser_queued_strip")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "أوامر معلّقة بانتظار انتهاء الوكيل (${queuedGoals.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusPending
                    )
                    queuedGoals.forEach { q ->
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
                                text = q.goal,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { browserViewModel.removeQueuedGoal(q.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إزالة الأمر المعلّق",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Agent Mission Composer (allows queueing a new command while agent is running!)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(top = 4.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = {
                        Text(
                            text = if (agentRunning) "اكتب أمرًا ليُعلّق حتى ينتهي الوكيل…"
                            else stringResource(R.string.browser_url_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (commandInput.isNotBlank()) {
                                val g = commandInput.trim()
                                commandInput = ""
                                focusManager.clearFocus()
                                browserViewModel.runBrowserAgent(
                                    rawGoal = g,
                                    readSnapshot = { readCurrentPageSnapshot() },
                                    executeAction = { decision, snapshot -> executeAgentDecision(decision, snapshot) }
                                )
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("agent_browser_command_input")
                )

                val canRun = commandInput.isNotBlank()
                if (agentRunning && canRun) {
                    IconButton(
                        onClick = {
                            val g = commandInput.trim()
                            commandInput = ""
                            focusManager.clearFocus()
                            browserViewModel.runBrowserAgent(
                                rawGoal = g,
                                readSnapshot = { readCurrentPageSnapshot() },
                                executeAction = { decision, snapshot -> executeAgentDecision(decision, snapshot) }
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .testTag("agent_browser_queue_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScheduleSend,
                            contentDescription = "تعليق الأمر لحين انتهاء الوكيل",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (agentRunning) {
                    IconButton(
                        onClick = browserViewModel::stopAgent,
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                            .testTag("agent_browser_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.browser_agent_stop),
                            tint = StatusDanger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            if (canRun) {
                                val g = commandInput.trim()
                                commandInput = ""
                                focusManager.clearFocus()
                                browserViewModel.runBrowserAgent(
                                    rawGoal = g,
                                    readSnapshot = { readCurrentPageSnapshot() },
                                    executeAction = { decision, snapshot -> executeAgentDecision(decision, snapshot) }
                                )
                            }
                        },
                        enabled = canRun,
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                color = if (canRun) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = CircleShape
                            )
                            .testTag("agent_browser_run_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = stringResource(R.string.browser_agent_run),
                            tint = if (canRun) MaterialTheme.colorScheme.onPrimary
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
private fun AgentBrowserEmptyConsole(onMissionClick: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = null,
            tint = StatusConnected,
            modifier = Modifier.size(34.dp)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.browser_start_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.browser_start_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 360.dp)
            )
        }

        // Security posture pill row
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(StatusConnected))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "Safe Browsing · TLS Strict · Auto Chrome Tabs",
                        style = MetricStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Quick Agent Missions
        Column(
            modifier = Modifier.widthIn(max = 440.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrowserUrlHelper.quickMissions.forEachIndexed { idx, mission ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMissionClick(mission.goal) }
                        .testTag("agent_mission_$idx")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(
                            text = mission.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = mission.goal,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgentSecuritySheet(
    settings: BrowserSecuritySettings,
    currentUrl: String,
    onToggleAutoChrome: () -> Unit,
    onToggleThirdPartyCookies: () -> Unit,
    onClearData: () -> Unit,
    onOpenInChrome: () -> Unit,
    onResetSession: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.browser_security_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Static active protections
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SecurityStatusRow("Google Safe Browsing", "مفعّل دائمًا لحظر المواقع الخبيثة")
                    SecurityStatusRow("سياسة شهادات SSL / TLS", "رفض فوري دون تجاوز")
                    SecurityStatusRow("عزل JavaScript", "بدون addJavascriptInterface")
                    SecurityStatusRow("الملفات والأذونات", "تأكيد صريح قبل أي تحميل أو صلاحية")
                }
            }

            // Toggle: Auto Chrome Custom Tabs
            SecurityToggleRow(
                title = stringResource(R.string.browser_security_auto_chrome),
                subtitle = stringResource(R.string.browser_security_auto_chrome_desc),
                checked = settings.autoOpenCustomTabOnBlock,
                onToggle = onToggleAutoChrome
            )

            // Toggle: Third-Party Cookies (default OFF)
            SecurityToggleRow(
                title = stringResource(R.string.browser_security_3p_cookies),
                subtitle = stringResource(R.string.browser_security_3p_cookies_desc),
                checked = settings.thirdPartyCookiesEnabled,
                onToggle = onToggleThirdPartyCookies
            )

            if (BrowserUrlHelper.isSafeWebUrl(currentUrl)) {
                Button(
                    onClick = { onDismiss(); onOpenInChrome() },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.browser_open_chrome))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClearData,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, null, tint = StatusDanger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مسح الكاش", color = StatusDanger)
                }
                OutlinedButton(
                    onClick = onResetSession,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(stringResource(R.string.browser_new_tab))
                }
            }
        }
    }
}

@Composable
private fun SecurityStatusRow(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(StatusConnected))
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SecurityToggleRow(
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
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgentTraceSheet(
    currentUrl: String,
    currentTitle: String,
    isRunning: Boolean,
    statusText: String,
    steps: List<BrowserAgentStep>,
    finalAnswer: String?,
    error: String?,
    onStop: () -> Unit,
    onClear: () -> Unit,
    onSaveToKb: (String) -> Unit,
    onOpenChrome: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.browser_agent_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row {
                    if (isRunning) {
                        TextButton(onClick = onStop) {
                            Text(stringResource(R.string.browser_agent_stop), color = StatusDanger)
                        }
                    } else if (steps.isNotEmpty() || finalAnswer != null) {
                        TextButton(onClick = onClear) { Text("مسح") }
                    }
                }
            }

            if (isRunning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = statusText.ifBlank { stringResource(R.string.browser_agent_working) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (steps.isEmpty() && finalAnswer == null && error == null && !isRunning) {
                Text(
                    text = "لا توجد خطوات مسجلة بعد. اكتب مهمة في الشريط السفلي ليبدأ chat xM1 بالتنفيذ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (steps.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        steps.forEach { st ->
                            Text(
                                text = "${st.index}. ${st.description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (st.isWarning) StatusPending else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = StatusDanger)
            }

            finalAnswer?.let { answer ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = answer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("chat xM1 Summary", answer))
                                    Toast.makeText(context, "تم النسخ.", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نسخ")
                            }
                            OutlinedButton(
                                onClick = { onSaveToKb(answer) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("حفظ بالقاعدة")
                            }
                        }
                        if (BrowserUrlHelper.isSafeWebUrl(currentUrl)) {
                            TextButton(onClick = { onOpenChrome(currentUrl) }) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "فتح ${currentTitle.ifBlank { BrowserUrlHelper.displayHost(currentUrl) }} في Chrome الآمن",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createHardenedAgentWebView(
    context: Context,
    tabId: String,
    thirdPartyCookies: Boolean,
    onUpdateTab: (String, (BrowserTab) -> BrowserTab) -> Unit,
    onSecurityBlock: (SecurityBlockEvent) -> Unit,
    onDownloadRequest: (PendingDownloadPrompt) -> Unit,
    onPermissionRequested: (PermissionRequest) -> Unit,
    onOpenNewTab: (String) -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor(android.graphics.Color.parseColor("#111113"))

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
            // Keep default honest WebView User-Agent (zero spoofing)
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, thirdPartyCookies)

        // Explicit user confirmation before any file download
        setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
            if (!BrowserUrlHelper.isSafeWebUrl(url)) return@setDownloadListener
            val guessed = URLUtil.guessFileName(url, contentDisposition, mimetype)
            onDownloadRequest(
                PendingDownloadPrompt(
                    url = url,
                    fileName = guessed,
                    mimeType = mimetype.orEmpty(),
                    contentLength = contentLength,
                    userAgent = userAgent.orEmpty()
                )
            )
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url ?: return true
                val urlStr = uri.toString()
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme == "http" || scheme == "https") {
                    // Check for protected login URLs BEFORE loading inside embedded WebView
                    val preBlock = BrowserProtectionDetector.inspectUrl(urlStr)
                    if (preBlock != null) {
                        onSecurityBlock(preBlock)
                        return true
                    }
                    return false
                }
                if (scheme == "mailto" || scheme == "tel" || scheme == "geo") {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    } catch (_: Exception) {
                    }
                    return true
                }
                return true // Block javascript:, file:, content:, data:
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    callback.backToSafety(true)
                }
                onSecurityBlock(
                    SecurityBlockEvent(
                        url = request.url?.toString().orEmpty(),
                        type = SecurityBlockType.SAFE_BROWSING,
                        reason = "تم رصد تهديد أمني (تصيّد أو برمجية ضارة) عبر Google Safe Browsing وتم حظر الصفحة فورًا."
                    )
                )
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError
            ) {
                // Strictly cancel — never bypass untrusted certificates
                handler.cancel()
                onSecurityBlock(
                    SecurityBlockEvent(
                        url = error.url.orEmpty(),
                        type = SecurityBlockType.SSL_ERROR,
                        reason = "شهادة التشفير غير موثوقة أو منتهية الصلاحية؛ تم إلغاء الاتصال لحماية بياناتك."
                    )
                )
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse
            ) {
                if (request.isForMainFrame && (errorResponse.statusCode == 403 || errorResponse.statusCode == 429)) {
                    onSecurityBlock(
                        SecurityBlockEvent(
                            url = request.url?.toString().orEmpty(),
                            type = SecurityBlockType.HTTP_FORBIDDEN,
                            reason = "أرجع الموقع رمز رفض (${errorResponse.statusCode}) للمتصفح المدمج؛ يُحوّل تلقائيًا إلى Chrome الآمن."
                        )
                    )
                }
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                val safeUrl = url.orEmpty()
                onUpdateTab(tabId) {
                    it.copy(
                        url = safeUrl,
                        isLoading = true,
                        progress = 10,
                        errorMessage = null,
                        canGoBack = view.canGoBack(),
                        canGoForward = view.canGoForward()
                    )
                }
            }

            override fun onPageFinished(view: WebView, url: String?) {
                onUpdateTab(tabId) {
                    it.copy(
                        url = url.orEmpty().ifBlank { it.url },
                        title = view.title?.takeIf(String::isNotBlank) ?: it.title,
                        isLoading = false,
                        progress = 100,
                        canGoBack = view.canGoBack(),
                        canGoForward = view.canGoForward()
                    )
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    onUpdateTab(tabId) {
                        it.copy(isLoading = false, errorMessage = "تعذر تحميل الصفحة: ${error.description}")
                    }
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                onUpdateTab(tabId) {
                    it.copy(
                        progress = newProgress,
                        isLoading = newProgress in 1..99,
                        canGoBack = view.canGoBack(),
                        canGoForward = view.canGoForward()
                    )
                }
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) {
                    onUpdateTab(tabId) { it.copy(title = title) }
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request != null) onPermissionRequested(request)
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val hitTest = view.hitTestResult
                val extraUrl = hitTest.extra
                if (BrowserUrlHelper.isSafeWebUrl(extraUrl)) {
                    onOpenNewTab(extraUrl!!)
                    return false
                }
                return false
            }
        }
    }
}

private fun enqueueSafeDownload(context: Context, dl: PendingDownloadPrompt) {
    try {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm != null) {
            val request = DownloadManager.Request(Uri.parse(dl.url)).apply {
                setTitle(dl.fileName)
                setDescription("تحميل عبر متصفح الوكيل الآمن")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                if (dl.mimeType.isNotBlank()) setMimeType(dl.mimeType)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, dl.fileName)
            }
            dm.enqueue(request)
            Toast.makeText(context, "بدأ تحميل ${dl.fileName}", Toast.LENGTH_SHORT).show()
        } else {
            CustomTabLauncher.openSecurely(context, dl.url)
        }
    } catch (_: Exception) {
        CustomTabLauncher.openSecurely(context, dl.url)
    }
}

private suspend fun evaluatePageSnapshot(
    webView: WebView,
    fallbackUrl: String,
    fallbackTitle: String
): BrowserPageSnapshot = suspendCancellableCoroutine { cont ->
    webView.post {
        webView.evaluateJavascript(DOM_EXTRACT_JS) { rawResult ->
            if (!cont.isActive) return@evaluateJavascript
            try {
                val decoded = if (rawResult != null && rawResult != "null") {
                    JSONTokener(rawResult).nextValue()?.toString().orEmpty()
                } else ""
                val obj = if (decoded.isNotBlank()) JSONObject(decoded) else JSONObject()
                val linksArr = obj.optJSONArray("links")
                val links = buildList {
                    if (linksArr != null) {
                        for (i in 0 until linksArr.length()) {
                            val item = linksArr.optJSONObject(i) ?: continue
                            add(
                                BrowserLink(
                                    index = item.optInt("index", i),
                                    text = item.optString("text"),
                                    url = item.optString("url")
                                )
                            )
                        }
                    }
                }
                cont.resume(
                    BrowserPageSnapshot(
                        url = obj.optString("url").ifBlank { fallbackUrl },
                        title = obj.optString("title").ifBlank { fallbackTitle },
                        textExcerpt = obj.optString("text"),
                        links = links
                    )
                )
            } catch (_: Exception) {
                cont.resume(BrowserPageSnapshot(url = fallbackUrl, title = fallbackTitle))
            }
        }
    }
}
