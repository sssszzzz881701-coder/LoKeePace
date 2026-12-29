package com.lokeepace.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokeepace.app.model.ConnectionStatusState
import com.lokeepace.app.model.CustomWorkoutPreset
import com.lokeepace.app.model.IntervalBlock
import com.lokeepace.app.model.WalkPreset
import com.lokeepace.app.ui.components.TopHeaderBar
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlansScreen(
    connectionStatus: ConnectionStatusState,
    walkingPresets: List<WalkPreset>,
    customPresets: List<CustomWorkoutPreset>,
    onStartBlocks: (title: String, blocks: List<IntervalBlock>) -> Unit,
    onCreateCustom: () -> Unit,
    onDeleteCustom: (String) -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val filters = listOf("Все", "Ходьба 1–6", "Мои интервалы")
    var selectedFilter by remember { mutableStateOf("Все") }

    Column(modifier = Modifier.fillMaxSize()) {
        TopHeaderBar(
            title = "Планы",
            connectionStatus = connectionStatus,
            onOpenBle = {},
            onOpenLogs = onOpenLogs,
            onOpenSettings = onOpenSettings,
            showDeviceStatus = false
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            stickyHeader {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LoKeeColors.BgOled)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filters) { f ->
                        val active = f == selectedFilter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (active) LoKeeColors.Mint else LoKeeColors.SurfaceCard)
                                .clickable { selectedFilter = f }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = f,
                                color = if (active) LoKeeColors.OnMint else LoKeeColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(LoKeeColors.Violet.copy(alpha = 0.22f))
                                .clickable(onClick = onCreateCustom)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Add, null, tint = LoKeeColors.VioletBright, modifier = Modifier.size(16.dp))
                                Text("Создать", color = LoKeeColors.VioletBright, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (selectedFilter == "Все" || selectedFilter == "Мои интервалы") {
                if (customPresets.isNotEmpty()) {
                    item {
                        Text("Мои интервалы", color = LoKeeColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    items(customPresets, key = { "c_${it.id}" }) { preset ->
                        val shape = RoundedCornerShape(18.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(LoKeeColors.SurfaceCard)
                                .luminousBorder(shape, topColor = LoKeeColors.Violet.copy(alpha = 0.45f))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name,
                                    color = LoKeeColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${preset.speedMode.label} • ${preset.totalSeconds / 60} мин • ${preset.blocks.size} бл. ×${preset.repeats}",
                                    color = LoKeeColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Удалить",
                                    tint = LoKeeColors.TextSecondary,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clickable { onDeleteCustom(preset.id) }
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(LoKeeColors.Mint)
                                        .clickable { onStartBlocks(preset.name, preset.flattenedBlocks()) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = LoKeeColors.OnMint, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                } else if (selectedFilter == "Мои интервалы") {
                    item {
                        Text(
                            text = "Пока нет сохранённых программ. Нажми «Создать», чтобы собрать свою интервалку.",
                            color = LoKeeColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }

            if (selectedFilter == "Все" || selectedFilter == "Ходьба 1–6") {
                item {
                    Text(
                        "Программы ходьбы RFX T340F (1–6 км/ч)",
                        color = LoKeeColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(walkingPresets, key = { "w_${it.id}" }) { preset ->
                    val shape = RoundedCornerShape(18.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(LoKeeColors.SurfaceCard)
                            .luminousBorder(shape, topColor = LoKeeColors.Mint.copy(alpha = 0.35f))
                            .clickable { onStartBlocks(preset.title, preset.blocks) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = preset.title,
                                color = LoKeeColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = preset.subtitle,
                                color = LoKeeColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${preset.totalMinutes} мин • ~${preset.estimatedSteps} шагов",
                                color = LoKeeColors.Mint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(LoKeeColors.Mint)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = LoKeeColors.OnMint, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
