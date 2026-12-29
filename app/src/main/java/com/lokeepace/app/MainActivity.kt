package com.lokeepace.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lokeepace.app.data.AppPreferences
import com.lokeepace.app.data.HomeContentCatalog
import com.lokeepace.app.data.IconSwitcher
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.health.HealthConnectManager
import com.lokeepace.app.model.*
import com.lokeepace.app.service.WorkoutForegroundService
import com.lokeepace.app.ui.components.AnimatedBrandLogo
import com.lokeepace.app.ui.components.FloatingNavCapsule
import com.lokeepace.app.ui.screens.*
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.LoKeeTheme
import com.lokeepace.app.ui.theme.oledAmbientBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var prefs: AppPreferences
    private var powerSaveState = mutableStateOf(false)

    private val powerSaveReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            powerSaveState.value = pm?.isPowerSaveMode == true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = AppPreferences(this)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        powerSaveState.value = pm?.isPowerSaveMode == true

        CrashLogger.setDiagContextProvider {
            val st = WorkoutForegroundService.workoutState.value
            "v=0.2.0 sdk=${Build.VERSION.SDK_INT} powerSave=${powerSaveState.value} phase=${st.phase} demo=${st.demoMode} tm=${st.connectionStatus.treadmill.health} hr=${st.connectionStatus.heartRate.health} speed=${st.speedKmh}"
        }

        val ble = WorkoutForegroundService.ensureBle(this)
        val db = WorkoutForegroundService.ensureDb(this)
        val hc = HealthConnectManager(this)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        setContent {
            LoKeeTheme {
                LoKeePaceApp(
                    prefs = prefs,
                    ble = ble,
                    db = db,
                    hc = hc,
                    powerSaveMode = powerSaveState.value,
                    onUpdateOrientation = { fullscreenRemote ->
                        requestedOrientation = if (fullscreenRemote) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        }
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            powerSaveReceiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(powerSaveReceiver) }
        // Deferred safe launcher icon switch when backgrounding (fixes ColorOS self-kill)
        prefs.getPendingIconStyle()?.let { pending ->
            IconSwitcher.applyLauncherIcon(this, pending)
            prefs.setIconStyle(pending)
            prefs.setPendingIconStyle(null)
            CrashLogger.event("ICON", "Deferred icon applied: ${pending.name}")
        }
    }
}

@Composable
private fun LoKeePaceApp(
    prefs: AppPreferences,
    ble: com.lokeepace.app.ble.TreadmillBleController,
    db: com.lokeepace.app.data.LocalWorkoutDb,
    hc: HealthConnectManager,
    powerSaveMode: Boolean,
    onUpdateOrientation: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Splash plays ONLY once per task/launch — never replays on screen rotation!
    var splashDone by rememberSaveable { mutableStateOf(!prefs.isSplashAnimationEnabled()) }
    LaunchedEffect(Unit) {
        if (!splashDone) {
            delay(950L)
            splashDone = true
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.WORKOUT) }
    var remoteUiMode by rememberSaveable { mutableStateOf(RemoteUiMode.NONE) }
    LaunchedEffect(remoteUiMode) {
        onUpdateOrientation(remoteUiMode == RemoteUiMode.FULLSCREEN_HUD)
    }

    var showBleDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showGoalSheet by remember { mutableStateOf(false) }
    var showCustomIntervalSheet by remember { mutableStateOf(false) }
    var showWalkingSheet by remember { mutableStateOf(false) }
    var showFaqSheet by remember { mutableStateOf(false) }

    var iconStyle by remember { mutableStateOf(prefs.getPendingIconStyle() ?: prefs.getIconStyle()) }
    var splashEnabled by remember { mutableStateOf(prefs.isSplashAnimationEnabled()) }
    var navStyle by remember { mutableStateOf(prefs.getNavCapsuleStyle()) }
    var speedMode by remember { mutableStateOf(prefs.getTreadmillSpeedMode()) }
    var hcWriteEnabled by remember { mutableStateOf(prefs.isHealthConnectWriteEnabled()) }
    var bleLoggerEnabled by remember { mutableStateOf(prefs.isBlePacketLoggerEnabled()) }

    val workoutState by WorkoutForegroundService.workoutState.collectAsState()
    val isScanning by ble.isScanning.collectAsState()
    val showAllBle by ble.showAllDevices.collectAsState()
    val bleDevices by ble.devices.collectAsState()

    var weekPoints by remember { mutableStateOf(db.getCurrentWeekPoints()) }
    var statsSource by remember { mutableStateOf("SQLite") }
    var recentSessions by remember { mutableStateOf(db.getRecentSessions(25)) }
    var customPresets by remember { mutableStateOf(db.getCustomPresets()) }
    var todayTotals by remember { mutableStateOf(db.getTodayTotals()) }
    var lubeHours by remember { mutableDoubleStateOf(db.getRealHoursSince(prefs.getLubricationResetEpochMs())) }

    fun refreshLocalAndHc() {
        weekPoints = db.getCurrentWeekPoints()
        recentSessions = db.getRecentSessions(25)
        customPresets = db.getCustomPresets()
        todayTotals = db.getTodayTotals()
        lubeHours = db.getRealHoursSince(prefs.getLubricationResetEpochMs())
        statsSource = "SQLite"
        scope.launch {
            if (hc.isAvailable() && hc.hasReadPermissions()) {
                val hcWeek = hc.readCurrentWeekTotals()
                if (!hcWeek.isNullOrEmpty() && hcWeek.any { it.kcal > 0 || it.steps > 0 }) {
                    weekPoints = hcWeek
                    statsSource = "Health Connect"
                }
            }
        }
    }

    LaunchedEffect(workoutState.phase) {
        refreshLocalAndHc()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshLocalAndHc()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val blePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            ble.startScan()
        } else {
            Toast.makeText(context, "Нужны разрешения Bluetooth для поиска дорожки и часов", Toast.LENGTH_SHORT).show()
        }
    }

    val hcPermLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        refreshLocalAndHc()
    }

    fun startWorkoutService(demo: Boolean, title: String, targetMin: Int = 30) {
        val intent = Intent(context, WorkoutForegroundService::class.java).apply {
            action = WorkoutForegroundService.ACTION_START
            putExtra(WorkoutForegroundService.EXTRA_DEMO, demo)
            putExtra(WorkoutForegroundService.EXTRA_TITLE, title)
            putExtra(WorkoutForegroundService.EXTRA_TARGET_MIN, targetMin)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun serviceAction(action: String) {
        val intent = Intent(context, WorkoutForegroundService::class.java).apply { this.action = action }
        context.startService(intent)
    }

    fun toast(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .oledAmbientBackdrop(powerSaveMode = powerSaveMode)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        if (!splashDone) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedBrandLogo(style = prefs.getSplashStyle(), size = 92.dp, powerSaveMode = powerSaveMode)
                Spacer(Modifier.height(14.dp))
                Text("LoKeePace", color = LoKeeColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("v0.2.0 • RFX T340F", color = LoKeeColors.TextSecondary, fontSize = 12.sp)
            }
        } else {
            Crossfade(targetState = selectedTab, label = "tabs") { tab ->
                when (tab) {
                    AppTab.WORKOUT -> WorkoutScreen(
                        state = workoutState,
                        todayKcal = todayTotals.kcal,
                        dailyKcalGoal = prefs.getDailyKcalGoal(),
                        todaySteps = todayTotals.steps,
                        powerSaveMode = powerSaveMode,
                        remoteUiMode = remoteUiMode,
                        walkingCount = HomeContentCatalog.walkingPresets.size,
                        faqCount = HomeContentCatalog.faqItems.size,
                        onSetRemoteMode = { remoteUiMode = it },
                        onStartWorkout = { demo, title ->
                            WorkoutForegroundService.prepareGoal(null)
                            WorkoutForegroundService.prepareIntervals(emptyList())
                            startWorkoutService(demo, title)
                        },
                        onPauseResume = { serviceAction(WorkoutForegroundService.ACTION_PAUSE_RESUME) },
                        onStop = { serviceAction(WorkoutForegroundService.ACTION_STOP) },
                        onAdjustSpeed = { delta -> WorkoutForegroundService.adjustTargetSpeed(context, delta) },
                        onSetSpeed = { kmh -> WorkoutForegroundService.setTargetSpeed(context, kmh) },
                        onToggleSpeedMode = {
                            val next = if (speedMode == TreadmillSpeedMode.PANEL_1_6) TreadmillSpeedMode.RUNNING_1_14
                            else TreadmillSpeedMode.PANEL_1_6
                            speedMode = next
                            prefs.setTreadmillSpeedMode(next)
                            WorkoutForegroundService.setSpeedMode(context, next)
                            toast("Режим дорожки: ${next.label}")
                        },
                        onOpenBle = { showBleDialog = true },
                        onOpenLogs = { showLogsDialog = true },
                        onOpenSettings = { showSettingsDialog = true },
                        onOpenGoalSheet = { showGoalSheet = true },
                        onOpenCustomInterval = { showCustomIntervalSheet = true },
                        onOpenWalkingPresets = { showWalkingSheet = true },
                        onOpenTipsFaq = { showFaqSheet = true },
                        onShowToast = ::toast
                    )
                    AppTab.PLANS -> PlansScreen(
                        connectionStatus = workoutState.connectionStatus,
                        walkingPresets = HomeContentCatalog.walkingPresets,
                        customPresets = customPresets,
                        onStartBlocks = { title, blocks ->
                            WorkoutForegroundService.prepareGoal(null)
                            WorkoutForegroundService.prepareIntervals(blocks)
                            selectedTab = AppTab.WORKOUT
                            startWorkoutService(demo = !workoutState.treadmillConnected, title = title)
                        },
                        onCreateCustom = { showCustomIntervalSheet = true },
                        onDeleteCustom = { id ->
                            db.deleteCustomPreset(id)
                            refreshLocalAndHc()
                        },
                        onOpenLogs = { showLogsDialog = true },
                        onOpenSettings = { showSettingsDialog = true }
                    )
                    AppTab.CHALLENGES -> ChallengesScreen(
                        connectionStatus = workoutState.connectionStatus,
                        todayKcal = todayTotals.kcal,
                        dailyKcalGoal = prefs.getDailyKcalGoal(),
                        lubeHours = lubeHours,
                        onQuickGoal = { type, valTarget ->
                            WorkoutForegroundService.prepareIntervals(emptyList())
                            WorkoutForegroundService.prepareGoal(WorkoutGoal(type, valTarget, prefs.isAutoSlowdownOnGoal()))
                            selectedTab = AppTab.WORKOUT
                            startWorkoutService(demo = !workoutState.treadmillConnected, title = "Цель: ${type.label}")
                        },
                        onOpenTipsFaq = { showFaqSheet = true },
                        onOpenLogs = { showLogsDialog = true },
                        onOpenSettings = { showSettingsDialog = true }
                    )
                    AppTab.STATS -> StatsScreen(
                        connectionStatus = workoutState.connectionStatus,
                        weekPoints = weekPoints,
                        recentSessions = recentSessions,
                        sourceLabel = statsSource,
                        onOpenLogs = { showLogsDialog = true },
                        onOpenSettings = { showSettingsDialog = true }
                    )
                }
            }

            if (remoteUiMode != RemoteUiMode.FULLSCREEN_HUD) {
                FloatingNavCapsule(
                    selectedTab = selectedTab,
                    navStyle = navStyle,
                    powerSaveMode = powerSaveMode,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    if (showBleDialog) {
        BleConnectDialog(
            isScanning = isScanning,
            showAll = showAllBle,
            devices = bleDevices,
            treadmillConnected = workoutState.treadmillConnected,
            hrConnected = workoutState.hrConnected,
            onToggleShowAll = { ble.setShowAllDevices(it) },
            onStartScan = {
                if (ble.hasScanPermission() && ble.hasConnectPermission()) {
                    ble.startScan()
                } else {
                    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                    } else {
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    blePermLauncher.launch(perms)
                }
            },
            onStopScan = { ble.stopScan() },
            onConnectTreadmill = { addr -> ble.connectTreadmill(addr); showBleDialog = false },
            onDisconnectTreadmill = { ble.disconnectTreadmill() },
            onConnectHr = { addr -> ble.connectHr(addr); showBleDialog = false },
            onDisconnectHr = { ble.disconnectHr() },
            onDismiss = { ble.stopScan(); showBleDialog = false }
        )
    }

    if (showLogsDialog) {
        LogsDialog(
            bleLoggerEnabled = bleLoggerEnabled,
            onToggleBleLogger = { enabled ->
                bleLoggerEnabled = enabled
                prefs.setBlePacketLoggerEnabled(enabled)
                ble.setPacketLoggerEnabled(enabled)
                toast(if (enabled) "BLE-логгер включён" else "BLE-логгер выключен, старый дамп сжат")
            },
            onShowToast = ::toast,
            onDismiss = { showLogsDialog = false }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            iconStyle = iconStyle,
            splashEnabled = splashEnabled,
            navStyle = navStyle,
            speedMode = speedMode,
            hcWriteEnabled = hcWriteEnabled,
            onSelectIcon = { st ->
                iconStyle = st
                prefs.setPendingIconStyle(st)
                toast("Иконка сменится при сворачивании приложения")
            },
            onToggleSplash = {
                splashEnabled = it
                prefs.setSplashAnimationEnabled(it)
            },
            onSelectNavStyle = {
                navStyle = it
                prefs.setNavCapsuleStyle(it)
            },
            onSelectSpeedMode = {
                speedMode = it
                prefs.setTreadmillSpeedMode(it)
                WorkoutForegroundService.setSpeedMode(context, it)
            },
            onToggleHcWrite = {
                hcWriteEnabled = it
                prefs.setHealthConnectWriteEnabled(it)
            },
            onRequestHcPermissions = {
                if (hc.isAvailable()) {
                    hcPermLauncher.launch(hc.permissions)
                } else {
                    toast("Health Connect недоступен на устройстве")
                }
            },
            onDismiss = { showSettingsDialog = false }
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
                startWorkoutService(demo, "Цель: ${type.label}")
            },
            onDismiss = { showGoalSheet = false }
        )
    }

    if (showCustomIntervalSheet) {
        CustomIntervalSheet(
            speedMode = speedMode,
            onSaveAndStart = { preset, demo ->
                db.saveCustomPreset(preset)
                refreshLocalAndHc()
                WorkoutForegroundService.prepareGoal(null)
                WorkoutForegroundService.prepareIntervals(preset.flattenedBlocks())
                showCustomIntervalSheet = false
                selectedTab = AppTab.WORKOUT
                startWorkoutService(demo, preset.name)
            },
            onDismiss = { showCustomIntervalSheet = false }
        )
    }

    if (showWalkingSheet) {
        WalkingPresetsSheet(
            presets = HomeContentCatalog.walkingPresets,
            onSelect = { preset ->
                WorkoutForegroundService.prepareGoal(null)
                WorkoutForegroundService.prepareIntervals(preset.blocks)
                showWalkingSheet = false
                selectedTab = AppTab.WORKOUT
                startWorkoutService(demo = !workoutState.treadmillConnected, title = preset.title)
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
                refreshLocalAndHc()
                toast("Счётчик смазки сброшен")
            },
            onDismiss = { showFaqSheet = false }
        )
    }
}
