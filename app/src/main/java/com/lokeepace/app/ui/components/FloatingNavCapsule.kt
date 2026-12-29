package com.lokeepace.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppTab
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

@Composable
fun FloatingNavCapsule(
    selectedTab: AppTab,
    capsuleStyle: NavCapsuleStyle,
    onSelect: (AppTab) -> Unit,
    powerSaveMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(32.dp)
    val isGlass = capsuleStyle == NavCapsuleStyle.LIQUID_GLASS && !powerSaveMode

    val containerModifier = if (isGlass) {
        Modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD62A2D31), Color(0xE01A1D21))
                )
            )
            .luminousBorder(
                shape = shape,
                topColor = Color(0x55FFFFFF),
                midColor = Color(0x18FFFFFF),
                bottomColor = Color(0x0DFFFFFF)
            )
    } else {
        Modifier
            .clip(shape)
            .background(LoKeeColors.SurfaceCard)
            .luminousBorder(shape = shape)
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .height(64.dp)
            .then(containerModifier)
            .padding(4.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val slotWidth = maxWidth / AppTab.entries.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedTab.ordinal,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = 0.82f
                ),
                label = "navPillOffset"
            )

            // Sliding glowing active pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .drawBehind {
                        if (isGlass) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(LoKeeColors.MintPill.copy(alpha = 0.32f), Color.Transparent),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.width * 0.72f
                                ),
                                radius = size.width * 0.72f
                            )
                        }
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        if (selectedTab == AppTab.WORKOUT) LoKeeColors.MintSoft else LoKeeColors.MintPill
                    )
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val solidMintActive = selected && tab != AppTab.WORKOUT
                    val contentColor = when {
                        solidMintActive -> LoKeeColors.MintInk
                        selected -> LoKeeColors.MintBright
                        else -> LoKeeColors.TextSecondary
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon(),
                            contentDescription = tab.title,
                            tint = contentColor,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = tab.title,
                            color = contentColor,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.WORKOUT -> Icons.AutoMirrored.Rounded.DirectionsRun
    AppTab.PLANS -> Icons.Rounded.CalendarMonth
    AppTab.CHALLENGES -> Icons.Rounded.EmojiEvents
    AppTab.STATS -> Icons.Rounded.BarChart
}
