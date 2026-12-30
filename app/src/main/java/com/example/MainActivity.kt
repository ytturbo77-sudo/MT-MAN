package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.view.Choreographer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.cloud.CloudSyncRepository
import com.example.core.common.AppLanguage
import com.example.core.common.AppThemeMode
import com.example.core.common.UserPreferences
import com.example.core.permissions.PermissionHelper
import com.example.feature.about.AboutScreen
import com.example.feature.auth.AuthScreen
import com.example.feature.cloud.CloudSyncScreen
import com.example.feature.cloud.CloudSyncViewModel
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.deviceinfo.DeviceInfoScreen
import com.example.feature.gaminghud.GamingHudService
import com.example.feature.gaminghud.HudSettingsScreen
import com.example.feature.gyroscope.GyroscopeLabScreen
import com.example.feature.motionlab.LabsHubScreen
import com.example.feature.motionlab.MotionLabScreen
import com.example.feature.network.NetworkScreen
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.optimization.OptimizationScreen
import com.example.feature.performance.PerformanceScreen
import com.example.feature.reports.ReportsScreen
import com.example.feature.sessions.SessionsScreen
import com.example.feature.settings.MoreHubScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.shizuku.ShizukuScreen
import com.example.feature.splash.SplashScreen
import com.example.ui.theme.MtManTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.Locale

private enum class TopTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    MONITOR("monitor", R.string.nav_performance, Icons.Filled.Speed, Icons.Outlined.Speed),
    NETWORK("network", R.string.nav_network, Icons.Filled.NetworkCheck, Icons.Outlined.NetworkCheck),
    LABS("labs", R.string.nav_labs, Icons.Filled.Science, Icons.Outlined.Science),
    MORE("more", R.string.nav_more, Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz)
}

private enum class AppRoute {
    SPLASH,
    ONBOARDING,
    MAIN,
    CLOUD_SYNC,
    GYRO_LAB,
    MOTION_LAB,
    HUD_SETTINGS,
    SESSIONS,
    OPTIMIZATION,
    SHIZUKU,
    DEVICE_INFO,
    REPORTS,
    SETTINGS,
    ABOUT
}

class MainActivity : ComponentActivity() {

    private var fpsFrameCount = 0
    private var fpsWindowStartNs = 0L
    private var frameCallback: Choreographer.FrameCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as MtManApplication).container
        appContainer.telemetryCoordinator.startCoreMonitoring()

        setContent {
            val prefs by appContainer.preferences.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val darkTheme = when (prefs.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            val layoutDirection = when (prefs.language) {
                AppLanguage.ARABIC -> LayoutDirection.Rtl
                AppLanguage.ENGLISH -> LayoutDirection.Ltr
                AppLanguage.SYSTEM -> {
                    val isRtl = Locale.getDefault().language == "ar"
                    if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                }
            }

            val localizedContext = remember(prefs.language) {
                wrapLocale(this@MainActivity, prefs.language)
            }

            // Lightweight Choreographer FPS sampler measuring ONLY MT MAN's own UI frames
            DisposableEffect(Unit) {
                val choreographer = Choreographer.getInstance()
                val cb = object : Choreographer.FrameCallback {
                    override fun doFrame(frameTimeNanos: Long) {
                        if (fpsWindowStartNs == 0L) fpsWindowStartNs = frameTimeNanos
                        fpsFrameCount++
                        val elapsed = frameTimeNanos - fpsWindowStartNs
                        if (elapsed >= 1_000_000_000L) {
                            val fps = (fpsFrameCount * 1_000_000_000f) / elapsed.toFloat()
                            appContainer.telemetryCoordinator.updateAppRenderFps(fps)
                            fpsFrameCount = 0
                            fpsWindowStartNs = frameTimeNanos
                        }
                        choreographer.postFrameCallback(this)
                    }
                }
                frameCallback = cb
                choreographer.postFrameCallback(cb)
                onDispose {
                    frameCallback?.let { choreographer.removeFrameCallback(it) }
                }
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalContext provides localizedContext
            ) {
                MtManTheme(darkTheme = darkTheme) {
                    MtManRootApp(appContainer = appContainer, prefs = prefs)
                }
            }
        }
    }

    override fun onDestroy() {
        frameCallback?.let { Choreographer.getInstance().removeFrameCallback(it) }
        super.onDestroy()
    }

    private fun wrapLocale(base: Context, language: AppLanguage): Context {
        val targetLocale = when (language) {
            AppLanguage.ENGLISH -> Locale("en")
            AppLanguage.ARABIC -> Locale("ar")
            AppLanguage.SYSTEM -> return base
        }
        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        config.setLayoutDirection(targetLocale)
        return base.createConfigurationContext(config)
    }
}

@Composable
private fun MtManRootApp(
    appContainer: AppContainer,
    prefs: UserPreferences
) {
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var startupStage by remember { mutableStateOf(AppRoute.SPLASH) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    when (startupStage) {
        AppRoute.SPLASH -> {
            SplashScreen(
                onFinished = {
                    startupStage = if (prefs.onboardingCompleted) AppRoute.MAIN else AppRoute.ONBOARDING
                }
            )
        }
        AppRoute.ONBOARDING -> {
            OnboardingScreen(
                onComplete = {
                    scope.launch { appContainer.preferences.setOnboardingCompleted(true) }
                    startupStage = AppRoute.MAIN
                }
            )
        }
        else -> {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    onAuthSuccess = {
                        currentUser = auth.currentUser
                    }
                )
            } else {
                key(user.uid) {
                    MtManAuthenticatedApp(
                        appContainer = appContainer,
                        prefs = prefs,
                        user = user
                    )
                }
            }
        }
    }
}

@Composable
private fun MtManAuthenticatedApp(
    appContainer: AppContainer,
    prefs: UserPreferences,
    user: FirebaseUser
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val displayName = remember(user.uid, user.displayName, user.email) {
        user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "MT Player"
    }
    val cloudSyncViewModel: CloudSyncViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CloudSyncViewModel(
                    repository = CloudSyncRepository(db),
                    currentUserId = user.uid,
                    initialDisplayName = displayName
                )
            }
        }
    )

    val performance by appContainer.telemetryCoordinator.performance.collectAsStateWithLifecycle()
    val perfHistory by appContainer.telemetryCoordinator.performanceHistory.collectAsStateWithLifecycle()
    val networkStats by appContainer.telemetryCoordinator.networkStats.collectAsStateWithLifecycle()
    val isProbing by appContainer.telemetryCoordinator.isProbing.collectAsStateWithLifecycle()
    val isSpeedTesting by appContainer.telemetryCoordinator.isSpeedTesting.collectAsStateWithLifecycle()
    val hudRunning by appContainer.telemetryCoordinator.hudRunning.collectAsStateWithLifecycle()
    val activeSession by appContainer.telemetryCoordinator.activeSession.collectAsStateWithLifecycle()
    val shizukuState by appContainer.shizukuManager.state.collectAsStateWithLifecycle()

    val sessions by appContainer.repository.sessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val networkRecords by appContainer.repository.recentNetwork.collectAsStateWithLifecycle(initialValue = emptyList())
    val interruptions by appContainer.repository.networkInterruptions.collectAsStateWithLifecycle(initialValue = emptyList())
    val profiles by appContainer.repository.userProfiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val optimizations by appContainer.repository.optimizationHistory.collectAsStateWithLifecycle(initialValue = emptyList())
    val snapshots by appContainer.repository.deviceSnapshots.collectAsStateWithLifecycle(initialValue = emptyList())
    val auditLogs by appContainer.repository.auditLogs.collectAsStateWithLifecycle(initialValue = emptyList())

    val sensorList = remember { appContainer.sensorEngine.inspectAllSensors() }
    val hasGyroscope = remember { appContainer.sensorEngine.hasHardwareGyroscope() }
    val deviceInfo = remember { appContainer.performanceEngine.getDeviceHardwareInfo() }

    var route by remember { mutableStateOf(AppRoute.MAIN) }
    var activeTab by remember { mutableStateOf(TopTab.DASHBOARD) }
    var speedTestMessage by remember { mutableStateOf<String?>(null) }

    when (route) {
        else -> {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (route == AppRoute.MAIN) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            TopTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                when (route) {
                    AppRoute.MAIN -> when (activeTab) {
                        TopTab.DASHBOARD -> DashboardScreen(
                            performance = performance,
                            network = networkStats,
                            hasGyroscope = hasGyroscope,
                            availableSensorCount = sensorList.count { it.isAvailable },
                            totalTrackedSensors = sensorList.size,
                            hudRunning = hudRunning,
                            activeSession = activeSession,
                            onToggleHud = {
                                if (hudRunning) {
                                    GamingHudService.stop(context)
                                } else if (PermissionHelper.canDrawOverlays(context)) {
                                    GamingHudService.start(context)
                                } else {
                                    route = AppRoute.HUD_SETTINGS
                                }
                            },
                            onRunQuickProbe = { appContainer.telemetryCoordinator.runSingleNetworkProbe() },
                            onOpenPerformance = { activeTab = TopTab.MONITOR },
                            onOpenNetwork = { activeTab = TopTab.NETWORK },
                            onOpenGyro = { route = AppRoute.GYRO_LAB },
                            onOpenSessions = { route = AppRoute.SESSIONS },
                            onOpenOptimization = { route = AppRoute.OPTIMIZATION },
                            onOpenShizuku = { route = AppRoute.SHIZUKU },
                            contentPadding = innerPadding
                        )
                        TopTab.MONITOR -> PerformanceScreen(
                            current = performance,
                            history = perfHistory,
                            contentPadding = innerPadding
                        )
                        TopTab.NETWORK -> NetworkScreen(
                            stats = networkStats,
                            selectedEndpointHost = prefs.selectedEndpointHost,
                            selectedEndpointPort = prefs.selectedEndpointPort,
                            isProbing = isProbing,
                            isSpeedTesting = isSpeedTesting,
                            speedTestMessage = speedTestMessage,
                            interruptions = interruptions,
                            onSelectEndpoint = { name, host, port ->
                                scope.launch { appContainer.preferences.setEndpoint(name, host, port) }
                            },
                            onRunSingleProbe = { appContainer.telemetryCoordinator.runSingleNetworkProbe() },
                            onToggleContinuousProbe = { appContainer.telemetryCoordinator.toggleContinuousNetworkMonitor() },
                            onRunSpeedTest = {
                                appContainer.telemetryCoordinator.runSpeedTest { msg -> speedTestMessage = msg }
                            },
                            onClearHistory = {
                                scope.launch {
                                    appContainer.repository.clearNetworkHistory()
                                    appContainer.telemetryCoordinator.resetNetworkBuffer()
                                }
                            },
                            contentPadding = innerPadding
                        )
                        TopTab.LABS -> LabsHubScreen(
                            hasGyroscope = hasGyroscope,
                            hudRunning = hudRunning,
                            onOpenGyroLab = { route = AppRoute.GYRO_LAB },
                            onOpenMotionLab = { route = AppRoute.MOTION_LAB },
                            onOpenHudSettings = { route = AppRoute.HUD_SETTINGS },
                            contentPadding = innerPadding
                        )
                        TopTab.MORE -> MoreHubScreen(
                            shizukuState = shizukuState.connectionState,
                            sessionsCount = sessions.size,
                            onOpenSessions = { route = AppRoute.SESSIONS },
                            onOpenCloudSync = { route = AppRoute.CLOUD_SYNC },
                            onOpenOptimization = { route = AppRoute.OPTIMIZATION },
                            onOpenShizuku = { route = AppRoute.SHIZUKU },
                            onOpenDeviceInfo = { route = AppRoute.DEVICE_INFO },
                            onOpenReports = { route = AppRoute.REPORTS },
                            onOpenSettings = { route = AppRoute.SETTINGS },
                            onOpenAbout = { route = AppRoute.ABOUT },
                            contentPadding = innerPadding
                        )
                    }
                    AppRoute.CLOUD_SYNC -> CloudSyncScreen(
                        viewModel = cloudSyncViewModel,
                        userEmail = user.email,
                        userDisplayName = displayName,
                        localSessions = sessions,
                        localProfiles = profiles,
                        localSnapshots = snapshots,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.GYRO_LAB -> GyroscopeLabScreen(
                        sensorEngine = appContainer.sensorEngine,
                        repository = appContainer.repository,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.MOTION_LAB -> MotionLabScreen(
                        sensorEngine = appContainer.sensorEngine,
                        profiles = profiles,
                        repository = appContainer.repository,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.HUD_SETTINGS -> HudSettingsScreen(
                        prefs = prefs,
                        preferencesRepository = appContainer.preferences,
                        performance = performance,
                        network = networkStats,
                        hudRunning = hudRunning,
                        hasGyroscope = hasGyroscope,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.SESSIONS -> SessionsScreen(
                        coordinator = appContainer.telemetryCoordinator,
                        repository = appContainer.repository,
                        sessions = sessions,
                        activeSession = activeSession,
                        performance = performance,
                        network = networkStats,
                        hasGyroscope = hasGyroscope,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.OPTIMIZATION -> OptimizationScreen(
                        performance = performance,
                        coordinator = appContainer.telemetryCoordinator,
                        history = optimizations,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.SHIZUKU -> ShizukuScreen(
                        state = shizukuState,
                        shizukuManager = appContainer.shizukuManager,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.DEVICE_INFO -> DeviceInfoScreen(
                        info = deviceInfo,
                        hasGyroscope = hasGyroscope,
                        sensorCount = sensorList.count { it.isAvailable },
                        repository = appContainer.repository,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.REPORTS -> ReportsScreen(
                        repository = appContainer.repository,
                        sessions = sessions,
                        networkRecords = networkRecords,
                        snapshots = snapshots,
                        optimizations = optimizations,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.SETTINGS -> SettingsScreen(
                        prefs = prefs,
                        preferencesRepository = appContainer.preferences,
                        auditLogs = auditLogs,
                        repository = appContainer.repository,
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    AppRoute.ABOUT -> AboutScreen(
                        onBack = { route = AppRoute.MAIN },
                        contentPadding = innerPadding
                    )
                    else -> Unit
                }
            }
        }
    }
}
