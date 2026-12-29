package com.lokeepace.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.ui.theme.LoKeeColors

@Composable
fun AnimatedBrandLogo(
    style: AppIconStyle,
    size: Dp = 84.dp,
    powerSaveMode: Boolean = false,
    playOnce: Boolean = true,
    modifier: Modifier = Modifier
) {
    val progress = remember(style) { Animatable(if (powerSaveMode || !playOnce) 1f else 0f) }
    LaunchedEffect(style, powerSaveMode, playOnce) {
        if (powerSaveMode || !playOnce) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
        }
    }
    val p = progress.value
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val s = 0.85f + 0.15f * p
        scale(s, s, Offset(cx, cy)) {
            drawRoundRect(
                color = Color(0xFF0E1412),
                size = this.size,
                cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
            )
            when (style) {
                AppIconStyle.TRACK_PULSE -> {
                    val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val path = Path().apply {
                        moveTo(w * 0.16f, h * 0.62f)
                        lineTo(w * 0.34f, h * 0.62f)
                        lineTo(w * 0.44f, h * 0.30f)
                        lineTo(w * 0.56f, h * 0.72f)
                        lineTo(w * 0.66f, h * 0.48f)
                        lineTo(w * 0.84f, h * 0.48f)
                    }
                    drawPath(
                        path = path,
                        brush = Brush.linearGradient(listOf(LoKeeColors.Mint, LoKeeColors.Cyan)),
                        style = stroke,
                        alpha = p
                    )
                }
                AppIconStyle.RUNNER_PULSE -> {
                    drawCircle(
                        color = LoKeeColors.Mint.copy(alpha = 0.22f * p),
                        radius = w * 0.34f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = LoKeeColors.Mint,
                        radius = w * 0.11f,
                        center = Offset(w * 0.56f, h * 0.28f),
                        alpha = p
                    )
                    val body = Path().apply {
                        moveTo(w * 0.30f, h * 0.56f)
                        lineTo(w * 0.50f, h * 0.44f)
                        lineTo(w * 0.66f, h * 0.54f)
                        moveTo(w * 0.50f, h * 0.44f)
                        lineTo(w * 0.44f, h * 0.66f)
                        lineTo(w * 0.30f, h * 0.78f)
                        moveTo(w * 0.44f, h * 0.66f)
                        lineTo(w * 0.66f, h * 0.76f)
                    }
                    drawPath(
                        body,
                        color = LoKeeColors.MintBright,
                        style = Stroke(w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        alpha = p
                    )
                }
                AppIconStyle.KINETIC_TRACK -> {
                    for (i in 0..2) {
                        val y = h * (0.30f + i * 0.20f)
                        val len = w * (0.68f - i * 0.10f) * p
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(LoKeeColors.Mint, LoKeeColors.Sky)),
                            start = Offset(w * 0.16f, y),
                            end = Offset(w * 0.16f + len, y),
                            strokeWidth = w * 0.09f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

/**
 * 6 LTPO-safe one-shot + tap-spring animated icons for Library tiles.
 * Zero infinite loops: animates once on entry or when tapTrigger increments.
 */
@Composable
fun LibraryMotionIcon(
    kind: String,
    accent: Color,
    tapTrigger: Int,
    powerSaveMode: Boolean,
    modifier: Modifier = Modifier
) {
    val scaleAnim = remember { Animatable(if (powerSaveMode) 1f else 0.86f) }
    LaunchedEffect(tapTrigger, powerSaveMode) {
        if (powerSaveMode) {
            scaleAnim.snapTo(1f)
        } else {
            scaleAnim.snapTo(0.84f)
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    val s = scaleAnim.value
    Canvas(modifier = modifier.size(34.dp)) {
        val w = size.width
        val h = size.height
        scale(s, s, Offset(w / 2f, h / 2f)) {
            val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (kind) {
                "learn" -> {
                    // Open book / play badge
                    drawRoundRect(accent.copy(alpha = 0.18f), Offset(0f, 0f), Size(w, h), CornerRadius(w * 0.3f, w * 0.3f))
                    val p = Path().apply {
                        moveTo(w * 0.36f, h * 0.28f)
                        lineTo(w * 0.72f, h * 0.50f)
                        lineTo(w * 0.36f, h * 0.72f)
                        close()
                    }
                    drawPath(p, color = accent)
                }
                "walks" -> {
                    // Dual cadence bars
                    drawRoundRect(accent.copy(alpha = 0.18f), Offset(0f, 0f), Size(w, h), CornerRadius(w * 0.3f, w * 0.3f))
                    drawLine(accent, Offset(w * 0.26f, h * 0.62f), Offset(w * 0.44f, h * 0.38f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.54f, h * 0.68f), Offset(w * 0.74f, h * 0.32f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
                }
                "coach" -> {
                    // Pulse ring
                    drawRoundRect(accent.copy(alpha = 0.18f), Offset(0f, 0f), Size(w, h), CornerRadius(w * 0.3f, w * 0.3f))
                    drawCircle(accent, radius = w * 0.24f, style = stroke)
                    drawCircle(accent, radius = w * 0.09f)
                }
                "music" -> {
                    // Equalizer bars
                    drawRoundRect(accent.copy(alpha = 0.18f), Offset(0f, 0f), Size(w, h), CornerRadius(w * 0.3f, w * 0.3f))
                    drawLine(accent, Offset(w * 0.30f, h * 0.66f), Offset(w * 0.30f, h * 0.42f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.28f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.70f, h * 0.62f), Offset(w * 0.70f, h * 0.38f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                }
                "routes" -> {
                    // S-curve route
                    drawRoundRect(accent.copy(alpha = 0.18f), Offset(0f, 0f), Size(w, h), CornerRadius(w * 0.3f, w * 0.3f))
                    val route = Path().apply {
                        moveTo(w * 0.26f, h * 0.70f)
                        cubicTo(w * 0.26f, h * 0.44f, w * 0.74f, h * 0.56f, w * 0.74f, h * 0.30f)
                    }
                    drawPath(route, color = accent, style = stroke)
                    drawCircle(accent, radius = w * 0.07f, center = Offset(w * 0.26f, h * 0.70f))
                    drawCircle(accent, radius = w * 0.07f, center = Offset(w * 0.74f, h * 0.30f))
                }
                else -> {
                    // FAQ / tips spark
                    drawRoundRect(accent.copy(alpha = 0.18f), Offset(0f, 0f), Size(w, h), CornerRadius(w * 0.3f, w * 0.3f))
                    drawLine(accent, Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.56f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
                    drawCircle(accent, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.72f))
                }
            }
        }
    }
}
