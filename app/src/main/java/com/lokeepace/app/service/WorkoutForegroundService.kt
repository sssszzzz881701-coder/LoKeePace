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
import android.graphics.Color
import android.graphics.drawable.Icon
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
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.health.HealthConnectManager
import com.lokeepace.app.model.WorkoutPhase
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
import kotlin.math.abs
import kotlin.math.roundToInt

class WorkoutForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "lokeepace_live_workout"
        const val NOTIFICATION_ID = 3401

        const val ACTION_START = "com.lokeepace.app.ACTION_START"
        const val ACTION_PAUSE_RESUME = "com.lokeepace.app.ACTION_PAUSE_RESUME"
        const val ACTION_STOP = "com.lokeepace.app.ACTION_STOP"
        const val EXTRA_DEMO = "extra_demo"
        const val EXTRA_TARGET_MIN = "extra_target_min"

        private val _workoutState = MutableStateFlow(WorkoutState())
        val workoutState: StateFlow<WorkoutState> = _workoutState.asStateFlow()

        @Volatile
        var bleController: TreadmillBleController? = null
            private set

        fun ensureBle(context: Context): TreadmillBleController {
            return bleController ?: synchronized(this) {
                bleController ?: TreadmillBleController(context.applicationContext).also {
                    bleController = it
                }
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var notificationManager: NotificationManager
    private lateinit var powerManager: PowerManager
    private lateinit var healthManager: HealthConnectManager

    private val hrSamplesLock = Any()
    private val hrSamplesBuffer = ArrayList<Pair<Long, Long>>(256)

    private var tickerJob: Job? = null
    private var startInstant: Instant = Instant.now()
    private var lastNotifyMs: Long = 0L
    private var lastNotifiedSteps: Int = -1
    private var lastNotifiedHr: Int = -1
    private var isForegroundActive: Boolean = false

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        healthManager = HealthConnectManager(applicationContext)
        ensureBle(applicationContext)
        createChannel()
        observeBleStreams()
        CrashLogger.event("FGS", "WorkoutForegroundService created")
    }

    private fun observeBleStreams() {
        val ble = ensureBle(applicationContext)
        scope.launch {
            ble.treadmillConnected.collect { connected ->
                _workoutState.update { it.copy(treadmillConnected = connected) }
            }
        }
        scope.launch {
            ble.treadmillName.collect { name ->
                _workoutState.update { it.copy(treadmillName = name) }
            }
        }
        scope.launch {
            ble.protocolLabel.collect { proto ->
                _workoutState.update { it.copy(protocolLabel = proto) }
            }
        }
        scope.launch {
            ble.hrConnected.collect { connected ->
                _workoutState.update { it.copy(hrConnected = connected) }
            }
        }
        scope.launch {
            ble.hrDeviceName.collect { name ->
                _workoutState.update { it.copy(hrDeviceName = name) }
            }
        }
        scope.launch {
            ble.heartRateBpm.collect { bpm ->
                val current = _workoutState.value
                if (current.phase == WorkoutPhase.RUNNING && bpm > 0) {
                    synchronized(hrSamplesLock) {
                        hrSamplesBuffer.add(System.currentTimeMillis() to bpm.toLong())
                    }
                }
                _workoutState.update { it.copy(heartRateBpm = bpm) }
            }
        }
        scope.launch {
            ble.telemetry.collect { tel ->
                _workoutState.update { st ->
                    if (st.phase == WorkoutPhase.RUNNING && !st.demoMode) {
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

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_START -> {
                val demo = intent.getBooleanExtra(EXTRA_DEMO, false)
                val targetMin = intent.getIntExtra(EXTRA_TARGET_MIN, 30)
                startWorkout(demo, targetMin)
            }
            ACTION_PAUSE_RESUME -> togglePauseResume()
            ACTION_STOP -> stopAndSaveWorkout()
        }
        return START_NOT_STICKY
    }

    private fun resolveAllowedFgsType(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return 0
        var mask = 0
        val hasHealth = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasHealth) {
            mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        }
        val hasBt = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        if (hasBt) {
            mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        }
        return mask
    }

    private fun startWorkout(demo: Boolean, targetMin: Int) {
        CrashLogger.event("FGS", "startWorkout(demo=$demo, targetMin=$targetMin)")
        startInstant = Instant.now()
        synchronized(hrSamplesLock) { hrSamplesBuffer.clear() }
        _workoutState.update {
            it.copy(
                phase = WorkoutPhase.RUNNING,
                demoMode = demo,
                elapsedSeconds = 0L,
                targetMinutes = targetMin,
                speedKmh = if (demo) 6.4 else it.speedKmh,
                distanceKm = 0.0,
                steps = 0,
                caloriesKcal = 0,
                lastHealthSyncMessage = null
            )
        }

        val notif = buildLiveNotification(_workoutState.value)
        val fgsType = resolveAllowedFgsType()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && fgsType == 0) {
            CrashLogger.logError("FGS", "Нет разрешений ACTIVITY_RECOGNITION/BLUETOOTH для Foreground Service")
            _workoutState.update {
                it.copy(
                    phase = WorkoutPhase.IDLE,
                    lastHealthSyncMessage = "Выдай разрешения «Физическая активность» или «Bluetooth» для старта"
                )
            }
            stopSelf()
            return
        }

        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notif, fgsType)
            isForegroundActive = true
            lastNotifyMs = System.currentTimeMillis()
        } catch (e: Exception) {
            CrashLogger.logError("FGS", "ServiceCompat.startForeground failed (type=$fgsType)", e)
            _workoutState.update {
                it.copy(
                    phase = WorkoutPhase.IDLE,
                    lastHealthSyncMessage = "Ошибка запуска сервиса (сохранено в Логи и краши)"
                )
            }
            stopSelf()
            return
        }

        startTicker()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val current = _workoutState.value
                if (current.phase != WorkoutPhase.RUNNING) break
                val nextElapsed = current.elapsedSeconds + 1L
                val updated = if (current.demoMode) {
                    val speed = 6.2 + ((nextElapsed % 20) / 10.0)
                    val dist = current.distanceKm + (speed / 3600.0)
                    val steps = current.steps + 2
                    val hr = if (current.hrConnected && current.heartRateBpm > 0) {
                        current.heartRateBpm
                    } else {
                        126 + ((nextElapsed % 12).toInt())
                    }
                    val kcal = (dist * 62.0).roundToInt()
                    synchronized(hrSamplesLock) {
                        hrSamplesBuffer.add(System.currentTimeMillis() to hr.toLong())
                    }
                    current.copy(
                        elapsedSeconds = nextElapsed,
                        speedKmh = speed,
                        distanceKm = dist,
                        steps = steps,
                        caloriesKcal = kcal,
                        heartRateBpm = hr
                    )
                } else {
                    current.copy(elapsedSeconds = nextElapsed)
                }
                _workoutState.value = updated
                maybePushNotification(updated, force = false)
            }
        }
    }

    private fun togglePauseResume() {
        val nextPhase = if (_workoutState.value.phase == WorkoutPhase.RUNNING) {
            WorkoutPhase.PAUSED
        } else {
            WorkoutPhase.RUNNING
        }
        _workoutState.update { it.copy(phase = nextPhase) }
        if (nextPhase == WorkoutPhase.PAUSED) {
            tickerJob?.cancel()
        } else {
            startTicker()
        }
        maybePushNotification(_workoutState.value, force = true)
    }

    private fun stopAndSaveWorkout() {
        CrashLogger.event("FGS", "stopAndSaveWorkout")
        tickerJob?.cancel()
        val snapshot = _workoutState.value
        val hrSnapshot = synchronized(hrSamplesLock) { hrSamplesBuffer.toList() }
        val endInstant = Instant.now()
        _workoutState.update { it.copy(phase = WorkoutPhase.IDLE) }

        scope.launch {
            val resultMsg = if (snapshot.elapsedSeconds >= 5) {
                healthManager.writeWorkout(snapshot, hrSnapshot, startInstant, endInstant)
                    .fold(
                        onSuccess = { it },
                        onFailure = { "Health Connect: ${it.message ?: "нужны разрешения"}" }
                    )
            } else {
                "Тренировка слишком короткая (<5 с)"
            }
            _workoutState.update { it.copy(lastHealthSyncMessage = resultMsg) }
        }

        if (isForegroundActive) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            isForegroundActive = false
        }
        stopSelf()
    }

    private fun maybePushNotification(state: WorkoutState, force: Boolean) {
        val now = System.currentTimeMillis()
        val screenOn = powerManager.isInteractive
        val minIntervalMs = if (screenOn) 3_000L else 20_000L
        val significantDelta = screenOn && (
            abs(state.heartRateBpm - lastNotifiedHr) >= 3 ||
                abs(state.steps - lastNotifiedSteps) >= 15
            )
        if (force || (now - lastNotifyMs >= minIntervalMs) || significantDelta) {
            runCatching {
                notificationManager.notify(NOTIFICATION_ID, buildLiveNotification(state))
            }.onFailure {
                CrashLogger.logError("NOTIF", "notify() failed", it)
            }
            lastNotifyMs = now
            lastNotifiedHr = state.heartRateBpm
            lastNotifiedSteps = state.steps
        }
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Живая тренировка (Fluid Cloud)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Отображение шагов, пульса и прогресса на экране блокировки и во Fluid Cloud"
            setSound(null, null)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildLiveNotification(state: WorkoutState): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseIntent = PendingIntent.getService(
            this, 1,
            Intent(this, WorkoutForegroundService::class.java).setAction(ACTION_PAUSE_RESUME),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, WorkoutForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stepsChip = if (state.steps >= 1000) "%.1fк".format(state.steps / 1000.0) else "${state.steps}"
        val shortChip = if (state.heartRateBpm > 0) "$stepsChip·${state.heartRateBpm}" else stepsChip
        val targetSec = (state.targetMinutes * 60).coerceAtLeast(60)
        val progressVal = state.elapsedSeconds.toInt().coerceIn(0, targetSec)
        val pauseLabel = if (state.phase == WorkoutPhase.PAUSED) "Продолжить" else "Пауза"

        val title = if (state.phase == WorkoutPhase.PAUSED) {
            "Пауза · ${state.treadmillName}"
        } else {
            "LoKeePace · %.1f км/ч".format(state.speedKmh)
        }
        val hrText = if (state.heartRateBpm > 0) "${state.heartRateBpm} уд/мин" else "—"
        val body = "${state.steps} шагов · %.2f км · ♥ $hrText".format(state.distanceKm)

        if (Build.VERSION.SDK_INT >= 36) {
            val promoted = runCatching {
                val segWarmup = (targetSec * 0.2f).roundToInt().coerceAtLeast(1)
                val segMain = (targetSec * 0.6f).roundToInt().coerceAtLeast(1)
                val segCool = (targetSec - segWarmup - segMain).coerceAtLeast(1)
                val actionIcon = Icon.createWithResource(this, R.drawable.ic_stat_lokeepace)

                val progressStyle = Notification.ProgressStyle()
                    .setProgress(progressVal)
                    .setStyledByProgress(true)
                    .setProgressSegments(
                        listOf(
                            Notification.ProgressStyle.Segment(segWarmup).setColor(Color.parseColor("#03E177")),
                            Notification.ProgressStyle.Segment(segMain).setColor(Color.parseColor("#4BA5FB")),
                            Notification.ProgressStyle.Segment(segCool).setColor(Color.parseColor("#5AF7A8"))
                        )
                    )
                    .setProgressPoints(
                        listOf(
                            Notification.ProgressStyle.Point(segWarmup).setColor(Color.parseColor("#03E177")),
                            Notification.ProgressStyle.Point(segWarmup + segMain).setColor(Color.parseColor("#4BA5FB"))
                        )
                    )

                Notification.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_lokeepace)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setContentIntent(openIntent)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setUsesChronometer(state.phase == WorkoutPhase.RUNNING)
                    .setWhen(startInstant.toEpochMilli())
                    .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
                    .setShortCriticalText(shortChip)
                    .setStyle(progressStyle)
                    .addAction(Notification.Action.Builder(actionIcon, pauseLabel, pauseIntent).build())
                    .addAction(Notification.Action.Builder(actionIcon, "Стоп", stopIntent).build())
                    .build()
            }.onFailure {
                CrashLogger.logError("NOTIF", "ProgressStyle fallback triggered", it)
            }.getOrNull()
            if (promoted != null) return promoted
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lokeepace)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(state.phase == WorkoutPhase.RUNNING)
            .setWhen(startInstant.toEpochMilli())
            .setProgress(targetSec, progressVal, false)
            .addAction(0, pauseLabel, pauseIntent)
            .addAction(0, "Стоп", stopIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        scope.cancel()
        bleController?.closeAll()
        super.onDestroy()
    }
}
