package com.lokeepace.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.health.connect.client.PermissionController
import com.lokeepace.app.data.AppPreferences
import com.lokeepace.app.data.IconSwitcher
import com.lokeepace.app.health.HealthConnectManager
import com.lokeepace.app.model.AppTab
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.service.WorkoutForegroundService
import com.lokeepace.app.ui.components.FloatingNavCapsule
import com.lokeepace.app.ui.components.LaunchSplashOverlay
import com.lokeepace.app.ui.screens.BleConnectionDialog
import com.lokeepace.app.ui.screens.ChallengesScreen
import com.lokeepace.app.ui.screens.PlansScreen
import com.lokeepace.app.ui.screens.SettingsDialog
import com.lokeepace.app.ui.screens.StatsScreen
import com.lokeepace.app.ui.screens.WorkoutScreen
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.LoKeeTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val prefs = AppPreferences(applicationContext)
        val ble = WorkoutForegroundService.ensureBle(applicationContext)
        val healthManager = HealthConnectManager(applicationContext)
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager

        setContent {
            LoKeeTheme {
                val scope = rememberCoroutineScope()
                val workoutState by WorkoutForegroundService.workoutState.collectAsState()
                val isScanning by ble.isScanning.collectAsState()
                val devices by ble.devices.collectAsState()
                val rawLog by ble.rawLog.collectAsState()

                var selectedTab by remember { mutableStateOf(AppTab.WORKOUT) }
                var iconStyle by remember { mutableStateOf(prefs.getIconStyle()) }
                var splashStyle by remember { mutableStateOf(prefs.getSplashStyle()) }
                var splashEnabled by remember { mutableStateOf(prefs.isSplashAnimationEnabled()) }
                var showSplash by remember { mutableStateOf(splashEnabled) }
                var navStyle by remember {
                    mutableStateOf(
                        if (powerManager.isPowerSaveMode) NavCapsuleStyle.TONAL_FALLBACK
                        else prefs.getNavCapsuleStyle()
                    )
                }
                var showBleDialog by remember { mutableStateOf(false) }
                var showSettingsDialog by remember { mutableStateOf(false) }
                var healthAuthorized by remember { mutableStateOf(false) }

                val runtimePermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {}

                val healthPermLauncher = rememberLauncherForActivityResult(
                    PermissionController.createRequestPermissionResultContract()
                ) { granted ->
                    healthAuthorized = granted.containsAll(healthManager.permissions)
                }

                LaunchedEffect(Unit) {
                    val perms = buildList {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            add(Manifest.permission.BLUETOOTH_SCAN)
                            add(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (perms.isNotEmpty()) {
                        runtimePermLauncher.launch(perms.toTypedArray())
                    }
                    healthAuthorized = healthManager.hasAllPermissions()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LoKeeColors.BgOled)
                ) {
                    when (selectedTab) {
                        AppTab.WORKOUT -> WorkoutScreen(
                            state = workoutState,
                            activeIconStyle = iconStyle,
                            onOpenBleSheet = {
                                showBleDialog = true
                                ble.startScan()
                            },
                            onOpenSettings = { showSettingsDialog = true },
                            onStartWorkout = { demo ->
                                val intent = Intent(this@MainActivity, WorkoutForegroundService::class.java).apply {
                                    action = WorkoutForegroundService.ACTION_START
                                    putExtra(WorkoutForegroundService.EXTRA_DEMO, demo)
                                    putExtra(WorkoutForegroundService.EXTRA_TARGET_MIN, 30)
                                }
                                startForegroundService(intent)
                            },
                            onPauseResume = {
                                val intent = Intent(this@MainActivity, WorkoutForegroundService::class.java)
                                    .setAction(WorkoutForegroundService.ACTION_PAUSE_RESUME)
                                startService(intent)
                            },
                            onStopWorkout = {
                                val intent = Intent(this@MainActivity, WorkoutForegroundService::class.java)
                                    .setAction(WorkoutForegroundService.ACTION_STOP)
                                startService(intent)
                            },
                            onChangeSpeed = { ble.setTargetSpeedKmh(it) }
                        )
                        AppTab.PLANS -> PlansScreen()
                        AppTab.CHALLENGES -> ChallengesScreen()
                        AppTab.STATS -> StatsScreen(state = workoutState)
                    }

                    FloatingNavCapsule(
                        selectedTab = selectedTab,
                        capsuleStyle = navStyle,
                        onSelect = { selectedTab = it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    if (showBleDialog) {
                        BleConnectionDialog(
                            isScanning = isScanning,
                            devices = devices,
                            rawLog = rawLog,
                            onStartScan = { ble.startScan() },
                            onConnectTreadmill = { dev ->
                                ble.connectTreadmill(dev.address, dev.name)
                            },
                            onConnectHr = { dev ->
                                ble.connectHrSensor(dev.address, dev.name)
                            },
                            onDismiss = {
                                ble.stopScan()
                                showBleDialog = false
                            }
                        )
                    }

                    if (showSettingsDialog) {
                        SettingsDialog(
                            selectedIcon = iconStyle,
                            selectedSplash = splashStyle,
                            splashEnabled = splashEnabled,
                            navStyle = navStyle,
                            healthAuthorized = healthAuthorized,
                            onSelectIcon = { style ->
                                iconStyle = style
                                prefs.setIconStyle(style)
                                IconSwitcher.applyLauncherIcon(applicationContext, style)
                            },
                            onSelectSplash = { style ->
                                splashStyle = style
                                prefs.setSplashStyle(style)
                            },
                            onToggleSplash = { enabled ->
                                splashEnabled = enabled
                                prefs.setSplashAnimationEnabled(enabled)
                            },
                            onSelectNavStyle = { st ->
                                navStyle = st
                                prefs.setNavCapsuleStyle(st)
                            },
                            onRequestHealthPermissions = {
                                if (healthManager.isAvailable()) {
                                    healthPermLauncher.launch(healthManager.permissions)
                                } else {
                                    scope.launch { healthAuthorized = false }
                                }
                            },
                            onReplaySplash = {
                                showSettingsDialog = false
                                showSplash = true
                            },
                            onDismiss = { showSettingsDialog = false }
                        )
                    }

                    if (showSplash) {
                        LaunchSplashOverlay(
                            style = splashStyle,
                            onFinished = { showSplash = false }
                        )
                    }
                }
            }
        }
    }
}
