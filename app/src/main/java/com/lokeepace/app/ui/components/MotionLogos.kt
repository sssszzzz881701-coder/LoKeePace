package com.lokeepace.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
    animated: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "iconPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val grad = Brush.linearGradient(
            colors = listOf(LoKeeColors.Mint, LoKeeColors.Cyan),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f)
        )

        when (style) {
            AppIconStyle.TRACK_PULSE -> {
                val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.40f)
                    cubicTo(w * 0.10f, h * 0.40f, w * 0.10f, h * 0.72f, w * 0.28f, h * 0.72f)
                    lineTo(w * 0.72f, h * 0.72f)
                    cubicTo(w * 0.90f, h * 0.72f, w * 0.90f, h * 0.40f, w * 0.72f, h * 0.40f)
                    lineTo(w * 0.62f, h * 0.40f)
                    lineTo(w * 0.55f, h * 0.58f)
                    lineTo(w * 0.47f, h * (if (animated) 0.22f / pulse else 0.22f))
                    lineTo(w * 0.40f, h * 0.40f)
                    close()
                }
                drawPath(p, brush = grad, style = stroke)
            }

            AppIconStyle.KINETIC_TRACK -> {
                rotate(-38f, pivot = Offset(w * 0.48f, h * 0.54f)) {
                    drawRoundRect(
                        brush = grad,
                        topLeft = Offset(w * 0.18f, h * 0.32f),
                        size = Size(w * 0.56f, h * 0.38f),
                        cornerRadius = CornerRadius(h * 0.19f, h * 0.19f),
                        style = Stroke(width = w * 0.075f)
                    )
                    drawRoundRect(
                        color = LoKeeColors.Cyan,
                        topLeft = Offset(w * 0.28f, h * 0.42f),
                        size = Size(w * 0.36f, h * 0.18f),
                        cornerRadius = CornerRadius(h * 0.09f, h * 0.09f),
                        style = Stroke(width = w * 0.06f)
                    )
                }
                val shift = if (animated) (pulse - 1f) * w * 0.04f else 0f
                val chev = Path().apply {
                    moveTo(w * 0.58f + shift, h * 0.18f)
                    lineTo(w * 0.66f + shift, h * 0.25f)
                    lineTo(w * 0.58f + shift, h * 0.32f)
                    moveTo(w * 0.69f + shift, h * 0.18f)
                    lineTo(w * 0.77f + shift, h * 0.25f)
                    lineTo(w * 0.69f + shift, h * 0.32f)
                }
                drawPath(chev, color = LoKeeColors.Mint, style = Stroke(w * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            AppIconStyle.RUNNER_PULSE -> {
                val bob = if (animated) (pulse - 1f) * h * 0.06f else 0f
                val arc = Path().apply {
                    moveTo(w * 0.16f, h * 0.84f)
                    quadraticTo(w * 0.50f, h * 0.75f, w * 0.84f, h * 0.84f)
                }
                drawPath(arc, color = LoKeeColors.Mint.copy(alpha = 0.8f), style = Stroke(w * 0.045f, cap = StrokeCap.Round))
                drawCircle(color = LoKeeColors.Mint, radius = w * 0.085f, center = Offset(w * 0.62f, h * 0.24f - bob))
                val body = Path().apply {
                    moveTo(w * 0.32f, h * 0.44f - bob)
                    quadraticTo(w * 0.48f, h * 0.32f - bob, w * 0.58f, h * 0.41f - bob)
                    lineTo(w * 0.50f, h * 0.57f - bob)
                    lineTo(w * 0.68f, h * 0.65f - bob)
                    lineTo(w * 0.64f, h * 0.78f - bob)
                    moveTo(w * 0.51f, h * 0.55f - bob)
                    lineTo(w * 0.37f, h * 0.67f - bob)
                    lineTo(w * 0.24f, h * 0.69f - bob)
                    moveTo(w * 0.58f, h * 0.42f - bob)
                    lineTo(w * 0.73f, h * 0.47f - bob)
                    lineTo(w * 0.80f, h * 0.38f - bob)
                }
                drawPath(body, color = LoKeeColors.Mint, style = Stroke(w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(
                    color = LoKeeColors.Coral,
                    radius = w * 0.055f * (if (animated) pulse else 1f),
                    center = Offset(w * 0.55f, h * 0.44f - bob)
                )
            }
        }
    }
}

@Composable
fun LaunchSplashOverlay(
    style: AppIconStyle,
    onFinished: () -> Unit
) {
    val alpha = remember { Animatable(1f) }
    val textAlpha = remember { Animatable(0f) }

    LaunchedEffect(style) {
        textAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        delay(650)
        alpha.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alpha.value)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF10241D), LoKeeColors.BgOled)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .background(LoKeeColors.SurfaceCard, RoundedCornerShape(32.dp))
                    .border(1.dp, LoKeeColors.BorderHairline, RoundedCornerShape(32.dp)),
                contentAlignment = Alignment.Center
            ) {
                LoKeeIconMark(style = style, size = 86.dp, animated = true)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = buildAnnotatedString {
                    append("LoKee")
                    withStyle(SpanStyle(color = LoKeeColors.Mint)) { append("Pace") }
                },
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = LoKeeColors.TextPrimary,
                modifier = Modifier.alpha(textAlpha.value)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "RFX T340F · LIVE PACE",
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                color = LoKeeColors.TextSecondary,
                modifier = Modifier.alpha(textAlpha.value)
            )
        }
    }
}
