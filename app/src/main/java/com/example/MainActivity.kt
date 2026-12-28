package com.example

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.WakeWordForegroundService
import com.example.ui.MainViewModel
import com.example.ui.auth.attemptSilentGoogleSignIn
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.example.ui.components.CosmicBackground
import com.example.ui.components.QuickDialSheet
import com.example.ui.screens.CallManagerScreen
import com.example.ui.screens.PortalScreen
import com.example.ui.screens.RemoteGuardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortcutsScreen
import com.example.ui.theme.AmberRune
import com.example.ui.theme.DrStrangeAiTheme
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.NebulaCyan
import com.example.ui.theme.SanctumCardElevated
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.SoftLavender

private enum class SanctumDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    PORTAL("portal", "Portal", Icons.Rounded.AutoAwesome, Icons.Rounded.AutoAwesome),
    SHORTCUTS("shortcuts", "Spells", Icons.Rounded.Bolt, Icons.Outlined.Bolt),
    CALLS("calls", "Calls", Icons.Rounded.Shield, Icons.Outlined.Shield),
    REMOTE("remote", "Admin", Icons.Rounded.PhonelinkLock, Icons.Outlined.PhonelinkLock),
    SETTINGS("settings", "Core", Icons.Rounded.Tune, Icons.Outlined.Tune)
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        configureLockScreenBehavior()
        handleVoiceIntent(intent)

        setContent {
            DrStrangeAiTheme {
                SanctumMainShell(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureLockScreenBehavior()
        handleVoiceIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshTelemetry()
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    private fun handleVoiceIntent(intent: Intent?) {
        val action = intent?.action ?: return
        if (action == WakeWordForegroundService.ACTION_WAKE_LAUNCH || action == Intent.ACTION_VOICE_COMMAND) {
            val hasMic = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                viewModel.startVoiceCommandCapture()
            }
        }
    }
}

@Composable
private fun SanctumMainShell(viewModel: MainViewModel) {
    val context = LocalContext.current
    val portalState by viewModel.portalState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val wakeStatus by viewModel.wakeStatus.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val spamRules by viewModel.spamRules.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val history by viewModel.commandHistory.collectAsStateWithLifecycle()
    val remoteGuardState by viewModel.remoteGuardState.collectAsStateWithLifecycle()
    val adminClientState by viewModel.adminClientState.collectAsStateWithLifecycle()
    val cloudState by viewModel.cloudState.collectAsStateWithLifecycle()
    val antiTheftStatus by viewModel.antiTheftStatus.collectAsStateWithLifecycle()
    val activeVoiceLabel by viewModel.activeVoiceLabel.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptSilentGoogleSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {}
            )
        }
    }

    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (!uid.isNullOrBlank()) {
            viewModel.attachCloudSession(uid)
        } else {
            viewModel.detachCloudSession()
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(SanctumDestination.PORTAL) }
    BackHandler(enabled = currentTab != SanctumDestination.PORTAL) {
        currentTab = SanctumDestination.PORTAL
    }
    var showDialer by remember { mutableStateOf(false) }
    var permissionTick by remember { mutableStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    val hasMic = remember(permissionTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val hasNotif = remember(permissionTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val hasContacts = remember(permissionTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    }
    val hasCallPhone = remember(permissionTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    }
    val hasLocation = remember(permissionTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val hasScreeningRole = remember(permissionTick) {
        viewModel.isCallScreeningRoleHeld(context)
    }
    val isDeviceAdminActive = remember(permissionTick) {
        viewModel.isDeviceAdminActive()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionTick++
        viewModel.syncCurrentDeviceToCloud(showToast = false)
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { permissionTick++ }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        if (granted) viewModel.startVoiceCommandCapture()
    }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionTick++ }

    val screeningRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { permissionTick++ }

    val requestAllNeeded = {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        multiPermissionLauncher.launch(perms)
    }

    val requestScreeningRole = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                screeningRoleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
            }
        }
    }

    val toggleWakeGuard = {
        if (!wakeStatus.isRunning) {
            if (!hasMic) {
                requestAllNeeded()
            } else {
                viewModel.setWakeWordServiceEnabled(context, true)
            }
        } else {
            viewModel.setWakeWordServiceEnabled(context, false)
        }
    }

    LaunchedEffect(portalState.statusNotice) {
        portalState.statusNotice?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusNotice()
        }
    }

    CosmicBackground {
        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.8.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color(0xFFFFFFFF).copy(alpha = 0.16f),
                                                ElectricAmethyst.copy(alpha = 0.35f),
                                                Color(0xFFFFFFFF).copy(alpha = 0.16f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            NavigationBar(
                                containerColor = SanctumSurface.copy(alpha = 0.96f),
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                SanctumDestination.entries.forEach { dest ->
                                    val selected = currentTab == dest
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NebulaCyan,
                                            selectedTextColor = NebulaCyan,
                                            indicatorColor = SanctumCardElevated,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${dest.route}")
                                    )
                                }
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
                        NavigationRail(
                            containerColor = SanctumSurface.copy(alpha = 0.9f),
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            SanctumDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = SoftLavender,
                                        selectedTextColor = ElectricAmethyst,
                                        indicatorColor = SanctumCardElevated
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        when (currentTab) {
                            SanctumDestination.PORTAL -> PortalScreen(
                                portalState = portalState,
                                settings = settings,
                                wakeStatus = wakeStatus,
                                recentHistory = history,
                                onOrbClick = {
                                    viewModel.onOrbTapped(hasMic) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onToggleWakeService = toggleWakeGuard,
                                onSubmitTextCommand = { viewModel.executeCommand(it, source = "TEXT") },
                                onToggleTorch = viewModel::toggleQuickTorch,
                                onVolumeUp = { viewModel.adjustQuickVolume(15) },
                                onVolumeDown = { viewModel.adjustQuickVolume(-15) },
                                onOpenWifi = { viewModel.openQuickPanel("wifi") },
                                onOpenBluetooth = { viewModel.openQuickPanel("bluetooth") },
                                onOpenCamera = { viewModel.launchQuickApp("camera") },
                                onOpenDialer = { showDialer = true }
                            )

                            SanctumDestination.SHORTCUTS -> ShortcutsScreen(
                                shortcuts = shortcuts,
                                onRunShortcut = viewModel::runShortcutNow,
                                onSaveShortcut = viewModel::saveShortcut,
                                onToggleShortcut = viewModel::toggleShortcut,
                                onDeleteShortcut = viewModel::deleteShortcut
                            )

                            SanctumDestination.CALLS -> CallManagerScreen(
                                settings = settings,
                                spamRules = spamRules,
                                callLogs = callLogs,
                                hasScreeningRole = hasScreeningRole,
                                hasContactsPermission = hasContacts,
                                onRequestScreeningRole = requestScreeningRole,
                                onRequestContactsPermission = requestAllNeeded,
                                onToggleCallerAnnouncer = viewModel::setCallerAnnouncerEnabled,
                                onToggleSpamAutoBlock = viewModel::setSpamAutoBlockEnabled,
                                onToggleBlockUnknown = viewModel::setBlockUnknownNumbers,
                                onAddSpamRule = viewModel::addSpamRule,
                                onToggleSpamRule = viewModel::toggleSpamRule,
                                onDeleteSpamRule = viewModel::deleteSpamRule,
                                onClearCallLogs = viewModel::clearCallLogs,
                                onTestAnnouncer = { viewModel.testCallerAnnouncer() },
                                onTestSpamShield = { viewModel.testSpamShield() },
                                onOpenDialer = { showDialer = true },
                                onCallBack = viewModel::placeOutgoingCall
                            )

                            SanctumDestination.REMOTE -> RemoteGuardScreen(
                                settings = settings,
                                guardState = remoteGuardState,
                                adminClientState = adminClientState,
                                signedInEmail = currentUser?.email ?: currentUser?.displayName,
                                currentDeviceId = viewModel.currentDeviceId,
                                cloudDevices = cloudState.devices,
                                isLoadingCloudDevices = cloudState.isLoadingDevices,
                                cloudError = cloudState.error,
                                isDeviceAdminActive = isDeviceAdminActive,
                                hasLocationPermission = hasLocation,
                                antiTheftStatus = antiTheftStatus,
                                onAuthChanged = { currentUser = Firebase.auth.currentUser },
                                onBeforeSignOut = { viewModel.detachCloudSession() },
                                onCloudSyncNow = { viewModel.syncCurrentDeviceToCloud(showToast = true) },
                                onEnableDeviceAdmin = {
                                    runCatching {
                                        deviceAdminLauncher.launch(viewModel.getEnableDeviceAdminIntent())
                                    }
                                },
                                onSendCloudCommand = viewModel::sendCloudCommand,
                                onToggleServer = { enabled -> viewModel.setRemoteServerEnabled(context, enabled) },
                                onSavePin = viewModel::saveAdminPin,
                                onRegeneratePin = viewModel::regenerateAdminPin,
                                onSaveAdminProfile = viewModel::saveAdminProfile,
                                onTestLostPopup = { ring -> viewModel.triggerLocalLostPopup(context, ring) },
                                onStopSiren = viewModel::stopLocalSiren,
                                onClearLogs = viewModel::clearRemoteLogs,
                                onRequestLocationPermission = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                onAdminConnect = viewModel::connectToRemoteDevice,
                                onAdminSendAction = viewModel::sendRemoteAdminAction
                            )

                            SanctumDestination.SETTINGS -> SettingsScreen(
                                settings = settings,
                                wakeStatus = wakeStatus,
                                historyCount = history.size,
                                shortcutCount = shortcuts.size,
                                spamRuleCount = spamRules.size,
                                hasMicPermission = hasMic,
                                hasNotifPermission = hasNotif,
                                hasContactsPermission = hasContacts,
                                hasCallPermission = hasCallPhone,
                                hasScreeningRole = hasScreeningRole,
                                onUpdateWakeWord = viewModel::updateWakeWord,
                                onToggleWakeService = { enabled ->
                                    if (enabled && !hasMic) requestAllNeeded()
                                    else viewModel.setWakeWordServiceEnabled(context, enabled)
                                },
                                onToggleLockListen = viewModel::setLockScreenListen,
                                onToggleKeepCpuAwake = viewModel::setKeepCpuAwake,
                                onSensitivityChange = viewModel::setWakeSensitivity,
                                onToggleOfflineSpeech = viewModel::setPreferOfflineSpeech,
                                onToggleSfx = viewModel::setSoundEffectsEnabled,
                                onToggleHaptics = viewModel::setHapticsEnabled,
                                onToggleTts = viewModel::setTtsEnabled,
                                onTtsRateChange = viewModel::setTtsRate,
                                onTtsPitchChange = viewModel::setTtsPitch,
                                onLanguageChange = viewModel::setVoiceLanguage,
                                onPreviewSound = viewModel::previewArcaneSound,
                                onPreviewVoice = viewModel::previewVoiceReply,
                                onPreviewHindiVoice = viewModel::previewHindiVoice,
                                activeVoiceLabel = activeVoiceLabel,
                                onClearHistory = viewModel::clearCommandHistory,
                                onRequestPermissions = requestAllNeeded,
                                onRequestScreeningRole = requestScreeningRole,
                                onOpenBatterySettings = { viewModel.deviceController.openBatteryOptimizationSettings() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialer) {
        QuickDialSheet(
            onDismiss = { showDialer = false },
            onCall = viewModel::placeOutgoingCall
        )
    }
}
