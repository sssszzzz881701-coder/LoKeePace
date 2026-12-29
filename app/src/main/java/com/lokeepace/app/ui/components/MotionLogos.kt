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
                            drawRoundRect(
                                brush = grad,
                                topLeft = Offset(w * 0.14f, h * 0.24f),
                                size = Size(w * 0.72f, h * 0.52f),
                                cornerRadius = CornerRadius(h * 0.26f, h * 0.26f),
                                style = stroke
                            )
                            path.moveTo(w * 0.22f, h * 0.52f)
                            path.lineTo(w * 0.37f, h * 0.52f)
                            path.lineTo(w * 0.44f, h * (0.52f - 0.19f * pulse))
                            path.lineTo(w * 0.53f, h * (0.52f + 0.15f * pulse))
                            path.lineTo(w * 0.61f, h * (0.52f - 0.08f * pulse))
                            path.lineTo(w * 0.78f, h * 0.52f)
                            drawPath(path, brush = grad, style = stroke)
                        }
                        AppIconStyle.KINETIC_TRACK -> {
                            path.moveTo(w * 0.16f, h * 0.64f)
                            path.quadraticTo(w * 0.44f, h * 0.18f, w * 0.80f, h * 0.36f)
                            drawPath(path, brush = grad, style = stroke)
                            path2.moveTo(w * 0.22f, h * 0.78f)
                            path2.quadraticTo(w * 0.50f, h * 0.34f, w * 0.84f, h * 0.52f)
                            drawPath(path2, brush = grad, style = stroke)
                            drawCircle(color = LoKeeColors.Mint, radius = w * 0.06f * pulse, center = Offset(w * 0.80f, h * 0.36f))
                        }
                        AppIconStyle.RUNNER_PULSE -> {
                            drawCircle(color = LoKeeColors.Cyan, radius = w * 0.085f, center = Offset(w * 0.60f, h * 0.24f))
                            path.moveTo(w * 0.42f, h * 0.44f)
                            path.lineTo(w * 0.56f, h * 0.38f)
                            path.lineTo(w * 0.72f, h * 0.45f)
                            path.moveTo(w * 0.55f, h * 0.39f)
                            path.lineTo(w * 0.48f, h * 0.58f)
                            path.lineTo(w * 0.34f, h * 0.72f)
                            path.moveTo(w * 0.49f, h * 0.56f)
                            path.lineTo(w * 0.66f, h * 0.66f)
                            path.lineTo(w * 0.74f, h * 0.76f)
                            drawPath(path, brush = grad, style = stroke)
                            path2.moveTo(w * 0.16f, h * 0.82f)
                            path2.quadraticTo(w * 0.50f, h * (0.72f - 0.04f * pulse), w * 0.84f, h * 0.82f)
                            drawPath(path2, brush = grad, style = stroke)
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
