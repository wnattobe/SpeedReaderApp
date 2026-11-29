package com.speedreader.app.presentation.reader

import androidx.compose.ui.graphics.Color

/**
 * Eye-friendly guide colours. Mid-brightness hues that stay legible on both light and dark
 * reading themes without becoming a hard contrast line.
 */
enum class ReadingGuideColor(val displayName: String, val argb: Long) {
    AMBER("Amber", 0xFFFFC46B),
    MINT("Nane", 0xFF7FE3C0),
    SKY("Gökyüzü", 0xFF89C2FF),
    ROSE("Gül", 0xFFFF9AA8);

    val color: Color get() = Color(argb)

    companion object {
        val DEFAULT = AMBER.displayName

        fun resolve(name: String?): ReadingGuideColor =
            entries.firstOrNull { it.displayName == name } ?: AMBER

        fun normalize(name: String?): String = resolve(name).displayName
    }
}
