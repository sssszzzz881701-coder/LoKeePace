package com.lokeepace.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.ui.theme.LoKeeColors
import kotlinx.coroutines.delay

@Composable
fun LoKeeIconMark(
    style: AppIconStyle,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animated: Boolean = false,
    powerSaveMode: Boolean = false
) {
    val pulseProvider: () -> Float = if (animated && !powerSaveMode) {
        val infinite = rememberInfiniteTransition(label = "iconPulse")
        val anim = infinite.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "pulse"
        )
        val provider: () -> Float = { anim.value }
        provider
    } else {
        { 1f }
    }

    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val grad = Brush.linearGradient(
                    colors = listOf(LoKeeColors.Mint, LoKeeColors.Cyan),
                    start = Offset(0f, h * 0.5f),
                    end = Offset(w, h * 0.5f)
                )
                val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val path = Path()
                val path2 = Path()
                onDrawBehind {
                    val pulse = pulseProvider()
                    path.rewind()
                    path2.rewind()
                    when (style) {
                        AppIconStyle.TRACK_PULSE -> {
                            // Synced with ic_fg_track_pulse.xml (centered, ECG peak + mint dot)
                            val sc = w / 108f
                            path.moveTo(39f * sc, 47f * sc)
                            path.cubicTo(26.5f * sc, 47f * sc, 26.5f * sc, 67f * sc, 39f * sc, 67f * sc)
                            path.lineTo(69f * sc, 67f * sc)
                            path.cubicTo(81.5f * sc, 67f * sc, 81.5f * sc, 47f * sc, 69f * sc, 47f * sc)
                            path.lineTo(62f * sc, 47f * sc)
                            path.lineTo(57.5f * sc, (54f + 5f * pulse) * sc)
                            path.lineTo(51.5f * sc, (47f - 12.5f * pulse) * sc)
                            path.lineTo(45.5f * sc, 47f * sc)
                            path.close()
                            drawPath(path, brush = grad, style = Stroke(width = 5.4f * sc, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawCircle(color = LoKeeColors.MintBright, radius = 3.0f * sc * pulse.coerceIn(0.85f, 1.15f), center = Offset(51.5f * sc, (47f - 12.5f * pulse) * sc))
                        }
                        AppIconStyle.KINETIC_TRACK -> {
                            // Synced with ic_fg_kinetic_track.xml (concentric rotated -38 deg open track + chevrons)
                            val sc = w / 108f
                            drawContext.canvas.save()
                            drawContext.canvas.translate(54f * sc, 54f * sc)
                            drawContext.canvas.rotate(-38f)
                            drawContext.canvas.translate(-54f * sc, -54f * sc)
                            path.moveTo(65f * sc, 38f * sc)
                            path.cubicTo(85f * sc, 38f * sc, 85f * sc, 70f * sc, 65f * sc, 70f * sc)
                            path.lineTo(43f * sc, 70f * sc)
                            path.cubicTo(23f * sc, 70f * sc, 23f * sc, 38f * sc, 43f * sc, 38f * sc)
                            drawPath(path, color = LoKeeColors.Mint, style = Stroke(width = 4.6f * sc, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            path2.moveTo(43f * sc, 45.5f * sc)
                            path2.lineTo(65f * sc, 45.5f * sc)
                            path2.cubicTo(76f * sc, 45.5f * sc, 76f * sc, 62.5f * sc, 65f * sc, 62.5f * sc)
                            path2.lineTo(43f * sc, 62.5f * sc)
                            path2.cubicTo(32f * sc, 62.5f * sc, 32f * sc, 45.5f * sc, 43f * sc, 45.5f * sc)
                            path2.close()
                            drawPath(path2, color = LoKeeColors.Cyan, style = Stroke(width = 3.8f * sc, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            val chPath = Path()
                            listOf(46.2f, 52.6f, 59.0f).forEach { cx ->
                                chPath.moveTo(cx * sc, 35.5f * sc)
                                chPath.lineTo((cx + 2.8f) * sc, 38.0f * sc)
                                chPath.lineTo(cx * sc, 40.5f * sc)
                            }
                            drawPath(chPath, color = LoKeeColors.MintBright, style = Stroke(width = 2.6f * sc, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawContext.canvas.restore()
                        }
                        AppIconStyle.RUNNER_PULSE -> {
                            // Synced with ic_fg_runner_pulse.xml (floating runner + coral heart dot)
                            val sc = w / 108f
                            path2.moveTo(32f * sc, 75f * sc)
                            path2.quadraticTo(54f * sc, (70.5f - 1.5f * (pulse - 1f)) * sc, 76f * sc, 75f * sc)
                            drawPath(path2, color = LoKeeColors.Mint, style = Stroke(width = 3.0f * sc, cap = StrokeCap.Round))
                            drawCircle(color = LoKeeColors.MintBright, radius = 5.2f * sc, center = Offset(60.5f * sc, 34.5f * sc))
                            path.moveTo(41f * sc, 49f * sc)
                            path.quadraticTo(50.5f * sc, 41.5f * sc, 58f * sc, 47f * sc)
                            path.lineTo(52.5f * sc, 56.5f * sc)
                            path.lineTo(64.5f * sc, 61f * sc)
                            path.lineTo(62f * sc, 67f * sc)
                            path.moveTo(53f * sc, 56.5f * sc)
                            path.lineTo(44f * sc, 63f * sc)
                            path.lineTo(36f * sc, 65f * sc)
                            path.moveTo(58f * sc, 47.5f * sc)
                            path.lineTo(67f * sc, 50.5f * sc)
                            path.lineTo(72f * sc, 44.5f * sc)
                            drawPath(path, brush = grad, style = Stroke(width = 4.8f * sc, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawCircle(color = Color(0xFFFF6B4A), radius = 3.2f * sc * pulse.coerceIn(0.88f, 1.14f), center = Offset(55.5f * sc, 47f * sc))
                        }
                    }
                }
            }
    )
}

@Composable
fun LaunchSplashOverlay(
    style: AppIconStyle,
    powerSaveMode: Boolean = false,
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.72f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(style) {
        alpha.animateTo(1f, tween(220))
        scale.animateTo(1.04f, tween(420, easing = FastOutSlowInEasing))
        scale.animateTo(1f, tween(180))
        delay(550)
        alpha.animateTo(0f, tween(240))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value }
            .background(LoKeeColors.BgPureBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            LoKeeIconMark(
                style = style,
                size = 96.dp,
                animated = true,
                modifier = Modifier.graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "LoKeePace",
                color = LoKeeColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = style.title,
                color = LoKeeColors.Mint,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
