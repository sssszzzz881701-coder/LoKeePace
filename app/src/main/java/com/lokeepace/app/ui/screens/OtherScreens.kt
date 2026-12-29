package com.lokeepace.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.theme.LoKeeColors

private data class PlanItem(val title: String, val meta: String, val accent: Color, val active: Boolean = false)

@Composable
fun PlansScreen() {
    val plans = listOf(
        PlanItem("Прогулка для похудения", "28 дней · 1–6 км/ч · Новичок", LoKeeColors.Mint, active = true),
        PlanItem("Старт для новичков", "20 дней · Новичок", LoKeeColors.Cyan),
        PlanItem("Бег для выносливости", "24 дня · Средний", LoKeeColors.Coral),
        PlanItem("План 5K на дорожке", "24 дня · Средний", LoKeeColors.Purple),
        PlanItem("План 10K", "28 дней · Продвинутый", LoKeeColors.Mint)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Планы тренировок", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = LoKeeColors.TextPrimary)
        }
        items(plans) { plan ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(LoKeeColors.SurfaceCard)
                    .border(1.dp, LoKeeColors.BorderHairline, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(plan.title, color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(plan.meta, color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (plan.active) LoKeeColors.Mint else LoKeeColors.SurfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (plan.active) "Активен" else "Начать",
                        color = if (plan.active) Color(0xFF041A0D) else LoKeeColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ChallengesScreen() {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Соревнования", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = LoKeeColors.TextPrimary)
            Text("Сезон Зима 2026–2027", fontSize = 13.sp, color = LoKeeColors.TextSecondary)
        }
        item {
            ChallengeCard("Новогодний вызов", "Цель: 7, 15 или 20 дней активности", LoKeeColors.Mint)
        }
        item {
            ChallengeCard("100 000 шагов на RFX T340F", "Личный челлендж · синхронизация с Health Connect", LoKeeColors.Coral)
        }
    }
}

@Composable
private fun ChallengeCard(title: String, subtitle: String, accent: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(LoKeeColors.SurfaceCard)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = LoKeeColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = LoKeeColors.TextSecondary, fontSize = 13.sp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(accent)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Присоединиться", color = Color(0xFF041A0D), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        }
    }
}

@Composable
fun StatsScreen(state: WorkoutState) {
    val steps = state.steps.coerceAtLeast(0)
    val kcal = state.caloriesKcal.coerceAtLeast(0)
    val mins = (state.elapsedSeconds / 60).toInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Статистика", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = LoKeeColors.TextPrimary)
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(LoKeeColors.SurfaceCard)
                    .border(1.dp, LoKeeColors.BorderHairline, RoundedCornerShape(26.dp))
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Canvas(modifier = Modifier.size(120.dp)) {
                    val stroke = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                    val pads = listOf(8.dp.toPx(), 23.dp.toPx(), 38.dp.toPx())
                    val colors = listOf(LoKeeColors.Coral, LoKeeColors.Mint, LoKeeColors.Cyan)
                    val sweeps = listOf(
                        (kcal / 500f).coerceIn(0.15f, 1f) * 360f,
                        (steps / 8000f).coerceIn(0.15f, 1f) * 360f,
                        (mins / 30f).coerceIn(0.15f, 1f) * 360f
                    )
                    pads.forEachIndexed { idx, pad ->
                        val s = Size(size.width - pad * 2, size.height - pad * 2)
                        drawArc(colors[idx].copy(alpha = 0.18f), 0f, 360f, false, Offset(pad, pad), s, style = stroke)
                        drawArc(colors[idx], -90f, sweeps[idx], false, Offset(pad, pad), s, style = stroke)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RingRow("Калории", "$kcal / 500 ккал", LoKeeColors.Coral)
                    RingRow("Шаги", "$steps / 8 000", LoKeeColors.Mint)
                    RingRow("Время", "$mins / 30 мин", LoKeeColors.Cyan)
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(LoKeeColors.SurfaceCard)
                    .border(1.dp, LoKeeColors.BorderHairline, RoundedCornerShape(24.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Health Connect", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    text = state.lastHealthSyncMessage ?: "После завершения тренировки шаги, дистанция, скорость и пульс автоматически запишутся в Health Connect.",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun RingRow(title: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).background(color, RoundedCornerShape(99.dp)))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, color = LoKeeColors.TextSecondary, fontSize = 11.sp)
            Text(value, color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}
