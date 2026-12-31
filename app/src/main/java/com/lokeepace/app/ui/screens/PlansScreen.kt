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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.IntervalBlock
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

private data class TrainingPlan(
    val id: String,
    val title: String,
    val daysLabel: String,
    val level: String,
    val icon: ImageVector,
    val accent: Color,
    val active: Boolean = false,
    val completedDays: Int = 0,
    val totalDays: Int = 24
)

@Composable
fun PlansScreen(
    state: WorkoutState,
    activeIconStyle: AppIconStyle,
    onStartBlocks: (String, List<IntervalBlock>) -> Unit = { _, _ -> },
    onOpenBleSheet: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val filters = listOf("Все", "Новичок", "Средний", "Продвинутый")
    var selectedFilter by remember { mutableStateOf("Все") }

    val allPlans = remember {
        listOf(
            TrainingPlan("walk_loss", "Прогулка для похудения", "28 дней", "Новичок", Icons.Rounded.DirectionsWalk, Color(0xFF28EAAC), active = false, completedDays = 0, totalDays = 28),
            TrainingPlan("beginner", "Старт для новичков", "20 дней", "Новичок", Icons.Rounded.Bolt, Color(0xFF5ABCFB), totalDays = 20),
            TrainingPlan("run_loss", "Бег для похудения", "24 дня", "Средний", Icons.Rounded.LocalFireDepartment, Color(0xFFFCA049), totalDays = 24),
            TrainingPlan("hill_walk", "Ходьба в гору", "24 дня", "Новичок", Icons.Rounded.Terrain, Color(0xFFA46BFA), totalDays = 24),
            TrainingPlan("plan_5k", "План 5K", "24 дня", "Средний", Icons.Rounded.Timer, Color(0xFFFD619D), totalDays = 24),
            TrainingPlan("plan_10k", "План 10K", "24 дня", "Продвинутый", Icons.Rounded.WorkspacePremium, Color(0xFF3EE39D), totalDays = 24)
        )
    }

    val visiblePlans = remember(selectedFilter) {
        if (selectedFilter == "Все") allPlans else allPlans.filter { it.level == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "plans_top_header") {
            TopHeaderBar(
                state = state,
                activeIconStyle = activeIconStyle,
                showLargeBrand = false,
                showChevron = true,
                showDeviceStatus = false,
                onOpenBleSheet = onOpenBleSheet,
                onOpenSettings = onOpenSettings
            )
        }

        item(key = "plans_title") {
            Column(modifier = Modifier.padding(top = 4.dp)) {
                Text("LoKeePace", color = LoKeeColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Планы тренировок",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                )
            }
        }

        item(key = "plans_filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(filters, key = { it }) { filter ->
                    val active = filter == selectedFilter
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(if (active) LoKeeColors.MintPill else LoKeeColors.SurfaceCard)
                            .then(if (!active) Modifier.luminousBorder(CircleShape) else Modifier)
                            .clickable { selectedFilter = filter }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter,
                            color = if (active) LoKeeColors.MintInk else LoKeeColors.TextSecondary,
                            fontSize = 13.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        items(visiblePlans, key = { it.id }) { plan ->
            PlanCard(
                plan = plan,
                onClick = {
                    val blocks = when (plan.id) {
                        "walk_loss" -> listOf(IntervalBlock("Разминка", 180, 3.0), IntervalBlock("Бодрая ходьба", 600, 4.8), IntervalBlock("Заминка", 180, 2.5))
                        "beginner" -> listOf(IntervalBlock("Разогрев", 180, 3.0), IntervalBlock("Лёгкий шаг", 480, 4.2), IntervalBlock("Заминка", 120, 2.5))
                        "run_loss" -> listOf(IntervalBlock("Разминка", 180, 3.5), IntervalBlock("Жиросжигание", 600, 5.5), IntervalBlock("Заминка", 180, 3.0))
                        "hill_walk" -> listOf(IntervalBlock("Ровный шаг", 240, 3.5), IntervalBlock("Силовой темп", 480, 5.2), IntervalBlock("Заминка", 180, 2.5))
                        "plan_5k" -> listOf(IntervalBlock("Разминка", 240, 4.0), IntervalBlock("Темповый бег", 900, 7.0), IntervalBlock("Заминка", 180, 3.5))
                        else -> listOf(IntervalBlock("Разминка", 300, 4.5), IntervalBlock("Длительный темп", 1200, 8.0), IntervalBlock("Заминка", 240, 3.5))
                    }
                    onStartBlocks(plan.title, blocks)
                }
            )
        }
    }
}

@Composable
private fun PlanCard(
    plan: TrainingPlan,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val squircle = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom))
            )
            .luminousBorder(
                shape = shape,
                topColor = if (plan.active) plan.accent.copy(alpha = 0.42f) else LoKeeColors.BorderTopSpecular
            )
            .clickable { onClick() }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(plan.accent.copy(alpha = 0.35f), Color.Transparent)
                            ),
                            radius = size.minDimension * 0.85f
                        )
                    }
                    .clip(squircle)
                    .background(plan.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = plan.icon,
                    contentDescription = plan.title,
                    tint = Color(0xFF0A1412),
                    modifier = Modifier.size(25.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = plan.title,
                    color = LoKeeColors.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${plan.daysLabel} · ${plan.level}",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }

            if (plan.active) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LoKeeColors.MintPill)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = LoKeeColors.MintInk,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Активен",
                        color = LoKeeColors.MintInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LoKeeColors.SurfaceElevated)
                        .luminousBorder(CircleShape, topColor = Color(0x38FFFFFF))
                        .padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Начать",
                        color = LoKeeColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = LoKeeColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (plan.active) {
            val pct = ((plan.completedDays.toFloat() / plan.totalDays.toFloat()) * 100).toInt()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(LoKeeColors.TrackDark)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((plan.completedDays.toFloat() / plan.totalDays.toFloat()).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(LoKeeColors.MintPill)
                    )
                }
                Text(
                    text = "${plan.completedDays} из ${plan.totalDays} дней · $pct%",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}
