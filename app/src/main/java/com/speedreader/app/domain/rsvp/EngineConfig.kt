package com.speedreader.app.domain.rsvp

/**
 * Immutable snapshot of every setting that affects playback.
 *
 * The engine publishes one instance at a time through a @Volatile reference, so a playback step
 * always works with a consistent configuration even while the settings UI updates values one by
 * one. Keeping the snapshot immutable also makes it safe to hand to another dispatcher thread.
 */
internal data class EngineConfig(
    val wpm: Int = 300,
    val smartPauseLevel: String = "Normal",
    val longWordDelayEnabled: Boolean = true,
    val paragraphDelayLevel: String = "Normal",
    val chunkMode: String = "Tek Kelime"
)
