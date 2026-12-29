package com.lokeepace.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.*
import com.lokeepace.app.ui.components.LibraryMotionIcon
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.linkHealthColor
import com.lokeepace.app.ui.theme.luminousBorder
import java.util.Locale

@Composable
fun WorkoutScreen(
    state: WorkoutState,
    todayKcal: Int,
    dailyKcalGoal: Int,
    todaySteps: Int,
    powerSaveMode: Boolean,
    remoteUiMode: RemoteUiMode,
    walkingCount: Int,
    faqCount: Int,
    onSetRemoteMode: (RemoteUiMode) -> Unit,
    onStartWorkout: (demo: Boolean, title: String) -> Unit,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    onAdjustSpeed: (Double) -> Unit,
    onSetSpeed: (Double) -> Unit,
    onToggleSpeedMode: () -> Unit,
    onOpenBle: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGoalSheet: () -> Unit,
    onOpenCustomInterval: () -> Unit,
    onOpenWalkingPresets: () -> Unit,
    onOpenTipsFaq: () -> Unit,
    onShowToast: (String) -> Unit
) {
    // Full-screen Treadmill Remote HUD mode (allows landscape rotation)
    if (remoteUiMode == RemoteUiMode.FULLSCREEN_HUD) {
        FullscreenRemoteHud(
            state = state,
            onExit = { onSetRemoteMode(RemoteUiMode.TOP_THIRD_DOCK) },
            onStart = { onStartWorkout(!state.treadmillConnected, "Пульт RFX T340F") },
            onPauseResume = onPauseResume,
            onStop = onStop,
            onAdjustSpeed = onAdjustSpeed,
            onSetSpeed = onSetSpeed,
            onToggleSpeedMode = onToggleSpeedMode
        )
        return
    }

    val listState = rememberLazyListState()
    val isScrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 60 } }

    Column(modifier = Modifier.fillMaxSize()) {
        TopHeaderBar(
            title = "Тренировка",
            connectionStatus = state.connectionStatus,
            onOpenBle = onOpenBle,
            onOpenLogs = onOpenLogs,
            onOpenSettings = onOpenSettings,
            compact = isScrolled,
            showDeviceStatus = true,
            onOpenRemoteDock = {
                onSetRemoteMode(
                    if (remoteUiMode == RemoteUiMode.TOP_THIRD_DOCK) RemoteUiMode.NONE
                    else RemoteUiMode.TOP_THIRD_DOCK
                )
            }
        )

        // Docked top-third Treadmill Remote pushing content down smoothly
        AnimatedVisibility(
            visible = remoteUiMode == RemoteUiMode.TOP_THIRD_DOCK,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            TopThirdRemoteDock(
                state = state,
                onExpandFullscreen = { onSetRemoteMode(RemoteUiMode.FULLSCREEN_HUD) },
                onCollapse = { onSetRemoteMode(RemoteUiMode.NONE) },
                onStart = { onStartWorkout(!state.treadmillConnected, "Быстрый старт") },
                onPauseResume = onPauseResume,
                onStop = onStop,
                onAdjustSpeed = onAdjustSpeed,
                onSetSpeed = onSetSpeed,
                onToggleSpeedMode = onToggleSpeedMode
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HeroWorkoutCard(
                    state = state,
                    todayKcal = todayKcal,
                    dailyKcalGoal = dailyKcalGoal,
                    todaySteps = todaySteps,
                    onStartReal = { onStartWorkout(false, "Свободный бег") },
                    onStartDemo = { onStartWorkout(true, "DEMO-тренировка") },
                    onPauseResume = onPauseResume,
                    onStop = onStop,
                    onOpenRemote = { onSetRemoteMode(RemoteUiMode.TOP_THIRD_DOCK) }
                )
            }

            if (state.lastHealthSyncMessage != null) {
                item {
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(LoKeeColors.SurfaceCard)
                            .luminousBorder(shape, topColor = LoKeeColors.Cyan.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.HealthAndSafety, null, tint = LoKeeColors.Cyan, modifier = Modifier.size(16.dp))
                        Text(
                            text = state.lastHealthSyncMessage,
                            color = LoKeeColors.TextPrimary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Quick Actions row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionPill(
                        icon = Icons.Rounded.Flag,
                        title = "Цель",
                        subtitle = "Время / км / ккал",
                        accent = LoKeeColors.Mint,
                        onClick = onOpenGoalSheet,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionPill(
                        icon = Icons.Rounded.Tune,
                        title = "Интервалы",
                        subtitle = "Своя программа",
                        accent = LoKeeColors.Violet,
                        onClick = onOpenCustomInterval,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Text(
                    text = "Библиотека",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // 6 LTPO-safe animated library tiles (2x3 grid)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        LibraryTile(
                            title = "Прогулки",
                            badge = "$walkingCount программ",
                            kind = "walks",
                            accent = LoKeeColors.Mint,
                            powerSaveMode = powerSaveMode,
                            onClick = onOpenWalkingPresets,
                            modifier = Modifier.weight(1f)
                        )
                        LibraryTile(
                            title = "Советы и FAQ",
                            badge = "$faqCount статей",
                            kind = "faq",
                            accent = LoKeeColors.Amber,
                            powerSaveMode = powerSaveMode,
                            onClick = onOpenTipsFaq,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        LibraryTile(
                            title = "Обучение",
                            badge = "Скоро",
                            kind = "learn",
                            accent = LoKeeColors.Sky,
                            powerSaveMode = powerSaveMode,
                            onClick = { onShowToast("Видео-уроки появятся в следующем обновлении") },
                            modifier = Modifier.weight(1f)
                        )
                        LibraryTile(
                            title = "С тренером",
                            badge = "Скоро",
                            kind = "coach",
                            accent = LoKeeColors.Violet,
                            powerSaveMode = powerSaveMode,
                            onClick = { onShowToast("Голосовые подсказки тренера запланированы в v0.2.1") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        LibraryTile(
                            title = "Музыка",
                            badge = "Скоро",
                            kind = "music",
                            accent = LoKeeColors.Rose,
                            powerSaveMode = powerSaveMode,
                            onClick = { onShowToast("Подбор плейлиста по темпу шагов — скоро") },
                            modifier = Modifier.weight(1f)
                        )
                        LibraryTile(
                            title = "Маршруты",
                            badge = "Скоро",
                            kind = "routes",
                            accent = LoKeeColors.Cyan,
                            powerSaveMode = powerSaveMode,
                            onClick = { onShowToast("Виртуальные маршруты будут добавлены позже") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroWorkoutCard(
    state: WorkoutState,
    todayKcal: Int,
    dailyKcalGoal: Int,
    todaySteps: Int,
    onStartReal: () -> Unit,
    onStartDemo: () -> Unit,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    onOpenRemote: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val isActive = state.phase == WorkoutPhase.RUNNING || state.phase == WorkoutPhase.PAUSED
    val progress = (todayKcal.toFloat() / dailyKcalGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceHeroBottom))
            )
            .luminousBorder(shape, topColor = LoKeeColors.Mint.copy(alpha = 0.45f), midColor = LoKeeColors.BorderMid)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isActive) state.title else "Сегодня на дорожке",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isActive) {
                        val min = state.elapsedSeconds / 60
                        val sec = state.elapsedSeconds % 60
                        "${String.format(Locale.US, "%02d:%02d", min, sec)} • ${String.format(Locale.US, "%.1f", state.speedKmh)} км/ч"
                    } else {
                        "$todayKcal / $dailyKcalGoal ккал • $todaySteps шагов"
                    },
                    color = LoKeeColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(LoKeeColors.SurfaceElevated)
                    .clickable(onClick = onOpenRemote)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("Пульт", color = LoKeeColors.Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        if (isActive && state.activeBlockTitle != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LoKeeColors.BgOled.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.activeBlockTitle} (${state.activeBlockIndex}/${state.activeBlockTotal})",
                    color = LoKeeColors.MintBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${state.activeBlockRemainingSec} с",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (!isActive) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = LoKeeColors.Mint,
                trackColor = LoKeeColors.TrackDark
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.35f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(LoKeeColors.Mint)
                        .clickable(onClick = onStartReal),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Быстрый старт",
                        color = LoKeeColors.OnMint,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(LoKeeColors.SurfaceElevated)
                        .luminousBorder(RoundedCornerShape(23.dp))
                        .clickable(onClick = onStartDemo),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "DEMO",
                        color = LoKeeColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricMini("КМ", String.format(Locale.US, "%.2f", state.distanceKm), LoKeeColors.Sky, Modifier.weight(1f))
                MetricMini("ККАЛ", "${state.caloriesKcal}", LoKeeColors.Coral, Modifier.weight(1f))
                MetricMini("ПУЛЬС", if (state.heartRateBpm > 0) "${state.heartRateBpm}" else "—", LoKeeColors.Rose, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(LoKeeColors.Mint)
                        .clickable(onClick = onPauseResume),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.phase == WorkoutPhase.PAUSED) "Дальше" else "Пауза",
                        color = LoKeeColors.OnMint,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(LoKeeColors.Rose)
                        .clickable(onClick = onStop),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Стоп",
                        color = LoKeeColors.OnRose,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun TopThirdRemoteDock(
    state: WorkoutState,
    onExpandFullscreen: () -> Unit,
    onCollapse: () -> Unit,
    onStart: () -> Unit,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    onAdjustSpeed: (Double) -> Unit,
    onSetSpeed: (Double) -> Unit,
    onToggleSpeedMode: () -> Unit
) {
    val isActive = state.phase == WorkoutPhase.RUNNING || state.phase == WorkoutPhase.PAUSED
    val presets = if (state.speedMode == TreadmillSpeedMode.PANEL_1_6) listOf(2.0, 3.0, 4.5, 6.0)
    else listOf(3.0, 6.0, 9.0, 12.0)
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(shape)
            .background(Color(0xFF14181A))
            .luminousBorder(shape, topColor = LoKeeColors.Mint.copy(alpha = 0.55f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(linkHealthColor(state.connectionStatus.treadmill.health))
                )
                Text(
                    text = "Пульт • ${state.speedMode.label}",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.clickable(onClick = onToggleSpeedMode)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Rounded.Fullscreen,
                    contentDescription = "Полный экран",
                    tint = LoKeeColors.Mint,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onExpandFullscreen)
                )
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Свернуть пульт",
                    tint = LoKeeColors.TextSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onCollapse)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .clickable { onAdjustSpeed(-0.5) },
                contentAlignment = Alignment.Center
            ) {
                Text("−", color = LoKeeColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.1f", state.targetSpeedKmh.coerceAtLeast(state.speedKmh)),
                    color = LoKeeColors.MintBright,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("км/ч", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .clickable { onAdjustSpeed(+0.5) },
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = LoKeeColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { sp ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LoKeeColors.SurfaceCard)
                        .clickable { onSetSpeed(sp) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (sp % 1.0 == 0.0) "${sp.toInt()}" else String.format(Locale.US, "%.1f", sp),
                        color = LoKeeColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1.3f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isActive) LoKeeColors.Rose else LoKeeColors.Mint)
                    .clickable { if (isActive) onStop() else onStart() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isActive) "Стоп" else "Старт",
                    color = if (isActive) LoKeeColors.OnRose else LoKeeColors.OnMint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun FullscreenRemoteHud(
    state: WorkoutState,
    onExit: () -> Unit,
    onStart: () -> Unit,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    onAdjustSpeed: (Double) -> Unit,
    onSetSpeed: (Double) -> Unit,
    onToggleSpeedMode: () -> Unit
) {
    val isActive = state.phase == WorkoutPhase.RUNNING || state.phase == WorkoutPhase.PAUSED
    val presets = if (state.speedMode == TreadmillSpeedMode.PANEL_1_6) listOf(2.0, 3.0, 4.5, 6.0)
    else listOf(3.0, 6.0, 9.0, 12.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LoKeeColors.BgPureBlack)
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top status bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(linkHealthColor(state.connectionStatus.treadmill.health))
                )
                Text(
                    text = state.connectionStatus.treadmill.label,
                    color = LoKeeColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = "• ${state.speedMode.label}",
                    color = LoKeeColors.Mint,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onToggleSpeedMode)
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoKeeColors.SurfaceElevated)
                    .clickable(onClick = onExit)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("Свернуть", color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Giant speed & metrics center
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .clickable { onAdjustSpeed(-0.5) },
                contentAlignment = Alignment.Center
            ) {
                Text("−", color = LoKeeColors.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.1f", state.targetSpeedKmh.coerceAtLeast(state.speedKmh)),
                    color = LoKeeColors.MintBright,
                    fontSize = 72.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "КМ/Ч  •  ${if (state.heartRateBpm > 0) "${state.heartRateBpm} уд/мин" else "пульс —"}",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 15.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .clickable { onAdjustSpeed(+0.5) },
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = LoKeeColors.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Presets + primary controls
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                presets.forEach { sp ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(LoKeeColors.SurfaceCard)
                            .luminousBorder(RoundedCornerShape(16.dp))
                            .clickable { onSetSpeed(sp) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (sp % 1.0 == 0.0) "${sp.toInt()} км/ч" else String.format(Locale.US, "%.1f км/ч", sp),
                            color = LoKeeColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isActive) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(29.dp))
                            .background(LoKeeColors.Mint)
                            .clickable(onClick = onStart),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Старт", color = LoKeeColors.OnMint, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(29.dp))
                            .background(LoKeeColors.Mint)
                            .clickable(onClick = onPauseResume),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.phase == WorkoutPhase.PAUSED) "Дальше" else "Пауза",
                            color = LoKeeColors.OnMint,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(29.dp))
                            .background(LoKeeColors.Rose)
                            .clickable(onClick = onStop),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Стоп", color = LoKeeColors.OnRose, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LoKeeColors.BgOled.copy(alpha = 0.55f))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = LoKeeColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun QuickActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(LoKeeColors.SurfaceCard)
            .luminousBorder(shape, topColor = accent.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Column {
            Text(title, color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, color = LoKeeColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LibraryTile(
    title: String,
    badge: String,
    kind: String,
    accent: Color,
    powerSaveMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tapCount by remember { mutableIntStateOf(0) }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom)))
            .luminousBorder(shape, topColor = accent.copy(alpha = 0.35f))
            .clickable {
                tapCount++
                onClick()
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LibraryMotionIcon(
            kind = kind,
            accent = accent,
            tapTrigger = tapCount,
            powerSaveMode = powerSaveMode
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = LoKeeColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = badge,
                color = if (badge == "Скоро") LoKeeColors.TextSecondary else accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
