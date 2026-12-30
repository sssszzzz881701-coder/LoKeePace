package com.lokeepace.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.IntervalBlock
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

@Composable
fun PlansScreen(
    state: WorkoutState,
    activeIconStyle: AppIconStyle,
    onStartBlocks: (title: String, blocks: List<IntervalBlock>) -> Unit = { _, _ -> },
    onOpenBleSheet: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val cardShape = remember { RoundedCornerShape(26.dp) }
    val cardBrush = remember {
        Brush.verticalGradient(listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceHeroBottom))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            TopHeaderBar(
                state = state,
                activeIconStyle = activeIconStyle,
                showLargeBrand = false,
                onOpenBleSheet = onOpenBleSheet,
                onOpenSettings = onOpenSettings
            )
        }

        item {
            Text(
                text = "Планы тренировок",
                color = LoKeeColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(cardBrush)
                    .luminousBorder(cardShape, topColor = Color(0x385FE7A7))
                    .padding(horizontal = 22.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(LoKeeColors.Mint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = LoKeeColors.MintBright,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = "Скоро добавлено будет",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Программы ходьбы, интервальные планы и персональные циклы под дорожку появятся после завершения базового модуля управления.",
                    color = LoKeeColors.TextSecondary,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LoKeeColors.SurfaceElevated)
                        .luminousBorder(CircleShape, topColor = Color(0x30FFFFFF))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "ДЕМО-ЗАГЛУШКА",
                        color = LoKeeColors.MintBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}
