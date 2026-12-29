package com.lokeepace.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.WorkoutPhase
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.components.LoKeeIconMark
import com.lokeepace.app.ui.theme.LoKeeColors

@Composable
fun WorkoutScreen(
    state: WorkoutState,
    activeIconStyle: AppIconStyle,
    onOpenBleSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartWorkout: (demo: Boolean) -> Unit,
    onPauseResume: () -> Unit,
    onStopWorkout: () -> Unit,
    onChangeSpeed: (Double) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand row
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LoKeeIconMark(style = activeIconStyle, size = 30.dp, animated = state.phase == WorkoutPhase.RUNNING)
                Text(
                    text = "LoKeePace",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = LoKeeColors.TextPrimary
                )
            }
        }

        // Top Floating Capsules: Treadmill switcher (left) + Watch HR & Settings (right)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Treadmill pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFF1D272B), Color(0xFF151C20)))
                        )
                        .border(1.dp, LoKeeColors.BorderHairline, RoundedCornerShape(26.dp))
                        .clickable { onOpenBleSheet() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.DirectionsRun,
                        contentDescription = null,
                        tint = LoKeeColors.Mint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = state.treadmillName,
                            color = LoKeeColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        if (state.treadmillConnected) LoKeeColors.Mint else LoKeeColors.TextSecondary,
                                        CircleShape
                                    )
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = state.protocolLabel,
                                color = LoKeeColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.width(10.dp))

                // Watch HR + Settings pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(26.dp))
                        .background(LoKeeColors.SurfaceElevated)
                        .border(1.dp, LoKeeColors.BorderHairline, RoundedCornerShape(26.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onOpenBleSheet, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.Watch,
                            contentDescription = "Трансляция пульса с часов",
                            tint = if (state.hrConnected) LoKeeColors.Coral else LoKeeColors.TextPrimary
                        )
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Настройки",
                            tint = LoKeeColors.TextPrimary
                        )
                    }
                }
            }
        }

        // Hero Quick Start OR Active Live Workout Card
        item {
            if (state.phase == WorkoutPhase.IDLE) {
                HeroQuickStartCard(
                    state = state,
                    onStartReal = { onStartWorkout(false) },
                    onStartDemo = { onStartWorkout(true) }
                )
            } else {
                ActiveWorkoutCard(
                    state = state,
                    onPauseResume = onPauseResume,
                    onStop = onStopWorkout,
                    onChangeSpeed = onChangeSpeed
                )
            }
        }

        // Health Connect sync status toast if present
        if (state.lastHealthSyncMessage != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(LoKeeColors.MintSoft)
                        .border(1.dp, LoKeeColors.Mint.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.lastHealthSyncMessage,
                        color = LoKeeColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Compact 2x3 Library Bento Grid (no stock photos)
        item {
            Text(
                text = "БИБЛИОТЕКА",
                color = LoKeeColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BentoTile(Icons.Rounded.School, "Обучение", "Техника шага", LoKeeColors.Mint, Modifier.weight(1f))
                    BentoTile(Icons.Rounded.Terrain, "Прогулки", "Режим 1–6 км/ч", LoKeeColors.Cyan, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BentoTile(Icons.Rounded.AutoAwesome, "Интервалы", "Бег 1–14 км/ч", LoKeeColors.Purple, Modifier.weight(1f))
                    BentoTile(Icons.Rounded.Headphones, "Музыка", "Ритм под темп", LoKeeColors.Coral, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BentoTile(Icons.Rounded.Explore, "Маршруты", "Виртуальные трассы", Color(0xFFFFB74D), Modifier.weight(1f))
                    BentoTile(Icons.Rounded.Info, "RFX T340F", "BLE-диагностика", Color(0xFFD7CCC8), Modifier.weight(1f), onClick = onOpenBleSheet)
                }
            }
        }
    }
}

@Composable
private fun HeroQuickStartCard(
    state: WorkoutState,
    onStartReal: () -> Unit,
    onStartDemo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(LoKeeColors.SurfaceCard)
            .border(1.dp, LoKeeColors.BorderHairline, RoundedCornerShape(26.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Сегодня · ${state.caloriesKcal} / 500 ккал",
                color = LoKeeColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = LoKeeColors.Coral)
        }

        LinearProgressIndicator(
            progress = { (state.caloriesKcal / 500f).coerceIn(0.06f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = LoKeeColors.Mint,
            trackColor = Color(0x26FFFFFF)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onStartReal,
                modifier = Modifier
                    .weight(1.45f)
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoKeeColors.Mint,
                    contentColor = Color(0xFF041A0D)
                )
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Быстрый старт", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }

            Button(
                onClick = onStartDemo,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoKeeColors.SurfaceElevated,
                    contentColor = LoKeeColors.TextPrimary
                )
            ) {
                Text("Демо Cloud", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ActiveWorkoutCard(
    state: WorkoutState,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    onChangeSpeed: (Double) -> Unit
) {
    val mm = state.elapsedSeconds / 60
    val ss = state.elapsedSeconds % 60
    val modeLabel = if (state.speedKmh >= 6.2) "Режим бега" else "Режим ходьбы"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF142520), LoKeeColors.SurfaceCard))
            )
            .border(1.dp, LoKeeColors.Mint.copy(alpha = 0.4f), RoundedCornerShape(26.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LoKeeIconMark(style = AppIconStyle.RUNNER_PULSE, size = 34.dp, animated = state.phase == WorkoutPhase.RUNNING)
                Column {
                    Text(
                        text = if (state.demoMode) "$modeLabel · Демо" else modeLabel,
                        color = LoKeeColors.Mint,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "%02d:%02d".format(mm, ss),
                        color = LoKeeColors.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = LoKeeColors.Coral, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.heartRateBpm > 0) "${state.heartRateBpm}" else "—",
                    color = LoKeeColors.Coral,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricBox("%.1f".format(state.speedKmh), "км/ч", LoKeeColors.Mint)
            MetricBox("${state.steps}", "шагов", LoKeeColors.Cyan)
            MetricBox("%.2f".format(state.distanceKm), "км", LoKeeColors.TextPrimary)
            MetricBox("${state.caloriesKcal}", "ккал", LoKeeColors.Coral)
        }

        // Speed stepper for RFX T340F (1–14 km/h, no incline)
        if (!state.demoMode && state.treadmillConnected) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Скорость RFX T340F (1–14 км/ч)", color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { onChangeSpeed((state.speedKmh - 0.5).coerceAtLeast(1.0)) },
                        modifier = Modifier
                            .size(36.dp)
                            .background(LoKeeColors.SurfaceElevated, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "-0.5", tint = LoKeeColors.TextPrimary)
                    }
                    IconButton(
                        onClick = { onChangeSpeed((state.speedKmh + 0.5).coerceAtMost(14.0)) },
                        modifier = Modifier
                            .size(36.dp)
                            .background(LoKeeColors.SurfaceElevated, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "+0.5", tint = LoKeeColors.Mint)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onPauseResume,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.SurfaceElevated)
            ) {
                Icon(
                    if (state.phase == WorkoutPhase.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null
                )
                Spacer(Modifier.width(6.dp))
                Text(if (state.phase == WorkoutPhase.PAUSED) "Продолжить" else "Пауза")
            }

            Button(
                onClick = onStop,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.Coral, contentColor = Color.White)
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Стоп и сохранить", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MetricBox(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Text(label, color = LoKeeColors.TextSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun BentoTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(LoKeeColors.SurfaceCard)
            .border(1.dp, LoKeeColors.BorderHairline, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        Column {
            Text(title, color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = LoKeeColors.TextSecondary, fontSize = 11.sp)
        }
    }
}
