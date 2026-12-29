package com.lokeepace.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.WeeklyDayPoint
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StatsScreen(
    state: WorkoutState,
    activeIconStyle: AppIconStyle,
    todayTotals: WeeklyDayPoint = WeeklyDayPoint("Сегодня", 0, 0, 0.0, 0),
    dailyKcalGoal: Int = 500,
    onOpenBleSheet: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val todayKcal = todayTotals.kcal + state.caloriesKcal
    val todaySteps = todayTotals.steps + state.steps
    val todayMin = todayTotals.minutes + (state.elapsedSeconds / 60).toInt()

    var chartMode by remember { mutableIntStateOf(0) } // 0=Ккал, 1=Шаги, 2=Мин

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "stats_top_header") {
            TopHeaderBar(
                state = state,
                activeIconStyle = activeIconStyle,
                showLargeBrand = false,
                onOpenBleSheet = onOpenBleSheet,
                onOpenSettings = onOpenSettings
            )
        }

        item(key = "stats_title") {
            Text(
                text = "Статистика",
                color = LoKeeColors.TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            )
        }

        item(key = "stats_rings") {
            ActivityRingsCard(
                kcal = todayKcal,
                steps = todaySteps,
                minutes = todayMin
            )
        }

        item(key = "stats_weekly") {
            WeeklyBarChartCard(
                selectedMode = chartMode,
                onSelectMode = { chartMode = it },
                todayKcal = todayKcal,
                todaySteps = todaySteps,
                todayMin = todayMin
            )
        }

        item(key = "stats_nutrition") {
            NutritionCard(burnedKcal = todayKcal)
        }
    }
}

@Composable
private fun ActivityRingsCard(
    kcal: Int,
    steps: Int,
    minutes: Int
) {
    val shape = RoundedCornerShape(26.dp)
    val kcalFrac = (kcal / 500f).coerceIn(0.08f, 1f)
    val stepsFrac = (steps / 8000f).coerceIn(0.08f, 1f)
    val minFrac = (minutes / 30f).coerceIn(0.08f, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom))
            )
            .luminousBorder(shape)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Canvas(modifier = Modifier.size(144.dp)) {
            val rings = listOf(
                Triple(LoKeeColors.Coral, kcalFrac, 0.dp.toPx()),
                Triple(LoKeeColors.MintEmerald, stepsFrac, 20.dp.toPx()),
                Triple(LoKeeColors.SkyRing, minFrac, 40.dp.toPx())
            )
            val strokePx = 13.dp.toPx()
            val glowStrokePx = 20.dp.toPx()

            rings.forEach { (color, frac, inset) ->
                val pad = strokePx / 2f + inset
                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                val topLeft = Offset(pad, pad)
                val sweep = 360f * frac

                drawArc(
                    color = color.copy(alpha = 0.16f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokePx, cap = StrokeCap.Round)
                )
                drawArc(
                    color = color.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(glowStrokePx, cap = StrokeCap.Round)
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokePx, cap = StrokeCap.Round)
                )
                // Specular bright dot at leading cap
                val endRad = Math.toRadians((-90f + sweep).toDouble())
                val r = arcSize.width / 2f
                val cx = topLeft.x + r + (r * cos(endRad)).toFloat()
                val cy = topLeft.y + r + (r * sin(endRad)).toFloat()
                drawCircle(color = Color.White.copy(alpha = 0.65f), radius = 3.dp.toPx(), center = Offset(cx, cy))
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RingMetricRow("Калории", "$kcal", "/ 500 ккал", LoKeeColors.Coral, kcalFrac)
            RingMetricRow("Шаги", "%,d".format(steps).replace(',', ' '), "/ 8 000", LoKeeColors.MintEmerald, stepsFrac)
            RingMetricRow("Время", "$minutes", "/ 30 мин", LoKeeColors.SkyRing, minFrac)
        }
    }
}

@Composable
private fun RingMetricRow(
    label: String,
    value: String,
    goal: String,
    color: Color,
    fraction: Float
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Text(label, color = LoKeeColors.TextSecondary, fontSize = 12.sp)
            }
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(LoKeeColors.TrackDark)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)) {
                    append("$value ")
                }
                withStyle(SpanStyle(color = LoKeeColors.TextSecondary, fontWeight = FontWeight.Normal, fontSize = 12.sp)) {
                    append(goal)
                }
            }
        )
    }
}

@Composable
private fun WeeklyBarChartCard(
    selectedMode: Int,
    onSelectMode: (Int) -> Unit,
    todayKcal: Int,
    todaySteps: Int,
    todayMin: Int
) {
    val shape = RoundedCornerShape(26.dp)
    val tabs = listOf("Ккал", "Шаги", "Мин")
    val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    val fractions = when (selectedMode) {
        0 -> listOf(0.55f, 0.70f, 0.82f, 0.50f, 0.44f, 0.36f, 0.72f)
        1 -> listOf(0.62f, 0.78f, 0.90f, 0.58f, 0.48f, 0.42f, 0.75f)
        else -> listOf(0.50f, 0.65f, 0.85f, 0.52f, 0.47f, 0.38f, 0.68f)
    }
    val activeColor = when (selectedMode) {
        0 -> LoKeeColors.CoralBar
        1 -> LoKeeColors.MintEmerald
        else -> LoKeeColors.SkyRing
    }
    val tooltipText = when (selectedMode) {
        0 -> "$todayKcal ккал"
        1 -> "%,d ш".format(todaySteps).replace(',', ' ')
        else -> "$todayMin мин"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom))
            )
            .luminousBorder(shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("За эту неделю", color = LoKeeColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF282A2E))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val active = idx == selectedMode
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) activeColor else Color.Transparent)
                            .clickable { onSelectMode(idx) }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else LoKeeColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(132.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val targetY = size.height * 0.16f
                drawLine(
                    color = Color(0x30FFFFFF),
                    start = Offset(28.dp.toPx(), targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                val barCount = days.size
                val slotW = size.width / barCount
                val barW = 16.dp.toPx()
                val topPad = 14.dp.toPx()
                val barMaxH = size.height - topPad - 6.dp.toPx()
                val grad = Brush.verticalGradient(listOf(activeColor.copy(alpha = 0.95f), activeColor))

                fractions.forEachIndexed { i, frac ->
                    val x = slotW * i + (slotW - barW) / 2f
                    // Track pill
                    drawRoundRect(
                        color = Color(0xFF282A2E),
                        topLeft = Offset(x, topPad),
                        size = Size(barW, barMaxH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                    // Filled gradient pill
                    val fillH = (barMaxH * frac).coerceAtLeast(barW)
                    val y = topPad + (barMaxH - fillH)
                    drawRoundRect(
                        brush = grad,
                        topLeft = Offset(x, y),
                        size = Size(barW, fillH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            Text(
                text = if (selectedMode == 0) "500" else if (selectedMode == 1) "8k" else "30",
                color = LoKeeColors.TextSecondary,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(top = 12.dp)
            )

            // Floating tooltip centered above Пт (index 4 of 7)
            val slotW = maxWidth / 7
            val tipOffsetX = (slotW * 4 - 20.dp).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .offset(x = tipOffsetX, y = 24.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2B2D32))
                    .luminousBorder(RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(tooltipText, color = LoKeeColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { day ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(day, color = LoKeeColors.TextSecondary, fontSize = 11.5.sp)
                }
            }
        }
    }
}

@Composable
private fun NutritionCard(burnedKcal: Int) {
    val shape = RoundedCornerShape(22.dp)
    val squircle = RoundedCornerShape(13.dp)
    val remaining = (2433 + burnedKcal)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom))
            )
            .luminousBorder(shape)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(squircle)
                .background(Color(0xFF1B3B2B))
                .luminousBorder(squircle, topColor = Color(0x662D8157)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Eco,
                contentDescription = "Питание",
                tint = LoKeeColors.MintBright,
                modifier = Modifier.size(24.dp)
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Питание", color = LoKeeColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Съедено 0 · Сожжено $burnedKcal ккал",
                color = LoKeeColors.TextSecondary,
                fontSize = 12.sp
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "%,d".format(remaining).replace(',', ' '),
                color = LoKeeColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text("остаток ккал", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
        }
    }
}
