package com.speedreader.app.domain.rsvp

import androidx.compose.ui.graphics.Color

/**
 * Accent palette for the RSVP focus letter.
 *
 * Names are persisted in DataStore, so they are part of the settings format: an unknown stored
 * value falls back to [DEFAULT] instead of breaking playback.
 */
object RsvpAccentColors {

    const val DEFAULT = "Kırmızı"

    /** Display order used by both the settings screen and the in-reader quick panel. */
    val names: List<String> = listOf("Kırmızı", "Turuncu", "Sarı", "Yeşil", "Mavi", "Mor", "Pembe")

    private val colors: Map<String, Color> = mapOf(
        "Kırmızı" to Color(0xFFFF5252),
        "Turuncu" to Color(0xFFFFB74D),
        "Sarı" to Color(0xFFFFEB3B),
        "Yeşil" to Color(0xFF81C784),
        "Mavi" to Color(0xFF64B5F6),
        "Mor" to Color(0xFFBA68C8),
        "Pembe" to Color(0xFFF06292)
    )

    /** Resolves a stored name to a color; unknown values keep the default accent. */
    fun resolve(name: String): Color = colors[name] ?: colors.getValue(DEFAULT)

    /** Normalizes a candidate name so only supported values are persisted. */
    fun normalize(name: String): String = if (name in names) name else DEFAULT
}
