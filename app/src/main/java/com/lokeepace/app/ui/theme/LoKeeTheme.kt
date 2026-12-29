package com.lokeepace.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object LoKeeColors {
    val BgOled = Color(0xFF0B0F11)
    val SurfaceCard = Color(0xFF141A1E)
    val SurfaceElevated = Color(0xFF1B2328)
    val BorderHairline = Color(0x1AFFFFFF)
    val Mint = Color(0xFF00E676)
    val MintSoft = Color(0x2600E676)
    val Cyan = Color(0xFF29B6F6)
    val Coral = Color(0xFFFF6B4A)
    val Purple = Color(0xFFAB7BFF)
    val TextPrimary = Color(0xFFEFF4F6)
    val TextSecondary = Color(0xFF8D9BA3)
}

private val DarkScheme = darkColorScheme(
    primary = LoKeeColors.Mint,
    onPrimary = Color(0xFF041A0D),
    secondary = LoKeeColors.Cyan,
    tertiary = LoKeeColors.Coral,
    background = LoKeeColors.BgOled,
    surface = LoKeeColors.SurfaceCard,
    surfaceContainerHigh = LoKeeColors.SurfaceElevated,
    onBackground = LoKeeColors.TextPrimary,
    onSurface = LoKeeColors.TextPrimary,
    onSurfaceVariant = LoKeeColors.TextSecondary
)

@Composable
fun LoKeeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
