package com.lokeepace.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.WorkoutState
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.linkHealthColor
import com.lokeepace.app.ui.theme.luminousBorder

@Composable
private fun TreadmillGlyphIcon(
    connected: Boolean,
    modifier: Modifier = Modifier
) {
    val deckColor = if (connected) LoKeeColors.Mint else LoKeeColors.TextSecondary
    val postColor = if (connected) LoKeeColors.MintBright else Color(0xFF7D8A99)
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val deckTop = h * 0.64f
        val deckHeight = h * 0.22f
        val deckLeft = w * 0.08f
        val deckRight = w * 0.90f

        // Empty treadmill handrail post & console (no runner silhouette)
        val postBaseX = deckRight - w * 0.14f
        val postTopX = deckRight - w * 0.02f
        val postTopY = h * 0.20f
        drawLine(
            color = postColor,
            start = Offset(postBaseX, deckTop),
            end = Offset(postTopX, postTopY),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = deckColor,
            start = Offset(postTopX - w * 0.22f, postTopY),
            end = Offset(postTopX + w * 0.04f, postTopY),
            strokeWidth = 2.8f,
            cap = StrokeCap.Round
        )
        // Running belt deck
        drawRoundRect(
            color = deckColor,
            topLeft = Offset(deckLeft, deckTop),
            size = Size(deckRight - deckLeft, deckHeight),
            cornerRadius = CornerRadius(deckHeight / 2f, deckHeight / 2f)
        )
    }
}

@Composable
fun TopHeaderBar(
    state: WorkoutState,
    activeIconStyle: AppIconStyle,
    showLargeBrand: Boolean,
    showChevron: Boolean = false,
    showDeviceStatus: Boolean = true,
    onOpenRemoteDock: (() -> Unit)? = null,
    onOpenBleSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = remember { RoundedCornerShape(24.dp) }
    val glassBrush = remember {
        Brush.verticalGradient(
            listOf(LoKeeColors.SurfaceGlassTop, LoKeeColors.SurfaceGlassBottom)
        )
    }
    val avatarBrush = remember {
        Brush.linearGradient(
            listOf(Color(0xFF394956), Color(0xFF232C35))
        )
    }
    val displayTreadmillTitle = if (state.treadmillConnected) {
        state.treadmillName
    } else {
        "Беговая дорожка"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showLargeBrand) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LoKeeIconMark(style = activeIconStyle, size = 28.dp, animated = false)
                Text(
                    text = "LoKeePace",
                    color = LoKeeColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDeviceStatus) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .height(if (showLargeBrand) 48.dp else 44.dp)
                        .clip(pillShape)
                        .background(glassBrush)
                        .luminousBorder(pillShape, topColor = Color(0x45FFFFFF))
                        .clickable { onOpenRemoteDock?.invoke() ?: onOpenBleSheet() }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TreadmillGlyphIcon(connected = state.treadmillConnected)
                    if (showLargeBrand) {
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = displayTreadmillTitle,
                                color = LoKeeColors.TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(linkHealthColor(state.connectionStatus.treadmill.health))
                                )
                                Text(
                                    text = if (state.treadmillConnected) "Подключена" else "Не подключена",
                                    color = if (state.treadmillConnected) LoKeeColors.Mint else LoKeeColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Text(
                            text = displayTreadmillTitle,
                            color = LoKeeColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (showChevron) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = LoKeeColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(linkHealthColor(state.connectionStatus.treadmill.health))
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Spacer(Modifier.width(10.dp))

            Row(
                modifier = Modifier
                    .height(if (showLargeBrand) 48.dp else 44.dp)
                    .clip(pillShape)
                    .background(glassBrush)
                    .luminousBorder(pillShape, topColor = Color(0x45FFFFFF))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onOpenBleSheet() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Watch,
                        contentDescription = "Часы и пульс",
                        tint = if (state.hrConnected) LoKeeColors.Coral else LoKeeColors.TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                    if (state.hrConnected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(LoKeeColors.Coral)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(Color(0x2AFFFFFF))
                )

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(avatarBrush)
                            .border(1.dp, Color(0x35FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Профиль и настройки",
                            tint = LoKeeColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(LoKeeColors.Mint)
                            .border(1.5.dp, Color(0xFF1A1E21), CircleShape)
                    )
                }
            }
        }
    }
}
