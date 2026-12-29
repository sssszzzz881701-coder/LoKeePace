package com.lokeepace.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.BuildConfig
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.BleDeviceInfo
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.ui.components.LoKeeIconMark
import com.lokeepace.app.ui.theme.LoKeeColors
import java.io.File

@Composable
fun BleConnectionDialog(
    isScanning: Boolean,
    showAllDevices: Boolean,
    devices: List<BleDeviceInfo>,
    rawLog: List<String>,
    onToggleShowAll: (Boolean) -> Unit,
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
                    colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.Mint, contentColor = LoKeeColors.MintInk)
                ) {
                    Text(if (isScanning) "Сканирую BLE..." else "Найти RFX T340F и пульс", fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Показать все BLE (без фильтра)", color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                    Switch(checked = showAllDevices, onCheckedChange = onToggleShowAll)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(devices, key = { it.address }) { dev ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LoKeeColors.SurfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("${dev.name} (${dev.rssi} dBm)", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onConnectTreadmill(dev) }) {
                                    Text("Как дорожку", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { onConnectHr(dev) }) {
                                    Text("Как пульс", color = LoKeeColors.Coral, fontWeight = FontWeight.Bold)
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
                        Toast.makeText(context, "BLE-лог скопирован", Toast.LENGTH_SHORT).show()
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
    onOpenCrashLogs: () -> Unit,
    onStartDemoCloud: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoKeeColors.SurfaceCard,
        title = {
            Column {
                Text("Настройки LoKeePace", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold)
                Text("v${BuildConfig.VERSION_NAME}", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "icon_header") {
                    Text("Иконка на рабочем столе (3 варианта)", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                items(AppIconStyle.entries, key = { it.name }) { style ->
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
                        LoKeeIconMark(style = style, size = 36.dp, animated = false)
                        Column {
                            Text(style.title, color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(style.subtitle, color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }

                item(key = "splash_section") {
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

                item(key = "nav_style") {
                    Text("Стиль нижней капсулы", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NavCapsuleStyle.entries.forEach { st ->
                            TextButton(
                                onClick = { onSelectNavStyle(st) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = (if (st == navStyle) "● " else "○ ") + st.title,
                                    color = if (st == navStyle) LoKeeColors.Mint else LoKeeColors.TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                    }
                }

                item(key = "actions_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Button(
                            onClick = onOpenCrashLogs,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LoKeeColors.SurfaceElevated,
                                contentColor = LoKeeColors.TextPrimary
                            )
                        ) {
                            Text("Логи и краши (${CrashLogger.listLogs().size})", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onStartDemoCloud,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LoKeeColors.SurfaceElevated,
                                contentColor = LoKeeColors.MintBright
                            )
                        ) {
                            Text("Тест Fluid Cloud (Демо-тренировка)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Готово", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
fun CrashLogsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var logs by remember { mutableStateOf(CrashLogger.listLogs()) }
    var selectedFile by remember { mutableStateOf<File?>(logs.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoKeeColors.SurfaceCard,
        title = {
            Text("Логи и краши", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val snap = CrashLogger.exportDiagnosticSnapshot()
                            logs = CrashLogger.listLogs()
                            if (snap != null) selectedFile = snap
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.Mint, contentColor = LoKeeColors.MintInk)
                    ) {
                        Text("Снять лог", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        CrashLogger.clearLogs()
                        logs = emptyList()
                        selectedFile = null
                    }) {
                        Text("Очистить", color = LoKeeColors.Rose, fontSize = 12.sp)
                    }
                }

                if (logs.isEmpty()) {
                    Text(
                        text = "Крашей пока нет. При любой ошибке файл сохранится автоматически.",
                        color = LoKeeColors.TextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(logs, key = { it.name }) { file ->
                            val isSel = file == selectedFile
                            Text(
                                text = file.name,
                                color = if (isSel) LoKeeColors.Mint else LoKeeColors.TextPrimary,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) LoKeeColors.MintSoft else LoKeeColors.SurfaceElevated)
                                    .clickable { selectedFile = file }
                                    .padding(8.dp)
                            )
                        }
                    }

                    selectedFile?.let { file ->
                        val preview = remember(file) { CrashLogger.readLog(file).take(1200) }
                        Text(
                            text = preview,
                            color = LoKeeColors.Cyan,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(LoKeeColors.BgPureBlack)
                                .padding(8.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText(file.name, CrashLogger.readLog(file)))
                                    Toast.makeText(context, "Лог скопирован", Toast.LENGTH_SHORT).show()
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Копировать", color = LoKeeColors.Mint, fontSize = 11.5.sp, maxLines = 1)
                            }
                            TextButton(
                                onClick = { CrashLogger.shareLog(context, file) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Отправить", color = LoKeeColors.Cyan, fontSize = 11.5.sp, maxLines = 1)
                            }
                            TextButton(
                                onClick = {
                                    val res = CrashLogger.exportToDocuments(context, file)
                                    val msg = res.fold(
                                        onSuccess = { "Сохранено: $it" },
                                        onFailure = { "Ошибка: ${it.message}" }
                                    )
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("В Documents", color = LoKeeColors.Amber, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть", color = LoKeeColors.TextPrimary) }
        }
    )
}
