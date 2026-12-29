package com.lokeepace.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.ConnectionStatusState
import com.lokeepace.app.model.WeeklyDayPoint
import com.lokeepace.app.model.WorkoutSessionRecord
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    connectionStatus: ConnectionStatusState,
    weekPoints: List<WeeklyDayPoint>,
    recentSessions: List<WorkoutSessionRecord>,
    sourceLabel: String,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val metrics = listOf("Ккал", "Шаги", "Км", "Мин")
    var selectedMetric by remember { mutableIntStateOf(0) }
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }

    val values = weekPoints.map {
        when (selectedMetric) {
            0 -> it.kcal.toDouble()
            1 -> it.steps.toDouble()
            2 -> it.distanceKm
            else -> it.minutes.toDouble()
        }
    }
    val maxVal = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
    val accent = when (selectedMetric) {
        0 -> LoKeeColors.CoralBar
        1 -> LoKeeColors.MintEmerald
        2 -> LoKeeColors.SkyRing
        else -> LoKeeColors.Rose
    }
    val activeInk = when (selectedMetric) {
        0 -> LoKeeColors.OnCoral
        1 -> LoKeeColors.OnMint
        2 -> LoKeeColors.OnSky
        else -> LoKeeColors.OnRose
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopHeaderBar(
            title = "Статистика",
            connectionStatus = connectionStatus,
            onOpenBle = {},
            onOpenLogs = onOpenLogs,
            onOpenSettings = onOpenSettings,
            showDeviceStatus = false
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Metric selector with WCAG AA dark ink on bright active pill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    metrics.forEachIndexed { idx, label ->
                        val active = idx == selectedMetric
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(19.dp))
                                .background(if (active) accent else LoKeeColors.SurfaceCard)
                                .clickable {
                                    selectedMetric = idx
                                    selectedDayIndex = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) activeInk else LoKeeColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Interactive weekly chart card
            item {
                val shape = RoundedCornerShape(22.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(LoKeeColors.SurfaceCard)
                        .luminousBorder(shape, topColor = accent.copy(alpha = 0.45f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("За эту неделю", color = LoKeeColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(sourceLabel, color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                    }

                    val tapped = selectedDayIndex?.let { weekPoints.getOrNull(it) }
                    if (tapped != null) {
                        Text(
                            text = "${tapped.dayLabel}: ${tapped.kcal} ккал • ${tapped.steps} шагов • ${String.format(Locale.US, "%.2f", tapped.distanceKm)} км • ${tapped.minutes} мин",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        weekPoints.forEachIndexed { idx, point ->
                            val frac = (values[idx] / maxVal).toFloat().coerceIn(0.04f, 1f)
                            val isSelected = idx == selectedDayIndex
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { selectedDayIndex = if (isSelected) null else idx },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                        .fillMaxHeight(frac * 0.80f)
                                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                        .background(if (isSelected) accent else accent.copy(alpha = 0.65f))
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = point.dayLabel,
                                    color = if (isSelected) LoKeeColors.TextPrimary else LoKeeColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text("Последние тренировки", color = LoKeeColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            if (recentSessions.isEmpty()) {
                item {
                    Text(
                        text = "История пока пуста. Запусти первую тренировку или DEMO, чтобы увидеть записи здесь.",
                        color = LoKeeColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                items(recentSessions, key = { it.id }) { s ->
                    val shape = RoundedCornerShape(18.dp)
                    val dateStr = remember(s.startedAtEpochMs) {
                        SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(s.startedAtEpochMs))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(LoKeeColors.SurfaceCard)
                            .luminousBorder(shape)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = s.title,
                                    color = LoKeeColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (s.isDemo) {
                                    Text(
                                        text = "DEMO",
                                        color = LoKeeColors.OnSky,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(LoKeeColors.Sky)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "$dateStr • ${s.durationSec / 60} мин • ${String.format(Locale.US, "%.2f", s.distanceKm)} км • ${s.caloriesKcal} ккал",
                                color = LoKeeColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        if (s.avgHeartRateBpm > 0) {
                            Text(
                                text = "${s.avgHeartRateBpm} ♥",
                                color = LoKeeColors.Rose,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
