package com.lokeepace.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.ConnectionStatusState
import com.lokeepace.app.model.LinkHealth
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.linkHealthColor
import com.lokeepace.app.ui.theme.luminousBorder

@Composable
fun TopHeaderBar(
    title: String,
    connectionStatus: ConnectionStatusState,
    onOpenBle: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit,
    compact: Boolean = false,
    showDeviceStatus: Boolean = true,
    onOpenRemoteDock: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = if (compact) 6.dp else 10.dp, bottom = if (compact) 4.dp else 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = LoKeeColors.TextPrimary,
                fontSize = if (compact) 21.sp else 27.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showDeviceStatus) {
                    HeaderIconButton(
                        onClick = onOpenBle,
                        tint = if (connectionStatus.treadmill.health == LinkHealth.CONNECTED ||
                            connectionStatus.treadmill.health == LinkHealth.DEMO ||
                            connectionStatus.heartRate.health == LinkHealth.CONNECTED ||
                            connectionStatus.heartRate.health == LinkHealth.DEMO
                        ) LoKeeColors.Mint else LoKeeColors.TextPrimary
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bluetooth,
                            contentDescription = "Подключение BLE",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                HeaderIconButton(onClick = onOpenLogs) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = "Логи",
                        modifier = Modifier.size(18.dp)
                    )
                }
                HeaderIconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Настройки",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (showDeviceStatus && !compact) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusDotChip(
                    icon = Icons.Rounded.DirectionsRun,
                    label = when {
                        connectionStatus.isDemoMode -> "DEMO"
                        connectionStatus.treadmill.protocol != null -> connectionStatus.treadmill.protocol
                        else -> "Дорожка"
                    },
                    health = if (connectionStatus.isDemoMode) LinkHealth.DEMO else connectionStatus.treadmill.health,
                    onClick = { onOpenRemoteDock?.invoke() ?: onOpenBle() },
                    modifier = Modifier.weight(1f)
                )
                StatusDotChip(
                    icon = Icons.Rounded.Favorite,
                    label = when (connectionStatus.heartRate.health) {
                        LinkHealth.CONNECTED, LinkHealth.DEMO -> "Пульс LIVE"
                        LinkHealth.STALE, LinkHealth.RECONNECTING, LinkHealth.CONNECTING -> "Пульс ждём"
                        LinkHealth.LOST -> "Пульс потерян"
                        LinkHealth.DISCONNECTED -> "Часы"
                    },
                    health = connectionStatus.heartRate.health,
                    onClick = onOpenBle,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    onClick: () -> Unit,
    tint: Color = LoKeeColors.TextPrimary,
    content: @Composable () -> Unit
) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(shape)
            .background(LoKeeColors.SurfaceElevated.copy(alpha = 0.85f))
            .luminousBorder(shape, topColor = LoKeeColors.BorderTopSpecular.copy(alpha = 0.35f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides tint,
            content = content
        )
    }
}

@Composable
private fun StatusDotChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    health: LinkHealth,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = linkHealthColor(health)
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(LoKeeColors.SurfaceCard, LoKeeColors.SurfaceCardBottom)
                )
            )
            .luminousBorder(shape, topColor = dotColor.copy(alpha = 0.45f), midColor = LoKeeColors.BorderMid)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = dotColor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = LoKeeColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
