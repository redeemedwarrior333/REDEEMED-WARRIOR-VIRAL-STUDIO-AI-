package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.ai.WarriorAiService
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.StudioConfig
import com.example.data.model.UserProfile
import com.example.data.repository.StudioRepository
import com.example.ui.components.GoldBadge
import com.example.ui.components.WarriorLuxuryBackground
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BrandVoiceScreen
import com.example.ui.screens.CaptionGeneratorScreen
import com.example.ui.screens.CompetitorIntelScreen
import com.example.ui.screens.ContentCalendarScreen
import com.example.ui.screens.CoverPickerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HookGeneratorScreen
import com.example.ui.screens.HookSurgeryScreen
import com.example.ui.screens.ScriptWriterScreen
import com.example.ui.screens.StudioRoutes
import com.example.ui.screens.SubscriptionAndSettingsScreen
import com.example.ui.screens.TrendRadarScreen
import com.example.ui.screens.VideoAnalyzerScreen
import com.example.ui.screens.VideoComparisonScreen
import com.example.ui.screens.ViralCoachScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.HotPink
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.VelvetDark
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarriorStudioTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.CreatorToolsViewModel
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.StudioMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE setContent or any ViewModel/Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            WarriorStudioTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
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
            AuthenticatedStudioShell(currentUserId = user.uid)
        }
    }
}

private data class PrimaryNavTab(
    val label: String,
    val route: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedStudioShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainVm: StudioMainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                StudioMainViewModel(StudioRepository(db), WarriorAiService(), currentUserId)
            }
        }
    )

    val toolsVm: CreatorToolsViewModel = viewModel(
        key = "tools_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CreatorToolsViewModel(StudioRepository(db), WarriorAiService(), currentUserId)
            }
        }
    )

    val profileState by mainVm.userProfileState.collectAsStateWithLifecycle()
    val brandVoiceState by mainVm.brandVoiceState.collectAsStateWithLifecycle()
    val historyState by mainVm.historyState.collectAsStateWithLifecycle()
    val calendarState by mainVm.calendarState.collectAsStateWithLifecycle()
    val coachMessagesState by mainVm.coachMessagesState.collectAsStateWithLifecycle()
    val configState by mainVm.studioConfigState.collectAsStateWithLifecycle()
    val ticketsState by mainVm.myTicketsState.collectAsStateWithLifecycle()
    val bannerMessage by mainVm.bannerMessage.collectAsState()

    val profile = (profileState as? DataUiState.Success)?.data ?: UserProfile(
        userId = currentUserId,
        displayName = Firebase.auth.currentUser?.displayName ?: "Warrior Creator",
        email = Firebase.auth.currentUser?.email.orEmpty()
    )
    val brandVoice = (brandVoiceState as? DataUiState.Success)?.data ?: BrandVoiceProfile()
    val historyItems = (historyState as? DataUiState.Success)?.data.orEmpty()
    val calendarEntries = (calendarState as? DataUiState.Success)?.data.orEmpty()
    val coachMessages = (coachMessagesState as? DataUiState.Success)?.data.orEmpty()
    val config = (configState as? DataUiState.Success)?.data ?: StudioConfig()
    val myTickets = (ticketsState as? DataUiState.Success)?.data.orEmpty()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: StudioRoutes.DASHBOARD

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        bannerMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainVm.clearBanner()
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    val primaryTabs = listOf(
        PrimaryNavTab("Studio", StudioRoutes.DASHBOARD, Icons.Default.Dashboard),
        PrimaryNavTab("Analyze", StudioRoutes.VIDEO_ANALYZER, Icons.Default.QueryStats),
        PrimaryNavTab("Create", StudioRoutes.HOOK_GENERATOR, Icons.Default.AutoAwesome),
        PrimaryNavTab("Grow", StudioRoutes.CONTENT_CALENDAR, Icons.Default.Explore),
        PrimaryNavTab("Coach", StudioRoutes.VIRAL_COACH, Icons.Default.Psychology)
    )
    val isTopTab = primaryTabs.any { it.route == currentRoute }

    WarriorLuxuryBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = VelvetDark,
                        contentColor = WarmIvory
                    ) {
                        primaryTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                        NavigationRailItem(
                            selected = currentRoute == StudioRoutes.HISTORY,
                            onClick = { navigateTo(StudioRoutes.HISTORY) },
                            icon = { Icon(Icons.Default.History, contentDescription = "History") },
                            label = { Text("History") }
                        )
                        NavigationRailItem(
                            selected = currentRoute == StudioRoutes.SUBSCRIPTION,
                            onClick = { navigateTo(StudioRoutes.SUBSCRIPTION) },
                            icon = { Icon(Icons.Default.WorkspacePremium, contentDescription = "Plans") },
                            label = { Text("Plans") }
                        )
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        CenterAlignedTopAppBar(
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = ObsidianBlack.copy(alpha = 0.88f),
                                titleContentColor = WarmIvory
                            ),
                            navigationIcon = {
                                if (!isTopTab || currentRoute != StudioRoutes.DASHBOARD) {
                                    IconButton(onClick = {
                                        if (!navController.popBackStack()) {
                                            navigateTo(StudioRoutes.DASHBOARD)
                                        }
                                    }) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back",
                                            tint = ChampagneGold
                                        )
                                    }
                                }
                            },
                            title = {
                                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Warrior Studio AI",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WarmIvory,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            actions = {
                                GoldBadge("${profile.aiCreditsRemaining} cr")
                                IconButton(onClick = { navigateTo(StudioRoutes.HISTORY) }) {
                                    Icon(Icons.Default.History, contentDescription = "Creator History", tint = ChampagneGold, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { navigateTo(StudioRoutes.SUBSCRIPTION) }) {
                                    Icon(Icons.Default.WorkspacePremium, contentDescription = "Plans & Settings", tint = HotPink, modifier = Modifier.size(20.dp))
                                }
                                if (profile.isAdminRole) {
                                    IconButton(onClick = { navigateTo(StudioRoutes.ADMIN) }) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = "Owner Admin", tint = ChampagneGold, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = VelvetDark,
                                tonalElevation = 8.dp
                            ) {
                                primaryTabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentRoute == tab.route,
                                        onClick = { navigateTo(tab.route) },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = WarmIvory,
                                            selectedTextColor = ChampagneGold,
                                            indicatorColor = DeepMagenta,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = StudioRoutes.DASHBOARD
                        ) {
                            composable(StudioRoutes.DASHBOARD) {
                                DashboardScreen(
                                    profile = profile,
                                    brandVoice = brandVoice,
                                    historyItems = historyItems,
                                    onNavigate = navigateTo
                                )
                            }
                            composable(StudioRoutes.VIDEO_ANALYZER) {
                                VideoAnalyzerScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onUpgradeClick = { navigateTo(StudioRoutes.SUBSCRIPTION) }
                                )
                            }
                            composable(StudioRoutes.HOOK_GENERATOR) {
                                HookGeneratorScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onShowBanner = { mainVm.showBanner(it) }
                                )
                            }
                            composable(StudioRoutes.HOOK_SURGERY) {
                                HookSurgeryScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onUpgradeClick = { navigateTo(StudioRoutes.SUBSCRIPTION) },
                                    onShowBanner = { mainVm.showBanner(it) }
                                )
                            }
                            composable(StudioRoutes.SCRIPT_WRITER) {
                                ScriptWriterScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onShowBanner = { mainVm.showBanner(it) }
                                )
                            }
                            composable(StudioRoutes.TREND_RADAR) {
                                TrendRadarScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onUpgradeClick = { navigateTo(StudioRoutes.SUBSCRIPTION) }
                                )
                            }
                            composable(StudioRoutes.BRAND_VOICE) {
                                BrandVoiceScreen(
                                    brandVoice = brandVoice,
                                    mainVm = mainVm
                                )
                            }
                            composable(StudioRoutes.COMPETITOR_INTEL) {
                                CompetitorIntelScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onUpgradeClick = { navigateTo(StudioRoutes.SUBSCRIPTION) }
                                )
                            }
                            composable(StudioRoutes.CONTENT_CALENDAR) {
                                ContentCalendarScreen(
                                    mainVm = mainVm,
                                    entries = calendarEntries
                                )
                            }
                            composable(StudioRoutes.CAPTION_GENERATOR) {
                                CaptionGeneratorScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onUpgradeClick = { navigateTo(StudioRoutes.SUBSCRIPTION) },
                                    onShowBanner = { mainVm.showBanner(it) }
                                )
                            }
                            composable(StudioRoutes.COVER_PICKER) {
                                CoverPickerScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onUpgradeClick = { navigateTo(StudioRoutes.SUBSCRIPTION) }
                                )
                            }
                            composable(StudioRoutes.VIRAL_COACH) {
                                ViralCoachScreen(
                                    mainVm = mainVm,
                                    profile = profile,
                                    brandVoice = brandVoice,
                                    messages = coachMessages,
                                    onUpgradeClick = { navigateTo(StudioRoutes.SUBSCRIPTION) }
                                )
                            }
                            composable(StudioRoutes.VIDEO_COMPARISON) {
                                VideoComparisonScreen(
                                    toolsVm = toolsVm,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice,
                                    onUpgradeClick = { navigateTo(StudioRoutes.SUBSCRIPTION) }
                                )
                            }
                            composable(StudioRoutes.HISTORY) {
                                HistoryScreen(
                                    itemsList = historyItems,
                                    mainVm = mainVm,
                                    onShowBanner = { mainVm.showBanner(it) }
                                )
                            }
                            composable(StudioRoutes.SUBSCRIPTION) {
                                SubscriptionAndSettingsScreen(
                                    profile = profile,
                                    config = config,
                                    myTickets = myTickets,
                                    mainVm = mainVm,
                                    onOpenAdmin = { navigateTo(StudioRoutes.ADMIN) },
                                    onSignOut = {
                                        signOut(credentialManager, scope)
                                    }
                                )
                            }
                            composable(StudioRoutes.ADMIN) {
                                if (profile.isAdminRole) {
                                    val adminVm: AdminViewModel = viewModel(
                                        key = "admin_$currentUserId",
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                                AdminViewModel(StudioRepository(db))
                                            }
                                        }
                                    )
                                    AdminDashboardScreen(adminVm = adminVm, config = config)
                                } else {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Owner Admin access required.", color = WarmIvory)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
