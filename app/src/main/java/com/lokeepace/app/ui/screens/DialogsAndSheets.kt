package com.lokeepace.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
    val scope = rememberCoroutineScope()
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
                            scope.launch {
                                val snap = CrashLogger.exportDiagnosticSnapshotAsync()
                                logs = CrashLogger.listLogs()
                                if (snap != null) selectedFile = snap
                            }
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
                                    val res = CrashLogger.exportToDownloads(context, file)
                                    val msg = res.fold(
                                        onSuccess = { "Сохранено: $it" },
                                        onFailure = { "Ошибка: ${it.message}" }
                                    )
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("В Download", color = LoKeeColors.Amber, fontSize = 11.5.sp, maxLines = 1)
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


@Composable
fun GoalWorkoutSheet(
    initialType: com.lokeepace.app.model.GoalType,
    initialValue: Double,
    autoSlowdown: Boolean,
    onStart: (com.lokeepace.app.model.GoalType, Double, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember { mutableStateOf(initialType) }
    var value by remember { mutableDoubleStateOf(initialValue) }
    var slowdown by remember { mutableStateOf(autoSlowdown) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoKeeColors.SurfaceCard,
        title = { Text("Тренировка по цели", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    com.lokeepace.app.model.GoalType.entries.forEach { gt ->
                        val active = gt == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) LoKeeColors.MintPill else LoKeeColors.SurfaceElevated)
                                .clickable {
                                    type = gt
                                    value = when (gt) {
                                        com.lokeepace.app.model.GoalType.TIME -> 20.0
                                        com.lokeepace.app.model.GoalType.DISTANCE -> 3.0
                                        com.lokeepace.app.model.GoalType.CALORIES -> 250.0
                                        com.lokeepace.app.model.GoalType.STEPS -> 3000.0
                                    }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = gt.label,
                                color = if (active) LoKeeColors.OnMint else LoKeeColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                val step = when (type) {
                    com.lokeepace.app.model.GoalType.TIME -> 5.0
                    com.lokeepace.app.model.GoalType.DISTANCE -> 0.5
                    com.lokeepace.app.model.GoalType.CALORIES -> 50.0
                    com.lokeepace.app.model.GoalType.STEPS -> 500.0
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { value = (value - step).coerceAtLeast(step) }) { Text("−", fontSize = 22.sp, color = LoKeeColors.TextPrimary) }
                    Text(
                        text = if (type == com.lokeepace.app.model.GoalType.DISTANCE) String.format(java.util.Locale.US, "%.1f %s", value, type.unit)
                        else "${value.toInt()} ${type.unit}",
                        color = LoKeeColors.MintBright,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { value += step }) { Text("+", fontSize = 22.sp, color = LoKeeColors.TextPrimary) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Замедление в конце", color = LoKeeColors.TextSecondary, fontSize = 13.sp)
                    Switch(checked = slowdown, onCheckedChange = { slowdown = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onStart(type, value, slowdown, false) },
                colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.MintPill, contentColor = LoKeeColors.OnMint)
            ) { Text("Старт", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = { onStart(type, value, slowdown, true) }) { Text("DEMO", color = LoKeeColors.Cyan) }
        }
    )
}

@Composable
fun WalkingPresetsSheet(
    presets: List<com.lokeepace.app.model.WalkPreset>,
    onSelect: (com.lokeepace.app.model.WalkPreset) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoKeeColors.SurfaceCard,
        title = { Text("Прогулки RFX T340F (1–6 км/ч)", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets, key = { it.id }) { p ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LoKeeColors.SurfaceElevated)
                            .clickable { onSelect(p) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(p.title, color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(p.subtitle, color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                        Text("${p.totalMinutes} мин · ~${p.estimatedSteps} шагов", color = LoKeeColors.MintBright, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть", color = LoKeeColors.TextSecondary) } }
    )
}

@Composable
fun TipsFaqSheet(
    items: List<com.lokeepace.app.model.FaqItem>,
    lubeHours: Double,
    onResetLube: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoKeeColors.SurfaceCard,
        title = { Text("Советы и FAQ", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LoKeeColors.SurfaceElevated)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Смазка RFX T340F", color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("${String.format(java.util.Locale.US, "%.1f", lubeHours)} ч / 20 ч", color = LoKeeColors.Amber, fontSize = 11.sp)
                        }
                        TextButton(onClick = onResetLube) { Text("Сбросить", color = LoKeeColors.MintBright) }
                    }
                }
                items(items, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LoKeeColors.SurfaceElevated)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(item.category, color = LoKeeColors.MintBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(item.title, color = LoKeeColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Text(item.body, color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть", color = LoKeeColors.TextSecondary) } }
    )
}
