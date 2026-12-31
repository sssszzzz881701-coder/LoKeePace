package com.lokeepace.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.lokeepace.app.model.RemoteUiMode
import com.lokeepace.app.model.TreadmillSpeedMode
import com.lokeepace.app.model.WorkoutPhase
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.linkHealthColor
import com.lokeepace.app.ui.theme.luminousBorder
import java.util.Locale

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
    healthAuthorized: Boolean = false,
    healthWriteEnabled: Boolean = true,
    onRequestHealthPermissions: () -> Unit = {},
    onEnterPip: () -> Unit = {},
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
    onOpenTipsFaq: () -> Unit = {}
) {
    val context = LocalContext.current
    val showStub: (String) -> Unit = remember(context) {
        { title ->
            Toast.makeText(context, "$title — скоро добавлено будет", Toast.LENGTH_SHORT).show()
        }
    }

    if (remoteUiMode == RemoteUiMode.FULLSCREEN_HUD) {
        FullscreenRemoteHud(
            state = state,
            onExit = { onSetRemoteMode(RemoteUiMode.NONE) },
            onEnterPip = onEnterPip,
            onStart = { onStartWorkout(!state.treadmillConnected) },
            onPauseResume = onPauseResume,
            onStop = onStopWorkout,
            onAdjustSpeed = onChangeSpeed,
            onSetSpeed = onSetSpeed,
            onToggleSpeedMode = onToggleSpeedMode
        )
        return
    }

    val bentoItems = remember {
        listOf(
            BentoItem("Обучение", "Скоро добавлено будет", Icons.Rounded.School, Color(0xFF5FE7A7)),
            BentoItem("Музыка", "Скоро добавлено будет", Icons.Rounded.Headphones, LoKeeColors.Pink),
            BentoItem("С тренером", "Скоро добавлено будет", Icons.Rounded.Sports, LoKeeColors.VioletBright),
            BentoItem("Прогулки", "Скоро добавлено будет", Icons.Rounded.Landscape, LoKeeColors.Sky),
            BentoItem("Маршруты", "Скоро добавлено будет", Icons.Rounded.Route, LoKeeColors.Amber),
            BentoItem("Советы", "Скоро добавлено будет", Icons.Rounded.AutoStories, LoKeeColors.WarmSand)
        )
    }

    val headerScrim = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xEE090C10),
                Color(0xD9090C10),
                Color(0x88090C10),
                Color(0x00090C10)
            )
        )
    }
    val rootModifier = if (state.phase == WorkoutPhase.RUNNING) {
        Modifier.fillMaxSize().keepScreenOn()
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = rootModifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 116.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

        if (remoteUiMode == RemoteUiMode.TOP_THIRD_DOCK) {
            item(key = "remote_dock") {
                TopThirdRemoteDock(
                    state = state,
                    onExpandFullscreen = { onSetRemoteMode(RemoteUiMode.FULLSCREEN_HUD) },
                    onEnterPip = onEnterPip,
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
                    treadmillConnected = state.treadmillConnected,
                    lastSyncMsg = state.lastHealthSyncMessage,
                    onQuickStart = { onStartWorkout(!state.treadmillConnected) },
                    onOpenFullscreen = { onSetRemoteMode(RemoteUiMode.FULLSCREEN_HUD) },
                    onEnterPip = onEnterPip,
                    onGoals = onOpenGoalSheet,
                    onCustom = onOpenCustomInterval
                )
            } else {
                LiveWorkoutHudCard(
                    state = state,
                    onPauseResume = onPauseResume,
                    onStop = onStopWorkout,
                    onChangeSpeed = onChangeSpeed,
                    onOpenFullscreen = { onSetRemoteMode(RemoteUiMode.FULLSCREEN_HUD) },
                    onEnterPip = onEnterPip
                )
            }
        }

        if (!healthAuthorized) {
            item(key = "health_connect_chip") {
                val chipShape = remember { RoundedCornerShape(16.dp) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(chipShape)
                        .background(LoKeeColors.SurfaceCard)
                        .luminousBorder(chipShape, topColor = Color(0x28FFFFFF))
                        .clickable { onRequestHealthPermissions() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = LoKeeColors.Coral,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Google Здоровье · только запись",
                            color = LoKeeColors.TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Выдать →",
                        color = LoKeeColors.MintBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        item(key = "library_header") {
            Text(
                text = "РАЗДЕЛЫ · СКОРО",
                color = LoKeeColors.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                modifier = Modifier.padding(top = 2.dp, start = 2.dp)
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
                    onClick = { showStub(left.title) }
                )
                BentoTile(
                    item = right,
                    modifier = Modifier.weight(1f),
                    onClick = { showStub(right.title) }
                )
            }
        }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(headerScrim)
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
        ) {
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
    }
}

@Composable
private fun HeroQuickStartCard(
    todayKcal: Int,
    goalKcal: Int,
    treadmillConnected: Boolean,
    lastSyncMsg: String?,
    onQuickStart: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onGoals: () -> Unit,
    onCustom: () -> Unit
) {
    val cardShape = remember { RoundedCornerShape(26.dp) }
    val heroBrush = remember {
        Brush.verticalGradient(listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceHeroBottom))
    }
    val progressBrush = remember {
        Brush.horizontalGradient(listOf(LoKeeColors.Mint, LoKeeColors.MintBright))
    }
    val progress = (todayKcal.toFloat() / goalKcal.toFloat().coerceAtLeast(1f)).coerceIn(0.06f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(heroBrush)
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
                fontSize = 15.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.Flame.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = LoKeeColors.Flame,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(CircleShape)
                .background(LoKeeColors.TrackDark)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(progressBrush)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val startBtnShape = remember { RoundedCornerShape(18.dp) }
            val startSmokeBorder = remember {
                Brush.linearGradient(
                    listOf(
                        LoKeeColors.MintBright.copy(alpha = 0.85f),
                        LoKeeColors.Cyan.copy(alpha = 0.65f),
                        Color(0x99B794F6),
                        Color(0x88F48FB1),
                        LoKeeColors.MintBright.copy(alpha = 0.78f)
                    )
                )
            }
            val startSmokeFill = remember {
                Brush.linearGradient(
                    listOf(
                        LoKeeColors.Mint,
                        Color(0xFF42E0A8),
                        Color(0xFF56D9BE)
                    )
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(startBtnShape)
                    .background(startSmokeFill)
                    .border(1.5.dp, startSmokeBorder, startBtnShape)
                    .clickable { onQuickStart() }
                    .padding(horizontal = 10.dp),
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
                    if (treadmillConnected) {
                        Text(
                            text = "Быстрый старт",
                            softWrap = false,
                            color = LoKeeColors.MintInk,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "Демо-старт",
                                softWrap = false,
                                color = LoKeeColors.MintInk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "без дорожки",
                                softWrap = false,
                                color = LoKeeColors.MintInk.copy(alpha = 0.78f),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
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

        // Quick 1-tap Fullscreen & PiP launchers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompactModePill(
                label = "Полный экран",
                icon = Icons.Rounded.Fullscreen,
                tint = LoKeeColors.MintBright,
                modifier = Modifier.weight(1f),
                onClick = onOpenFullscreen
            )
            CompactModePill(
                label = "Окно (PiP)",
                icon = Icons.Rounded.PictureInPictureAlt,
                tint = LoKeeColors.Sky,
                modifier = Modifier.weight(1f),
                onClick = onEnterPip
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
private fun CompactModePill(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(LoKeeColors.SurfaceElevated)
            .luminousBorder(shape, topColor = Color(0x30FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = LoKeeColors.TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroSquareAction(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(16.dp) }
    Column(
        modifier = Modifier
            .width(64.dp)
            .height(54.dp)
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
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun HealthConnectStatusCard(
    authorized: Boolean,
    writeEnabled: Boolean,
    lastSyncMsg: String?,
    onConnect: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val shape = remember { RoundedCornerShape(22.dp) }
    val cardBrush = remember {
        Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom))
    }
    val isReady = authorized && writeEnabled
    val statusColor = when {
        isReady -> LoKeeColors.Mint
        authorized -> LoKeeColors.Amber
        else -> LoKeeColors.Coral
    }
    val statusLabel = when {
        isReady -> "Подключено · автозапись"
        authorized -> "Запись выключена в настройках"
        else -> "Нужны разрешения на запись"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBrush)
            .luminousBorder(shape, topColor = Color(0x2EFFFFFF))
            .clickable { if (!authorized) onConnect() else onOpenSettings() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(LoKeeColors.Coral.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = LoKeeColors.Coral,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Google Здоровье",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
            }
            Text(
                text = "Шаги · Пульс · Дистанция · Скорость",
                color = LoKeeColors.TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (!lastSyncMsg.isNullOrBlank()) lastSyncMsg else statusLabel,
                color = statusColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!authorized) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(LoKeeColors.MintPill)
                    .clickable(onClick = onConnect)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Выдать",
                    color = LoKeeColors.OnMint,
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
private fun BentoTile(
    item: BentoItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(20.dp) }
    val cardBrush = remember {
        Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom))
    }
    Row(
        modifier = modifier
            .height(80.dp)
            .clip(shape)
            .background(cardBrush)
            .luminousBorder(shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(item.tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = item.tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.title,
                color = LoKeeColors.TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                color = LoKeeColors.TextSecondary,
                fontSize = 10.5.sp,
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
    onChangeSpeed: (Double) -> Unit,
    onOpenFullscreen: () -> Unit,
    onEnterPip: () -> Unit
) {
    val shape = remember { RoundedCornerShape(26.dp) }
    val heroBrush = remember {
        Brush.verticalGradient(listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceHeroBottom))
    }
    val mins = state.elapsedSeconds / 60
    val secs = state.elapsedSeconds % 60

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(heroBrush)
            .luminousBorder(shape, topColor = LoKeeColors.Mint.copy(alpha = 0.55f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.demoMode) "ДЕМО · БЕЗ ДОРОЖКИ" else "АКТИВНАЯ ТРЕНИРОВКА",
                color = LoKeeColors.Mint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "%02d:%02d".format(mins, secs),
                color = LoKeeColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricMini("Скорость", String.format(Locale.US, "%.1f км/ч", state.speedKmh), LoKeeColors.Mint)
            MetricMini("Шаги", "${state.steps}", LoKeeColors.Cyan)
            MetricMini("Пульс", if (state.heartRateBpm > 0) "${state.heartRateBpm}" else "—", LoKeeColors.Coral)
            MetricMini("Дистанция", String.format(Locale.US, "%.2f км", state.distanceKm), LoKeeColors.VioletBright)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onChangeSpeed(-0.5) },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.SurfaceElevated)
            ) {
                Text(
                    text = "−0.5 км/ч",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Button(
                onClick = { onChangeSpeed(+0.5) },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.SurfaceElevated)
            ) {
                Text(
                    text = "+0.5 км/ч",
                    color = LoKeeColors.Mint,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPauseResume,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoKeeColors.SurfaceElevated,
                    contentColor = LoKeeColors.TextPrimary
                )
            ) {
                Icon(
                    imageVector = if (state.phase == WorkoutPhase.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (state.phase == WorkoutPhase.PAUSED) "Дальше" else "Пауза",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Button(
                onClick = onStop,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoKeeColors.Rose,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Стоп",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompactModePill(
                label = "Весь экран",
                icon = Icons.Rounded.Fullscreen,
                tint = LoKeeColors.MintBright,
                modifier = Modifier.weight(1f),
                onClick = onOpenFullscreen
            )
            CompactModePill(
                label = "Окно (PiP)",
                icon = Icons.Rounded.PictureInPictureAlt,
                tint = LoKeeColors.Sky,
                modifier = Modifier.weight(1f),
                onClick = onEnterPip
            )
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, color = LoKeeColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
        Text(value, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun TopThirdRemoteDock(
    state: WorkoutState,
    onExpandFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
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
    val shape = remember { RoundedCornerShape(24.dp) }
    val heroBrush = remember {
        Brush.verticalGradient(listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceHeroBottom))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(heroBrush)
            .luminousBorder(shape, topColor = Color(0x455FE7A7))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(linkHealthColor(state.connectionStatus.treadmill.health))
                )
                Text(
                    text = "Пульт · ${state.speedMode.label}",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onToggleSpeedMode)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "PiP",
                    color = LoKeeColors.Sky,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clickable(onClick = onEnterPip)
                )
                Text(
                    text = "Экран",
                    color = LoKeeColors.MintBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clickable(onClick = onExpandFullscreen)
                )
                Text(
                    text = "Скрыть",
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
                val presetShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(presetShape)
                        .background(LoKeeColors.SurfaceCard)
                        .luminousBorder(presetShape)
                        .clickable { onSetSpeed(sp) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (sp % 1.0 == 0.0) "${sp.toInt()}" else String.format(Locale.US, "%.1f", sp),
                        color = LoKeeColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1.35f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) LoKeeColors.Rose else LoKeeColors.MintPill)
                    .clickable { if (isActive) onStop() else onStart() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isActive) "Стоп" else if (state.treadmillConnected) "Старт" else "Демо",
                    color = if (isActive) LoKeeColors.OnRose else LoKeeColors.OnMint,
                    fontSize = 12.5.sp,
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
    onEnterPip: () -> Unit,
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
    val presetBrush = remember {
        Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom))
    }
    val presetShape = remember { RoundedCornerShape(16.dp) }
    val mins = state.elapsedSeconds / 60
    val secs = state.elapsedSeconds % 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LoKeeColors.BgPureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .keepScreenOn()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(linkHealthColor(state.connectionStatus.treadmill.health))
                )
                Text(
                    text = "${state.connectionStatus.treadmill.label} · ${state.speedMode.label}",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onToggleSpeedMode)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LoKeeColors.SurfaceElevated)
                        .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                        .clickable(onClick = onEnterPip)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "PiP",
                        color = LoKeeColors.Sky,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LoKeeColors.SurfaceElevated)
                        .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                        .clickable(onClick = onExit)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Свернуть",
                        color = LoKeeColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(LoKeeColors.SurfaceElevated)
                        .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                        .clickable { onAdjustSpeed(-0.5) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("−", color = LoKeeColors.TextPrimary, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%.1f", state.targetSpeedKmh.coerceAtLeast(state.speedKmh)),
                        color = LoKeeColors.MintBright,
                        fontSize = 68.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = "КМ/Ч  ·  ${if (state.heartRateBpm > 0) "♥ ${state.heartRateBpm}" else "♥ —"}",
                        color = LoKeeColors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(LoKeeColors.SurfaceElevated)
                        .luminousBorder(CircleShape, topColor = Color(0x40FFFFFF))
                        .clickable { onAdjustSpeed(+0.5) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", color = LoKeeColors.TextPrimary, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(LoKeeColors.SurfaceCard)
                    .luminousBorder(RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMini("Время", "%02d:%02d".format(mins, secs), LoKeeColors.TextPrimary)
                MetricMini("Дистанция", String.format(Locale.US, "%.2f км", state.distanceKm), LoKeeColors.VioletBright)
                MetricMini("Шаги", "${state.steps}", LoKeeColors.Cyan)
                MetricMini("Ккал", "${state.caloriesKcal}", LoKeeColors.Flame)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { sp ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(presetShape)
                            .background(presetBrush)
                            .luminousBorder(presetShape)
                            .clickable { onSetSpeed(sp) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (sp % 1.0 == 0.0) "${sp.toInt()}" else String.format(Locale.US, "%.1f", sp),
                            color = LoKeeColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "км/ч",
                            color = LoKeeColors.TextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isActive) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(CircleShape)
                            .background(LoKeeColors.MintPill)
                            .clickable(onClick = onStart),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.treadmillConnected) "Старт" else "Демо-старт (без дорожки)",
                            color = LoKeeColors.OnMint,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(CircleShape)
                            .background(LoKeeColors.MintPill)
                            .clickable(onClick = onPauseResume),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.phase == WorkoutPhase.PAUSED) "Дальше" else "Пауза",
                            color = LoKeeColors.OnMint,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(CircleShape)
                            .background(LoKeeColors.Rose)
                            .clickable(onClick = onStop),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Стоп",
                            color = LoKeeColors.OnRose,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
