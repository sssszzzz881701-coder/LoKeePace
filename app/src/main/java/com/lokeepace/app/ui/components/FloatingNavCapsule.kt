package com.lokeepace.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppTab
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.ui.theme.LoKeeColors

@Composable
fun FloatingNavCapsule(
    selectedTab: AppTab,
    capsuleStyle: NavCapsuleStyle,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(30.dp)
    val bgModifier = if (capsuleStyle == NavCapsuleStyle.LIQUID_GLASS) {
        Modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xCC252E34), Color(0xD9141A1E))
                ),
                shape
            )
            .border(1.dp, Color(0x28FFFFFF), shape)
    } else {
        Modifier
            .background(LoKeeColors.SurfaceElevated, shape)
            .border(1.dp, Color(0x14FFFFFF), shape)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(bgModifier)
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppTab.entries.forEach { tab ->
                val active = tab == selectedTab
                val icon = when (tab) {
                    AppTab.WORKOUT -> Icons.Rounded.DirectionsRun
                    AppTab.PLANS -> Icons.Rounded.CalendarMonth
                    AppTab.CHALLENGES -> Icons.Rounded.EmojiEvents
                    AppTab.STATS -> Icons.Rounded.BarChart
                }
                val pillBg = if (active) LoKeeColors.MintSoft else Color.Transparent
                val tint = if (active) LoKeeColors.Mint else LoKeeColors.TextSecondary

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillBg)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, contentDescription = tab.title, tint = tint, modifier = Modifier.size(22.dp))
                    Text(
                        text = tab.title,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
