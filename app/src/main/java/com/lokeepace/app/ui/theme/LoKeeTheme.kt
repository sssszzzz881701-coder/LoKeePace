package com.lokeepace.app.ui.theme

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lokeepace.app.model.LinkHealth

object LoKeeColors {
    val BgOled = Color(0xFF050709)
    val BgPureBlack = Color(0xFF000000)

    val SurfaceCard = Color(0xFF1C1D21)
    val SurfaceCardBottom = Color(0xFF15171A)
    val SurfaceHeroTop = Color(0xFF212E2C)
    val SurfaceHeroBottom = Color(0xFF16191C)
    val SurfaceElevated = Color(0xFF2C2E33)
    val SurfaceGlassTop = Color(0xD9283032)
    val SurfaceGlassBottom = Color(0xD91A1E21)
    val NavCapsuleBg = Color(0xD627282A)

    val BorderTopSpecular = Color(0x42FFFFFF)
    val BorderMid = Color(0x1AFFFFFF)
    val BorderBottom = Color(0x0AFFFFFF)
    val BorderHairline = Color(0x20FFFFFF)

    val Mint = Color(0xFF03E177)
    val MintBright = Color(0xFF3DF998)
    val MintPill = Color(0xFF01E09E)
    val MintEmerald = Color(0xFF24DD95)
    val MintSoft = Color(0xFF2F4A40)
    val MintInk = Color(0xFF041A0D)

    val Cyan = Color(0xFF4BA5FB)
    val Sky = Color(0xFF5EB6FD)
    val SkyRing = Color(0xFF3FBAF5)

    val Violet = Color(0xFFA577FD)
    val VioletBright = Color(0xFFB17EFD)

    val Coral = Color(0xFFFC6F3A)
    val CoralBar = Color(0xFFFC5D36)
    val Flame = Color(0xFFFF882D)
    val Rose = Color(0xFFFD697B)
    val Pink = Color(0xFFFF6D9A)

    val Amber = Color(0xFFFFA253)
    val WarmSand = Color(0xFFCBB09D)

    val TextPrimary = Color(0xFFF5F7F8)
    val TextSecondary = Color(0xFF8E959C)
    val TrackDark = Color(0xFF2B3035)

    // WCAG AA dark-ink tokens for bright pills/buttons
    val OnMint = Color(0xFF041A0D)
    val OnRose = Color(0xFF23060A)
    val OnSky = Color(0xFF04141F)
    val OnCoral = Color(0xFF1F0802)

    // Connection status indicator colors
    val StatusLive = Color(0xFF03E177)
    val StatusStale = Color(0xFFFFA253)
    val StatusLost = Color(0xFFFD697B)
    val StatusOff = Color(0xFF6B7278)
}

fun linkHealthColor(health: LinkHealth): Color = when (health) {
    LinkHealth.CONNECTED, LinkHealth.DEMO -> LoKeeColors.StatusLive
    LinkHealth.CONNECTING, LinkHealth.STALE, LinkHealth.RECONNECTING -> LoKeeColors.StatusStale
    LinkHealth.LOST -> LoKeeColors.StatusLost
    LinkHealth.DISCONNECTED -> LoKeeColors.StatusOff
}

fun Modifier.oledAmbientBackdrop(
    primaryGlow: Color = Color(0xFF00E676),
    secondaryGlow: Color = Color(0xFF13302C),
    showBottomGlow: Boolean = false,
    powerSaveMode: Boolean = false
): Modifier = drawWithCache {
    if (powerSaveMode) {
        onDrawBehind { drawRect(LoKeeColors.BgPureBlack) }
    } else {
        val topRight = Brush.radialGradient(
            colors = listOf(primaryGlow.copy(alpha = 0.20f), secondaryGlow.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(size.width * 0.78f, size.height * 0.05f),
            radius = size.width * 0.88f
        )
        val topCenter = Brush.radialGradient(
            colors = listOf(secondaryGlow.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(size.width * 0.34f, 0f),
            radius = size.width * 0.75f
        )
        val bottom = if (showBottomGlow) {
            Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.20f, size.height * 0.90f),
                radius = size.width * 0.65f
            )
        } else null
        onDrawBehind {
            drawRect(LoKeeColors.BgOled)
            drawRect(topCenter)
            drawRect(topRight)
            bottom?.let { drawRect(it) }
        }
    }
}

fun Modifier.luminousBorder(
    shape: Shape,
    topColor: Color = LoKeeColors.BorderTopSpecular,
    midColor: Color = LoKeeColors.BorderMid,
    bottomColor: Color = LoKeeColors.BorderBottom,
    width: Dp = 1.dp
): Modifier = border(
    width = width,
    brush = Brush.verticalGradient(listOf(topColor, midColor, bottomColor)),
    shape = shape
)

private val LoKeeColorScheme = darkColorScheme(
    primary = LoKeeColors.Mint,
    onPrimary = LoKeeColors.MintInk,
    secondary = LoKeeColors.Cyan,
    onSecondary = Color(0xFF04141F),
    tertiary = LoKeeColors.Violet,
    background = LoKeeColors.BgOled,
    onBackground = LoKeeColors.TextPrimary,
    surface = LoKeeColors.SurfaceCard,
    onSurface = LoKeeColors.TextPrimary,
    surfaceVariant = LoKeeColors.SurfaceElevated,
    onSurfaceVariant = LoKeeColors.TextSecondary,
    outline = LoKeeColors.BorderHairline
)

@Composable
fun LoKeeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LoKeeColorScheme,
        content = content
    )
}
