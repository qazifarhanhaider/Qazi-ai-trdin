package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.PermissionHelper
import com.example.core.configureAppCheck
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TradingScreen
import com.example.ui.theme.KaziAiTheme
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondarySlate
import com.example.ui.viewmodel.KaziViewModel

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_TRADING = "trading"
private const val ROUTE_CONTROL = "control"
private const val ROUTE_SETTINGS = "settings"

private data class KaziNavDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            KaziAiTheme {
                KaziMainApp()
            }
        }
    }
}

@Composable
fun KaziMainApp(viewModel: KaziViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val assistantPhase by viewModel.assistantPhase.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.normalizedRms.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val latestReply by viewModel.latestReply.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val isFloatingRunning by viewModel.isFloatingRunning.collectAsStateWithLifecycle()
    val selectedChartBitmap by viewModel.selectedChartBitmap.collectAsStateWithLifecycle()
    val latestTradingAnalysis by viewModel.latestTradingAnalysis.collectAsStateWithLifecycle()
    val tradingHistory by viewModel.tradingAnalyses.collectAsStateWithLifecycle()
    val tradingError by viewModel.tradingError.collectAsStateWithLifecycle()
    val hasScreenCaptureConsent by viewModel.hasScreenCaptureConsent.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val currentPackage by viewModel.currentPackage.collectAsStateWithLifecycle()
    val latestSnapshot by viewModel.latestSnapshot.collectAsStateWithLifecycle()
    val lastScreenAnalysis by viewModel.lastScreenAnalysis.collectAsStateWithLifecycle()
    val recentNotifications by viewModel.recentNotifications.collectAsStateWithLifecycle()
    val contactResults by viewModel.contactSearchResults.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val automationLogs by viewModel.automationLogs.collectAsStateWithLifecycle()
    val controlFeedback by viewModel.controlFeedback.collectAsStateWithLifecycle()

    // Refresh permissions whenever returning from Android System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Runtime Permission Launchers
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) {
            viewModel.toggleVoiceListening()
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.screenCaptureManager.storeConsent(result.resultCode, result.data)
        viewModel.refreshPermissions()
    }

    val chartPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.loadChartFromUri(it) }
    }

    val navItems = listOf(
        KaziNavDestination(ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Default.Home, "nav_dashboard"),
        KaziNavDestination(ROUTE_TRADING, R.string.nav_trading, Icons.Default.CandlestickChart, "nav_trading"),
        KaziNavDestination(ROUTE_CONTROL, R.string.nav_control, Icons.Default.Tune, "nav_control"),
        KaziNavDestination(ROUTE_SETTINGS, R.string.nav_settings, Icons.Default.Settings, "nav_settings")
    )

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MidnightNavy,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        navItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(item.icon, contentDescription = stringResource(item.labelRes))
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianBlack,
                                    selectedTextColor = NeonCyanBlue,
                                    indicatorColor = NeonCyanBlue,
                                    unselectedIconColor = TextSecondarySlate,
                                    unselectedTextColor = TextSecondarySlate
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MidnightNavy) {
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(item.icon, contentDescription = stringResource(item.labelRes))
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianBlack,
                                    selectedTextColor = NeonCyanBlue,
                                    indicatorColor = NeonCyanBlue,
                                    unselectedIconColor = TextSecondarySlate,
                                    unselectedTextColor = TextSecondarySlate
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            settings = settings,
                            permissionStatus = permissionStatus,
                            assistantPhase = assistantPhase,
                            voiceState = voiceState,
                            rmsLevel = rmsLevel,
                            partialTranscript = partialTranscript,
                            latestReply = latestReply,
                            messages = messages,
                            pendingConfirmation = pendingConfirmation,
                            isFloatingRunning = isFloatingRunning,
                            onToggleVoice = {
                                if (!permissionStatus.microphoneGranted) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.toggleVoiceListening()
                                }
                            },
                            onStopVoice = viewModel::stopAllVoice,
                            onSendCommand = { text -> viewModel.sendTextCommand(text) },
                            onConfirmAction = viewModel::confirmPendingAction,
                            onCancelAction = viewModel::cancelPendingAction,
                            onToggleFloatingService = { enable ->
                                if (enable) viewModel.startFloatingIcon() else viewModel.stopFloatingIcon()
                            },
                            onAnalyzeScreen = { viewModel.analyzeCurrentScreen() },
                            onNavigateToTrading = { navigateTo(ROUTE_TRADING) },
                            onNavigateToPermissions = { navigateTo(ROUTE_SETTINGS) },
                            onClearHistory = viewModel::clearAllConversation
                        )
                    }

                    composable(ROUTE_TRADING) {
                        TradingScreen(
                            selectedChartBitmap = selectedChartBitmap,
                            latestAnalysis = latestTradingAnalysis,
                            tradingHistory = tradingHistory,
                            assistantPhase = assistantPhase,
                            tradingError = tradingError,
                            defaultTimeframe = settings.defaultTradingTimeframe,
                            hasScreenCaptureConsent = hasScreenCaptureConsent,
                            onPickChartImage = {
                                chartPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onCaptureLiveScreen = viewModel::captureLiveScreenForChart,
                            onRequestScreenCapturePermission = {
                                screenCaptureLauncher.launch(
                                    viewModel.screenCaptureManager.createConsentIntent()
                                )
                            },
                            onAnalyzeChart = viewModel::analyzeSelectedChart,
                            onClearHistory = viewModel::clearTradingHistory
                        )
                    }

                    composable(ROUTE_CONTROL) {
                        ControlScreen(
                            accessibilityConnected = accessibilityConnected,
                            currentPackage = currentPackage,
                            latestSnapshot = latestSnapshot,
                            lastScreenAnalysis = lastScreenAnalysis,
                            recentNotifications = recentNotifications,
                            contactResults = contactResults,
                            memories = memories,
                            automationLogs = automationLogs,
                            controlFeedback = controlFeedback,
                            onExecuteControl = viewModel::executeDirectControl,
                            onPrepareWhatsApp = viewModel::prepareWhatsAppWithConfirm,
                            onSearchContacts = viewModel::searchContacts,
                            onAnalyzeScreen = viewModel::analyzeCurrentScreen,
                            onAddMemory = viewModel::addMemory,
                            onDeleteMemory = viewModel::deleteMemory,
                            onClearFeedback = viewModel::clearControlFeedback
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            permissionStatus = permissionStatus,
                            isFloatingRunning = isFloatingRunning,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onRequestPostNotificationsPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onRequestContactsPermission = {
                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            },
                            onOpenOverlaySettings = { PermissionHelper.openOverlaySettings(context) },
                            onOpenAccessibilitySettings = { PermissionHelper.openAccessibilitySettings(context) },
                            onOpenNotificationListenerSettings = {
                                PermissionHelper.openNotificationListenerSettings(context)
                            },
                            onOpenBatterySettings = { PermissionHelper.openBatteryOptimizationSettings(context) },
                            onRequestScreenCapture = {
                                screenCaptureLauncher.launch(
                                    viewModel.screenCaptureManager.createConsentIntent()
                                )
                            },
                            onToggleFloating = { enable ->
                                if (enable) {
                                    if (permissionStatus.overlayGranted) {
                                        viewModel.startFloatingIcon()
                                    } else {
                                        PermissionHelper.openOverlaySettings(context)
                                    }
                                } else {
                                    viewModel.stopFloatingIcon()
                                }
                            },
                            onWakeWordChanged = viewModel::setWakeWordEnabled,
                            onVoiceLanguageChanged = viewModel::setVoiceLanguage,
                            onTtsChanged = viewModel::setTtsEnabled,
                            onSpeechRateChanged = viewModel::setTtsSpeechRate,
                            onContinuousChanged = viewModel::setContinuousConversation,
                            onConfirmSendChanged = viewModel::setRequireConfirmationBeforeSend,
                            onRedactSensitiveChanged = viewModel::setPrivacyRedactSensitive,
                            onDefaultTimeframeChanged = viewModel::setDefaultTradingTimeframe,
                            onClearAllData = {
                                viewModel.clearAllConversation()
                                viewModel.clearTradingHistory()
                                viewModel.clearMemories()
                            }
                        )
                    }
                }
            }
        }
    }
}
