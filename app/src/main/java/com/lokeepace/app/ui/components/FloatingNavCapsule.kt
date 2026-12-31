package com.lokeepace.app.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppTab
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

private fun hasHapticMotor(context: Context): Boolean = runCatching {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(VibratorManager::class.java)
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } ?: return false
    if (!vibrator.hasVibrator()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        vibrator.hasAmplitudeControl() ||
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
    } else {
        vibrator.hasAmplitudeControl()
    }
}.getOrDefault(false)

@Composable
fun FloatingNavCapsule(
    selectedTab: AppTab,
    capsuleStyle: NavCapsuleStyle,
    onSelect: (AppTab) -> Unit,
    powerSaveMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val hapticsSupported = remember(context) { hasHapticMotor(context) }
    val currentOnSelect by rememberUpdatedState(onSelect)

    val triggerSlideTick = remember(view, hapticsSupported) {
        {
            if (hapticsSupported) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }
    val triggerTapClick = remember(view, hapticsSupported) {
        {
            if (hapticsSupported) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
    }

    val shape = remember { RoundedCornerShape(32.dp) }
    val pillShape = remember { RoundedCornerShape(28.dp) }
    val glassBrush = remember {
        Brush.verticalGradient(listOf(Color(0xD62A2D31), Color(0xE01A1D21)))
    }
    val isGlass = capsuleStyle == NavCapsuleStyle.LIQUID_GLASS && !powerSaveMode

    val containerModifier = if (isGlass) {
        Modifier
            .clip(shape)
            .background(glassBrush)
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

    var isDragging by remember { mutableStateOf(false) }
    var dragPillXPx by remember { mutableFloatStateOf(0f) }
    var lastDraggedTabIndex by remember { mutableIntStateOf(selectedTab.ordinal) }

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
            val tabs = AppTab.entries
            val tabsCount = tabs.size
            val slotWidth = maxWidth / tabsCount
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val slotWidthPx = totalWidthPx / tabsCount

            val animatedOffset by animateDpAsState(
                targetValue = slotWidth * selectedTab.ordinal,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = 0.82f
                ),
                label = "navPillOffset"
            )

            val effectiveOffset = if (isDragging) {
                with(density) { dragPillXPx.toDp() }
            } else {
                animatedOffset
            }

            // Sliding glowing active pill
            Box(
                modifier = Modifier
                    .offset(x = effectiveOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .drawBehind {
                        if (isGlass) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(LoKeeColors.MintPill.copy(alpha = 0.30f), Color.Transparent),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.width * 0.72f
                                ),
                                radius = size.width * 0.72f
                            )
                        }
                    }
                    .clip(pillShape)
                    .background(
                        if (selectedTab == AppTab.WORKOUT) LoKeeColors.MintSoft else LoKeeColors.MintPill
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(tabsCount, totalWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                isDragging = true
                                val idx = ((startOffset.x / totalWidthPx) * tabsCount)
                                    .toInt()
                                    .coerceIn(0, tabsCount - 1)
                                dragPillXPx = (startOffset.x - slotWidthPx / 2f)
                                    .coerceIn(0f, (totalWidthPx - slotWidthPx).coerceAtLeast(0f))
                                lastDraggedTabIndex = idx
                                if (tabs[idx] != selectedTab) {
                                    triggerSlideTick()
                                    currentOnSelect(tabs[idx])
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val x = change.position.x.coerceIn(0f, totalWidthPx)
                                dragPillXPx = (x - slotWidthPx / 2f)
                                    .coerceIn(0f, (totalWidthPx - slotWidthPx).coerceAtLeast(0f))
                                val idx = ((x / totalWidthPx) * tabsCount)
                                    .toInt()
                                    .coerceIn(0, tabsCount - 1)
                                if (idx != lastDraggedTabIndex) {
                                    lastDraggedTabIndex = idx
                                    triggerSlideTick()
                                    currentOnSelect(tabs[idx])
                                }
                            },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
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
                            ) {
                                if (tab != selectedTab) {
                                    triggerTapClick()
                                    onSelect(tab)
                                }
                            },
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
