package com.lokeepace.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.BleDeviceInfo
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.ui.components.LoKeeIconMark
import com.lokeepace.app.ui.theme.LoKeeColors

@Composable
fun BleConnectionDialog(
    isScanning: Boolean,
    devices: List<BleDeviceInfo>,
    rawLog: List<String>,
    onStartScan: () -> Unit,
    onConnectTreadmill: (BleDeviceInfo) -> Unit,
    onConnectHr: (BleDeviceInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoKeeColors.SurfaceCard,
        title = {
            Text("Bluetooth · Дорожка и Часы", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onStartScan,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.Mint, contentColor = Color(0xFF041A0D))
                ) {
                    Text(if (isScanning) "Сканирую BLE..." else "Найти RFX T340F и часы (Пульс)", fontWeight = FontWeight.Bold)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(devices, key = { it.address }) { dev ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LoKeeColors.SurfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${dev.name} (${dev.rssi} dBm)", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onConnectTreadmill(dev) }) {
                                    Text("Как дорожку", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { onConnectHr(dev) }) {
                                    Text("Как пульс (часы)", color = LoKeeColors.Coral, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (rawLog.isNotEmpty()) {
                    Text("Диагностический BLE-лог:", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                    Text(
                        text = rawLog.takeLast(6).joinToString("\n"),
                        color = LoKeeColors.Cyan,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    TextButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("LoKeePace BLE Log", rawLog.joinToString("\n")))
                    }) {
                        Text("Скопировать сырой BLE-лог", color = LoKeeColors.Mint)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть", color = LoKeeColors.TextPrimary) }
        }
    )
}

@Composable
fun SettingsDialog(
    selectedIcon: AppIconStyle,
    selectedSplash: AppIconStyle,
    splashEnabled: Boolean,
    navStyle: NavCapsuleStyle,
    healthAuthorized: Boolean,
    onSelectIcon: (AppIconStyle) -> Unit,
    onSelectSplash: (AppIconStyle) -> Unit,
    onToggleSplash: (Boolean) -> Unit,
    onSelectNavStyle: (NavCapsuleStyle) -> Unit,
    onRequestHealthPermissions: () -> Unit,
    onReplaySplash: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoKeeColors.SurfaceCard,
        title = {
            Text("Настройки LoKeePace", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Иконка на рабочем столе (3 варианта)", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                items(AppIconStyle.entries) { style ->
                    val active = style == selectedIcon
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) LoKeeColors.MintSoft else LoKeeColors.SurfaceElevated)
                            .border(1.dp, if (active) LoKeeColors.Mint else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable { onSelectIcon(style) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LoKeeIconMark(style = style, size = 36.dp)
                        Column {
                            Text(style.title, color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(style.subtitle, color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Анимация при запуске", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Switch(checked = splashEnabled, onCheckedChange = onToggleSplash)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        AppIconStyle.entries.forEach { st ->
                            TextButton(onClick = { onSelectSplash(st) }) {
                                Text(
                                    text = st.title.substringBefore(" "),
                                    color = if (st == selectedSplash) LoKeeColors.Cyan else LoKeeColors.TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    TextButton(onClick = onReplaySplash) {
                        Text("▶ Посмотреть заставку сейчас", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold)
                    }
                }

                item {
                    Text("Стиль нижней капсулы", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NavCapsuleStyle.entries.forEach { st ->
                            TextButton(onClick = { onSelectNavStyle(st) }) {
                                Text(
                                    text = st.title,
                                    color = if (st == navStyle) LoKeeColors.Mint else LoKeeColors.TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = onRequestHealthPermissions,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (healthAuthorized) LoKeeColors.SurfaceElevated else LoKeeColors.Cyan,
                            contentColor = if (healthAuthorized) LoKeeColors.Mint else Color(0xFF04141F)
                        )
                    ) {
                        Text(
                            if (healthAuthorized) "✓ Health Connect подключён" else "Подключить Health Connect",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Готово", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold) }
        }
    )
}
