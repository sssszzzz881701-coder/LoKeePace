package com.lokeepace.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lokeepace.app.audio.ProceduralMusicEngine
import com.lokeepace.app.model.AudioEngineState
import com.lokeepace.app.model.CoachVoiceGender
import com.lokeepace.app.model.MusicGenre
import com.lokeepace.app.model.TrackFeedback
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

@Composable
fun MusicCoachSheet(
    audioState: AudioEngineState,
    onSelectGenre: (MusicGenre) -> Unit,
    onToggleVocal: (Boolean) -> Unit,
    onTogglePlay: () -> Unit,
    onNextVariation: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onFeedback: (TrackFeedback) -> Unit,
    onToggleCoach: () -> Unit,
    onSelectCoachGender: (CoachVoiceGender) -> Unit,
    onChangeHrLimit: (Int) -> Unit,
    onPreviewCoach: () -> Unit,
    onToggleNightGen: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val cardShape = RoundedCornerShape(28.dp)
        val glassBg = Brush.verticalGradient(
            listOf(LoKeeColors.SurfaceHeroTop, LoKeeColors.SurfaceCardBottom)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 720.dp)
                .clip(cardShape)
                .background(glassBg)
                .luminousBorder(cardShape, topColor = LoKeeColors.BorderTopSpecular)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(LoKeeColors.Violet.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = LoKeeColors.VioletBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Музыка и Голосовой тренер",
                            color = LoKeeColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Адаптивный ритм под скорость и пульс",
                            color = LoKeeColors.TextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(LoKeeColors.SurfaceElevated)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = LoKeeColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Live Transport Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(LoKeeColors.SurfaceCard)
                    .luminousBorder(
                        RoundedCornerShape(20.dp),
                        topColor = if (audioState.musicPlaying) LoKeeColors.Mint.copy(alpha = 0.5f) else LoKeeColors.BorderMid
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            audioState.currentTrackLabel,
                            color = LoKeeColors.TextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (audioState.isDucked) {
                                "${audioState.currentBpm} BPM · Приглушено для тренера"
                            } else {
                                "${audioState.currentBpm} BPM · Зона пульса ${audioState.hrZone}/5"
                            },
                            color = if (audioState.isDucked) LoKeeColors.Cyan else LoKeeColors.Mint,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(LoKeeColors.SurfaceElevated)
                                .clickable { onNextVariation() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SkipNext, "Другой рисунок", tint = LoKeeColors.TextPrimary, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (audioState.musicPlaying) LoKeeColors.Mint else LoKeeColors.Violet)
                                .clickable { onTogglePlay() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (audioState.musicPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = LoKeeColors.MintInk,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Like / Dislike row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val liked = audioState.currentFeedback == TrackFeedback.LIKED
                    val disliked = audioState.currentFeedback == TrackFeedback.DISLIKED
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (liked) LoKeeColors.Mint.copy(alpha = 0.22f) else LoKeeColors.SurfaceElevated)
                            .clickable { onFeedback(TrackFeedback.LIKED) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.ThumbUp,
                            null,
                            tint = if (liked) LoKeeColors.Mint else LoKeeColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "  Нравится",
                            color = if (liked) LoKeeColors.Mint else LoKeeColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (disliked) LoKeeColors.Rose.copy(alpha = 0.20f) else LoKeeColors.SurfaceElevated)
                            .clickable { onFeedback(TrackFeedback.DISLIKED) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.ThumbDown,
                            null,
                            tint = if (disliked) LoKeeColors.Rose else LoKeeColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "  Другой",
                            color = if (disliked) LoKeeColors.Rose else LoKeeColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Music volume slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Громкость", color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                    Slider(
                        value = audioState.musicVolume,
                        onValueChange = onVolumeChange,
                        valueRange = 0.1f..1.0f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = LoKeeColors.Mint,
                            activeTrackColor = LoKeeColors.Mint,
                            inactiveTrackColor = LoKeeColors.TrackDark
                        )
                    )
                    Text("${(audioState.musicVolume * 100).toInt()}%", color = LoKeeColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Text(
                    ProceduralMusicEngine.DEMO_SYNTH_DISCLAIMER,
                    color = LoKeeColors.TextSecondary,
                    fontSize = 10.5.sp
                )
            }

            // Genre Selector (2x2 grid)
            Text("Стиль генерации", color = LoKeeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            val genres = MusicGenre.entries
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                genres.chunked(2).forEach { rowGenres ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowGenres.forEach { g ->
                            val selected = g == audioState.genre
                            val score = audioState.genreScores[g] ?: 0
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) LoKeeColors.MintSoft else LoKeeColors.SurfaceCard)
                                    .luminousBorder(
                                        RoundedCornerShape(16.dp),
                                        topColor = if (selected) LoKeeColors.Mint else LoKeeColors.BorderMid
                                    )
                                    .clickable { onSelectGenre(g) }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        g.title,
                                        color = if (selected) LoKeeColors.MintBright else LoKeeColors.TextPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (score != 0) {
                                        Text(
                                            text = if (score > 0) "+$score" else "$score",
                                            color = if (score > 0) LoKeeColors.Mint else LoKeeColors.Rose,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    g.subtitle,
                                    color = LoKeeColors.TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Vocal vs Instrumental
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LoKeeColors.SurfaceCard)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Вокальная мелодия", color = LoKeeColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (audioState.vocalMelodyEnabled) "Включена (лид-линия / вокал)" else "Чистый инструментал без голоса",
                        color = LoKeeColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
                Switch(
                    checked = audioState.vocalMelodyEnabled,
                    onCheckedChange = onToggleVocal,
                    colors = SwitchDefaults.colors(checkedThumbColor = LoKeeColors.MintInk, checkedTrackColor = LoKeeColors.Mint)
                )
            }

            // Voice Coach Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(LoKeeColors.SurfaceCard)
                    .luminousBorder(RoundedCornerShape(20.dp), topColor = LoKeeColors.Cyan.copy(alpha = 0.35f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, null, tint = LoKeeColors.Cyan, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Голосовой тренер-наблюдатель",
                                color = LoKeeColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Мягко приглушает музыку при подсказке",
                                color = LoKeeColors.TextSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Switch(
                        checked = audioState.coachEnabled,
                        onCheckedChange = { onToggleCoach() },
                        colors = SwitchDefaults.colors(checkedThumbColor = LoKeeColors.MintInk, checkedTrackColor = LoKeeColors.Cyan)
                    )
                }

                // Voice gender chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CoachVoiceGender.entries.forEach { gender ->
                        val active = gender == audioState.coachGender
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) LoKeeColors.Cyan.copy(alpha = 0.18f) else LoKeeColors.SurfaceElevated)
                                .luminousBorder(
                                    RoundedCornerShape(14.dp),
                                    topColor = if (active) LoKeeColors.Cyan else Color.Transparent
                                )
                                .clickable { onSelectCoachGender(gender) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                gender.title,
                                color = if (active) LoKeeColors.Cyan else LoKeeColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(gender.subtitle, color = LoKeeColors.TextSecondary, fontSize = 10.5.sp)
                        }
                    }
                }

                // HR alert threshold
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Мягко предупредить при пульсе выше", color = LoKeeColors.TextSecondary, fontSize = 12.sp)
                        Text("${audioState.coachHrLimitBpm} уд/мин", color = LoKeeColors.Coral, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = audioState.coachHrLimitBpm.toFloat(),
                        onValueChange = { onChangeHrLimit(it.toInt()) },
                        valueRange = 115f..195f,
                        colors = SliderDefaults.colors(
                            thumbColor = LoKeeColors.Coral,
                            activeTrackColor = LoKeeColors.Coral,
                            inactiveTrackColor = LoKeeColors.TrackDark
                        )
                    )
                }

                Button(
                    onClick = onPreviewCoach,
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LoKeeColors.Cyan,
                        contentColor = LoKeeColors.OnSky
                    )
                ) {
                    Text(
                        if (audioState.coachSpeaking) "Тренер говорит…" else "Проверить голос и приглушение музыки",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                if (!audioState.lastCoachCue.isNullOrBlank()) {
                    Text(
                        "Последняя фраза: «${audioState.lastCoachCue}»",
                        color = LoKeeColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }

            // Night charging generation template card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LoKeeColors.SurfaceCard)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = LoKeeColors.Amber, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ночная генерация на зарядке", color = LoKeeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Заготовка для ACE-Step 1.5 / облачного кэша по твоей карте вкусов",
                        color = LoKeeColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = audioState.nightGenerationOnCharge,
                    onCheckedChange = onToggleNightGen,
                    colors = SwitchDefaults.colors(checkedThumbColor = LoKeeColors.MintInk, checkedTrackColor = LoKeeColors.Amber)
                )
            }

            Spacer(Modifier.height(2.dp))
        }
    }
}
