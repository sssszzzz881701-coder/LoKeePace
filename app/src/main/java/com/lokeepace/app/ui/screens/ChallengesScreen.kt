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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

@Composable
fun ChallengesScreen(
    state: WorkoutState,
    activeIconStyle: AppIconStyle,
    onOpenBleSheet: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val segments = listOf("Все вызовы", "Пройденные", "Командные")
    var selectedSegment by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "challenges_top_header") {
            TopHeaderBar(
                state = state,
                activeIconStyle = activeIconStyle,
                showLargeBrand = false,
                showDeviceStatus = false,
                onOpenBleSheet = onOpenBleSheet,
                onOpenSettings = onOpenSettings
            )
        }

        item(key = "challenges_title") {
            Column(modifier = Modifier.padding(top = 2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = LoKeeColors.MintPill,
                        modifier = Modifier.size(14.dp)
                    )
                    Text("LoKeePace", color = LoKeeColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Соревнования",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Сезон Зима 2026 ❄️",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
        }

        item(key = "challenges_segments") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1B1F))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                segments.forEachIndexed { idx, label ->
                    val active = idx == selectedSegment
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (active) Color(0xFF0E2B22) else Color.Transparent)
                            .then(
                                if (active) Modifier.border(1.dp, LoKeeColors.MintPill, CircleShape) else Modifier
                            )
                            .clickable { selectedSegment = idx },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) LoKeeColors.MintPill else LoKeeColors.TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (selectedSegment == 0 || selectedSegment == 2) {
            item(key = "challenge_christmas") {
                AtmosphericChallengeCard(
                    badgeText = "Осталось 2 дня",
                    badgeBg = Color(0xFF452C32),
                    title = "Рождественский вызов",
                    subtitle = "Цель: 7, 15 или 20 дней активности",
                    participants = "14 820 участников",
                    accent = LoKeeColors.Rose,
                    glowColor = Color(0xFF8C5E65),
                    icon = Icons.Rounded.EmojiEvents,
                    onJoin = {
                        Toast.makeText(context, "Вызов «Рождественский вызов» — скоро подключим трекер", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        if (selectedSegment == 0 || selectedSegment == 2) {
            item(key = "challenge_newyear") {
                AtmosphericChallengeCard(
                    badgeText = "Начало через 3 дня",
                    badgeBg = Color(0xFF173B30),
                    title = "Новогодний вызов",
                    subtitle = "Цель: 7, 15 или 20 дней активности",
                    participants = "9 340 записались",
                    accent = LoKeeColors.MintEmerald,
                    glowColor = Color(0xFF497E6E),
                    icon = Icons.Rounded.CalendarToday,
                    onJoin = {
                        Toast.makeText(context, "Вызов «Новогодний вызов» — скоро подключим трекер", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        if (selectedSegment == 1) {
            item(key = "challenge_empty_done") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom)))
                        .luminousBorder(RoundedCornerShape(22.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Пройденных вызовов пока нет — заверши первую серию тренировок!",
                        color = LoKeeColors.TextSecondary,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AtmosphericChallengeCard(
    badgeText: String,
    badgeBg: Color,
    title: String,
    subtitle: String,
    participants: String,
    accent: Color,
    glowColor: Color,
    icon: ImageVector,
    onJoin: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val squircle = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF1B1C20))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.22f),
                        radius = size.width * 0.72f
                    )
                )
            }
            .luminousBorder(shape, topColor = accent.copy(alpha = 0.32f))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = title,
                    color = LoKeeColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp
                )
                Text(
                    text = subtitle,
                    color = LoKeeColors.TextSecondary,
                    fontSize = 13.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = LoKeeColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = participants,
                        color = LoKeeColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.40f), Color.Transparent)
                            ),
                            radius = size.minDimension * 0.95f
                        )
                    }
                    .clip(squircle)
                    .background(accent.copy(alpha = 0.24f))
                    .border(1.dp, accent.copy(alpha = 0.65f), squircle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(accent)
                .clickable { onJoin() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Присоединиться",
                color = Color(0xFF0A1412),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
