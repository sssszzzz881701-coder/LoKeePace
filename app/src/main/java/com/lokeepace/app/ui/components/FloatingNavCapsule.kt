package com.lokeepace.app.ui.components

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppTab
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

private class GentleCapsuleHaptics(context: Context) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val canVibrate: Boolean = runCatching {
        vibrator != null && vibrator.hasVibrator() && vibrator.hasAmplitudeControl()
    }.getOrDefault(false)

    private val slideEffect: VibrationEffect? = if (!canVibrate) {
        null
    } else {
        val v = vibrator
        if (v == null) null else runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) ->
                    VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.22f)
                        .compose()
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) ->
                    VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.18f)
                        .compose()
                else -> VibrationEffect.createOneShot(6L, 26)
            }
        }.getOrNull()
    }

    private val tapEffect: VibrationEffect? = if (!canVibrate) {
        null
    } else {
        val v = vibrator
        if (v == null) null else runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) ->
                    VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.28f)
                        .compose()
                else -> VibrationEffect.createOneShot(8L, 32)
            }
        }.getOrNull()
    }

    private var lastHapticMs: Long = 0L

    fun slideTick() {
        val v = vibrator ?: return
        val effect = slideEffect ?: return
        val now = SystemClock.uptimeMillis()
        if (now - lastHapticMs < MIN_INTERVAL_MS) return
        lastHapticMs = now
        runCatching { v.vibrate(effect) }
    }

    fun tapClick() {
        val v = vibrator ?: return
        val effect = tapEffect ?: return
        val now = SystemClock.uptimeMillis()
        if (now - lastHapticMs < MIN_INTERVAL_MS) return
        lastHapticMs = now
        runCatching { v.vibrate(effect) }
    }

    companion object {
        private const val MIN_INTERVAL_MS = 45L
    }
}

@Composable
fun FloatingNavCapsule(
    selectedTab: AppTab,
    capsuleStyle: NavCapsuleStyle,
    onSelect: (AppTab) -> Unit,
    powerSaveMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = remember(context) { GentleCapsuleHaptics(context.applicationContext) }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelectedTab by rememberUpdatedState(selectedTab)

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
            val maxPillX = (totalWidthPx - slotWidthPx).coerceAtLeast(0f)

            val animatedOffsetPx by animateFloatAsState(
                targetValue = slotWidthPx * selectedTab.ordinal,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMedium,
                    dampingRatio = 0.85f
                ),
                label = "navPillOffsetPx"
            )

            // 120 FPS GPU-only sliding pill (zero layout passes, zero per-frame Brush allocations)
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = if (isDragging) dragPillXPx else animatedOffsetPx
                    }
                    .width(slotWidth)
                    .fillMaxHeight()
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
                                dragPillXPx = (startOffset.x - slotWidthPx / 2f).coerceIn(0f, maxPillX)
                                lastDraggedTabIndex = idx
                                if (tabs[idx] != currentSelectedTab) {
                                    haptics.slideTick()
                                    currentOnSelect(tabs[idx])
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val x = change.position.x.coerceIn(0f, totalWidthPx)
                                dragPillXPx = (x - slotWidthPx / 2f).coerceIn(0f, maxPillX)
                                val idx = ((x / totalWidthPx) * tabsCount)
                                    .toInt()
                                    .coerceIn(0, tabsCount - 1)
                                if (idx != lastDraggedTabIndex) {
                                    lastDraggedTabIndex = idx
                                    haptics.slideTick()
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
                                    haptics.tapClick()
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
