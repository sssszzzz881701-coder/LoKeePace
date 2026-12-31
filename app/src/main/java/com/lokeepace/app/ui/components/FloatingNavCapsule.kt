package com.lokeepace.app.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppTab
import com.lokeepace.app.model.HapticStrength
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class GentleCapsuleHaptics(
    context: Context,
    @Volatile var strength: HapticStrength = HapticStrength.COMFORTABLE
) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val amplitudeCapable: Boolean = runCatching {
        val v = vibrator
        v != null && v.hasVibrator() && v.hasAmplitudeControl()
    }.getOrDefault(false)

    private val vibrationAttributes: VibrationAttributes? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
        } else {
            null
        }

    @Suppress("DEPRECATION")
    private val legacyAudioAttributes: AudioAttributes? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        } else {
            null
        }

    private val tickEffects = HashMap<HapticStrength, VibrationEffect>(3)
    private val tapEffects = HashMap<HapticStrength, VibrationEffect>(3)
    private var lastTriggerMs: Long = 0L

    init {
        val v = vibrator
        if (amplitudeCapable && v != null) {
            val supportsLowTick = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) }.getOrDefault(false)
            val supportsTick = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                runCatching { v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) }.getOrDefault(false)
            val supportsClick = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                runCatching { v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) }.getOrDefault(false)

            for (level in HapticStrength.entries) {
                if (level == HapticStrength.OFF) continue
                runCatching {
                    val tick = when {
                        supportsLowTick -> VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, level.baseScale)
                            .compose()
                        supportsTick -> VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, level.baseScale)
                            .compose()
                        else -> VibrationEffect.createOneShot(7L, (level.baseScale * 110f).toInt().coerceIn(20, 120))
                    }
                    val tap = when {
                        supportsClick -> VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, level.tapScale)
                            .compose()
                        else -> VibrationEffect.createOneShot(9L, (level.tapScale * 130f).toInt().coerceIn(24, 150))
                    }
                    tickEffects[level] = tick
                    tapEffects[level] = tap
                }
            }
        }
    }

    fun slideTick() = fire(tickEffects[strength])

    fun tapClick() = fire(tapEffects[strength])

    fun preview(level: HapticStrength) {
        strength = level
        if (level != HapticStrength.OFF) {
            lastTriggerMs = 0L
            fire(tapEffects[level])
        }
    }

    private fun fire(effect: VibrationEffect?) {
        if (!amplitudeCapable || strength == HapticStrength.OFF || effect == null) return
        val v = vibrator ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerMs < MIN_INTERVAL_MS) return
        lastTriggerMs = now
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && vibrationAttributes != null) {
                v.vibrate(effect, vibrationAttributes)
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(effect, legacyAudioAttributes)
            }
        }
    }

    companion object {
        const val MIN_INTERVAL_MS = 50L
    }
}

@Composable
fun FloatingNavCapsule(
    selectedTab: AppTab,
    capsuleStyle: NavCapsuleStyle,
    hapticStrength: HapticStrength = HapticStrength.COMFORTABLE,
    onSelect: (AppTab) -> Unit,
    powerSaveMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = remember(context) { GentleCapsuleHaptics(context.applicationContext, hapticStrength) }
    haptics.strength = hapticStrength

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

    val tapSlopPx = remember(density) { with(density) { 6.dp.toPx() } }
    val verticalCancelPx = remember(density) { with(density) { 28.dp.toPx() } }
    val flickVelocityPxPerSec = remember(density) { with(density) { 420.dp.toPx() } }
    val capsuleSpring = remember { spring<Float>(dampingRatio = 0.82f, stiffness = 620f) }

    val rawDragOffsetPx = remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val settleAnim = remember { Animatable(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var lastHapticSlot by remember { mutableIntStateOf(selectedTab.ordinal) }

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
            val slotWidthPx = (totalWidthPx / tabsCount).coerceAtLeast(1f)
            val maxPillX = (totalWidthPx - slotWidthPx).coerceAtLeast(0f)

            LaunchedEffect(selectedTab, slotWidthPx) {
                val targetX = (selectedTab.ordinal * slotWidthPx).coerceIn(0f, maxPillX)
                if (!isDragging) {
                    settleJob?.cancel()
                    settleAnim.animateTo(targetX, capsuleSpring)
                }
            }

            // 120 FPS GPU-only pill: zero touchSlop lag, zero layout passes
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = if (isDragging) rawDragOffsetPx.floatValue else settleAnim.value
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
                    .pointerInput(tabsCount, slotWidthPx) {
                        val velocityTracker = VelocityTracker()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            velocityTracker.resetTracking()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)

                            val startVisualX = if (isDragging) rawDragOffsetPx.floatValue else settleAnim.value
                            settleJob?.cancel()

                            val startSlot = (down.position.x / slotWidthPx)
                                .toInt()
                                .coerceIn(0, tabsCount - 1)
                            val activeAtDown = currentSelectedTab.ordinal

                            rawDragOffsetPx.floatValue = startVisualX
                            lastHapticSlot = (startVisualX / slotWidthPx).roundToInt().coerceIn(0, tabsCount - 1)

                            val pointerId = down.id
                            var totalAbsDx = 0f
                            var totalAbsDy = 0f
                            var engaged = false
                            var canceled = false
                            var isSwipe = false

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                                if (!change.pressed) {
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val vx = velocityTracker.calculateVelocity().x

                                    val targetIdx = if (!isSwipe) {
                                        startSlot
                                    } else {
                                        val base = (rawDragOffsetPx.floatValue / slotWidthPx)
                                            .roundToInt()
                                            .coerceIn(0, tabsCount - 1)
                                        when {
                                            vx > flickVelocityPxPerSec && base <= activeAtDown ->
                                                (base + 1).coerceAtMost(tabsCount - 1)
                                            vx < -flickVelocityPxPerSec && base >= activeAtDown ->
                                                (base - 1).coerceAtLeast(0)
                                            else -> base
                                        }
                                    }

                                    val targetX = (targetIdx * slotWidthPx).coerceIn(0f, maxPillX)
                                    val releaseX = if (engaged) rawDragOffsetPx.floatValue else startVisualX
                                    isDragging = false

                                    if (!canceled) {
                                        if (!isSwipe && tabs[targetIdx] != currentSelectedTab) {
                                            haptics.tapClick()
                                        }
                                        if (tabs[targetIdx] != currentSelectedTab) {
                                            currentOnSelect(tabs[targetIdx])
                                        }
                                    }

                                    settleJob = scope.launch {
                                        settleAnim.snapTo(releaseX)
                                        settleAnim.animateTo(targetX, capsuleSpring)
                                    }
                                    change.consume()
                                    break
                                }

                                val delta = change.positionChange()
                                if (delta.x != 0f || delta.y != 0f) {
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    totalAbsDx += abs(delta.x)
                                    totalAbsDy += abs(delta.y)

                                    if (!engaged && totalAbsDy > verticalCancelPx && totalAbsDy > totalAbsDx * 1.4f) {
                                        canceled = true
                                        isDragging = false
                                        val fallbackX = (currentSelectedTab.ordinal * slotWidthPx).coerceIn(0f, maxPillX)
                                        settleJob = scope.launch { settleAnim.animateTo(fallbackX, capsuleSpring) }
                                        break
                                    }

                                    // Start moving pill on the very first pixel (zero touchSlop dead zone!)
                                    if (!engaged && totalAbsDx >= 0.5f && totalAbsDx >= totalAbsDy * 0.7f) {
                                        engaged = true
                                        isDragging = true
                                    }

                                    if (engaged) {
                                        val rawX = (change.position.x - slotWidthPx / 2f)
                                        rawDragOffsetPx.floatValue = when {
                                            rawX < 0f -> rawX * 0.18f
                                            rawX > maxPillX -> maxPillX + (rawX - maxPillX) * 0.18f
                                            else -> rawX
                                        }

                                        if (!isSwipe && totalAbsDx >= tapSlopPx) {
                                            isSwipe = true
                                        }

                                        val hoverSlot = (rawDragOffsetPx.floatValue / slotWidthPx)
                                            .roundToInt()
                                            .coerceIn(0, tabsCount - 1)
                                        if (hoverSlot != lastHapticSlot) {
                                            lastHapticSlot = hoverSlot
                                            haptics.slideTick()
                                            if (tabs[hoverSlot] != currentSelectedTab) {
                                                currentOnSelect(tabs[hoverSlot])
                                            }
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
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
                            .fillMaxHeight(),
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
