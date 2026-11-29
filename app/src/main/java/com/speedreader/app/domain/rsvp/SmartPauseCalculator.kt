package com.speedreader.app.domain.rsvp

import javax.inject.Inject

class SmartPauseCalculator @Inject constructor() {
    
    fun getDelayMultiplier(
        word: String, 
        nextWord: String?,
        smartPauseLevel: String, // "Kapalı", "Hafif", "Normal", "Belirgin"
        longWordDelayEnabled: Boolean,
        paragraphDelayLevel: String // "Kapalı", "Kısa", "Normal", "Uzun"
    ): Float {
        val token = word.trimEnd { it.isClosingPunctuation() }
        val hasSentenceEnd = token.endsWithAny(".", "!", "?", "…")
        val isEllipsis = word.contains("…") || word.contains("...")
        val punctuationExtra = when {
            smartPauseLevel == "Kapalı" -> 0f
            isEllipsis -> when (smartPauseLevel) { "Hafif" -> 0.35f; "Belirgin" -> 1.15f; else -> 0.7f }
            hasSentenceEnd && !isDecimalOrAbbreviation(word, nextWord) -> when (smartPauseLevel) { "Hafif" -> 0.3f; "Belirgin" -> 1.1f; else -> 0.65f }
            // Clause punctuation is classified on the same quote/bracket-trimmed token as
            // sentence punctuation, so "geldi," and «geldi,» pause like geldi,.
            token.endsWithAny(",", "،") -> when (smartPauseLevel) { "Hafif" -> 0.12f; "Belirgin" -> 0.45f; else -> 0.25f }
            token.endsWithAny(";", ":", "—", "–") -> when (smartPauseLevel) { "Hafif" -> 0.2f; "Belirgin" -> 0.7f; else -> 0.4f }
            else -> 0f
        }

        val cleanWordLength = word.count { it.isLetterOrDigit() }
        val lengthExtra = if (!longWordDelayEnabled) 0f else when {
            cleanWordLength <= 5 -> 0f
            cleanWordLength <= 9 -> 0.08f * (cleanWordLength - 5)
            cleanWordLength <= 14 -> 0.32f + 0.04f * (cleanWordLength - 9)
            else -> 0.52f
        }

        // Keep combined pauses bounded, including long words followed by sentence punctuation.
        return (1f + punctuationExtra + lengthExtra).coerceIn(1f, 3.5f)
    }

    fun getParagraphDelayMultiplier(level: String): Float {
        return when (level) {
            "Kısa" -> 1.5f
            "Normal" -> 2.5f
            "Uzun" -> 4.0f
            else -> 0f // Kapalı
        }
    }

    private fun String.endsWithAny(vararg suffixes: String): Boolean = suffixes.any(::endsWith)

    /** Quotes/brackets that follow real punctuation and must not hide it from classification. */
    private fun Char.isClosingPunctuation(): Boolean = this in "\"'’”»)]}】"
    private fun isDecimalOrAbbreviation(word: String, nextWord: String?): Boolean {
        val token = word.trimEnd { it.isClosingPunctuation() }
        if (Regex("\\d+\\.$").containsMatchIn(token) && nextWord?.firstOrNull()?.isDigit() == true) return true
        if (Regex("\\d+\\.\\d+\\.?$").containsMatchIn(token)) return true
        val abbreviation = token.removeSuffix(".").lowercase()
        return token.endsWith('.') && abbreviation in setOf(
            "dr", "prof", "doç", "doc", "op", "vb", "vs", "örn", "bkz", "sn", "sy", "sf", "no", "mr", "mrs", "ms", "st", "etc", "e.g", "i.e"
        )
    }
}
