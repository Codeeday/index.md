package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.billing.ProBillingManager
import com.example.data.DeviceSecurityInspector
import com.example.data.SecurityNewsRepository
import com.example.data.ShieldRepository
import com.example.data.model.UserProfile
import com.example.ui.RankCardExporter
import com.example.ui.ReportExporter
import com.example.ui.ShieldViewModel
import com.example.ui.UiState
import com.example.ui.components.ProUpgradeSheet
import com.example.ui.screens.BriefingsScreen
import com.example.ui.screens.CheckupsScreen
import com.example.ui.screens.RanksScreen
import com.example.ui.screens.ShareRankCardDialog
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.ShieldPulseTheme
import com.example.widget.ShieldPulseWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class ShieldTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHECKUPS("checkups", R.string.nav_checkups, Icons.Filled.Shield, Icons.Outlined.Shield),
    BRIEFINGS("briefings", R.string.nav_news, Icons.Filled.Newspaper, Icons.Outlined.Newspaper),
    VAULT("vault", R.string.nav_rewards, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
    RANKS("ranks", R.string.nav_ranks, Icons.Filled.Leaderboard, Icons.Outlined.Leaderboard)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

@Composable
private fun AppRoot() {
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
        ShieldPulseTheme(activeThemeId = AppThemeSpec.OBSIDIAN_SENTINEL.id) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedShieldApp(user = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShieldApp(user: FirebaseUser) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ShieldViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ShieldViewModel(
                    repository = ShieldRepository(db),
                    newsRepository = SecurityNewsRepository(),
                    currentUserId = user.uid
                )
            }
        }
    )

    val billingManager = remember(user.uid, context.applicationContext) {
        ProBillingManager(
            context = context.applicationContext,
            onProVerified = { productId -> viewModel.activateProPurchase(productId) },
            onUserMessage = { msg -> viewModel.emitUserMessage(msg) }
        )
    }

    DisposableEffect(billingManager) {
        billingManager.start()
        onDispose { billingManager.destroy() }
    }

    LaunchedEffect(user.uid) {
        viewModel.ensureUserInitialized(user)
        viewModel.updateDevicePosture(DeviceSecurityInspector.inspect(context))
    }

    DisposableEffect(lifecycleOwner, context, billingManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.updateDevicePosture(DeviceSecurityInspector.inspect(context))
                billingManager.queryActivePurchases(userInitiated = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val redemptionsState by viewModel.redemptionsState.collectAsStateWithLifecycle()
    val logsState by viewModel.checkupLogsState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val customCheckupsState by viewModel.customCheckupsState.collectAsStateWithLifecycle()
    val billingState by billingManager.state.collectAsStateWithLifecycle()
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val selectedArticle by viewModel.selectedArticle.collectAsStateWithLifecycle()
    val devicePosture by viewModel.devicePosture.collectAsStateWithLifecycle()
    val busyActionId by viewModel.busyActionId.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val activeTipIndex by viewModel.activeTipIndex.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val activeThemeId = profile?.activeThemeId ?: AppThemeSpec.OBSIDIAN_SENTINEL.id
    val activeThemeSpec = AppThemeSpec.fromId(activeThemeId)
    var rankDialogRank by remember { mutableStateOf<Int?>(null) }
    var showRankShareDialog by remember { mutableStateOf(false) }
    var showProSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ShieldTab.CHECKUPS.route

    ShieldPulseTheme(activeThemeId = activeThemeId) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useNavRail = maxWidth >= 700.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        ShieldTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                            },
                            actions = {
                                if (profile != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(end = 14.dp)
                                    ) {
                                        if (profile.proUnlocked) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "PRO",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "${profile.points} pts",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                ShieldTab.entries.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    val label = stringResource(tab.labelRes)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    when (val state = profileState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Button(onClick = { viewModel.ensureUserInitialized(user) }) {
                                        Text("Retry Sync")
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            val activeProfile: UserProfile = state.data
                            val redemptions = (redemptionsState as? UiState.Success)?.data.orEmpty()
                            val logs = (logsState as? UiState.Success)?.data.orEmpty()
                            val customCheckups = (customCheckupsState as? UiState.Success)?.data.orEmpty()
                            val leaderboardEntries = (leaderboardState as? UiState.Success)?.data.orEmpty()
                            val myRank = leaderboardEntries.indexOfFirst { it.userId == activeProfile.userId }
                                .let { if (it >= 0) it + 1 else null }

                            NavHost(
                                navController = navController,
                                startDestination = ShieldTab.CHECKUPS.route,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                composable(ShieldTab.CHECKUPS.route) {
                                    val today = viewModel.todayDateKey()
                                    CheckupsScreen(
                                        profile = activeProfile,
                                        todayKey = today,
                                        devicePosture = devicePosture,
                                        isScanning = isScanning,
                                        activeTipIndex = activeTipIndex,
                                        checkupLogs = logs,
                                        customCheckups = customCheckups,
                                        busyActionId = busyActionId,
                                        onRunScan = {
                                            viewModel.triggerSecurityScan(
                                                inspectAction = { DeviceSecurityInspector.inspect(context) },
                                                onComplete = { ShieldPulseWidgetProvider.refreshAllWidgets(context) }
                                            )
                                        },
                                        onClearCache = {
                                            val freed = DeviceSecurityInspector.clearAppCache(context)
                                            val updated = DeviceSecurityInspector.inspect(context)
                                            viewModel.recordCacheCleared(
                                                freedBytes = freed,
                                                updatedSnapshot = updated,
                                                formattedSize = DeviceSecurityInspector.formatByteSize(freed)
                                            )
                                            ShieldPulseWidgetProvider.refreshAllWidgets(context)
                                        },
                                        onOpenStorageManager = {
                                            DeviceSecurityInspector.launchStorageManager(context)
                                        },
                                        onNextTip = { viewModel.cycleNextTip() },
                                        onCompleteCheckup = { item -> viewModel.completeCheckup(item) },
                                        onShareProgress = {
                                            rankDialogRank = myRank
                                            showRankShareDialog = true
                                        },
                                        onOpenProSheet = { showProSheet = true },
                                        onExportAuditReport = {
                                            ReportExporter.exportAndShareReport(
                                                context = context,
                                                profile = activeProfile,
                                                posture = devicePosture,
                                                customCheckups = customCheckups,
                                                todayKey = today
                                            )
                                        },
                                        onAddCustomCheckup = { title, note, category ->
                                            viewModel.addCustomCheckup(title, note, category)
                                        },
                                        onCompleteCustomCheckup = { custom ->
                                            viewModel.completeCustomCheckup(custom)
                                        },
                                        onDeleteCustomCheckup = { id ->
                                            viewModel.deleteCustomCheckup(id)
                                        }
                                    )
                                }

                                composable(ShieldTab.BRIEFINGS.route) {
                                    BriefingsScreen(
                                        profile = activeProfile,
                                        newsState = newsState,
                                        selectedArticle = selectedArticle,
                                        busyActionId = busyActionId,
                                        onRefreshNews = { viewModel.refreshNews() },
                                        onOpenArticle = { article -> viewModel.openArticle(article) },
                                        onCloseArticle = { viewModel.closeArticle() },
                                        onClaimArticlePoints = { article -> viewModel.claimArticlePoints(article) },
                                        onSubmitQuiz = { article, bonus ->
                                            viewModel.submitArticleQuiz(article, bonus)
                                        },
                                        onShareArticle = { article ->
                                            shareText(
                                                context = context,
                                                subject = article.title,
                                                text = "${article.title}\n\n${article.summary}\n\nRead more: ${article.url}"
                                            )
                                        }
                                    )
                                }

                                composable(ShieldTab.VAULT.route) {
                                    VaultScreen(
                                        profile = activeProfile,
                                        redemptions = redemptions,
                                        billingState = billingState,
                                        busyActionId = busyActionId,
                                        onOpenProUpgrade = { showProSheet = true },
                                        onRedeemReward = { reward -> viewModel.redeemReward(reward) },
                                        onApplyTheme = { themeId -> viewModel.applyTheme(themeId) },
                                        onShareBadge = { badge ->
                                            shareText(
                                                context = context,
                                                subject = "ShieldPulse Badge Unlocked",
                                                text = viewModel.buildBadgeShareText(badge, activeProfile)
                                            )
                                        },
                                        onCopyCodeNotification = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    )
                                }

                                composable(ShieldTab.RANKS.route) {
                                    RanksScreen(
                                        profile = activeProfile,
                                        leaderboardState = leaderboardState,
                                        onShareRank = { rank ->
                                            rankDialogRank = rank
                                            showRankShareDialog = true
                                        },
                                        onUpdatePublicProfile = { name, visible ->
                                            viewModel.updatePublicProfile(name, visible)
                                        },
                                        onSignOut = {
                                            signOut(credentialManager = credentialManager, scope = scope)
                                        }
                                    )
                                }
                            }

                            if (showRankShareDialog) {
                                ShareRankCardDialog(
                                    profile = activeProfile,
                                    globalRank = rankDialogRank,
                                    themeSpec = activeThemeSpec,
                                    onDismiss = { showRankShareDialog = false },
                                    onSelectStyle = { styleId -> viewModel.selectRankCardStyle(styleId) },
                                    onOpenProSheet = {
                                        showRankShareDialog = false
                                        showProSheet = true
                                    },
                                    onShareImage = { styleId ->
                                        showRankShareDialog = false
                                        RankCardExporter.shareRankCardImage(
                                            context = context,
                                            profile = activeProfile,
                                            globalRank = rankDialogRank,
                                            themeSpec = activeThemeSpec,
                                            styleId = styleId,
                                            summaryText = viewModel.buildProgressShareText(activeProfile, rankDialogRank)
                                        )
                                    },
                                    onShareTextOnly = {
                                        showRankShareDialog = false
                                        shareText(
                                            context = context,
                                            subject = "My ShieldPulse Global Rank",
                                            text = viewModel.buildProgressShareText(activeProfile, rankDialogRank)
                                        )
                                    }
                                )
                            }

                            if (showProSheet) {
                                ProUpgradeSheet(
                                    profile = activeProfile,
                                    billingState = billingState,
                                    onDismiss = { showProSheet = false },
                                    onPurchaseClick = {
                                        val activity = context.findActivity()
                                        if (activity != null) {
                                            billingManager.launchUpgradeFlow(activity, activeProfile.userId)
                                        } else {
                                            viewModel.emitUserMessage("Unable to open Play Store checkout from this screen.")
                                        }
                                    },
                                    onRestoreClick = {
                                        billingManager.queryActivePurchases(userInitiated = true)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun shareText(context: Context, subject: String, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, "Share via")
    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}
