package com.lokeepace.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.ConnectionStatusState
import com.lokeepace.app.model.GoalType
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder
import java.util.Locale

@Composable
fun ChallengesScreen(
    connectionStatus: ConnectionStatusState,
    todayKcal: Int,
    dailyKcalGoal: Int,
    lubeHours: Double,
    onQuickGoal: (GoalType, Double) -> Unit,
    onOpenTipsFaq: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopHeaderBar(
            title = "Цели",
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
            item {
                val shape = RoundedCornerShape(22.dp)
                val p = (todayKcal.toFloat() / dailyKcalGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(LoKeeColors.SurfaceCard)
                        .luminousBorder(shape, topColor = LoKeeColors.Mint.copy(alpha = 0.45f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Дневная цель", color = LoKeeColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("$todayKcal из $dailyKcalGoal ккал", color = LoKeeColors.Mint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(
                        progress = { p },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = LoKeeColors.Mint,
                        trackColor = LoKeeColors.TrackDark
                    )
                }
            }

            item {
                Text("Быстрый старт по цели", color = LoKeeColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GoalCard("20 минут ходьбы или бега", "Время • с мягким замедлением", LoKeeColors.Mint) {
                        onQuickGoal(GoalType.TIME, 20.0)
                    }
                    GoalCard("3 километра", "Дистанция • для стабильного темпа", LoKeeColors.Sky) {
                        onQuickGoal(GoalType.DISTANCE, 3.0)
                    }
                    GoalCard("250 килокалорий", "Энергия • по реальной нагрузке", LoKeeColors.Coral) {
                        onQuickGoal(GoalType.CALORIES, 250.0)
                    }
                    GoalCard("3 000 шагов", "Шаги • идеально для 1–6 км/ч", LoKeeColors.Violet) {
                        onQuickGoal(GoalType.STEPS, 3000.0)
                    }
                }
            }

            item {
                val warn = lubeHours >= 18.0
                val shape = RoundedCornerShape(20.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(LoKeeColors.SurfaceCard)
                        .luminousBorder(shape, topColor = if (warn) LoKeeColors.Amber else LoKeeColors.BorderTopSpecular)
                        .clickable(onClick = onOpenTipsFaq)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.Build,
                        contentDescription = null,
                        tint = if (warn) LoKeeColors.Amber else LoKeeColors.Mint,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Смазка полотна RFX T340F",
                            color = LoKeeColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Наработано ${String.format(Locale.US, "%.1f", lubeHours)} ч из 20 ч до обслуживания",
                            color = if (warn) LoKeeColors.Amber else LoKeeColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalCard(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LoKeeColors.SurfaceCard)
            .luminousBorder(shape, topColor = accent.copy(alpha = 0.4f))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Rounded.Flag, null, tint = accent, modifier = Modifier.size(22.dp))
        Column {
            Text(title, color = LoKeeColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = LoKeeColors.TextSecondary, fontSize = 12.sp)
        }
    }
}
