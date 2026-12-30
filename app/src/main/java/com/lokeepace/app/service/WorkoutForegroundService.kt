package com.lokeepace.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lokeepace.app.MainActivity
import com.lokeepace.app.R
import com.lokeepace.app.ble.TreadmillBleController
import com.lokeepace.app.data.AppPreferences
import com.lokeepace.app.data.LocalWorkoutDb
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.health.HealthConnectManager
import com.lokeepace.app.model.IntervalBlock
import com.lokeepace.app.model.LinkHealth
import com.lokeepace.app.model.TreadmillSpeedMode
import com.lokeepace.app.model.WorkoutGoal
import com.lokeepace.app.model.WorkoutPhase
import com.lokeepace.app.model.WorkoutSessionRecord
import com.lokeepace.app.model.WorkoutState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToInt

class WorkoutForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "lokeepace_live_workout"
        const val NOTIFICATION_ID = 3401

        const val ACTION_START = "com.lokeepace.app.ACTION_START"
        const val ACTION_PAUSE_RESUME = "com.lokeepace.app.ACTION_PAUSE_RESUME"
        const val ACTION_STOP = "com.lokeepace.app.ACTION_STOP"
        const val ACTION_SPEED_UP = "com.lokeepace.app.ACTION_SPEED_UP"
        const val ACTION_SPEED_DOWN = "com.lokeepace.app.ACTION_SPEED_DOWN"
        const val EXTRA_DEMO = "extra_demo"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TARGET_MIN = "extra_target_min"

        private val _workoutState = MutableStateFlow(WorkoutState())
        val workoutState: StateFlow<WorkoutState> = _workoutState.asStateFlow()

        private val _pendingGoal = MutableStateFlow<WorkoutGoal?>(null)
        private val _pendingIntervals = MutableStateFlow<List<IntervalBlock>>(emptyList())

        @Volatile
        var bleController: TreadmillBleController? = null
            private set

        @Volatile
        var workoutDb: LocalWorkoutDb? = null
            private set

        fun ensureBle(context: Context): TreadmillBleController {
            return bleController ?: synchronized(this) {
                bleController ?: TreadmillBleController(context.applicationContext).also {
                    val prefs = AppPreferences(context.applicationContext)
                    it.setPacketLoggerEnabled(prefs.isBlePacketLoggerEnabled())
                    it.setSpeedMode(prefs.getTreadmillSpeedMode())
                    bleController = it
                }
            }
        }

        fun ensureDb(context: Context): LocalWorkoutDb {
            return workoutDb ?: synchronized(this) {
                workoutDb ?: LocalWorkoutDb(context.applicationContext).also {
                    workoutDb = it
                }
            }
        }

        fun prepareGoal(goal: WorkoutGoal?) {
            _pendingGoal.value = goal
        }

        fun prepareIntervals(blocks: List<IntervalBlock>) {
            _pendingIntervals.value = blocks
        }

        fun setSpeedMode(context: Context, mode: TreadmillSpeedMode) {
            AppPreferences(context).setTreadmillSpeedMode(mode)
            ensureBle(context).setSpeedMode(mode)
            _workoutState.update { st ->
                st.copy(
                    speedMode = mode,
                    targetSpeedKmh = st.targetSpeedKmh.coerceIn(mode.minKmh, mode.maxKmh),
                    speedKmh = if (st.speedKmh > 0) st.speedKmh.coerceIn(0.0, mode.maxKmh) else 0.0
                )
            }
        }

        fun adjustTargetSpeed(context: Context, deltaKmh: Double) {
            val st = _workoutState.value
            val mode = st.speedMode
            val base = if (st.targetSpeedKmh > 0.0) st.targetSpeedKmh else st.speedKmh.coerceAtLeast(mode.minKmh)
            setTargetSpeed(context, base + deltaKmh)
        }

        fun setTargetSpeed(context: Context, kmh: Double) {
            val st = _workoutState.value
            val clamped = ((kmh.coerceIn(st.speedMode.minKmh, st.speedMode.maxKmh)) * 10.0).roundToInt() / 10.0
            _workoutState.update {
                it.copy(
                    targetSpeedKmh = clamped,
                    speedKmh = if (it.demoMode && it.phase == WorkoutPhase.RUNNING) clamped else it.speedKmh
                )
            }
            if (!st.demoMode && st.treadmillConnected && st.phase == WorkoutPhase.RUNNING) {
                ensureBle(context).sendTargetSpeed(clamped)
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var notificationManager: NotificationManager
    private lateinit var powerManager: PowerManager
    private lateinit var healthManager: HealthConnectManager
    private lateinit var prefs: AppPreferences

    // Cached objects to eliminate ColorOS SystemUI lag on notify()
    private lateinit var cachedOpenIntent: PendingIntent
    private lateinit var cachedPauseIntent: PendingIntent
    private lateinit var cachedStopIntent: PendingIntent
    private lateinit var cachedTrackerIcon: Icon

    private val hrSamplesLock = Any()
    private val hrSamplesBuffer = ArrayList<Pair<Long, Long>>(256)
    private val speedSamplesLock = Any()
    private val speedSamplesBuffer = ArrayList<Pair<Long, Double>>(256)
    private var maxSpeedObserved = 0.0
    private var speedSum = 0.0
    private var speedCount = 0
    private var hrSum = 0
    private var hrCount = 0
    private var maxHrObserved = 0

    private var activeIntervals: List<IntervalBlock> = emptyList()
    private var currentBlockIdx = 0
    private var currentBlockElapsed = 0

    private var tickerJob: Job? = null
    private var startInstant: Instant = Instant.now()
    private var lastNotifyMs: Long = 0L
    private var isForegroundActive: Boolean = false

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        healthManager = HealthConnectManager(applicationContext)
        prefs = AppPreferences(applicationContext)
        ensureBle(applicationContext)
        ensureDb(applicationContext)
        createChannel()
        cacheNotificationObjects()
        observeBleStreams()

        CrashLogger.setDiagContextProvider {
            val st = _workoutState.value
            val cs = st.connectionStatus
            "treadmill=${cs.treadmill.health}(${cs.treadmill.protocol ?: "-"},age=${cs.treadmill.lastPacketAgeMs ?: -1}ms), " +
                "hr=${cs.heartRate.health}(bpm=${st.heartRateBpm},age=${cs.heartRate.lastPacketAgeMs ?: -1}ms), " +
                "phase=${st.phase}, demo=${st.demoMode}, hcWrite=${prefs.isHealthConnectWriteEnabled()}"
        }
        CrashLogger.event("FGS", "WorkoutForegroundService created")
    }

    private fun cacheNotificationObjects() {
        val openActivity = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        cachedOpenIntent = PendingIntent.getActivity(
            this, 10, openActivity,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseAction = Intent(this, WorkoutForegroundService::class.java).apply { action = ACTION_PAUSE_RESUME }
        cachedPauseIntent = PendingIntent.getService(
            this, 11, pauseAction,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopAction = Intent(this, WorkoutForegroundService::class.java).apply { action = ACTION_STOP }
        cachedStopIntent = PendingIntent.getService(
            this, 12, stopAction,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        cachedTrackerIcon = Icon.createWithResource(this, R.drawable.ic_stat_lokeepace)
    }

    private fun observeBleStreams() {
        val ble = ensureBle(applicationContext)
        scope.launch { ble.treadmillConnected.collect { v -> _workoutState.update { it.copy(treadmillConnected = v) } } }
        scope.launch { ble.treadmillName.collect { v -> _workoutState.update { it.copy(treadmillName = v) } } }
        scope.launch { ble.protocolLabel.collect { v -> _workoutState.update { it.copy(protocolLabel = v) } } }
        scope.launch { ble.hrConnected.collect { v -> _workoutState.update { it.copy(hrConnected = v) } } }
        scope.launch { ble.hrDeviceName.collect { v -> _workoutState.update { it.copy(hrDeviceName = v) } } }
        scope.launch { ble.hrSensorContact.collect { v -> _workoutState.update { it.copy(hrSensorContact = v) } } }
        scope.launch {
            ble.connectionStatus.collect { cs ->
                _workoutState.update { it.copy(connectionStatus = cs) }
            }
        }
        scope.launch {
            ble.heartRateBpm.collect { bpm ->
                val current = _workoutState.value
                if (current.phase == WorkoutPhase.RUNNING && bpm > 0) {
                    recordHrSample(bpm)
                }
                _workoutState.update { it.copy(heartRateBpm = bpm) }
            }
        }
        scope.launch {
            ble.telemetry.collect { tel ->
                _workoutState.update { st ->
                    if (st.phase == WorkoutPhase.RUNNING && !st.demoMode) {
                        if (tel.speedKmh > 0.0) {
                            recordSpeedSample(tel.speedKmh)
                            speedSum += tel.speedKmh
                            speedCount++
                            if (tel.speedKmh > maxSpeedObserved) maxSpeedObserved = tel.speedKmh
                        }
                        st.copy(
                            speedKmh = tel.speedKmh,
                            distanceKm = tel.distanceKm,
                            steps = tel.steps,
                            caloriesKcal = tel.calories
                        )
                    } else st
                }
            }
        }
    }

    private fun recordHrSample(bpm: Int) {
        synchronized(hrSamplesLock) {
            if (hrSamplesBuffer.size < 7_200) {
                hrSamplesBuffer.add(System.currentTimeMillis() to bpm.toLong())
            }
        }
        hrSum += bpm
        hrCount++
        if (bpm > maxHrObserved) maxHrObserved = bpm
    }

    private fun recordSpeedSample(kmh: Double) {
        synchronized(speedSamplesLock) {
            if (speedSamplesBuffer.size < 7_200) {
                speedSamplesBuffer.add(System.currentTimeMillis() to kmh)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val demo = intent.getBooleanExtra(EXTRA_DEMO, true)
                val title = intent.getStringExtra(EXTRA_TITLE) ?: if (demo) "Демо-тренировка" else "Быстрый старт"
                val targetMin = intent.getIntExtra(EXTRA_TARGET_MIN, 30)
                startWorkoutSession(demo, title, targetMin)
            }
            ACTION_PAUSE_RESUME -> togglePauseResume()
            ACTION_STOP -> stopWorkoutSession()
            ACTION_SPEED_UP -> {
                adjustTargetSpeed(applicationContext, +0.5)
                maybePushNotification(_workoutState.value, force = true)
            }
            ACTION_SPEED_DOWN -> {
                adjustTargetSpeed(applicationContext, -0.5)
                maybePushNotification(_workoutState.value, force = true)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Живая тренировка (Fluid Cloud)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Отображение скорости, пульса, дистанции и статуса связи во время тренировки"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun resolveForegroundServiceType(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return 0
        val hasActivity = ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        val hasBtConnect = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        var types = 0
        if (hasActivity) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        if (hasBtConnect) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        return types
    }

    private fun startWorkoutSession(demo: Boolean, title: String, targetMin: Int) {
        startInstant = Instant.now()
        synchronized(hrSamplesLock) { hrSamplesBuffer.clear() }
        synchronized(speedSamplesLock) { speedSamplesBuffer.clear() }
        maxSpeedObserved = 0.0
        speedSum = 0.0
        speedCount = 0
        hrSum = 0
        hrCount = 0
        maxHrObserved = 0

        val goal = _pendingGoal.value
        _pendingGoal.value = null
        activeIntervals = _pendingIntervals.value
        _pendingIntervals.value = emptyList()
        currentBlockIdx = 0
        currentBlockElapsed = 0

        val mode = prefs.getTreadmillSpeedMode()
        val initialSpeed = activeIntervals.firstOrNull()?.speedKmh?.coerceIn(mode.minKmh, mode.maxKmh)
            ?: if (mode == TreadmillSpeedMode.PANEL_1_6) 3.6 else 6.0

        val state = _workoutState.value.copy(
            phase = WorkoutPhase.RUNNING,
            demoMode = demo,
            title = title,
            elapsedSeconds = 0L,
            targetMinutes = targetMin,
            speedKmh = if (demo) initialSpeed else _workoutState.value.speedKmh,
            targetSpeedKmh = initialSpeed,
            distanceKm = 0.0,
            steps = 0,
            caloriesKcal = 0,
            speedMode = mode,
            activeGoal = goal,
            goalReached = false,
            activeBlockTitle = activeIntervals.firstOrNull()?.title,
            activeBlockIndex = if (activeIntervals.isNotEmpty()) 1 else 0,
            activeBlockTotal = activeIntervals.size,
            activeBlockRemainingSec = activeIntervals.firstOrNull()?.durationSec ?: 0,
            lastHealthSyncMessage = null
        )
        _workoutState.value = state

        val notification = buildLiveNotification(state)
        try {
            val fgsType = resolveForegroundServiceType()
            if (fgsType != 0) {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundActive = true
        } catch (t: Throwable) {
            CrashLogger.logError("FGS", "startForeground failed", t)
            runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
        }
        lastNotifyMs = System.currentTimeMillis()

        if (!demo && state.treadmillConnected) {
            val ble = ensureBle(applicationContext)
            ble.sendStartOrResume()
            ble.sendTargetSpeed(initialSpeed)
        }

        startTicker()
        CrashLogger.event("WORKOUT", "Старт: $title (demo=$demo, mode=${mode.label}, intervals=${activeIntervals.size})")
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                val st = _workoutState.value
                if (st.phase != WorkoutPhase.RUNNING) continue

                val nextElapsed = st.elapsedSeconds + 1L
                var nextSpeed = st.speedKmh
                var nextDist = st.distanceKm
                var nextSteps = st.steps
                var nextCal = st.caloriesKcal
                var nextHr = st.heartRateBpm

                var nextBlockTitle = st.activeBlockTitle
                var nextBlockIdx = st.activeBlockIndex
                var nextBlockRem = st.activeBlockRemainingSec

                if (activeIntervals.isNotEmpty() && currentBlockIdx < activeIntervals.size) {
                    currentBlockElapsed++
                    val block = activeIntervals[currentBlockIdx]
                    val rem = (block.durationSec - currentBlockElapsed).coerceAtLeast(0)
                    if (rem == 0 && currentBlockIdx + 1 < activeIntervals.size) {
                        currentBlockIdx++
                        currentBlockElapsed = 0
                        val nextB = activeIntervals[currentBlockIdx]
                        nextBlockTitle = nextB.title
                        nextBlockIdx = currentBlockIdx + 1
                        nextBlockRem = nextB.durationSec
                        playChime()
                        setTargetSpeed(applicationContext, nextB.speedKmh)
                    } else {
                        nextBlockRem = rem
                    }
                }

                if (st.demoMode) {
                    nextSpeed = if (st.targetSpeedKmh > 0.0) st.targetSpeedKmh else 6.0
                    nextDist = st.distanceKm + (nextSpeed / 3600.0)
                    nextSteps = st.steps + (if (nextSpeed >= 6.0) 3 else 2)
                    nextCal = (nextDist * 62.0).roundToInt()
                    if (!st.hrConnected) {
                        nextHr = 118 + ((nextElapsed % 8).toInt())
                        recordHrSample(nextHr)
                    }
                    recordSpeedSample(nextSpeed)
                    speedSum += nextSpeed
                    speedCount++
                    if (nextSpeed > maxSpeedObserved) maxSpeedObserved = nextSpeed
                }

                var reached = st.goalReached
                val goal = st.activeGoal
                if (goal != null && !reached) {
                    val progress = when (goal.type) {
                        com.lokeepace.app.model.GoalType.TIME -> nextElapsed / 60.0
                        com.lokeepace.app.model.GoalType.DISTANCE -> nextDist
                        com.lokeepace.app.model.GoalType.CALORIES -> nextCal.toDouble()
                        com.lokeepace.app.model.GoalType.STEPS -> nextSteps.toDouble()
                    }
                    if (progress >= goal.targetValue) {
                        reached = true
                        playChime()
                        CrashLogger.event("GOAL", "Цель достигнута: ${goal.type.label} ${goal.targetValue}")
                        if (goal.autoSlowdownOnFinish && !st.demoMode && st.treadmillConnected) {
                            setTargetSpeed(applicationContext, 1.0)
                        }
                    }
                }

                val updated = st.copy(
                    elapsedSeconds = nextElapsed,
                    speedKmh = nextSpeed,
                    distanceKm = nextDist,
                    steps = nextSteps,
                    caloriesKcal = nextCal,
                    heartRateBpm = nextHr,
                    goalReached = reached,
                    activeBlockTitle = nextBlockTitle,
                    activeBlockIndex = nextBlockIdx,
                    activeBlockRemainingSec = nextBlockRem
                )
                _workoutState.value = updated
                maybePushNotification(updated, force = reached && !st.goalReached)
            }
        }
    }

    private fun playChime() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
            scope.launch {
                delay(300L)
                tg.release()
            }
        }
    }

    private fun togglePauseResume() {
        val current = _workoutState.value
        val next = when (current.phase) {
            WorkoutPhase.RUNNING -> WorkoutPhase.PAUSED
            WorkoutPhase.PAUSED -> WorkoutPhase.RUNNING
            WorkoutPhase.IDLE -> return
        }
        val updated = current.copy(phase = next)
        _workoutState.value = updated
        if (!current.demoMode && current.treadmillConnected) {
            val ble = ensureBle(applicationContext)
            if (next == WorkoutPhase.PAUSED) ble.sendPause() else ble.sendStartOrResume()
        }
        maybePushNotification(updated, force = true)
        CrashLogger.event("WORKOUT", "Фаза: $next")
    }

    private fun stopWorkoutSession() {
        tickerJob?.cancel()
        val snapshot = _workoutState.value
        val endInstant = Instant.now()
        val hrSnapshot = synchronized(hrSamplesLock) { hrSamplesBuffer.toList() }
        val speedSnapshot = synchronized(speedSamplesLock) { speedSamplesBuffer.toList() }

        if (!snapshot.demoMode && snapshot.treadmillConnected) {
            ensureBle(applicationContext).sendStop()
        }

        scope.launch {
            val resultMsg: String = if (snapshot.elapsedSeconds < 5) {
                "Тренировка слишком короткая (<5 с)"
            } else {
                val avgSpeed = if (speedCount > 0) speedSum / speedCount else snapshot.speedKmh
                val avgHr = if (hrCount > 0) hrSum / hrCount else snapshot.heartRateBpm
                val hcRes = healthManager.writeWorkout(
                    state = snapshot,
                    hrSamples = hrSnapshot,
                    speedSamples = speedSnapshot,
                    startTime = startInstant,
                    endTime = endInstant,
                    writeEnabledByUser = prefs.isHealthConnectWriteEnabled()
                )
                val hcMessage = hcRes.fold(
                    onSuccess = { it },
                    onFailure = {
                        val msg = it.message ?: "нужны разрешения"
                        if (msg.startsWith("Health Connect") || msg.startsWith("Здоровье")) msg else "Здоровье: $msg"
                    }
                )
                val syncTag = when {
                    snapshot.demoMode -> "SKIPPED_DEMO"
                    !prefs.isHealthConnectWriteEnabled() -> "DISABLED"
                    hcRes.isSuccess -> "SYNCED"
                    else -> "FAILED"
                }
                runCatching {
                    ensureDb(applicationContext).insertSession(
                        WorkoutSessionRecord(
                            id = UUID.randomUUID().toString(),
                            isDemo = snapshot.demoMode,
                            title = snapshot.title,
                            startedAtEpochMs = startInstant.toEpochMilli(),
                            durationSec = snapshot.elapsedSeconds,
                            distanceKm = snapshot.distanceKm,
                            steps = snapshot.steps,
                            caloriesKcal = snapshot.caloriesKcal,
                            avgSpeedKmh = avgSpeed,
                            maxSpeedKmh = maxSpeedObserved,
                            avgHeartRateBpm = avgHr,
                            maxHeartRateBpm = maxHrObserved,
                            protocolLabel = if (snapshot.demoMode) "DEMO" else snapshot.protocolLabel,
                            hcSyncState = syncTag
                        )
                    )
                }.onFailure { CrashLogger.logError("DB", "Не удалось сохранить сессию", it) }
                hcMessage
            }

            _workoutState.update {
                it.copy(
                    phase = WorkoutPhase.IDLE,
                    demoMode = false,
                    elapsedSeconds = 0L,
                    speedKmh = 0.0,
                    activeGoal = null,
                    goalReached = false,
                    activeBlockTitle = null,
                    activeBlockIndex = 0,
                    activeBlockTotal = 0,
                    activeBlockRemainingSec = 0,
                    lastHealthSyncMessage = resultMsg
                )
            }
            CrashLogger.event("WORKOUT", "Стоп: $resultMsg")
            if (isForegroundActive) {
                ServiceCompat.stopForeground(this@WorkoutForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                isForegroundActive = false
            }
            stopSelf()
        }
    }

    /** Hard LTPO & ColorOS SystemUI throttle: >= 5s screen ON, >= 20s AOD/screen OFF. */
    private fun maybePushNotification(state: WorkoutState, force: Boolean = false) {
        val now = System.currentTimeMillis()
        val screenOn = powerManager.isInteractive
        val minIntervalMs = if (screenOn) 5_000L else 20_000L
        if (!force && (now - lastNotifyMs) < minIntervalMs) return
        lastNotifyMs = now
        runCatching { notificationManager.notify(NOTIFICATION_ID, buildLiveNotification(state)) }
    }

    private fun statusDot(h: LinkHealth): String = when (h) {
        LinkHealth.CONNECTED -> "🟢"
        LinkHealth.STALE, LinkHealth.RECONNECTING, LinkHealth.CONNECTING -> "🟡"
        LinkHealth.LOST -> "🔴"
        LinkHealth.DEMO -> "🔵"
        LinkHealth.DISCONNECTED -> "⚪"
    }

    private fun buildLiveNotification(state: WorkoutState): Notification {
        val speedText = if (state.speedKmh > 0.0) "%.1f км/ч".format(state.speedKmh) else "—"
        val hrChip = when {
            state.heartRateBpm > 0 -> "${state.heartRateBpm}"
            state.speedKmh > 0 -> "%.1f".format(state.speedKmh)
            else -> "БЕГ"
        }
        val tDot = if (state.demoMode) "🔵" else statusDot(state.connectionStatus.treadmill.health)
        val hDot = if (state.demoMode && !state.hrConnected) "🔵" else statusDot(state.connectionStatus.heartRate.health)
        val distText = "%.2f км".format(state.distanceKm)
        val modeLabel = if (state.demoMode) "ДЕМО" else state.title
        val statusText = "$modeLabel · $distText · ${state.steps} шаг. · $tDot $hDot"

        val pauseLabel = if (state.phase == WorkoutPhase.PAUSED) "Далее" else "Пауза"
        // Correct chronometer base across pauses!
        val chronometerBaseMs = System.currentTimeMillis() - (state.elapsedSeconds * 1000L)

        if (Build.VERSION.SDK_INT >= 36) {
            runCatching {
                val maxProgress = (state.targetMinutes * 60).coerceAtLeast(1)
                val currentProgress = state.elapsedSeconds.toInt().coerceIn(0, maxProgress)
                val progressStyle = Notification.ProgressStyle()
                    .setStyledByProgress(false)
                    .setProgress(currentProgress)
                    .setProgressTrackerIcon(cachedTrackerIcon)
                    .setProgressSegments(
                        listOf(
                            Notification.ProgressStyle.Segment(maxProgress / 3).setColor(0xFF03E177.toInt()),
                            Notification.ProgressStyle.Segment(maxProgress / 3).setColor(0xFF4BA5FB.toInt()),
                            Notification.ProgressStyle.Segment(maxProgress - 2 * (maxProgress / 3)).setColor(0xFFFD697B.toInt())
                        )
                    )
                    .setProgressPoints(
                        listOf(
                            Notification.ProgressStyle.Point(maxProgress / 3).setColor(0xFF5AF7A8.toInt()),
                            Notification.ProgressStyle.Point(2 * maxProgress / 3).setColor(0xFF4BA5FB.toInt())
                        )
                    )

                val extras = Bundle().apply {
                    putBoolean("android.requestPromotedOngoing", true)
                }

                return Notification.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_lokeepace)
                    .setContentTitle("LoKeePace · $speedText")
                    .setContentText(statusText)
                    .setShortCriticalText(hrChip.take(6))
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(true)
                    .setUsesChronometer(state.phase == WorkoutPhase.RUNNING)
                    .setWhen(chronometerBaseMs)
                    .setContentIntent(cachedOpenIntent)
                    .setStyle(progressStyle)
                    .addAction(Notification.Action.Builder(null, pauseLabel, cachedPauseIntent).build())
                    .addAction(Notification.Action.Builder(null, "Стоп", cachedStopIntent).build())
                    .addExtras(extras)
                    .build()
            }.onFailure {
                CrashLogger.event("FGS", "ProgressStyle fallback: ${it.message}")
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lokeepace)
            .setContentTitle("LoKeePace · $speedText")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setUsesChronometer(state.phase == WorkoutPhase.RUNNING)
            .setWhen(chronometerBaseMs)
            .setContentIntent(cachedOpenIntent)
            .addAction(0, pauseLabel, cachedPauseIntent)
            .addAction(0, "Стоп", cachedStopIntent)
            .build()
    }
}
