package com.lokeepace.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VolumeOff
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
import com.lokeepace.app.model.AudioEngineState
import com.lokeepace.app.model.ModelDownloadState
import com.lokeepace.app.model.MusicGenerationState
import com.lokeepace.app.model.TrackFeedback
import com.lokeepace.app.ui.theme.LoKeeColors
import com.lokeepace.app.ui.theme.luminousBorder

@Composable
fun MusicCoachPill(
    audioState: AudioEngineState,
    onOpenSheet: () -> Unit,
    onTogglePlay: () -> Unit,
    onToggleCoach: () -> Unit,
    onFeedback: (TrackFeedback) -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(if (compact) 18.dp else 22.dp)
    val glass = Brush.verticalGradient(
        listOf(LoKeeColors.SurfaceGlassTop, LoKeeColors.SurfaceGlassBottom)
    )
    val isDownloading = audioState.modelState is ModelDownloadState.Downloading
    val isGenerating = audioState.generationState is MusicGenerationState.Generating
    val modelReady = audioState.modelState is ModelDownloadState.Ready

    val borderTop = when {
        audioState.coachSpeaking -> LoKeeColors.Cyan.copy(alpha = 0.65f)
        isGenerating || isDownloading -> LoKeeColors.VioletBright.copy(alpha = 0.55f)
        audioState.musicPlaying -> LoKeeColors.Mint.copy(alpha = 0.45f)
        !modelReady -> LoKeeColors.Amber.copy(alpha = 0.40f)
        else -> LoKeeColors.BorderTopSpecular
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass)
            .luminousBorder(shape, topColor = borderTop)
            .clickable { onOpenSheet() }
            .padding(
                horizontal = if (compact) 10.dp else 14.dp,
                vertical = if (compact) 8.dp else 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Play / Pause circle (if model not ready, opens sheet so user can download)
        Box(
            modifier = Modifier
                .size(if (compact) 38.dp else 42.dp)
                .clip(CircleShape)
                .background(
                    when {
                        audioState.musicPlaying -> LoKeeColors.Mint
                        !modelReady -> LoKeeColors.Amber.copy(alpha = 0.20f)
                        else -> LoKeeColors.SurfaceElevated
                    }
                )
                .clickable {
                    if (modelReady) onTogglePlay() else onOpenSheet()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (audioState.musicPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (audioState.musicPlaying) "Пауза музыки" else "Включить музыку",
                tint = when {
                    audioState.musicPlaying -> LoKeeColors.MintInk
                    !modelReady -> LoKeeColors.Amber
                    else -> LoKeeColors.TextPrimary
                },
                modifier = Modifier.size(if (compact) 18.dp else 20.dp)
            )
        }

        // Track & Coach info
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = if (audioState.musicPlaying) LoKeeColors.Mint else LoKeeColors.VioletBright,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = audioState.currentTrackLabel,
                    color = LoKeeColors.TextPrimary,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val subText = when {
                audioState.coachSpeaking -> "Тренер говорит · музыка приглушена"
                audioState.modelState is ModelDownloadState.Downloading -> {
                    val doneMb = audioState.modelState.downloadedBytes / (1024 * 1024)
                    val totalMb = (audioState.modelState.totalBytes / (1024 * 1024)).coerceAtLeast(1)
                    "Загрузка SA3: $doneMb / $totalMb МБ"
                }
                audioState.modelState is ModelDownloadState.Verifying -> "Проверка файлов модели SA3…"
                audioState.generationState is MusicGenerationState.Generating -> {
                    val pct = (audioState.generationState.progress * 100).toInt().coerceIn(0, 100)
                    "${audioState.generationState.stage} · $pct%"
                }
                !modelReady -> "Нужна модель SA3 (1.12 ГБ) — нажми"
                audioState.generationState is MusicGenerationState.Error -> "Ошибка SA3 — открой панель"
                audioState.musicPlaying -> "${audioState.currentBpm} BPM · Зона ${audioState.hrZone}"
                else -> "Stable Audio 3 · ${audioState.currentBpm} BPM"
            }
            val subColor = when {
                audioState.coachSpeaking -> LoKeeColors.Cyan
                isDownloading || isGenerating -> LoKeeColors.VioletBright
                !modelReady -> LoKeeColors.Amber
                audioState.generationState is MusicGenerationState.Error -> LoKeeColors.Rose
                else -> LoKeeColors.TextSecondary
            }
            Text(
                text = subText,
                color = subColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Like / Dislike
        Box(
            modifier = Modifier
                .size(if (compact) 34.dp else 40.dp)
                .clip(CircleShape)
                .background(
                    if (audioState.currentFeedback == TrackFeedback.LIKED) {
                        LoKeeColors.Mint.copy(alpha = 0.22f)
                    } else {
                        Color.Transparent
                    }
                )
                .clickable { onFeedback(TrackFeedback.LIKED) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ThumbUp,
                contentDescription = "Нравится",
                tint = if (audioState.currentFeedback == TrackFeedback.LIKED) LoKeeColors.Mint else LoKeeColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(if (compact) 34.dp else 40.dp)
                .clip(CircleShape)
                .background(
                    if (audioState.currentFeedback == TrackFeedback.DISLIKED) {
                        LoKeeColors.Rose.copy(alpha = 0.20f)
                    } else {
                        Color.Transparent
                    }
                )
                .clickable { onFeedback(TrackFeedback.DISLIKED) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ThumbDown,
                contentDescription = "Другой вариант",
                tint = if (audioState.currentFeedback == TrackFeedback.DISLIKED) LoKeeColors.Rose else LoKeeColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }

        Spacer(Modifier.width(1.dp))

        // Coach voice toggle
        Box(
            modifier = Modifier
                .size(if (compact) 34.dp else 40.dp)
                .clip(CircleShape)
                .background(
                    if (audioState.coachEnabled) {
                        LoKeeColors.Cyan.copy(alpha = 0.20f)
                    } else {
                        LoKeeColors.SurfaceElevated
                    }
                )
                .clickable { onToggleCoach() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (audioState.coachEnabled) Icons.Rounded.RecordVoiceOver else Icons.Rounded.VolumeOff,
                contentDescription = "Голосовой тренер",
                tint = if (audioState.coachEnabled) LoKeeColors.Cyan else LoKeeColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
