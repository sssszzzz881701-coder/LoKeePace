package com.lokeepace.app.audio

import com.lokeepace.app.model.MusicGenre

/**
 * Контракт локального музыкального движка LoKeePace.
 * Позволяет подключать нейросетевые бэкенды (Stable Audio 3 LiteRT, будущие Magenta RT2 / audio.cpp)
 * без изменений в координаторе, сервисе тренировки и UI.
 */
interface LocalMusicEngine {
    val engineNotice: String
    var genre: MusicGenre
    var onStoppedUnexpectedly: (() -> Unit)?

    fun setBpm(bpm: Float)
    fun setSpeedKmh(speedKmh: Double): Int
    fun setDuckLevel(level: Float)
    fun setVocalMelodyEnabled(enabled: Boolean)
    fun setHeartRateZone(zone: Int)
    fun setMasterVolume(volume: Float)
    fun nextVariation()

    fun isPlaying(): Boolean
    fun start()
    fun stop()
    fun release()
    fun trimMemory() {}
}
