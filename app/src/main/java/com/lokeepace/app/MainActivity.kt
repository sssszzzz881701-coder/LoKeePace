package com.lokeepace.app

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lokeepace.app.data.AppPreferences
import com.lokeepace.app.data.HomeContentCatalog
import com.lokeepace.app.data.IconSwitcher
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.health.HealthConnectManager
import com.lokeepace.app.model.AppTab
import com.lokeepace.app.model.GoalType
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.model.RemoteUiMode
import com.lokeepace.app.model.TreadmillSpeedMode
import com.lokeepace.app.model.WorkoutGoal
import com.lokeepace.app.model.WorkoutPhase
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.service.WorkoutForegroundService
import com.lokeepace.app.ui.components.FloatingNavCapsule
import com.lokeepace.app.ui.components.LaunchSplashOverlay
import com.lokeepace.app.ui.screens.BleConnectionDialog
import com.lokeepace.app.ui.screens.ChallengesScreen
import com.lokeepace.app.ui.screens.CrashLogsDialog
import com.lokeepace.app.ui.screens.CustomIntervalSheet
import com.lokeepace.app.ui.screens.GoalWorkoutSheet
import com.lokeepace.app.ui.screens.PlansScreen
import com.lokeepace.app.ui.screens.SettingsDialog
import com.lokeepace.app.ui.screens.StatsScreen
import com.lokeepace.app.ui.screens.TipsFaqSheet
import com.lokeepace.app.ui.screens.WalkingPresetsSheet
import com.lokeepace.app.ui.screens.WorkoutScreen
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.LoKeeTheme
import com.lokeepace.app.ui.theme.linkHealthColor
import com.lokeepace.app.ui.theme.oledAmbientBackdrop
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var isInPipModeState by mutableStateOf(false)

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    override fun onStop() {
        super.onStop()
        val p = AppPreferences(this)
        p.getPendingIconStyle()?.let { pending ->
            IconSwitcher.applyLauncherIcon(this, pending)
            p.setIconStyle(pending)
            p.setPendingIconStyle(null)
        }
    }

    private fun buildPipParams(phase: WorkoutPhase): PictureInPictureParams {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val speedDownPending = PendingIntent.getService(
            this, 201,
            Intent(this, WorkoutForegroundService::class.java).setAction(WorkoutForegroundService.ACTION_SPEED_DOWN),
            flags
        )
        val pauseResumePending = PendingIntent.getService(
            this, 202,
            Intent(this, WorkoutForegroundService::class.java).setAction(WorkoutForegroundService.ACTION_PAUSE_RESUME),
            flags
        )
        val speedUpPending = PendingIntent.getService(
            this, 203,
            Intent(this, WorkoutForegroundService::class.java).setAction(WorkoutForegroundService.ACTION_SPEED_UP),
            flags
        )

        val pauseIcon = if (phase == WorkoutPhase.PAUSED) R.drawable.ic_pip_play else R.drawable.ic_pip_pause
        val pauseTitle = if (phase == WorkoutPhase.PAUSED) "Дальше" else "Пауза"

        val actions = listOf(
            RemoteAction(
                Icon.createWithResource(this, R.drawable.ic_pip_minus),
                "−0.5",
                "Уменьшить скорость на 0.5 км/ч",
                speedDownPending
            ),
            RemoteAction(
                Icon.createWithResource(this, pauseIcon),
                pauseTitle,
                "Пауза или продолжить тренировку",
                pauseResumePending
            ),
            RemoteAction(
                Icon.createWithResource(this, R.drawable.ic_pip_plus),
                "+0.5",
                "Увеличить скорость на 0.5 км/ч",
                speedUpPending
            )
        )

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 10))
            .setActions(actions)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(phase == WorkoutPhase.RUNNING)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun enterPipNow(phase: WorkoutPhase) {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            Toast.makeText(this, "Режим «Картинка в картинке» не поддерживается устройством", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            enterPictureInPictureMode(buildPipParams(phase))
        }.onFailure { e ->
            CrashLogger.logError("PIP", "enterPictureInPictureMode failed", e)
            Toast.makeText(this, "Включи «Картинка в картинке» для LoKeePace в настройках Android", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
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

                var selectedTab by rememberSaveable { mutableStateOf(AppTab.WORKOUT) }
                var remoteUiMode by rememberSaveable { mutableStateOf(RemoteUiMode.NONE) }
                var showGoalSheet by remember { mutableStateOf(false) }
                var showWalkingSheet by remember { mutableStateOf(false) }
                var showFaqSheet by remember { mutableStateOf(false) }
                var showCustomIntervalSheet by remember { mutableStateOf(false) }
                var healthWriteEnabled by remember { mutableStateOf(prefs.isHealthConnectWriteEnabled()) }
                var blePacketLoggerEnabled by remember { mutableStateOf(prefs.isBlePacketLoggerEnabled()) }
                var speedMode by remember { mutableStateOf(prefs.getTreadmillSpeedMode()) }
                val db = remember { WorkoutForegroundService.ensureDb(this@MainActivity) }
                val todayTotals = remember(workoutState.phase) { db.getTodayTotals() }
                val weekPoints = remember(workoutState.phase) { db.getCurrentWeekPoints() }
                val savedPresets = remember(showCustomIntervalSheet) { db.getCustomPresets() }
                val lubeHours = remember(workoutState.phase, showFaqSheet) { db.getRealHoursSince(prefs.getLubricationResetEpochMs()) }
                var iconStyle by remember { mutableStateOf(prefs.getIconStyle()) }
                var splashStyle by remember { mutableStateOf(prefs.getSplashStyle()) }
                var splashEnabled by remember { mutableStateOf(prefs.isSplashAnimationEnabled()) }
                var showSplash by rememberSaveable { mutableStateOf(splashEnabled) }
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
                    healthAuthorized = granted.containsAll(healthManager.writePermissions)
                }

                // Update system PiP params only when workout phase changes (zero per-second overhead)
                LaunchedEffect(workoutState.phase) {
                    runCatching { setPictureInPictureParams(buildPipParams(workoutState.phase)) }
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
                    healthAuthorized = healthManager.hasWritePermissions()
                }

                if (isInPipModeState) {
                    PipCompactHud(state = workoutState)
                    return@LoKeeTheme
                }

                val requestHealthPermissions: () -> Unit = {
                    if (healthManager.isAvailable()) {
                        healthPermLauncher.launch(healthManager.permissions)
                    } else {
                        scope.launch { healthAuthorized = false }
                        Toast.makeText(
                            this@MainActivity,
                            "Google Health Connect («Здоровье») не найден на устройстве",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                val startWorkoutWithTarget: (Boolean, Int) -> Unit = { demo, targetMin ->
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
                            putExtra(WorkoutForegroundService.EXTRA_TARGET_MIN, targetMin.coerceAtLeast(1))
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

                val startWorkoutSafe: (Boolean) -> Unit = { demo -> startWorkoutWithTarget(demo, 30) }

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
                        animationSpec = tween(180),
                        label = "tabCrossfade"
                    ) { tab ->
                        when (tab) {
                            AppTab.WORKOUT -> WorkoutScreen(
                                state = workoutState,
                                activeIconStyle = iconStyle,
                                todayKcal = todayTotals.kcal,
                                dailyKcalGoal = prefs.getDailyKcalGoal(),
                                remoteUiMode = remoteUiMode,
                                healthAuthorized = healthAuthorized,
                                healthWriteEnabled = healthWriteEnabled,
                                onRequestHealthPermissions = requestHealthPermissions,
                                onEnterPip = { enterPipNow(workoutState.phase) },
                                onSetRemoteMode = { mode ->
                                    remoteUiMode = mode
                                    requestedOrientation =
                                        if (mode == RemoteUiMode.FULLSCREEN_HUD) ActivityInfo.SCREEN_ORIENTATION_SENSOR
                                        else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                },
                                onSetSpeed = { kmh -> WorkoutForegroundService.setTargetSpeed(this@MainActivity, kmh) },
                                onToggleSpeedMode = {
                                    val next = if (prefs.getTreadmillSpeedMode() == TreadmillSpeedMode.PANEL_1_6)
                                        TreadmillSpeedMode.RUNNING_1_14 else TreadmillSpeedMode.PANEL_1_6
                                    prefs.setTreadmillSpeedMode(next)
                                    WorkoutForegroundService.setSpeedMode(this@MainActivity, next)
                                },
                                onOpenGoalSheet = { showGoalSheet = true },
                                onOpenCustomInterval = { showCustomIntervalSheet = true },
                                onOpenWalkingPresets = { showWalkingSheet = true },
                                onOpenTipsFaq = { showFaqSheet = true },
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
                                onChangeSpeed = { delta -> WorkoutForegroundService.adjustTargetSpeed(this@MainActivity, delta) }
                            )
                            AppTab.PLANS -> PlansScreen(
                                state = workoutState,
                                activeIconStyle = iconStyle,
                                onStartBlocks = { _, blocks ->
                                    WorkoutForegroundService.prepareGoal(null)
                                    WorkoutForegroundService.prepareIntervals(blocks)
                                    val mins = (blocks.sumOf { it.durationSec } / 60).coerceAtLeast(1)
                                    selectedTab = AppTab.WORKOUT
                                    startWorkoutWithTarget(!workoutState.treadmillConnected, mins)
                                },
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
                                todayTotals = todayTotals,
                                weekPoints = weekPoints,
                                dailyKcalGoal = prefs.getDailyKcalGoal(),
                                onOpenBleSheet = {
                                    showBleDialog = true
                                    ble.startScan()
                                },
                                onOpenSettings = { showSettingsDialog = true }
                            )
                        }
                    }

                    if (remoteUiMode != RemoteUiMode.FULLSCREEN_HUD) {
                        FloatingNavCapsule(
                            selectedTab = selectedTab,
                            capsuleStyle = navStyle,
                            onSelect = { selectedTab = it },
                            powerSaveMode = isPowerSave,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }

                    if (showGoalSheet) {
                        GoalWorkoutSheet(
                            initialType = prefs.getLastGoalType(),
                            initialValue = prefs.getLastGoalValue(),
                            autoSlowdown = prefs.isAutoSlowdownOnGoal(),
                            onStart = { type, target, slowdown, demo ->
                                prefs.setLastGoal(type, target)
                                prefs.setAutoSlowdownOnGoal(slowdown)
                                WorkoutForegroundService.prepareIntervals(emptyList())
                                WorkoutForegroundService.prepareGoal(WorkoutGoal(type, target, slowdown))
                                showGoalSheet = false
                                val mins = if (type == GoalType.TIME) target.toInt().coerceAtLeast(1) else 30
                                startWorkoutWithTarget(demo, mins)
                            },
                            onDismiss = { showGoalSheet = false }
                        )
                    }

                    if (showWalkingSheet) {
                        WalkingPresetsSheet(
                            presets = HomeContentCatalog.walkingPresets,
                            onSelect = { preset ->
                                WorkoutForegroundService.prepareGoal(null)
                                WorkoutForegroundService.prepareIntervals(preset.blocks)
                                showWalkingSheet = false
                                val mins = (preset.blocks.sumOf { it.durationSec } / 60).coerceAtLeast(1)
                                startWorkoutWithTarget(!workoutState.treadmillConnected, mins)
                            },
                            onDismiss = { showWalkingSheet = false }
                        )
                    }

                    if (showFaqSheet) {
                        TipsFaqSheet(
                            items = HomeContentCatalog.faqItems,
                            lubeHours = lubeHours,
                            onResetLube = {
                                prefs.markLubricatedNow()
                                showFaqSheet = false
                                Toast.makeText(this@MainActivity, "Счётчик смазки сброшен", Toast.LENGTH_SHORT).show()
                            },
                            onDismiss = { showFaqSheet = false }
                        )
                    }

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
                            onConnectTreadmill = { dev -> ble.connectTreadmill(dev.address) },
                            onConnectHr = { dev -> ble.connectHr(dev.address) },
                            onDisconnectTreadmill = { ble.disconnectTreadmill() },
                            onDisconnectHr = { ble.disconnectHr() },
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
                            healthWriteEnabled = healthWriteEnabled,
                            blePacketLoggerEnabled = blePacketLoggerEnabled,
                            speedMode = speedMode,
                            onToggleHealthWrite = { en ->
                                healthWriteEnabled = en
                                prefs.setHealthConnectWriteEnabled(en)
                            },
                            onToggleBlePacketLogger = { en ->
                                blePacketLoggerEnabled = en
                                prefs.setBlePacketLoggerEnabled(en)
                            },
                            onSelectSpeedMode = { m ->
                                speedMode = m
                                prefs.setTreadmillSpeedMode(m)
                                WorkoutForegroundService.setSpeedMode(this@MainActivity, m)
                            },
                            onSelectIcon = { style ->
                                iconStyle = style
                                prefs.setIconStyle(style)
                                prefs.setPendingIconStyle(style)
                                Toast.makeText(this@MainActivity, "Иконка сменится при сворачивании", Toast.LENGTH_SHORT).show()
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
                            onRequestHealthPermissions = requestHealthPermissions,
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

                    if (showCustomIntervalSheet) {
                        CustomIntervalSheet(
                            speedMode = speedMode,
                            savedPresets = savedPresets,
                            onSaveAndStart = { preset, demo ->
                                db.saveCustomPreset(preset)
                                WorkoutForegroundService.prepareGoal(null)
                                WorkoutForegroundService.prepareIntervals(preset.flattenedBlocks())
                                val mins = (preset.totalSeconds / 60).coerceAtLeast(1)
                                showCustomIntervalSheet = false
                                startWorkoutWithTarget(demo, mins)
                            },
                            onDeletePreset = { id -> db.deleteCustomPreset(id) },
                            onDismiss = { showCustomIntervalSheet = false }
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

@Composable
private fun PipCompactHud(state: WorkoutState) {
    val mins = state.elapsedSeconds / 60
    val secs = state.elapsedSeconds % 60
    val displaySpeed = if (state.speedKmh > 0.0) state.speedKmh else state.targetSpeedKmh

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LoKeeColors.BgPureBlack)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(linkHealthColor(state.connectionStatus.treadmill.health))
                )
                Text(
                    text = if (state.phase == WorkoutPhase.PAUSED) "ПАУЗА" else "LOKEEPACE",
                    color = if (state.phase == WorkoutPhase.PAUSED) LoKeeColors.Amber else LoKeeColors.Mint,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                text = "%02d:%02d".format(mins, secs),
                color = LoKeeColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = String.format(Locale.US, "%.1f", displaySpeed),
                    color = LoKeeColors.MintBright,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = "км/ч",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 5.dp),
                    maxLines = 1
                )
            }
            Text(
                text = if (state.heartRateBpm > 0) "♥ ${state.heartRateBpm}" else "♥ —",
                color = LoKeeColors.Coral,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(Locale.US, "%.2f км", state.distanceKm),
                color = LoKeeColors.VioletBright,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = "${state.steps} шаг.",
                color = LoKeeColors.Cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
