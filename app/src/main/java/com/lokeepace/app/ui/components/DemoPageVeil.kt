package com.lokeepace.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

/**
 * Translucent gray-dark OLED veil placed over preview tabs (Plans / Challenges / Stats)
 * so the rich UI stays visible underneath while clearly marking the page as a non-interactive demo.
 */
@Composable
fun DemoPageVeil(
    modifier: Modifier = Modifier
) {
    val badgeShape = remember { RoundedCornerShape(22.dp) }
    val veilBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color(0x5516191D),
                Color(0x8816191D),
                Color(0xA8121518)
            )
        )
    }
    val badgeBrush = remember {
        Brush.verticalGradient(listOf(Color(0xE824282E), Color(0xEE171A1F)))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 66.dp)
            .background(veilBrush)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .clip(badgeShape)
                .background(badgeBrush)
                .luminousBorder(badgeShape, topColor = Color(0x48FFFFFF))
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Демо-страница",
                color = LoKeeColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Скоро добавлено будет",
                color = LoKeeColors.MintBright,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}
