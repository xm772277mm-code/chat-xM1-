package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ApiKeyRepository
import com.example.data.AppPreferences
import com.example.data.ChatThread
import com.example.data.KnowledgeRepository
import com.example.data.ThreadRepository
import com.example.data.configureAppCheck
import com.example.operator.OperatorController
import com.example.ui.AuthScreen
import com.example.ui.BrowserScreen
import com.example.ui.BrowserViewModel
import com.example.ui.ChatScreen
import com.example.ui.DataUiState
import com.example.ui.KnowledgeScreen
import com.example.ui.MadarDrawerContent
import com.example.ui.MadarViewModel
import com.example.ui.OperatorScreen
import com.example.ui.OperatorViewModel
import com.example.ui.SettingsHubOverlay
import com.example.ui.ToolsWorkspaceScreen
import com.example.ui.WorkspaceHubScreen
import com.example.ui.performSignOut
import com.example.ui.theme.MadarTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

/**
 * Clean 2-tab primary navigation:
 * - CHAT: Unified voice & text chat with live web, KB, Google context, browser & operator handoffs.
 * - TASKS: Unified task management (Phone Operator | Agent Browser | Workspace & API Keys).
 * Settings, Account, Permissions, Battery Exemption, Model Customization & Themes live inside the 3-lines drawer.
 */
enum class MadarTab(
    val routeTag: String,
    val labelRes: Int,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
) {
    CHAT("nav_chat", R.string.nav_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    TASKS("nav_tasks", R.string.nav_tasks, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize persisted theme/model preferences and sync operator TTS setting
        AppPreferences.init(this)
        OperatorController.syncSpeakRepliesFromPrefs()

        // REQUIRED: Configure Firebase App Check with launch Intent BEFORE setContent or any Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val themeConfig by AppPreferences.themeConfig.collectAsStateWithLifecycle()
            MadarTheme(themeConfig = themeConfig) {
                MadarAppRoot()
            }
        }
    }
}

@Composable
private fun MadarAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            MadarAuthenticatedShell(currentUser = user)
        }
    }
}

@Composable
private fun MadarAuthenticatedShell(currentUser: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val factory = remember(currentUser.uid) {
        viewModelFactory {
            initializer {
                MadarViewModel(
                    currentUserId = currentUser.uid,
                    knowledgeRepo = KnowledgeRepository(context.applicationContext),
                    threadRepo = ThreadRepository(context.applicationContext),
                    apiKeyRepo = ApiKeyRepository(context.applicationContext)
                )
            }
        }
    }
    val madarViewModel: MadarViewModel = viewModel(key = currentUser.uid, factory = factory)
    val browserViewModel: BrowserViewModel = viewModel(
        key = "${currentUser.uid}_browser",
        factory = remember(currentUser.uid) { viewModelFactory { initializer { BrowserViewModel() } } }
    )
    val operatorViewModel: OperatorViewModel = viewModel(
        key = "${currentUser.uid}_operator",
        factory = remember(currentUser.uid) { viewModelFactory { initializer { OperatorViewModel() } } }
    )

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var activeTab by remember { mutableStateOf(MadarTab.CHAT) }
    var tasksSubTab by remember { mutableIntStateOf(0) } // 0 = Operator, 1 = Browser, 2 = Hub, 3 = Tools
    var browserMounted by remember { mutableStateOf(false) }
    var showSettingsHub by remember { mutableStateOf(false) }
    var showKnowledgeOverlay by remember { mutableStateOf(false) }
    var threadToDelete by remember { mutableStateOf<ChatThread?>(null) }

    LaunchedEffect(activeTab, tasksSubTab) {
        if (activeTab == MadarTab.TASKS && tasksSubTab == 1) {
            browserMounted = true
        }
    }

    val threadsState by madarViewModel.threadsState.collectAsStateWithLifecycle()
    val activeThreadId by madarViewModel.activeThreadId.collectAsStateWithLifecycle()
    val operatorSteps by operatorViewModel.steps.collectAsStateWithLifecycle()
    val threads = (threadsState as? DataUiState.Success)?.data.orEmpty()

    val snackbarHostState = remember { SnackbarHostState() }
    val feedback by madarViewModel.feedbackMessage.collectAsStateWithLifecycle()

    LaunchedEffect(feedback) {
        feedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            madarViewModel.clearFeedback()
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(enabled = !drawerState.isOpen && !showSettingsHub && !showKnowledgeOverlay && activeTab != MadarTab.CHAT) {
        activeTab = MadarTab.CHAT
    }

    val handleSignOut: () -> Unit = {
        performSignOut(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    val openUrlInBrowser: (String) -> Unit = { url ->
        browserMounted = true
        tasksSubTab = 1
        browserViewModel.openUrlInActiveOrNewTab(url)
        activeTab = MadarTab.TASKS
    }

    val browseWithAgent: (String) -> Unit = { goal ->
        browserMounted = true
        tasksSubTab = 1
        browserViewModel.queueAgentGoalFromOutside(goal)
        activeTab = MadarTab.TASKS
    }

    val runPhoneOperatorFromChat: (String) -> Unit = { command ->
        tasksSubTab = 0
        activeTab = MadarTab.TASKS
        operatorViewModel.executeCommand(context, command) {}
    }

    val tabContent: @Composable (Modifier) -> Unit = { contentMod ->
        Column(modifier = contentMod.fillMaxSize()) {
            if (activeTab == MadarTab.TASKS) {
                TasksHeaderBar(
                    selectedSubTab = tasksSubTab,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onSelect = { tasksSubTab = it }
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Keep BrowserScreen mounted once visited so live WebViews stay intact
                if (browserMounted) {
                    val isBrowserActive = activeTab == MadarTab.TASKS && tasksSubTab == 1
                    BrowserScreen(
                        browserViewModel = browserViewModel,
                        madarViewModel = madarViewModel,
                        isActiveTab = isBrowserActive,
                        modifier = Modifier
                            .fillMaxSize()
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                if (isBrowserActive) {
                                    layout(placeable.width, placeable.height) {
                                        placeable.place(0, 0)
                                    }
                                } else {
                                    layout(0, 0) {}
                                }
                            }
                    )
                }

                when (activeTab) {
                    MadarTab.CHAT -> ChatScreen(
                        viewModel = madarViewModel,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenUrlInBrowser = openUrlInBrowser,
                        onBrowseWithAgent = browseWithAgent,
                        onRunPhoneOperator = runPhoneOperatorFromChat
                    )
                    MadarTab.TASKS -> when (tasksSubTab) {
                        0 -> OperatorScreen(operatorViewModel = operatorViewModel)
                        1 -> { /* BrowserScreen rendered persistently above */ }
                        2 -> WorkspaceHubScreen(madarViewModel)
                        else -> ToolsWorkspaceScreen()
                    }
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !showSettingsHub && !showKnowledgeOverlay,
        drawerContent = {
            MadarDrawerContent(
                currentUser = currentUser,
                threads = threads,
                activeThreadId = activeThreadId,
                recentLogs = operatorSteps,
                onNewChat = {
                    madarViewModel.startNewThread()
                    activeTab = MadarTab.CHAT
                    scope.launch { drawerState.close() }
                },
                onSelectThread = { thread ->
                    madarViewModel.selectThread(thread)
                    activeTab = MadarTab.CHAT
                    scope.launch { drawerState.close() }
                },
                onDeleteThread = { thread -> threadToDelete = thread },
                onOpenKnowledgeBase = {
                    scope.launch { drawerState.close() }
                    showKnowledgeOverlay = true
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    showSettingsHub = true
                }
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useRail = maxWidth >= 600.dp

            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        MadarTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.routeTag)
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outline)
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.weight(1f)
                    ) { innerPadding ->
                        tabContent(Modifier.padding(innerPadding))
                    }
                }
            } else {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                MadarTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            indicatorColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(tab.routeTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    tabContent(Modifier.padding(innerPadding))
                }
            }
        }
    }

    // Full-screen Settings Hub triggered from the bottom of the 3-lines drawer
    if (showSettingsHub) {
        SettingsHubOverlay(
            currentUser = currentUser,
            madarViewModel = madarViewModel,
            onSignOut = handleSignOut,
            onOpenKnowledgeBase = { showKnowledgeOverlay = true },
            onDismiss = { showSettingsHub = false }
        )
    }

    // Knowledge Base overlay triggered from drawer or settings
    if (showKnowledgeOverlay) {
        BackHandler { showKnowledgeOverlay = false }
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.kb_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    IconButton(
                        onClick = { showKnowledgeOverlay = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                KnowledgeScreen(
                    viewModel = madarViewModel,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    threadToDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { threadToDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.chat_delete_thread_title)) },
            text = { Text(stringResource(R.string.chat_delete_thread_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        madarViewModel.deleteThread(t.id)
                        threadToDelete = null
                    }
                ) {
                    Text(stringResource(R.string.confirm_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { threadToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun TasksHeaderBar(
    selectedSubTab: Int,
    onOpenDrawer: () -> Unit,
    onSelect: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.size(48.dp).testTag("tasks_drawer_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.cd_threads_menu),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 520.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val items = listOf(
                        Triple(0, R.string.tasks_tab_operator, Icons.Rounded.AccessibilityNew),
                        Triple(1, R.string.tasks_tab_browser, Icons.Rounded.Public),
                        Triple(2, R.string.tasks_tab_hub, Icons.Rounded.Hub),
                        Triple(3, R.string.tasks_tab_tools, Icons.Rounded.Terminal)
                    )
                    items.forEach { (idx, labelRes, icon) ->
                        val selected = selectedSubTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.surfaceContainerHighest
                                    else Color.Transparent
                                )
                                .clickable { onSelect(idx) }
                                .testTag("tasks_subtab_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 2.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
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
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}
