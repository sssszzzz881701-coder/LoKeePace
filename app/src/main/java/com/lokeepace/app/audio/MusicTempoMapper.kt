package com.lokeepace.app.audio

import com.lokeepace.app.model.MusicGenre
import kotlin.math.roundToInt

/**
 * Единая математика пересчёта скорости дорожки и пульса в музыкальный темп (BPM) и пульсовую зону.
 */
object MusicTempoMapper {

    fun kmhToBpm(speedKmh: Double, genre: MusicGenre): Int {
        val target = when {
            speedKmh <= 0.5 -> genre.defaultBpm.toDouble()
            speedKmh < 5.5 -> genre.minBpm + (speedKmh - 1.0) / 4.5 * (genre.defaultBpm - genre.minBpm)
            else -> genre.defaultBpm + ((speedKmh - 5.5) / 8.5).coerceIn(0.0, 1.0) * (genre.maxBpm - genre.defaultBpm)
        }
        return target.roundToInt().coerceIn(genre.minBpm, genre.maxBpm)
    }

    fun hrToZone(hrBpm: Int, hrLimit: Int): Int {
        if (hrBpm <= 0) return 2
        val ratio = hrBpm.toFloat() / hrLimit.coerceAtLeast(120).toFloat()
        return when {
            ratio < 0.72f -> 1
            ratio < 0.85f -> 2
            ratio < 0.96f -> 3
            else -> 4
        }
    }

    /**
     * Формирует текстовый промпт для Stable Audio 3 Small Music с учётом жанра, BPM, пульсовой зоны и стиля.
     */
    fun buildPrompt(genre: MusicGenre, bpm: Int, hrZone: Int, melodicLead: Boolean, variationSeed: Int): String {
        val energy = when (hrZone) {
            1 -> "steady warm-up groove, clean mix, relaxed drive"
            2 -> "steady aerobic cadence, punchy rhythm section, uplifting energy"
            3 -> "high-energy tempo run, driving bassline, tight drums, motivating groove"
            else -> "intense sprint peak energy, powerful drums, wide stereo mix"
        }
        val leadHint = if (melodicLead) "expressive melodic synth and guitar lead hook" else "pure instrumental backing track, rhythmic focus"
        val moodVariants = arrayOf(
            "modern studio production, crisp stereo separation",
            "warm analog punch, wide dynamic punch",
            "crisp festival mix, tight low-end",
            "clean energetic workout mix, forward rhythm"
        )
        val mood = moodVariants[(variationSeed and 0x7FFFFFFF) % moodVariants.size]

        val baseStyle = when (genre) {
            MusicGenre.ROCK -> "Alternative driving rock instrumental, crunchy electric guitars, live acoustic drums, punchy bass guitar"
            MusicGenre.HARD_ROCK -> "Heavy hard rock workout instrumental, distorted riff guitars, powerful double-kick drums, aggressive bass"
            MusicGenre.POP -> "Modern upbeat synth-pop instrumental, bright dance beat, bouncy bass, shimmering chords"
            MusicGenre.DRUM_AND_BASS -> "Liquid and energetic drum and bass instrumental, fast crisp breakbeats, deep rolling sub-bass, atmospheric pads"
        }
        return "$baseStyle, $leadHint, $energy, $mood, $bpm BPM"
    }
}
