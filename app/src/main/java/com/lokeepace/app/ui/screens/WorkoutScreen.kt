package com.lokeepace.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.AudioEngineState
import com.lokeepace.app.model.TrackFeedback
import com.lokeepace.app.ui.components.MusicCoachPill
import com.lokeepace.app.model.RemoteUiMode
import com.lokeepace.app.model.TreadmillSpeedMode
import com.lokeepace.app.model.WorkoutPhase
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.theme.linkHealthColor
import java.util.Locale
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

private data class BentoItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
fun WorkoutScreen(
    state: WorkoutState,
    activeIconStyle: AppIconStyle,
    todayKcal: Int = 0,
    dailyKcalGoal: Int = 500,
    remoteUiMode: RemoteUiMode = RemoteUiMode.NONE,
    walkingCount: Int = 8,
    faqCount: Int = 6,
    onSetRemoteMode: (RemoteUiMode) -> Unit = {},
    onOpenBleSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartWorkout: (demo: Boolean) -> Unit,
    onPauseResume: () -> Unit,
    onStopWorkout: () -> Unit,
    onChangeSpeed: (Double) -> Unit,
    onSetSpeed: (Double) -> Unit = {},
    onToggleSpeedMode: () -> Unit = {},
    onOpenGoalSheet: () -> Unit = {},
    onOpenCustomInterval: () -> Unit = {},
    onOpenWalkingPresets: () -> Unit = {},
    onOpenTipsFaq: () -> Unit = {},
    audioState: AudioEngineState = AudioEngineState(),
    onOpenMusicCoach: () -> Unit = {},
    onToggleMusicPlay: () -> Unit = {},
    onToggleCoach: () -> Unit = {},
    onTrackFeedback: (TrackFeedback) -> Unit = {}
) {
    val context = LocalContext.current
    val showStub: (String) -> Unit = { title ->
        Toast.makeText(context, "$title — скоро добавим", Toast.LENGTH_SHORT).show()
    }

    if (remoteUiMode == RemoteUiMode.FULLSCREEN_HUD) {
        FullscreenRemoteHud(
            state = state,
            audioState = audioState,
            onExit = { onSetRemoteMode(RemoteUiMode.TOP_THIRD_DOCK) },
            onStart = { onStartWorkout(!state.treadmillConnected) },
            onPauseResume = onPauseResume,
            onStop = onStopWorkout,
            onAdjustSpeed = onChangeSpeed,
            onSetSpeed = onSetSpeed,
            onToggleSpeedMode = onToggleSpeedMode,
            onOpenMusicCoach = onOpenMusicCoach,
            onToggleMusicPlay = onToggleMusicPlay,
            onToggleCoach = onToggleCoach,
            onTrackFeedback = onTrackFeedback
        )
        return
    }

    val bentoItems = listOf(
        BentoItem("Прогулки", "$walkingCount программ", Icons.Rounded.Landscape, LoKeeColors.Sky),
        BentoItem("Советы и FAQ", "$faqCount статей", Icons.Rounded.AutoStories, LoKeeColors.WarmSand),
        BentoItem("Обучение", "Скоро", Icons.Rounded.School, Color(0xFF5FE7A7)),
        BentoItem("С тренером", if (audioState.coachEnabled) audioState.coachGender.title else "Выключен", Icons.Rounded.Sports, LoKeeColors.VioletBright),
        BentoItem("Музыка", "${if (audioState.genre.title == "Drum & Bass") "DnB" else audioState.genre.title} · ${audioState.currentBpm} BPM", Icons.Rounded.Headphones, LoKeeColors.Pink),
        BentoItem("Маршруты", "Скоро", Icons.Rounded.Route, LoKeeColors.Amber)
    )

    val listModifier = if (state.phase == WorkoutPhase.RUNNING) {
        Modifier.fillMaxSize().statusBarsPadding().keepScreenOn()
    } else {
        Modifier.fillMaxSize().statusBarsPadding()
    }

    LazyColumn(
        modifier = listModifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            TopHeaderBar(
                state = state,
                activeIconStyle = activeIconStyle,
                showLargeBrand = true,
                onOpenRemoteDock = {
                    onSetRemoteMode(
                        if (remoteUiMode == RemoteUiMode.TOP_THIRD_DOCK) RemoteUiMode.NONE
                        else RemoteUiMode.TOP_THIRD_DOCK
                    )
                },
                onOpenBleSheet = onOpenBleSheet,
                onOpenSettings = onOpenSettings
            )
        }

        if (remoteUiMode == RemoteUiMode.TOP_THIRD_DOCK) {
            item(key = "remote_dock") {
                TopThirdRemoteDock(
                    state = state,
                    onExpandFullscreen = { onSetRemoteMode(RemoteUiMode.FULLSCREEN_HUD) },
                    onCollapse = { onSetRemoteMode(RemoteUiMode.NONE) },
                    onStart = { onStartWorkout(!state.treadmillConnected) },
                    onStop = onStopWorkout,
                    onAdjustSpeed = onChangeSpeed,
                    onSetSpeed = onSetSpeed,
                    onToggleSpeedMode = onToggleSpeedMode
                )
            }
        }

        item(key = "hero") {
            if (state.phase == WorkoutPhase.IDLE) {
                HeroQuickStartCard(
                    todayKcal = todayKcal + state.caloriesKcal,
                    goalKcal = dailyKcalGoal,
                    lastSyncMsg = state.lastHealthSyncMessage,
                    onQuickStart = { onStartWorkout(!state.treadmillConnected) },
                    onGoals = onOpenGoalSheet,
                    onCustom = onOpenCustomInterval
                )
            } else {
                LiveWorkoutHudCard(
                    state = state,
                    onPauseResume = onPauseResume,
                    onStop = onStopWorkout,
                    onChangeSpeed = onChangeSpeed
                )
            }
        }

        item(key = "music_coach_pill") {
            MusicCoachPill(
                audioState = audioState,
                onOpenSheet = onOpenMusicCoach,
                onTogglePlay = onToggleMusicPlay,
                onToggleCoach = onToggleCoach,
                onFeedback = onTrackFeedback
            )
        }

        item(key = "library_header") {
            Text(
                text = "БИБЛИОТЕКА",
                color = LoKeeColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp)
            )
        }

        items(count = 3, key = { "bento_row_$it" }) { rowIdx ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val left = bentoItems[rowIdx * 2]
                val right = bentoItems[rowIdx * 2 + 1]
                BentoTile(
                    item = left,
                    modifier = Modifier.weight(1f),
                    onClick = { when (left.title) { "Прогулки" -> onOpenWalkingPresets(); "Советы и FAQ" -> onOpenTipsFaq(); "С тренером", "Музыка" -> onOpenMusicCoach(); else -> showStub(left.title) } }
                )
                BentoTile(
                    item = right,
                    modifier = Modifier.weight(1f),
                    onClick = { when (right.title) { "Прогулки" -> onOpenWalkingPresets(); "Советы и FAQ" -> onOpenTipsFaq(); "С тренером", "Музыка" -> onOpenMusicCoach(); else -> showStub(right.title) } }
                )
            }
        }
    }
}

@Composable
private fun HeroQuickStartCard(
    todayKcal: Int,
    goalKcal: Int,
    lastSyncMsg: String?,
    onQuickStart: () -> Unit,
    onGoals: () -> Unit,
    onCustom: () -> Unit
) {
    val cardShape = RoundedCornerShape(26.dp)
    val progress = (todayKcal.toFloat() / goalKcal.toFloat()).coerceIn(0.06f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceHeroBottom)
                )
            )
            .luminousBorder(cardShape, topColor = Color(0x3D5FE7A7))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = LoKeeColors.TextPrimary, fontWeight = FontWeight.SemiBold)) {
                        append("Сегодня · $todayKcal ")
                    }
                    withStyle(SpanStyle(color = LoKeeColors.TextSecondary, fontWeight = FontWeight.Normal)) {
                        append("/ $goalKcal ккал")
                    }
                },
                fontSize = 16.sp
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(LoKeeColors.Flame.copy(alpha = 0.34f), Color.Transparent)
                            ),
                            radius = size.minDimension * 0.9f
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = LoKeeColors.Flame,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Glowing mint progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(LoKeeColors.TrackDark)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .drawBehind {
                        drawRoundRect(
                            color = LoKeeColors.Mint.copy(alpha = 0.28f),
                            cornerRadius = CornerRadius(size.height, size.height)
                        )
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(LoKeeColors.Mint, LoKeeColors.MintBright)
                        )
                    )
            )
        }

        // Primary CTA + two identical square-rounded buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .drawBehind {
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(LoKeeColors.Mint.copy(alpha = 0.36f), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.55f),
                                radius = size.width * 0.65f
                            ),
                            cornerRadius = CornerRadius(24.dp.toPx())
                        )
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(LoKeeColors.Mint)
                    .clickable { onQuickStart() },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = LoKeeColors.MintInk,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Быстрый старт",
                softWrap = false,
                        color = LoKeeColors.MintInk,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            HeroSquareAction(
                label = "Цели",
                icon = Icons.Rounded.TrackChanges,
                tint = LoKeeColors.Cyan,
                onClick = onGoals
            )
            HeroSquareAction(
                label = "Своя",
                icon = Icons.Rounded.Tune,
                tint = LoKeeColors.Violet,
                onClick = onCustom
            )
        }

        if (!lastSyncMsg.isNullOrBlank()) {
            Text(
                text = lastSyncMsg,
                color = LoKeeColors.MintBright,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroSquareAction(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .width(68.dp)
            .height(56.dp)
            .clip(shape)
            .background(LoKeeColors.SurfaceElevated)
            .luminousBorder(shape, topColor = Color(0x36FFFFFF))
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = LoKeeColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun BentoTile(
    item: BentoItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .height(88.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom)
                )
            )
            .luminousBorder(shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(item.tint.copy(alpha = 0.28f), Color.Transparent)
                        ),
                        radius = size.minDimension * 0.95f
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = item.tint,
                modifier = Modifier.size(26.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                color = LoKeeColors.TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                color = LoKeeColors.TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveWorkoutHudCard(
    state: WorkoutState,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    onChangeSpeed: (Double) -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val mins = state.elapsedSeconds / 60
    val secs = state.elapsedSeconds % 60
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceHeroBottom))
            )
            .luminousBorder(shape, topColor = LoKeeColors.Mint.copy(alpha = 0.55f))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.demoMode) "ДЕМО · FLUID CLOUD" else "АКТИВНАЯ ТРЕНИРОВКА",
                color = LoKeeColors.Mint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = "%02d:%02d".format(mins, secs),
                color = LoKeeColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricMini("Скорость", "%.1f км/ч".format(state.speedKmh), LoKeeColors.Mint)
            MetricMini("Шаги", "${state.steps}", LoKeeColors.Cyan)
            MetricMini("Пульс", if (state.heartRateBpm > 0) "${state.heartRateBpm}" else "—", LoKeeColors.Coral)
            MetricMini("Дистанция", "%.2f км".format(state.distanceKm), LoKeeColors.Violet)
        }

        if (state.treadmillConnected) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onChangeSpeed(-0.5) },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.SurfaceElevated)
                ) { Text("−0.5 км/ч", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { onChangeSpeed(0.5) },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.SurfaceElevated)
                ) { Text("+0.5 км/ч", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPauseResume,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoKeeColors.SurfaceElevated,
                    contentColor = LoKeeColors.TextPrimary
                )
            ) {
                Icon(
                    imageVector = if (state.phase == WorkoutPhase.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null
                )
                Spacer(Modifier.width(6.dp))
                Text(if (state.phase == WorkoutPhase.PAUSED) "Продолжить" else "Пауза", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onStop,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoKeeColors.Rose,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Завершить", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, color = LoKeeColors.TextSecondary, fontSize = 11.sp)
        Text(value, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}


@Composable
private fun TopThirdRemoteDock(
    state: WorkoutState,
    onExpandFullscreen: () -> Unit,
    onCollapse: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onAdjustSpeed: (Double) -> Unit,
    onSetSpeed: (Double) -> Unit,
    onToggleSpeedMode: () -> Unit
) {
    val isActive = state.phase == WorkoutPhase.RUNNING || state.phase == WorkoutPhase.PAUSED
    val presets = if (state.speedMode == TreadmillSpeedMode.PANEL_1_6) listOf(2.0, 3.0, 4.5, 6.0)
    else listOf(3.0, 6.0, 9.0, 12.0)
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceHeroBottom)))
            .luminousBorder(shape, topColor = Color(0x455FE7A7))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(linkHealthColor(state.connectionStatus.treadmill.health))
                )
                Text(
                    text = "Пульт · ${state.speedMode.label}",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.clickable(onClick = onToggleSpeedMode)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Весь экран",
                    color = LoKeeColors.MintBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clickable(onClick = onExpandFullscreen)
                )
                Text(
                    text = "Свернуть",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clickable(onClick = onCollapse)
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
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                    .clickable { onAdjustSpeed(-0.5) },
                contentAlignment = Alignment.Center
            ) {
                Text("−", color = LoKeeColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.1f", state.targetSpeedKmh.coerceAtLeast(state.speedKmh)),
                    color = LoKeeColors.MintBright,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("км/ч", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                    .clickable { onAdjustSpeed(+0.5) },
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = LoKeeColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { sp ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LoKeeColors.SurfaceCard)
                        .luminousBorder(RoundedCornerShape(12.dp))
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
                    .height(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) LoKeeColors.Rose else LoKeeColors.MintPill)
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
    audioState: AudioEngineState,
    onExit: () -> Unit,
    onStart: () -> Unit,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    onAdjustSpeed: (Double) -> Unit,
    onSetSpeed: (Double) -> Unit,
    onToggleSpeedMode: () -> Unit,
    onOpenMusicCoach: () -> Unit,
    onToggleMusicPlay: () -> Unit,
    onToggleCoach: () -> Unit,
    onTrackFeedback: (TrackFeedback) -> Unit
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
                    text = "· ${state.speedMode.label}",
                    color = LoKeeColors.MintBright,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onToggleSpeedMode)
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                    .clickable(onClick = onExit)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Свернуть", color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }

        MusicCoachPill(
            audioState = audioState,
            onOpenSheet = onOpenMusicCoach,
            onTogglePlay = onToggleMusicPlay,
            onToggleCoach = onToggleCoach,
            onFeedback = onTrackFeedback,
            compact = true
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                    .clickable { onAdjustSpeed(-0.5) },
                contentAlignment = Alignment.Center
            ) { Text("−", color = LoKeeColors.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.Bold) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.1f", state.targetSpeedKmh.coerceAtLeast(state.speedKmh)),
                    color = LoKeeColors.MintBright,
                    fontSize = 76.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "КМ/Ч  ·  ${if (state.heartRateBpm > 0) "${state.heartRateBpm} уд/мин" else "пульс —"}",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 15.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.SurfaceElevated)
                    .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                    .clickable { onAdjustSpeed(+0.5) },
                contentAlignment = Alignment.Center
            ) { Text("+", color = LoKeeColors.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.Bold) }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                presets.forEach { sp ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom)))
                            .luminousBorder(RoundedCornerShape(16.dp))
                            .clickable { onSetSpeed(sp) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (sp % 1.0 == 0.0) "${sp.toInt()} км/ч" else String.format(Locale.US, "%.1f км/ч", sp),
                            color = LoKeeColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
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
                            .clip(CircleShape)
                            .background(LoKeeColors.MintPill)
                            .clickable(onClick = onStart),
                        contentAlignment = Alignment.Center
                    ) { Text("Старт", color = LoKeeColors.OnMint, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(CircleShape)
                            .background(LoKeeColors.MintPill)
                            .clickable(onClick = onPauseResume),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.phase == WorkoutPhase.PAUSED) "Дальше" else "Пауза",
                            color = LoKeeColors.OnMint,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(CircleShape)
                            .background(LoKeeColors.Rose)
                            .clickable(onClick = onStop),
                        contentAlignment = Alignment.Center
                    ) { Text("Стоп", color = LoKeeColors.OnRose, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}
