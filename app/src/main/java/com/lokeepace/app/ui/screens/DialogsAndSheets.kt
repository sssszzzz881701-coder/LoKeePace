package com.lokeepace.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.model.*
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun BleConnectDialog(
    isScanning: Boolean,
    showAll: Boolean,
    devices: List<BleDeviceInfo>,
    treadmillConnected: Boolean,
    hrConnected: Boolean,
    onToggleShowAll: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectTreadmill: (String) -> Unit,
    onDisconnectTreadmill: () -> Unit,
    onConnectHr: (String) -> Unit,
    onDisconnectHr: () -> Unit,
    onDismiss: () -> Unit
) {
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
                Text("BLE-устройства", color = LoKeeColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.Close, "Закрыть", tint = LoKeeColors.TextSecondary, modifier = Modifier.clickable(onClick = onDismiss))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isScanning) LoKeeColors.Rose else LoKeeColors.Mint)
                        .clickable { if (isScanning) onStopScan() else onStartScan() }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (isScanning) "Стоп" else "Поиск",
                        color = if (isScanning) LoKeeColors.OnRose else LoKeeColors.OnMint,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showAll, onCheckedChange = onToggleShowAll)
                    Text("Все BLE", color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                if (treadmillConnected) {
                    Text("Откл. дорожку", color = LoKeeColors.Rose, fontSize = 11.sp, modifier = Modifier.clickable(onClick = onDisconnectTreadmill))
                }
                if (hrConnected) {
                    Text("Откл. HR", color = LoKeeColors.Amber, fontSize = 11.sp, modifier = Modifier.clickable(onClick = onDisconnectHr))
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(devices, key = { it.address }) { d ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LoKeeColors.BgOled)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(d.name, color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${d.address} • ${d.rssi} дБм", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (d.isTreadmillCandidate || showAll) {
                                Text(
                                    text = "Дорожка",
                                    color = LoKeeColors.OnMint,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LoKeeColors.Mint)
                                        .clickable { onConnectTreadmill(d.address) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                            if (d.isHrCandidate || showAll) {
                                Text(
                                    text = "Пульс",
                                    color = LoKeeColors.OnRose,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LoKeeColors.Rose)
                                        .clickable { onConnectHr(d.address) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LogsDialog(
    bleLoggerEnabled: Boolean,
    onToggleBleLogger: (Boolean) -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf(CrashLogger.listLogs()) }
    var selected by remember { mutableStateOf<File?>(files.firstOrNull()) }
    val contentText = remember(selected) { selected?.let { CrashLogger.readLog(it) } ?: "Логов пока нет." }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f)
                .clip(shape)
                .background(LoKeeColors.SurfaceCard)
                .luminousBorder(shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Логи и диагностика", color = LoKeeColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.Close, "Закрыть", tint = LoKeeColors.TextSecondary, modifier = Modifier.clickable(onClick = onDismiss))
            }

            // One-tap export into Download/LoKeePace/
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LoKeeColors.Mint)
                        .clickable {
                            scope.launch {
                                val file = selected ?: CrashLogger.exportDiagnosticSnapshotAsync()
                                if (file != null) {
                                    CrashLogger.exportToDownloads(context, file)
                                        .onSuccess { msg -> onShowToast(msg) }
                                        .onFailure { onShowToast("Не удалось сохранить в Download: ${it.message}") }
                                } else {
                                    onShowToast("Нечего сохранять")
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Сохранить в Download", color = LoKeeColors.OnMint, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .weight(0.9f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LoKeeColors.SurfaceElevated)
                        .clickable {
                            val file = selected
                            if (file != null) CrashLogger.shareLog(context, file)
                            else onShowToast("Нет выбранного лога")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Поделиться", color = LoKeeColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("BLE Packet Logger (сжатие .gz)", color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Сохраняет сырые FTMS/FitShow/HR пакеты", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                }
                Switch(checked = bleLoggerEnabled, onCheckedChange = onToggleBleLogger)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Снять снимок",
                    color = LoKeeColors.Sky,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        scope.launch {
                            val snap = CrashLogger.exportDiagnosticSnapshotAsync()
                            files = CrashLogger.listLogs()
                            selected = snap ?: files.firstOrNull()
                            onShowToast(if (snap != null) "Снимок готов: ${snap.name}" else "Ошибка снимка")
                        }
                    }
                )
                Text(
                    text = "Очистить всё",
                    color = LoKeeColors.Rose,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        CrashLogger.clearLogs()
                        files = emptyList()
                        selected = null
                        onShowToast("Логи очищены")
                    }
                )
            }

            // File list with newest badge
            LazyColumn(modifier = Modifier.heightIn(max = 120.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(files) { idx, f ->
                    val isSel = f == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) LoKeeColors.MintSoft else LoKeeColors.BgOled)
                            .clickable { selected = f }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (idx == 0) {
                                Text(
                                    text = "Свежий",
                                    color = LoKeeColors.OnMint,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(LoKeeColors.Mint)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text(f.name, color = LoKeeColors.TextPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${(f.length() / 1024).coerceAtLeast(1)} КБ", color = LoKeeColors.TextSecondary, fontSize = 10.sp)
                    }
                }
            }

            // Log preview
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LoKeeColors.BgOled)
                    .padding(10.dp)
            ) {
                item {
                    Text(
                        text = contentText,
                        color = LoKeeColors.TextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    iconStyle: AppIconStyle,
    splashEnabled: Boolean,
    navStyle: NavCapsuleStyle,
    speedMode: TreadmillSpeedMode,
    hcWriteEnabled: Boolean,
    onSelectIcon: (AppIconStyle) -> Unit,
    onToggleSplash: (Boolean) -> Unit,
    onSelectNavStyle: (NavCapsuleStyle) -> Unit,
    onSelectSpeedMode: (TreadmillSpeedMode) -> Unit,
    onToggleHcWrite: (Boolean) -> Unit,
    onRequestHcPermissions: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .clip(shape)
                .background(LoKeeColors.SurfaceCard)
                .luminousBorder(shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Настройки", color = LoKeeColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.Close, "Закрыть", tint = LoKeeColors.TextSecondary, modifier = Modifier.clickable(onClick = onDismiss))
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text("Диапазон скорости RFX T340F", color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TreadmillSpeedMode.entries.forEach { mode ->
                            val active = mode == speedMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) LoKeeColors.Mint else LoKeeColors.BgOled)
                                    .clickable { onSelectSpeedMode(mode) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mode.label, color = if (active) LoKeeColors.OnMint else LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Запись в Health Connect", color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("По умолчанию выключена. DEMO никогда не пишется.", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                        }
                        Switch(checked = hcWriteEnabled, onCheckedChange = onToggleHcWrite)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Запросить права Health Connect →",
                        color = LoKeeColors.Sky,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onRequestHcPermissions)
                    )
                }

                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LoKeeColors.BgOled)
                            .clickable {
                                try {
                                    val action = if (android.os.Build.VERSION.SDK_INT >= 36) {
                                        Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS
                                    } else {
                                        Settings.ACTION_APP_NOTIFICATION_SETTINGS
                                    }
                                    val i = Intent(action).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    context.startActivity(i)
                                } catch (_: ActivityNotFoundException) {
                                    val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    runCatching { context.startActivity(fallback) }
                                }
                            }
                            .padding(12.dp)
                    ) {
                        Column {
                            Text("Live Updates / Fluid Cloud", color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Открыть системное разрешение продвижения уведомлений", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }

                item {
                    Text("Иконка приложения", color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Сменится безопасно при сворачивании приложения.", color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppIconStyle.entries.forEach { st ->
                            val active = st == iconStyle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) LoKeeColors.MintSoft else LoKeeColors.BgOled)
                                    .clickable { onSelectIcon(st) }
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(st.title, color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(st.subtitle, color = LoKeeColors.TextSecondary, fontSize = 11.sp)
                                }
                                if (active) Icon(Icons.Rounded.Check, null, tint = LoKeeColors.Mint)
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Анимация запуска", color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = splashEnabled, onCheckedChange = onToggleSplash)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Стиль нижней капсулы", color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NavCapsuleStyle.entries.forEach { st ->
                            val active = st == navStyle
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) LoKeeColors.Mint else LoKeeColors.BgOled)
                                    .clickable { onSelectNavStyle(st) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.title, color = if (active) LoKeeColors.OnMint else LoKeeColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GoalWorkoutSheet(
    initialType: GoalType,
    initialValue: Double,
    autoSlowdown: Boolean,
    onStart: (GoalType, Double, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember { mutableStateOf(initialType) }
    var value by remember { mutableDoubleStateOf(initialValue) }
    var slowdown by remember { mutableStateOf(autoSlowdown) }

    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(LoKeeColors.SurfaceCard)
                .luminousBorder(shape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Тренировка по цели", color = LoKeeColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                GoalType.entries.forEach { gt ->
                    val active = gt == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) LoKeeColors.Mint else LoKeeColors.BgOled)
                            .clickable {
                                type = gt
                                value = when (gt) {
                                    GoalType.TIME -> 20.0
                                    GoalType.DISTANCE -> 3.0
                                    GoalType.CALORIES -> 250.0
                                    GoalType.STEPS -> 3000.0
                                }
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(gt.label, color = if (active) LoKeeColors.OnMint else LoKeeColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            val step = when (type) {
                GoalType.TIME -> 5.0
                GoalType.DISTANCE -> 0.5
                GoalType.CALORIES -> 50.0
                GoalType.STEPS -> 500.0
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LoKeeColors.SurfaceElevated)
                        .clickable { value = (value - step).coerceAtLeast(step) },
                    contentAlignment = Alignment.Center
                ) { Text("−", color = LoKeeColors.TextPrimary, fontSize = 22.sp) }
                Text(
                    text = if (type == GoalType.DISTANCE) "${String.format(Locale.US, "%.1f", value)} ${type.unit}"
                    else "${value.toInt()} ${type.unit}",
                    color = LoKeeColors.MintBright,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LoKeeColors.SurfaceElevated)
                        .clickable { value += step },
                    contentAlignment = Alignment.Center
                ) { Text("+", color = LoKeeColors.TextPrimary, fontSize = 22.sp) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Плавное замедление в конце", color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                Switch(checked = slowdown, onCheckedChange = { slowdown = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(LoKeeColors.Mint)
                        .clickable { onStart(type, value, slowdown, false) },
                    contentAlignment = Alignment.Center
                ) { Text("Старт", color = LoKeeColors.OnMint, fontWeight = FontWeight.Bold) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(LoKeeColors.SurfaceElevated)
                        .clickable { onStart(type, value, slowdown, true) },
                    contentAlignment = Alignment.Center
                ) { Text("DEMO", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
fun CustomIntervalSheet(
    speedMode: TreadmillSpeedMode,
    onSaveAndStart: (CustomWorkoutPreset, Boolean) -> Unit,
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
                Text("−", color = LoKeeColors.TextPrimary, fontSize = 20.sp, modifier = Modifier.clickable { repeats = (repeats - 1).coerceAtLeast(1) })
                Text("+", color = LoKeeColors.TextPrimary, fontSize = 20.sp, modifier = Modifier.clickable { repeats = (repeats + 1).coerceAtMost(10) })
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
            }
            val preset = CustomWorkoutPreset(
                id = "custom_${System.currentTimeMillis()}",
                name = name.ifBlank { "Интервалы" },
                speedMode = speedMode,
                blocks = blocks,
                repeats = repeats
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(LoKeeColors.Mint)
                        .clickable { onSaveAndStart(preset, false) },
                    contentAlignment = Alignment.Center
                ) { Text("Сохранить и старт", color = LoKeeColors.OnMint, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                Box(
                    modifier = Modifier
                        .weight(0.9f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(LoKeeColors.SurfaceElevated)
                        .clickable { onSaveAndStart(preset, true) },
                    contentAlignment = Alignment.Center
                ) { Text("DEMO", color = LoKeeColors.TextPrimary, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
fun WalkingPresetsSheet(
    presets: List<WalkPreset>,
    onSelect: (WalkPreset) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.80f)
                .clip(shape)
                .background(LoKeeColors.SurfaceCard)
                .luminousBorder(shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Прогулки RFX T340F (1–6 км/ч)", color = LoKeeColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.Close, "Закрыть", tint = LoKeeColors.TextSecondary, modifier = Modifier.clickable(onClick = onDismiss))
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets, key = { it.id }) { p ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LoKeeColors.BgOled)
                            .clickable { onSelect(p) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(p.title, color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(p.subtitle, color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                        Text("${p.totalMinutes} мин • ~${p.estimatedSteps} шагов", color = LoKeeColors.Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun TipsFaqSheet(
    items: List<FaqItem>,
    lubeHours: Double,
    onResetLube: () -> Unit,
    onDismiss: () -> Unit
) {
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
                Text("Советы и FAQ", color = LoKeeColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.Close, "Закрыть", tint = LoKeeColors.TextSecondary, modifier = Modifier.clickable(onClick = onDismiss))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoKeeColors.BgOled)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Счётчик смазки полотна", color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("${String.format(Locale.US, "%.1f", lubeHours)} ч с последней смазки (норма 20 ч)", color = LoKeeColors.Amber, fontSize = 11.sp)
                }
                Text(
                    "Сбросить",
                    color = LoKeeColors.OnMint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LoKeeColors.Mint)
                        .clickable(onClick = onResetLube)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LoKeeColors.BgOled)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(item.category, color = LoKeeColors.Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(item.title, color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(item.body, color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
