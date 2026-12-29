package com.lokeepace.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.lokeepace.app.MainActivity
import com.lokeepace.app.R
import com.lokeepace.app.ble.TreadmillBleController
import com.lokeepace.app.health.HealthConnectManager
import com.lokeepace.app.model.WorkoutPhase
import com.lokeepace.app.model.WorkoutState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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

    private var tickerJob: Job? = null
    private var startInstant: Instant = Instant.now()
    private var lastNotifyMs: Long = 0L
    private var lastNotifiedSteps: Int = -1
    private var lastNotifiedHr: Int = -1

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        healthManager = HealthConnectManager(applicationContext)
        ensureBle(applicationContext)
        createChannel()
        observeBleStreams()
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
                _workoutState.update { st ->
                    val samples = if (st.phase == WorkoutPhase.RUNNING && bpm > 0) {
                        st.hrSamples + (System.currentTimeMillis() to bpm.toLong())
                    } else st.hrSamples
                    st.copy(heartRateBpm = bpm, hrSamples = samples)
                }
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
        when (intent?.action) {
            ACTION_START -> {
                val demo = intent.getBooleanExtra(EXTRA_DEMO, false)
                val targetMin = intent.getIntExtra(EXTRA_TARGET_MIN, 30)
                startWorkout(demo, targetMin)
            }
            ACTION_PAUSE_RESUME -> togglePauseResume()
            ACTION_STOP -> stopAndSaveWorkout()
        }
        return START_STICKY
    }

    private fun startWorkout(demo: Boolean, targetMin: Int) {
        startInstant = Instant.now()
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
                hrSamples = emptyList(),
                lastHealthSyncMessage = null
            )
        }
        val notif = buildLiveNotification(_workoutState.value)
        startForeground(NOTIFICATION_ID, notif)
        lastNotifyMs = System.currentTimeMillis()

        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val current = _workoutState.value
                if (current.phase == WorkoutPhase.RUNNING) {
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
                        current.copy(
                            elapsedSeconds = nextElapsed,
                            speedKmh = speed,
                            distanceKm = dist,
                            steps = steps,
                            caloriesKcal = kcal,
                            heartRateBpm = hr,
                            hrSamples = current.hrSamples + (System.currentTimeMillis() to hr.toLong())
                        )
                    } else {
                        current.copy(elapsedSeconds = nextElapsed)
                    }
                    _workoutState.value = updated
                    maybePushNotification(updated, force = false)
                }
            }
        }
    }

    private fun togglePauseResume() {
        _workoutState.update { st ->
            val next = if (st.phase == WorkoutPhase.RUNNING) WorkoutPhase.PAUSED else WorkoutPhase.RUNNING
            st.copy(phase = next)
        }
        maybePushNotification(_workoutState.value, force = true)
    }

    private fun stopAndSaveWorkout() {
        tickerJob?.cancel()
        val snapshot = _workoutState.value
        val endInstant = Instant.now()
        _workoutState.update { it.copy(phase = WorkoutPhase.IDLE) }

        scope.launch {
            val resultMsg = if (snapshot.elapsedSeconds >= 5) {
                healthManager.writeWorkout(snapshot, startInstant, endInstant)
                    .fold(
                        onSuccess = { it },
                        onFailure = { "Health Connect: ${it.message ?: "нужны разрешения"}" }
                    )
            } else {
                "Тренировка слишком короткая (<5 с)"
            }
            _workoutState.update { it.copy(lastHealthSyncMessage = resultMsg) }
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * LTPO 1-120 Hz & AOD-friendly notification throttle:
     * - Screen ON: update every 3s (or immediately on significant HR/step delta)
     * - Screen OFF / AOD: update every 20s to let LTPO stay at 1 Hz
     * - Pause/Resume/Stop: always immediate
     */
    private fun maybePushNotification(state: WorkoutState, force: Boolean) {
        val now = System.currentTimeMillis()
        val screenOn = powerManager.isInteractive
        val minIntervalMs = if (screenOn) 3_000L else 20_000L
        val significantDelta = screenOn && (
            abs(state.heartRateBpm - lastNotifiedHr) >= 3 ||
                abs(state.steps - lastNotifiedSteps) >= 15
            )
        if (force || (now - lastNotifyMs >= minIntervalMs) || significantDelta) {
            notificationManager.notify(NOTIFICATION_ID, buildLiveNotification(state))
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

        // Android 16/17 Native Live Update with Notification.ProgressStyle for Fluid Cloud
        if (Build.VERSION.SDK_INT >= 36) {
            val segWarmup = (targetSec * 0.2f).roundToInt().coerceAtLeast(1)
            val segMain = (targetSec * 0.6f).roundToInt().coerceAtLeast(1)
            val segCool = (targetSec - segWarmup - segMain).coerceAtLeast(1)

            val progressStyle = Notification.ProgressStyle()
                .setProgress(progressVal)
                .setStyledByProgress(true)
                .setProgressSegments(
                    listOf(
                        Notification.ProgressStyle.Segment(segWarmup).setColor(Color.parseColor("#00E676")),
                        Notification.ProgressStyle.Segment(segMain).setColor(Color.parseColor("#29B6F6")),
                        Notification.ProgressStyle.Segment(segCool).setColor(Color.parseColor("#69F0AE"))
                    )
                )
                .setProgressPoints(
                    listOf(
                        Notification.ProgressStyle.Point(segWarmup).setColor(Color.parseColor("#00E676")),
                        Notification.ProgressStyle.Point(segWarmup + segMain).setColor(Color.parseColor("#29B6F6"))
                    )
                )

            return Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_lokeepace)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(openIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setUsesChronometer(state.phase == WorkoutPhase.RUNNING)
                .setWhen(System.currentTimeMillis() - state.elapsedSeconds * 1000L)
                .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
                .setShortCriticalText(shortChip)
                .setStyle(progressStyle)
                .addAction(Notification.Action.Builder(null, pauseLabel, pauseIntent).build())
                .addAction(Notification.Action.Builder(null, "Стоп", stopIntent).build())
                .build()
        }

        // Fallback for Android 10–15
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lokeepace)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(state.phase == WorkoutPhase.RUNNING)
            .setWhen(System.currentTimeMillis() - state.elapsedSeconds * 1000L)
            .setProgress(targetSec, progressVal, false)
            .addAction(0, pauseLabel, pauseIntent)
            .addAction(0, "Стоп", stopIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        super.onDestroy()
    }
}
