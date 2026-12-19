package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ApiKeyRecord
import com.example.data.ApiKeyScope
import com.example.data.ApiKeyStatus
import com.example.data.CalendarEventItem
import com.example.data.ContactItem
import com.example.data.DriveFileItem
import com.example.data.GeneratedApiKey
import com.example.data.GmailSummary
import com.example.data.GoogleQuickShortcuts
import com.example.data.GoogleWorkspaceSnapshot
import com.example.ui.theme.MetricStyle
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusPending
import com.google.android.gms.auth.api.identity.Identity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class PendingEmailDraft(val to: String, val subject: String, val body: String)
private data class PendingEventDraft(
    val title: String,
    val startIso: String,
    val endIso: String,
    val description: String
)

@Composable
fun WorkspaceHubScreen(
    viewModel: MadarViewModel,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        Text(
            text = stringResource(R.string.hub_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 10.dp, bottom = 10.dp)
        )

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline) },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        text = stringResource(R.string.hub_tab_google),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.testTag("hub_tab_google")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Text(
                        text = stringResource(R.string.hub_tab_vault),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.testTag("hub_tab_vault")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedTab == 0) {
            GoogleWorkspaceTab(viewModel = viewModel, modifier = Modifier.weight(1f))
        } else {
            ApiKeyVaultTab(viewModel = viewModel, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun GoogleWorkspaceTab(
    viewModel: MadarViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snapshot by viewModel.googleSnapshot.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isGoogleSyncing.collectAsStateWithLifecycle()

    var driveQuery by remember { mutableStateOf("") }
    var showComposeEmail by remember { mutableStateOf(false) }
    var prefillEmail by remember { mutableStateOf("") }
    var pendingEmailApproval by remember { mutableStateOf<PendingEmailDraft?>(null) }

    var showNewEvent by remember { mutableStateOf(false) }
    var pendingEventApproval by remember { mutableStateOf<PendingEventDraft?>(null) }

    var oauthError by remember { mutableStateOf<String?>(null) }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val activity = context.findActivity() ?: return@rememberLauncherForActivityResult
            try {
                val authResult = Identity.getAuthorizationClient(activity)
                    .getAuthorizationResultFromIntent(result.data)
                val token = authResult.accessToken
                if (!token.isNullOrBlank()) {
                    oauthError = null
                    viewModel.onGoogleTokenAcquired(token)
                } else {
                    oauthError = "لم يتم استلام رمز الوصول من Google."
                }
            } catch (e: Exception) {
                oauthError = e.localizedMessage ?: "تعذر إكمال ربط حساب Google."
            }
        } else {
            oauthError = "تم إلغاء منح الصلاحيات."
        }
    }

    val startOAuth: () -> Unit = {
        oauthError = null
        authorizeGoogleWorkspace(
            context = context,
            onTokenReady = { token -> viewModel.onGoogleTokenAcquired(token) },
            onResolutionRequired = { req -> authLauncher.launch(req) },
            onError = { err -> oauthError = err }
        )
    }

    if (showComposeEmail) {
        ComposeEmailDialog(
            initialTo = prefillEmail,
            onDismiss = {
                showComposeEmail = false
                prefillEmail = ""
            },
            onReview = { draft ->
                showComposeEmail = false
                prefillEmail = ""
                pendingEmailApproval = draft
            }
        )
    }

    pendingEmailApproval?.let { draft ->
        ApprovalDialog(
            title = stringResource(R.string.hub_approval_title),
            summary = "سيتم إرسال رسالة Gmail فعلية إلى:\n${draft.to}\n\nالعنوان: ${draft.subject}\n\n${draft.body.take(260)}",
            confirmLabel = stringResource(R.string.hub_confirm_send),
            onDismiss = { pendingEmailApproval = null },
            onConfirm = {
                viewModel.sendGmailApproved(draft.to, draft.subject, draft.body)
                pendingEmailApproval = null
            }
        )
    }

    if (showNewEvent) {
        CreateEventDialog(
            onDismiss = { showNewEvent = false },
            onReview = { draft ->
                showNewEvent = false
                pendingEventApproval = draft
            }
        )
    }

    pendingEventApproval?.let { draft ->
        ApprovalDialog(
            title = stringResource(R.string.hub_approval_title),
            summary = "سيتم إنشاء موعد في Google Calendar:\n${draft.title}\n\nمن: ${draft.startIso}\nإلى: ${draft.endIso}",
            confirmLabel = stringResource(R.string.hub_confirm_create),
            onDismiss = { pendingEventApproval = null },
            onConfirm = {
                viewModel.createCalendarEventApproved(draft.title, draft.startIso, draft.endIso, draft.description)
                pendingEventApproval = null
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Connection Status Card
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (snapshot.isConnected) StatusConnected
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                            )
                            Text(
                                text = stringResource(
                                    if (snapshot.isConnected) R.string.hub_google_connected
                                    else R.string.hub_google_disconnected
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (snapshot.isConnected) {
                            IconButton(
                                onClick = { viewModel.syncGoogleWorkspace(driveQuery) },
                                enabled = !isSyncing,
                                modifier = Modifier.testTag("google_sync_button")
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.hub_refresh),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.hub_google_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    oauthError?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusDanger
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = startOAuth,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (snapshot.isConnected) MaterialTheme.colorScheme.surfaceContainerHigh
                            else MaterialTheme.colorScheme.primary,
                            contentColor = if (snapshot.isConnected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onPrimary
                        ),
                        border = if (snapshot.isConnected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("connect_google_workspace_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (snapshot.isConnected) R.string.hub_google_reconnect
                                else R.string.hub_google_connect
                            ),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Quick Launch Shortcuts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.hub_quick_apps),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GoogleQuickShortcuts.items.forEach { app ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { GoogleQuickShortcuts.open(context, app.url) }
                                .testTag("quick_app_${app.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (snapshot.isConnected) {
            // Gmail Card
            item {
                GmailSectionCard(
                    emails = snapshot.emails,
                    onCompose = {
                        prefillEmail = ""
                        showComposeEmail = true
                    }
                )
            }

            // Calendar Card
            item {
                CalendarSectionCard(
                    events = snapshot.events,
                    onCreateEvent = { showNewEvent = true }
                )
            }

            // Drive / Docs / Sheets Card
            item {
                DriveSectionCard(
                    files = snapshot.files,
                    query = driveQuery,
                    onQueryChange = { driveQuery = it },
                    onSearch = { viewModel.searchDriveFiles(driveQuery) }
                )
            }

            // Contacts Card
            item {
                ContactsSectionCard(
                    contacts = snapshot.contacts,
                    onEmailContact = { email ->
                        prefillEmail = email
                        showComposeEmail = true
                    }
                )
            }
        }
    }
}

@Composable
private fun GmailSectionCard(
    emails: List<GmailSummary>,
    onCompose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.hub_gmail_title), style = MaterialTheme.typography.titleSmall)
                }
                TextButton(
                    onClick = onCompose,
                    modifier = Modifier.testTag("gmail_compose_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.hub_compose_email))
                }
            }

            if (emails.isEmpty()) {
                Text(
                    text = "لا توجد رسائل متزامنة حاليًا.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                emails.forEachIndexed { idx, mail ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = mail.subject,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = mail.from,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (mail.snippet.isNotBlank()) {
                            Text(
                                text = mail.snippet,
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
}

@Composable
private fun CalendarSectionCard(
    events: List<CalendarEventItem>,
    onCreateEvent: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.hub_calendar_title), style = MaterialTheme.typography.titleSmall)
                }
                TextButton(
                    onClick = onCreateEvent,
                    modifier = Modifier.testTag("calendar_new_event_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.hub_new_event))
                }
            }

            if (events.isEmpty()) {
                Text(
                    text = "لا توجد مواعيد قادمة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.forEachIndexed { idx, ev ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = ev.htmlLink.startsWith("https://")) {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ev.htmlLink)))
                                } catch (_: Exception) {
                                }
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ev.summary,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = ev.startTime.take(16).replace("T", " "),
                                    style = MetricStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (ev.htmlLink.startsWith("https://")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = stringResource(R.string.cd_open_link),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveSectionCard(
    files: List<DriveFileItem>,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.hub_drive_title), style = MaterialTheme.typography.titleSmall)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            stringResource(R.string.hub_drive_search_hint),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drive_search_input")
                )
                IconButton(
                    onClick = onSearch,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .testTag("drive_search_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "بحث")
                }
            }

            if (files.isEmpty()) {
                Text(
                    text = "لا توجد ملفات مطابقة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                files.forEachIndexed { idx, file ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    val icon = when (file.kindLabel) {
                        "Docs" -> Icons.Rounded.Description
                        "Sheets" -> Icons.Rounded.TableChart
                        else -> Icons.Rounded.Folder
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = file.webViewLink.startsWith("https://")) {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(file.webViewLink)))
                                } catch (_: Exception) {
                                }
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${file.kindLabel} · ${file.modifiedTime}",
                                style = MetricStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (file.webViewLink.startsWith("https://")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = stringResource(R.string.cd_open_link),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactsSectionCard(
    contacts: List<ContactItem>,
    onEmailContact: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.hub_contacts_title), style = MaterialTheme.typography.titleSmall)
            }
            if (contacts.isEmpty()) {
                Text(
                    text = "لا توجد جهات اتصال متزامنة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                contacts.take(10).forEachIndexed { idx, c ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = c.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (c.email.isNotBlank()) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = c.email,
                                        style = MetricStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (c.email.contains("@")) {
                            IconButton(onClick = { onEmailContact(c.email) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.hub_compose_email),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiKeyVaultTab(
    viewModel: MadarViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val apiKeysState by viewModel.apiKeysState.collectAsStateWithLifecycle()
    val newlyGenerated by viewModel.newlyGeneratedKey.collectAsStateWithLifecycle()

    var showCreateSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ApiKeyRecord?>(null) }
    var snippetTab by remember { mutableIntStateOf(0) }

    if (showCreateSheet) {
        CreateApiKeySheet(
            onDismiss = { showCreateSheet = false },
            onCreate = { name, scopes ->
                showCreateSheet = false
                viewModel.createApiKey(name, scopes)
            }
        )
    }

    newlyGenerated?.let { generated ->
        RevealApiKeyDialog(
            generated = generated,
            onCopy = { copyText(context, "chat xM1 Key", generated.plaintextKey) },
            onDismiss = { viewModel.dismissRevealedKey() }
        )
    }

    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("حذف المفتاح؟") },
            text = { Text("سيتم حذف «${record.name}» (${record.keyPrefix}) نهائيًا من الخزنة.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteApiKey(record)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_apikey_button")
                ) {
                    Text(stringResource(R.string.confirm_delete), color = StatusDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Create CTA
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.vault_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.vault_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showCreateSheet = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("create_api_key_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.vault_create_button), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Keys list
        when (val state = apiKeysState) {
            is DataUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    Text(
                        text = state.message,
                        color = StatusDanger,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            is DataUiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.vault_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(state.data, key = { it.id }) { record ->
                        ApiKeyCard(
                            record = record,
                            onTest = { viewModel.testApiKey(record) },
                            onRevoke = { viewModel.revokeApiKey(record) },
                            onDelete = { pendingDelete = record }
                        )
                    }
                }
            }
        }

        // Integration Code Templates
        item {
            IntegrationSnippetsCard(
                selectedTab = snippetTab,
                onSelectTab = { snippetTab = it },
                onCopy = { code -> copyText(context, "chat xM1 snippet", code) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApiKeyCard(
    record: ApiKeyRecord,
    onTest: () -> Unit,
    onRevoke: () -> Unit,
    onDelete: () -> Unit
) {
    val isActive = record.parsedStatus == ApiKeyStatus.ACTIVE
    val statusColor = if (isActive) StatusConnected else StatusDanger

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("api_key_card_${record.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = record.keyPrefix,
                            style = MetricStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusColor.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = record.parsedStatus.arabicLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_apikey_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.kb_delete_button),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (record.scopes.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    record.scopes.forEach { rawScope ->
                        val label = ApiKeyScope.fromKey(rawScope)?.arabicLabel ?: rawScope
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "requests: ${record.usageCount}",
                        style = MetricStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onTest,
                        enabled = isActive,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("test_apikey_${record.id}")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.vault_test), style = MaterialTheme.typography.labelMedium)
                    }
                    if (isActive) {
                        OutlinedButton(
                            onClick = onRevoke,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("revoke_apikey_${record.id}")
                        ) {
                            Icon(
                                Icons.Rounded.Block,
                                contentDescription = null,
                                tint = StatusDanger,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(R.string.vault_revoke),
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusDanger
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntegrationSnippetsCard(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onCopy: (String) -> Unit
) {
    val snippets = remember {
        listOf(
            "cURL" to """
                curl -X POST https://your-gateway.example/v1/chat/completions \
                  -H "Authorization: Bearer xm1_live_YOUR_KEY" \
                  -H "Content-Type: application/json" \
                  -d '{"model":"chat-xm1","messages":[{"role":"user","content":"مرحبا"}]}'
            """.trimIndent(),
            "Kotlin" to """
                val req = Request.Builder()
                  .url("https://your-gateway.example/v1/chat/completions")
                  .header("Authorization", "Bearer ${'$'}{System.getenv("XM1_API_KEY")}")
                  .post(body.toRequestBody("application/json".toMediaType()))
                  .build()
            """.trimIndent(),
            "Python" to """
                import os, requests
                r = requests.post(
                    "https://your-gateway.example/v1/chat/completions",
                    headers={"Authorization": f"Bearer {os.environ['XM1_API_KEY']}"},
                    json={"model": "chat-xm1", "messages": [{"role": "user", "content": "مرحبا"}]}
                )
            """.trimIndent()
        )
    }

    val (langLabel, codeText) = snippets[selectedTab.coerceIn(0, snippets.lastIndex)]

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.vault_snippets_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onCopy(codeText) },
                    modifier = Modifier.testTag("copy_snippet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.vault_copy),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                snippets.forEachIndexed { idx, (label, _) ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { onSelectTab(idx) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = codeText,
                        style = MetricStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.vault_honest_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // Keep unused variable referenced cleanly
            Spacer(modifier = Modifier.height(0.dp))
            check(langLabel.isNotEmpty())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateApiKeySheet(
    onDismiss: () -> Unit,
    onCreate: (name: String, scopes: Set<ApiKeyScope>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var selectedScopes by remember {
        mutableStateOf(setOf(ApiKeyScope.CHAT, ApiKeyScope.WEB_SEARCH))
    }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                text = stringResource(R.string.vault_create_button),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60); error = null },
                label = { Text(stringResource(R.string.vault_key_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_key_name_input")
            )

            Text(
                text = stringResource(R.string.vault_scopes_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ApiKeyScope.entries.forEach { scope ->
                val checked = scope in selectedScopes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            selectedScopes = if (checked) selectedScopes - scope else selectedScopes + scope
                            error = null
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            selectedScopes = if (isChecked) selectedScopes + scope else selectedScopes - scope
                            error = null
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    Text(
                        text = scope.arabicLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            error?.let {
                Text(it, color = StatusDanger, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val trimmed = name.trim()
                    when {
                        trimmed.length < 2 -> error = "أدخل اسمًا واضحًا للمفتاح (حرفين على الأقل)."
                        selectedScopes.isEmpty() -> error = "اختر صلاحية واحدة على الأقل."
                        else -> onCreate(trimmed, selectedScopes)
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_create_api_key_button")
            ) {
                Text("إنشاء وتوليد المفتاح", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun RevealApiKeyDialog(
    generated: GeneratedApiKey,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* Force explicit acknowledgement */ },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusPending)
                Text(stringResource(R.string.vault_once_title))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.vault_once_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = generated.plaintextKey,
                            style = MetricStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = onCopy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_revealed_key_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.vault_copy))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("dismiss_revealed_key_button")
            ) {
                Text(stringResource(R.string.vault_done))
            }
        }
    )
}

@Composable
private fun ComposeEmailDialog(
    initialTo: String,
    onDismiss: () -> Unit,
    onReview: (PendingEmailDraft) -> Unit
) {
    var to by remember(initialTo) { mutableStateOf(initialTo) }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.hub_compose_email)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = to,
                    onValueChange = { to = it; err = null },
                    label = { Text("إلى (بريد إلكتروني)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; err = null },
                    label = { Text("العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it; err = null },
                    label = { Text("نص الرسالة") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                err?.let { Text(it, color = StatusDanger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!to.contains("@") || subject.isBlank() || body.isBlank()) {
                        err = "يرجى إكمال البريد والعنوان ونص الرسالة."
                    } else {
                        onReview(PendingEmailDraft(to.trim(), subject.trim(), body.trim()))
                    }
                }
            ) { Text("مراجعة قبل الإرسال") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun CreateEventDialog(
    onDismiss: () -> Unit,
    onReview: (PendingEventDraft) -> Unit
) {
    val (defaultStart, defaultEnd) = remember {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val cal = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
        val start = fmt.format(cal.time)
        cal.add(Calendar.HOUR_OF_DAY, 1)
        val end = fmt.format(cal.time)
        start to end
    }

    var title by remember { mutableStateOf("") }
    var startIso by remember { mutableStateOf(defaultStart) }
    var endIso by remember { mutableStateOf(defaultEnd) }
    var description by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.hub_new_event)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; err = null },
                    label = { Text("عنوان الموعد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = startIso,
                        onValueChange = { startIso = it; err = null },
                        label = { Text("Start (ISO)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endIso,
                        onValueChange = { endIso = it; err = null },
                        label = { Text("End (ISO)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف (اختياري)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                err?.let { Text(it, color = StatusDanger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank() || startIso.length < 16 || endIso.length < 16) {
                        err = "يرجى إدخال عنوان الموعد وأوقات البدء والانتهاء."
                    } else {
                        onReview(PendingEventDraft(title.trim(), startIso.trim(), endIso.trim(), description.trim()))
                    }
                }
            ) { Text("مراجعة قبل الإنشاء") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun ApprovalDialog(
    title: String,
    summary: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusConnected)
                Text(title)
            }
        },
        text = {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("confirm_google_action_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "تم النسخ إلى الحافظة.", Toast.LENGTH_SHORT).show()
}
