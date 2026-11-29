package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import java.util.Locale

data class ReadingTimeEstimate(
    val totalWords: Int,
    val wordsRead: Int,
    val remainingWords: Int,
    val remainingMinutes: Long,
    val completionTime: String?,
    val estimatedDurationMs: Long
)

class ReadingTimeEstimator(
    private val smartPauseCalculator: SmartPauseCalculator = SmartPauseCalculator()
) {
    fun estimate(
        document: ParsedDocument,
        currentWordIndex: Int,
        wpm: Int,
        smartPauseLevel: String,
        longWordDelayEnabled: Boolean,
        paragraphDelayLevel: String,
        nowMillis: Long = System.currentTimeMillis()
    ): ReadingTimeEstimate? {
        if (document.totalWords <= 0 || wpm <= 0) return null

        val current = currentWordIndex.coerceIn(0, document.totalWords)
        val remaining = document.totalWords - current
        val remainingMs = estimateRemainingWords(document, current, wpm, smartPauseLevel, longWordDelayEnabled, paragraphDelayLevel) ?: return null

        val remainingMinutes = if (remaining == 0) 0L else kotlin.math.ceil(remainingMs / 60_000.0).toLong().coerceAtLeast(1)
        val completionTime = if (remaining == 0) null else java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(java.util.Date(nowMillis + remainingMs))
        return ReadingTimeEstimate(document.totalWords, current, remaining, remainingMinutes, completionTime, remainingMs)
    }

    fun estimateRemainingWords(
        document: ParsedDocument,
        currentWordIndex: Int,
        wpm: Int,
        smartPauseLevel: String,
        longWordDelayEnabled: Boolean,
        paragraphDelayLevel: String
    ): Long? {
        if (document.totalWords <= 0 || wpm <= 0) return null
        val current = currentWordIndex.coerceIn(0, document.totalWords)
        val baseDelay = 60_000.0 / wpm
        var totalMs = 0.0
        val pauseCalculator = smartPauseCalculator
        for (index in current until document.totalWords) {
            val word = document.getWordAt(index) ?: return null
            totalMs += baseDelay * pauseCalculator.getDelayMultiplier(
                word.text,
                document.getWordAt(index + 1)?.text,
                smartPauseLevel,
                longWordDelayEnabled,
                paragraphDelayLevel
            )
            if (index in document.paragraphEndWordIndices) {
                totalMs += baseDelay * pauseCalculator.getParagraphDelayMultiplier(paragraphDelayLevel)
            }
        }
        return totalMs.toLong()
    }

    companion object {
        fun formatDuration(minutes: Long): String = when {
            minutes <= 0 -> "0 dk"
            minutes < 60 -> "$minutes dk"
            else -> "${minutes / 60} sa ${minutes % 60} dk"
        }
    }
}
