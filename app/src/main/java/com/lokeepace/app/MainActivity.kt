package com.lokeepace.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lokeepace.app.data.AppPreferences
import com.lokeepace.app.data.IconSwitcher
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.health.HealthConnectManager
import com.lokeepace.app.model.AppTab
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.service.WorkoutForegroundService
import com.lokeepace.app.ui.components.FloatingNavCapsule
import com.lokeepace.app.ui.components.LaunchSplashOverlay
import com.lokeepace.app.ui.screens.BleConnectionDialog
import com.lokeepace.app.ui.screens.ChallengesScreen
import com.lokeepace.app.ui.screens.CrashLogsDialog
import com.lokeepace.app.ui.screens.PlansScreen
import com.lokeepace.app.ui.screens.SettingsDialog
import com.lokeepace.app.ui.screens.StatsScreen
import com.lokeepace.app.ui.screens.WorkoutScreen
import com.lokeepace.app.ui.theme.LoKeeTheme
import com.lokeepace.app.ui.theme.oledAmbientBackdrop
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
                val workoutState by WorkoutForegroundService.workoutState.collectAsStateWithLifecycle()

                var selectedTab by remember { mutableStateOf(AppTab.WORKOUT) }
                var iconStyle by remember { mutableStateOf(prefs.getIconStyle()) }
                var splashStyle by remember { mutableStateOf(prefs.getSplashStyle()) }
                var splashEnabled by remember { mutableStateOf(prefs.isSplashAnimationEnabled()) }
                var showSplash by remember { mutableStateOf(splashEnabled) }
                val isPowerSave = powerManager.isPowerSaveMode
                var navStyle by remember {
                    mutableStateOf(
                        if (isPowerSave) NavCapsuleStyle.TONAL_FALLBACK
                        else prefs.getNavCapsuleStyle()
                    )
                }
                var showBleDialog by remember { mutableStateOf(false) }
                var showSettingsDialog by remember { mutableStateOf(false) }
                var showCrashLogsDialog by remember { mutableStateOf(false) }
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
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            add(Manifest.permission.ACTIVITY_RECOGNITION)
                        }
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

                val startWorkoutSafe: (Boolean) -> Unit = { demo ->
                    val hasActivityPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                        ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
                    val hasBtPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                        ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !hasActivityPerm && !hasBtPerm) {
                        val req = listOf(
                            Manifest.permission.ACTIVITY_RECOGNITION,
                            Manifest.permission.BLUETOOTH_SCAN,
                            Manifest.permission.BLUETOOTH_CONNECT
                        )
                        runtimePermLauncher.launch(req.toTypedArray())
                        Toast.makeText(
                            this@MainActivity,
                            "Выдай разрешение «Физическая активность» или «Bluetooth» и нажми старт ещё раз",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        val intent = Intent(this@MainActivity, WorkoutForegroundService::class.java).apply {
                            action = WorkoutForegroundService.ACTION_START
                            putExtra(WorkoutForegroundService.EXTRA_DEMO, demo)
                            putExtra(WorkoutForegroundService.EXTRA_TARGET_MIN, 30)
                        }
                        runCatching {
                            startForegroundService(intent)
                        }.onFailure { e ->
                            CrashLogger.logError("MAIN", "startForegroundService failed", e)
                            Toast.makeText(
                                this@MainActivity,
                                "Не удалось запустить тренировку (см. Логи и краши)",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .oledAmbientBackdrop(
                            showBottomGlow = selectedTab == AppTab.STATS,
                            powerSaveMode = isPowerSave
                        )
                ) {
                    Crossfade(
                        targetState = selectedTab,
                        animationSpec = tween(200),
                        label = "tabCrossfade"
                    ) { tab ->
                        when (tab) {
                            AppTab.WORKOUT -> WorkoutScreen(
                                state = workoutState,
                                activeIconStyle = iconStyle,
                                onOpenBleSheet = {
                                    showBleDialog = true
                                    ble.startScan()
                                },
                                onOpenSettings = { showSettingsDialog = true },
                                onStartWorkout = startWorkoutSafe,
                                onPauseResume = {
                                    runCatching {
                                        startService(
                                            Intent(this@MainActivity, WorkoutForegroundService::class.java)
                                                .setAction(WorkoutForegroundService.ACTION_PAUSE_RESUME)
                                        )
                                    }
                                },
                                onStopWorkout = {
                                    runCatching {
                                        startService(
                                            Intent(this@MainActivity, WorkoutForegroundService::class.java)
                                                .setAction(WorkoutForegroundService.ACTION_STOP)
                                        )
                                    }
                                },
                                onChangeSpeed = { ble.setTargetSpeedKmh(it) }
                            )
                            AppTab.PLANS -> PlansScreen(
                                state = workoutState,
                                activeIconStyle = iconStyle,
                                onOpenBleSheet = {
                                    showBleDialog = true
                                    ble.startScan()
                                },
                                onOpenSettings = { showSettingsDialog = true }
                            )
                            AppTab.CHALLENGES -> ChallengesScreen(
                                state = workoutState,
                                activeIconStyle = iconStyle,
                                onOpenBleSheet = {
                                    showBleDialog = true
                                    ble.startScan()
                                },
                                onOpenSettings = { showSettingsDialog = true }
                            )
                            AppTab.STATS -> StatsScreen(
                                state = workoutState,
                                activeIconStyle = iconStyle,
                                onOpenBleSheet = {
                                    showBleDialog = true
                                    ble.startScan()
                                },
                                onOpenSettings = { showSettingsDialog = true }
                            )
                        }
                    }

                    FloatingNavCapsule(
                        selectedTab = selectedTab,
                        capsuleStyle = navStyle,
                        onSelect = { selectedTab = it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    if (showBleDialog) {
                        val isScanning by ble.isScanning.collectAsStateWithLifecycle()
                        val showAllDevices by ble.showAllDevices.collectAsStateWithLifecycle()
                        val devices by ble.devices.collectAsStateWithLifecycle()
                        val rawLog by ble.rawLog.collectAsStateWithLifecycle()

                        BleConnectionDialog(
                            isScanning = isScanning,
                            showAllDevices = showAllDevices,
                            devices = devices,
                            rawLog = rawLog,
                            onToggleShowAll = { ble.setShowAllDevices(it) },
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
                            onOpenCrashLogs = {
                                showSettingsDialog = false
                                showCrashLogsDialog = true
                            },
                            onStartDemoCloud = {
                                showSettingsDialog = false
                                selectedTab = AppTab.WORKOUT
                                startWorkoutSafe(true)
                            },
                            onDismiss = { showSettingsDialog = false }
                        )
                    }

                    if (showCrashLogsDialog) {
                        CrashLogsDialog(onDismiss = { showCrashLogsDialog = false })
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
