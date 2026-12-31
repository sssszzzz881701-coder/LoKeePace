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
import com.lokeepace.app.model.HapticStrength
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.ui.components.GentleCapsuleHaptics
import com.lokeepace.app.ui.components.LoKeeIconMark
import com.lokeepace.app.ui.theme.LoKeeColors
import java.io.File
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lokeepace.app.model.CustomWorkoutPreset
import com.lokeepace.app.model.IntervalBlock
import com.lokeepace.app.model.TreadmillSpeedMode
import com.lokeepace.app.ui.theme.luminousBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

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
    onDisconnectTreadmill: () -> Unit = {},
    onDisconnectHr: () -> Unit = {},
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = onDisconnectTreadmill, modifier = Modifier.weight(1f)) {
                        Text("Откл. дорожку", color = LoKeeColors.Rose, fontSize = 11.5.sp, maxLines = 1)
                    }
                    TextButton(onClick = onDisconnectHr, modifier = Modifier.weight(1f)) {
                        Text("Откл. часы", color = LoKeeColors.Amber, fontSize = 11.5.sp, maxLines = 1)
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
    hapticStrength: HapticStrength = HapticStrength.COMFORTABLE,
    userWeightKg: Int = 78,
    dailyKcalGoal: Int = 500,
    healthAuthorized: Boolean,
    healthWriteEnabled: Boolean = false,
    blePacketLoggerEnabled: Boolean = false,
    speedMode: TreadmillSpeedMode = TreadmillSpeedMode.PANEL_1_6,
    onSelectHapticStrength: (HapticStrength) -> Unit = {},
    onUpdateWeightKg: (Int) -> Unit = {},
    onUpdateDailyKcalGoal: (Int) -> Unit = {},
    onToggleHealthWrite: (Boolean) -> Unit = {},
    onToggleBlePacketLogger: (Boolean) -> Unit = {},
    onSelectSpeedMode: (TreadmillSpeedMode) -> Unit = {},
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
    val ctx = LocalContext.current
    val previewHaptics = remember(ctx) { GentleCapsuleHaptics(ctx.applicationContext, hapticStrength) }
    var activeSection by remember { mutableStateOf(0) } // 0 = Профиль, 1 = Настройки

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoKeeColors.SurfaceCard,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (activeSection == 0) "Профиль" else "Настройки",
                        color = LoKeeColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text("v${BuildConfig.VERSION_NAME}", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LoKeeColors.SurfaceElevated)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Профиль", "Настройки").forEachIndexed { idx, label ->
                        val active = activeSection == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) LoKeeColors.MintSoft else Color.Transparent)
                                .clickable { activeSection = idx }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) LoKeeColors.MintBright else LoKeeColors.TextSecondary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeSection == 0) {
                    item(key = "profile_metrics") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(LoKeeColors.SurfaceElevated)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Параметры для расчёта", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Вес", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("Для точности калорий", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(LoKeeColors.SurfaceCard)
                                            .clickable { onUpdateWeightKg((userWeightKg - 1).coerceAtLeast(35)) },
                                        contentAlignment = Alignment.Center
                                    ) { Text("−", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold) }
                                    Text("$userWeightKg кг", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(LoKeeColors.SurfaceCard)
                                            .clickable { onUpdateWeightKg((userWeightKg + 1).coerceAtMost(200)) },
                                        contentAlignment = Alignment.Center
                                    ) { Text("+", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold) }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Цель дня", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("Активные килокалории", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(LoKeeColors.SurfaceCard)
                                            .clickable { onUpdateDailyKcalGoal((dailyKcalGoal - 50).coerceAtLeast(100)) },
                                        contentAlignment = Alignment.Center
                                    ) { Text("−", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold) }
                                    Text("$dailyKcalGoal", color = LoKeeColors.MintBright, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(LoKeeColors.SurfaceCard)
                                            .clickable { onUpdateDailyKcalGoal((dailyKcalGoal + 50).coerceAtMost(3000)) },
                                        contentAlignment = Alignment.Center
                                    ) { Text("+", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }

                    item(key = "profile_health_connect") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(LoKeeColors.SurfaceElevated)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Google Здоровье (только запись)", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                "Передаём только шаги, пульс, скорость, дистанцию и калории. Историю из «Здоровья» не читаем.",
                                color = LoKeeColors.TextSecondary,
                                fontSize = 11.5.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Автозапись тренировок", color = LoKeeColors.TextPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                Switch(checked = healthWriteEnabled, onCheckedChange = onToggleHealthWrite)
                            }
                            Button(
                                onClick = onRequestHealthPermissions,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (healthAuthorized) LoKeeColors.SurfaceCard else LoKeeColors.Mint,
                                    contentColor = if (healthAuthorized) LoKeeColors.MintBright else LoKeeColors.MintInk
                                )
                            ) {
                                Text(
                                    if (healthAuthorized) "✓ Права записи выданы" else "Выдать права на запись",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    item(key = "haptic_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Сила виброотклика (OnePlus 15)", color = LoKeeColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HapticStrength.entries.forEach { level ->
                                    val active = level == hapticStrength
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) LoKeeColors.MintSoft else LoKeeColors.SurfaceElevated)
                                            .border(1.dp, if (active) LoKeeColors.Mint else Color.Transparent, RoundedCornerShape(10.dp))
                                            .clickable {
                                                previewHaptics.preview(level)
                                                onSelectHapticStrength(level)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = level.label,
                                            color = if (active) LoKeeColors.MintBright else LoKeeColors.TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("BLE Packet Logger (.jsonl.gz)", color = LoKeeColors.TextPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                Switch(checked = blePacketLoggerEnabled, onCheckedChange = onToggleBlePacketLogger)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(TreadmillSpeedMode.PANEL_1_6, TreadmillSpeedMode.RUNNING_1_14).forEach { m ->
                                    val active = m == speedMode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) LoKeeColors.MintSoft else LoKeeColors.SurfaceElevated)
                                            .border(1.dp, if (active) LoKeeColors.Mint else Color.Transparent, RoundedCornerShape(12.dp))
                                            .clickable { onSelectSpeedMode(m) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            if (m == TreadmillSpeedMode.PANEL_1_6) "Панель 1–6" else "Бег 1–14",
                                            color = if (active) LoKeeColors.Mint else LoKeeColors.TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    val promoIntent = Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS")
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                    val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                    runCatching { ctx.startActivity(promoIntent) }
                                        .onFailure { runCatching { ctx.startActivity(fallback) } }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LoKeeColors.SurfaceElevated,
                                    contentColor = LoKeeColors.Sky
                                )
                            ) {
                                Text("Уведомления Fluid Cloud", fontWeight = FontWeight.Bold)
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
    var logs by remember { mutableStateOf<List<File>>(emptyList()) }
    var selectedFile by remember { mutableStateOf<File?>(null) }
    var previewText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { CrashLogger.listLogs() }
        logs = loaded
        selectedFile = loaded.firstOrNull()
    }
    LaunchedEffect(selectedFile) {
        val f = selectedFile
        previewText = if (f != null) withContext(Dispatchers.IO) { CrashLogger.readLog(f).take(1200) } else ""
    }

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
                        itemsIndexed(logs, key = { _, f -> f.name }) { idx, file ->
                            val isSel = file == selectedFile
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) LoKeeColors.MintSoft else LoKeeColors.SurfaceElevated)
                                    .clickable { selectedFile = file }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = file.name,
                                    color = if (isSel) LoKeeColors.Mint else LoKeeColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1
                                )
                                if (idx == 0) {
                                    Text(
                                        text = "Свежий",
                                        color = LoKeeColors.MintInk,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(LoKeeColors.Mint)
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    selectedFile?.let { file ->
                        Text(
                            text = previewText,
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


@Composable
fun CustomIntervalSheet(
    speedMode: TreadmillSpeedMode,
    savedPresets: List<CustomWorkoutPreset> = emptyList(),
    onSaveAndStart: (CustomWorkoutPreset, Boolean) -> Unit,
    onDeletePreset: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("Мои интервалы") }
    var repeats by remember { mutableIntStateOf(2) }
    var blocks by remember {
        mutableStateOf(
            listOf(
                IntervalBlock("Разминка", 120, 3.0.coerceIn(speedMode.minKmh, speedMode.maxKmh)),
                IntervalBlock("Рабочий отрезок", 180, 5.5.coerceIn(speedMode.minKmh, speedMode.maxKmh)),
                IntervalBlock("Заминка", 90, 2.5.coerceIn(speedMode.minKmh, speedMode.maxKmh))
            )
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.82f)
                .clip(shape)
                .background(LoKeeColors.SurfaceCard)
                .luminousBorder(shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Своя интервалка", color = LoKeeColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.Close, "Закрыть", tint = LoKeeColors.TextSecondary, modifier = Modifier.clickable(onClick = onDismiss))
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Повторов: $repeats", color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("−", color = LoKeeColors.TextPrimary, fontSize = 20.sp, modifier = Modifier.clickable { repeats = (repeats - 1).coerceAtLeast(1) }.padding(horizontal = 6.dp))
                Text("+", color = LoKeeColors.TextPrimary, fontSize = 20.sp, modifier = Modifier.clickable { repeats = (repeats + 1).coerceAtMost(10) }.padding(horizontal = 6.dp))
                Spacer(Modifier.weight(1f))
                Text(
                    "+ Блок",
                    color = LoKeeColors.Mint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        blocks = blocks + IntervalBlock("Блок ${blocks.size + 1}", 60, 4.0.coerceIn(speedMode.minKmh, speedMode.maxKmh))
                    }
                )
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(blocks) { idx, b ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LoKeeColors.BgOled)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.title, color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${b.durationSec} с • ${String.format(Locale.US, "%.1f", b.speedKmh)} км/ч", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("−км/ч", color = LoKeeColors.Sky, fontSize = 11.sp, modifier = Modifier.clickable {
                                val next = (b.speedKmh - 0.5).coerceIn(speedMode.minKmh, speedMode.maxKmh)
                                blocks = blocks.toMutableList().also { it[idx] = b.copy(speedKmh = next) }
                            })
                            Text("+км/ч", color = LoKeeColors.Mint, fontSize = 11.sp, modifier = Modifier.clickable {
                                val next = (b.speedKmh + 0.5).coerceIn(speedMode.minKmh, speedMode.maxKmh)
                                blocks = blocks.toMutableList().also { it[idx] = b.copy(speedKmh = next) }
                            })
                            if (blocks.size > 1) {
                                Icon(Icons.Rounded.Delete, null, tint = LoKeeColors.Rose, modifier = Modifier.size(18.dp).clickable {
                                    blocks = blocks.toMutableList().also { it.removeAt(idx) }
                                })
                            }
                        }
                    }
                }
                if (savedPresets.isNotEmpty()) {
                    item(key = "saved_hdr") {
                        Text("Сохранённые пресеты", color = LoKeeColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                    }
                    items(savedPresets, key = { it.id }) { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(LoKeeColors.SurfaceElevated)
                                .clickable { onSaveAndStart(preset, false) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(preset.name, color = LoKeeColors.TextPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.Delete, null, tint = LoKeeColors.Rose, modifier = Modifier.size(16.dp).clickable { onDeletePreset(preset.id) })
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSaveAndStart(CustomWorkoutPreset(java.util.UUID.randomUUID().toString(), name.ifBlank { "Мои интервалы" }, speedMode, blocks, repeats), true)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.SurfaceElevated, contentColor = LoKeeColors.Amber)
                ) {
                    Text("Демо", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Button(
                    onClick = {
                        onSaveAndStart(CustomWorkoutPreset(java.util.UUID.randomUUID().toString(), name.ifBlank { "Мои интервалы" }, speedMode, blocks, repeats), false)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = LoKeeColors.Mint, contentColor = LoKeeColors.MintInk)
                ) {
                    Text("Сохранить и старт", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}
