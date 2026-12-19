package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AccentPreset
import com.example.data.AppPreferences
import com.example.data.ChatModelTier
import com.example.data.ThemePreset
import com.example.operator.DeviceActionExecutor
import com.example.operator.MadarAccessibilityService
import com.example.operator.OperatorController
import com.example.tools.DeveloperToolsClient
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnectedBg
import com.example.ui.theme.StatusConnectedInk
import com.example.ui.theme.StatusDangerInk
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingInk
import com.google.firebase.auth.FirebaseUser
import java.util.Locale

@Composable
fun SettingsHubOverlay(
    currentUser: FirebaseUser,
    madarViewModel: MadarViewModel,
    onSignOut: () -> Unit,
    onOpenKnowledgeBase: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedTab by remember { mutableIntStateOf(0) }

    var a11yEnabled by remember { mutableStateOf(MadarAccessibilityService.isEnabledInSettings(context)) }
    var overlayGranted by remember { mutableStateOf(DeviceActionExecutor.canDrawOverlays(context)) }
    var batteryExempt by remember { mutableStateOf(DeviceActionExecutor.isIgnoringBatteryOptimizations(context)) }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                a11yEnabled = MadarAccessibilityService.isEnabledInSettings(context)
                overlayGranted = DeviceActionExecutor.canDrawOverlays(context)
                batteryExempt = DeviceActionExecutor.isIgnoringBatteryOptimizations(context)
                micGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                notifGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context, Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showA11yDisclosure by remember { mutableStateOf(false) }
    var showOverlayDisclosure by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_hub_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // 3-tab Segmented Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    Triple(0, R.string.settings_tab_account, Icons.Rounded.Person),
                    Triple(1, R.string.settings_tab_model, Icons.Rounded.Tune),
                    Triple(2, R.string.settings_tab_theme, Icons.Rounded.Palette)
                )
                tabs.forEach { (idx, labelRes, icon) ->
                    val selected = selectedTab == idx
                    Surface(
                        onClick = { selectedTab = idx },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.outlineVariant
                            else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_tab_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (selectedTab) {
                    0 -> AccountAndPermissionsTab(
                        currentUser = currentUser,
                        madarViewModel = madarViewModel,
                        a11yEnabled = a11yEnabled,
                        overlayGranted = overlayGranted,
                        batteryExempt = batteryExempt,
                        micGranted = micGranted,
                        notifGranted = notifGranted,
                        onRequestA11y = { showA11yDisclosure = true },
                        onRequestOverlay = { showOverlayDisclosure = true },
                        onRequestBattery = { DeviceActionExecutor.requestIgnoreBatteryOptimizations(context) },
                        onOpenAppSettings = { DeviceActionExecutor.openSystemSetting(context, "apps") },
                        onOpenKnowledgeBase = {
                            onDismiss()
                            onOpenKnowledgeBase()
                        },
                        onSignOut = {
                            onDismiss()
                            onSignOut()
                        }
                    )
                    1 -> ModelCustomizationTab(madarViewModel = madarViewModel)
                    2 -> ThemeCustomizationTab()
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showA11yDisclosure) {
        AlertDialog(
            onDismissRequest = { showA11yDisclosure = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.operator_disclosure_title)) },
            text = { Text(stringResource(R.string.operator_disclosure_body)) },
            confirmButton = {
                Button(onClick = {
                    showA11yDisclosure = false
                    DeviceActionExecutor.openAccessibilitySettings(context)
                }) { Text(stringResource(R.string.operator_disclosure_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showA11yDisclosure = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showOverlayDisclosure) {
        AlertDialog(
            onDismissRequest = { showOverlayDisclosure = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.operator_overlay_disclosure_title)) },
            text = { Text(stringResource(R.string.operator_overlay_disclosure_body)) },
            confirmButton = {
                Button(onClick = {
                    showOverlayDisclosure = false
                    DeviceActionExecutor.openOverlaySettings(context)
                }) { Text(stringResource(R.string.operator_overlay_disclosure_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayDisclosure = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun AccountAndPermissionsTab(
    currentUser: FirebaseUser,
    madarViewModel: MadarViewModel,
    a11yEnabled: Boolean,
    overlayGranted: Boolean,
    batteryExempt: Boolean,
    micGranted: Boolean,
    notifGranted: Boolean,
    onRequestA11y: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestBattery: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenKnowledgeBase: () -> Unit,
    onSignOut: () -> Unit
) {
    val googleSnapshot by madarViewModel.googleSnapshot.collectAsStateWithLifecycle()

    // Account Card
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = (currentUser.displayName ?: currentUser.email ?: "X").take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "مستخدم chat xM1",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = currentUser.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (googleSnapshot.isConnected) "Google Workspace: متصل" else "Google Workspace: غير مرتبط",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (googleSnapshot.isConnected) StatusConnectedInk else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenKnowledgeBase,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(stringResource(R.string.drawer_kb_shortcut), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSignOut,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.height(48.dp).testTag("settings_sign_out")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusDangerInk)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sign_out), color = StatusDangerInk, maxLines = 1)
                }
            }
        }
    }

    // Battery Optimization Exemption Card
    PermissionRowCard(
        icon = Icons.Rounded.BatteryChargingFull,
        title = stringResource(R.string.settings_battery_title),
        subtitle = stringResource(
            if (batteryExempt) R.string.settings_battery_exempt
            else R.string.settings_battery_restricted
        ),
        description = stringResource(R.string.settings_battery_desc),
        granted = batteryExempt,
        buttonText = if (batteryExempt) "مفعّل" else stringResource(R.string.settings_battery_btn),
        tag = "settings_battery_btn",
        onClick = onRequestBattery
    )

    PermissionRowCard(
        icon = Icons.Rounded.AccessibilityNew,
        title = "خدمة إمكانية الوصول (Accessibility)",
        subtitle = if (a11yEnabled) "مفعّلة — تحكم كامل متاح" else "غير مفعّلة",
        description = "تسمح بتنفيذ النقرات والكتابة والتمرير داخل التطبيقات بأمرك الصريح.",
        granted = a11yEnabled,
        buttonText = if (a11yEnabled) "إدارة" else "تفعيل",
        tag = "settings_a11y_btn",
        onClick = onRequestA11y
    )

    PermissionRowCard(
        icon = Icons.Rounded.Layers,
        title = "الظهور فوق التطبيقات",
        subtitle = if (overlayGranted) "ممنوح — القائمة العائمة جاهزة" else "غير ممنوح",
        description = "لعرض الزر العائم وقائمة التحكم الصوتية فوق أي تطبيق.",
        granted = overlayGranted,
        buttonText = if (overlayGranted) "إدارة" else "منح الإذن",
        tag = "settings_overlay_btn",
        onClick = onRequestOverlay
    )

    PermissionRowCard(
        icon = Icons.Rounded.Mic,
        title = "إذن الميكروفون",
        subtitle = if (micGranted) "ممنوح" else "غير ممنوح",
        description = "مطلوب للأوامر الصوتية في الشات والمشغّل والقائمة العائمة.",
        granted = micGranted,
        buttonText = "إعدادات",
        tag = "settings_mic_btn",
        onClick = onOpenAppSettings
    )

    PermissionRowCard(
        icon = Icons.Rounded.Notifications,
        title = "الإشعارات ووضع القفل",
        subtitle = if (notifGranted) "ممنوح" else "غير ممنوح",
        description = "لعرض إشعار التحكم السريع من شاشة القفل.",
        granted = notifGranted,
        buttonText = "إعدادات",
        tag = "settings_notif_btn",
        onClick = onOpenAppSettings
    )

    // --- Agent Workspace, Developer Bridges, Cloud IDE, Media & Gemini Voice Permissions ---
    val context = LocalContext.current
    val agentPerms by AppPreferences.agentPermissions.collectAsStateWithLifecycle()
    var bridgeRefresh by remember { mutableIntStateOf(0) }
    val bridgeStatus = remember(bridgeRefresh) { DeveloperToolsClient.inspectDeviceBridge(context) }

    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "صلاحيات وقدرات الوكيل الذكي",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .padding(top = 4.dp)
    )

    TogglePermissionRowCard(
        icon = Icons.Rounded.Folder,
        title = "مساحة الوكيل وتحميل الأدوات",
        subtitle = if (agentPerms.allowWorkspaceDownloads) "مفعّل (يطلب موافقتك قبل كل تحميل)" else "معطّل",
        description = "مساحة داخلية معزولة لتنزيل الأدوات والملفات الآمنة (https فقط) مع حظر الملفات التنفيذية.",
        checked = agentPerms.allowWorkspaceDownloads,
        tag = "perm_toggle_workspace_downloads",
        onCheckedChange = { enabled ->
            AppPreferences.updateAgentPermissions { it.copy(allowWorkspaceDownloads = enabled) }
        }
    )

    TogglePermissionRowCard(
        icon = Icons.Rounded.Lan,
        title = "الاتصال بـ SSH",
        subtitle = if (agentPerms.allowSshBridge) "مفعّل — فحص الخوادم وبناء السكربتات" else "معطّل",
        description = "يسمح لوكيل chat xM1 بفحص منافذ SSH وتجهيز وحفظ سكربتات الاتصال داخل مساحة العمل.",
        checked = agentPerms.allowSshBridge,
        tag = "perm_toggle_ssh",
        onCheckedChange = { enabled ->
            AppPreferences.updateAgentPermissions { it.copy(allowSshBridge = enabled) }
        }
    )

    TogglePermissionRowCard(
        icon = Icons.Rounded.DeveloperMode,
        title = "ADB اللاسلكي و Shizuku",
        subtitle = buildString {
            append(if (agentPerms.allowAdbShizukuBridge) "مفعّل" else "معطّل")
            append(" · Shizuku: ")
            append(if (bridgeStatus.shizukuInstalled) "مثبّت" else "غير مثبّت")
            append(" · خيارات المطوّر: ")
            append(if (bridgeStatus.developerOptionsEnabled) "مفعّلة" else "مغلقة")
        },
        description = "يدعم فحص منافذ ADB وإدارة ربط Shizuku. يلزم تفعيل Wireless Debugging يدويًا وإقرانه من إعدادات الهاتف.",
        checked = agentPerms.allowAdbShizukuBridge,
        tag = "perm_toggle_adb_shizuku",
        onCheckedChange = { enabled ->
            AppPreferences.updateAgentPermissions { it.copy(allowAdbShizukuBridge = enabled) }
        },
        actionLabel = if (bridgeStatus.shizukuInstalled) "فتح Shizuku" else "خيارات المطوّر",
        onActionClick = {
            bridgeRefresh++
            if (bridgeStatus.shizukuInstalled) {
                DeveloperToolsClient.openShizukuApp(context)
            } else {
                DeveloperToolsClient.openDeveloperOptions(context)
            }
        }
    )

    TogglePermissionRowCard(
        icon = Icons.Rounded.CloudQueue,
        title = "توليد المشاريع وبيئة Google السحابية",
        subtitle = if (agentPerms.allowCloudProjectGen) "مفعّل — توليد مشاريع وفتح Cloud Shell / IDX" else "معطّل",
        description = "يسمح للوكيل بتوليد ملفات المشاريع البرمجية وحفظها وفتح Firebase Studio وGoogle Cloud Shell وColab.",
        checked = agentPerms.allowCloudProjectGen,
        tag = "perm_toggle_cloud_projects",
        onCheckedChange = { enabled ->
            AppPreferences.updateAgentPermissions { it.copy(allowCloudProjectGen = enabled) }
        },
        actionLabel = "فتح Cloud Shell",
        onActionClick = { CustomTabLauncher.openSecurely(context, "https://shell.cloud.google.com") }
    )

    TogglePermissionRowCard(
        icon = Icons.Rounded.AttachFile,
        title = "إرسال واستقبال جميع الوسائط والملفات",
        subtitle = if (agentPerms.allowMediaAttachments) "مفعّل عبر منتقي Android الآمن (دون إذن تخزين واسع)" else "معطّل",
        description = "يتيح إرسال الصور والفيديو والصوت والمستندات وملفات الكود للتحليل داخل الشات باستخدام Photo Picker الرسمي.",
        checked = agentPerms.allowMediaAttachments,
        tag = "perm_toggle_media",
        onCheckedChange = { enabled ->
            AppPreferences.updateAgentPermissions { it.copy(allowMediaAttachments = enabled) }
        }
    )

    TogglePermissionRowCard(
        icon = Icons.Rounded.GraphicEq,
        title = "فويس نوتس بصوت Gemini الطبيعي",
        subtitle = if (agentPerms.allowGeminiVoiceNotes) "مفعّل — gemini-3.1-flash-tts-preview" else "معطّل",
        description = "يولّد رسائل صوتية حقيقية بصوت Gemini السحابي الطبيعي (بدون صوت الجهاز الآلي) قابلة للتشغيل والمشاركة.",
        checked = agentPerms.allowGeminiVoiceNotes,
        tag = "perm_toggle_gemini_voice",
        onCheckedChange = { enabled ->
            AppPreferences.updateAgentPermissions { it.copy(allowGeminiVoiceNotes = enabled) }
        }
    )
}

@Composable
private fun TogglePermissionRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    description: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (checked) StatusConnected.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) StatusConnected else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (checked) StatusConnectedInk else StatusPendingInk
                    )
                }
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.testTag(tag)
                )
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onActionClick != null) {
                OutlinedButton(
                    onClick = onActionClick,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    description: String,
    granted: Boolean,
    buttonText: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (granted) StatusConnected.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = if (granted) StatusConnected else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = if (granted) StatusConnectedInk else StatusPendingInk)
                }
                OutlinedButton(
                    onClick = onClick,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp).testTag(tag)
                ) {
                    Text(buttonText, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelCustomizationTab(madarViewModel: MadarViewModel) {
    val modelCfg by AppPreferences.modelConfig.collectAsStateWithLifecycle()
    val metricsHistory by madarViewModel.sessionMetricsHistory.collectAsStateWithLifecycle()

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("النموذج الافتراضي", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChatModelTier.entries.forEach { tier ->
                    val selected = modelCfg.defaultTier == tier
                    Surface(
                        onClick = {
                            AppPreferences.updateModel { it.copy(defaultTier = tier) }
                            madarViewModel.selectModelTier(tier)
                        },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = tier.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = modelCfg.customSystemPrompt,
                onValueChange = { txt -> AppPreferences.updateModel { it.copy(customSystemPrompt = txt) } },
                label = { Text(stringResource(R.string.settings_model_prompt_label)) },
                placeholder = { Text(stringResource(R.string.settings_model_prompt_hint)) },
                minLines = 3,
                maxLines = 5,
                shape = MaterialTheme.shapes.small,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth().testTag("settings_system_prompt")
            )

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.settings_model_temp), style = MaterialTheme.typography.bodyMedium)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = String.format(Locale.US, "%.2f", modelCfg.temperature),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Slider(
                    value = modelCfg.temperature,
                    onValueChange = { v -> AppPreferences.updateModel { it.copy(temperature = v) } },
                    valueRange = 0f..1f
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_model_thinking), style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("MINIMAL" to "سريع جدًا", "LOW" to "متوازن", "MEDIUM" to "عميق").forEach { (key, label) ->
                        val selected = modelCfg.thinkingLevel.equals(key, ignoreCase = true)
                        Surface(
                            onClick = { AppPreferences.updateModel { it.copy(thinkingLevel = key) } },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.settings_model_steps), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${modelCfg.operatorMaxSteps}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = modelCfg.operatorMaxSteps.toFloat(),
                    onValueChange = { v -> AppPreferences.updateModel { it.copy(operatorMaxSteps = v.toInt()) } },
                    valueRange = 4f..12f,
                    steps = 7
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.settings_model_autospeak), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = modelCfg.autoSpeakReplies,
                    onCheckedChange = { checked ->
                        AppPreferences.updateModel { it.copy(autoSpeakReplies = checked) }
                        OperatorController.syncSpeakRepliesFromPrefs()
                    }
                )
            }

            if (metricsHistory.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                val avgTps = metricsHistory.map { it.tokensPerSecond }.average()
                val totalTokens = metricsHistory.sumOf { it.outputTokens }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("متوسط السرعة: ${String.format(Locale.US, "%.1f", avgTps)} tok/s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("التوكنات: $totalTokens", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            OutlinedButton(
                onClick = { AppPreferences.resetModel() },
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_reset_default))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeCustomizationTab() {
    val cfg by AppPreferences.themeConfig.collectAsStateWithLifecycle()

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.settings_theme_presets), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePreset.entries.forEach { preset ->
                    val selected = cfg.preset == preset
                    Surface(
                        onClick = { AppPreferences.updateTheme { it.copy(preset = preset) } },
                        shape = MaterialTheme.shapes.small,
                        color = preset.layer2,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) cfg.accent.color else preset.hairline),
                        modifier = Modifier.width(104.dp).height(62.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(preset.canvas))
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(preset.inkPrimary))
                                if (selected) {
                                    Spacer(modifier = Modifier.weight(1f))
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = cfg.accent.color, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(
                                text = preset.arabicName,
                                style = MaterialTheme.typography.labelSmall,
                                color = preset.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Text(stringResource(R.string.settings_theme_accents), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPreset.entries.forEach { accent ->
                    val selected = cfg.accent == accent
                    Surface(
                        onClick = { AppPreferences.updateTheme { it.copy(accent = accent) } },
                        shape = CircleShape,
                        color = accent.color,
                        border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent),
                        modifier = Modifier.size(48.dp)
                    ) {
                        if (selected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, contentDescription = accent.arabicName, tint = accent.onColor, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_theme_font), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.9f to "صغير", 1.0f to "عادي", 1.1f to "كبير", 1.2f to "كبير جدًا").forEach { (scale, label) ->
                        val selected = kotlin.math.abs(cfg.fontScale - scale) < 0.03f
                        Surface(
                            onClick = { AppPreferences.updateTheme { it.copy(fontScale = scale) } },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_theme_corners), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(8 to "حاد", 14 to "متوازن", 20 to "ناعم").forEach { (radius, label) ->
                        val selected = cfg.cornerRadiusDp == radius
                        Surface(
                            onClick = { AppPreferences.updateTheme { it.copy(cornerRadiusDp = radius) } },
                            shape = RoundedCornerShape(radius.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.settings_theme_compact), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = cfg.compactMode, onCheckedChange = { v -> AppPreferences.updateTheme { it.copy(compactMode = v) } })
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.settings_theme_metrics), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = cfg.showMetricsBadges, onCheckedChange = { v -> AppPreferences.updateTheme { it.copy(showMetricsBadges = v) } })
            }

            OutlinedButton(
                onClick = { AppPreferences.resetTheme() },
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_reset_default))
            }
        }
    }
}
