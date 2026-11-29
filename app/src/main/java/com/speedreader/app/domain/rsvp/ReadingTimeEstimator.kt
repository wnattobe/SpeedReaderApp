package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.ceil

data class ReadingTimeEstimate(
    val totalWords: Int,
    val wordsRead: Int,
    val remainingWords: Int,
    val remainingMinutes: Long,
    val completionTime: String?,
    val estimatedDurationMs: Long
)

/** Remaining costs in baseline-word units, independent of WPM and the current position. */
internal class ReadingTimeCosts(
    val document: ParsedDocument,
    private val remainingCosts: DoubleArray
) {
    fun estimate(
        currentWordIndex: Int,
        wpm: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): ReadingTimeEstimate? {
        if (wpm <= 0) return null

        val current = currentWordIndex.coerceIn(0, document.totalWords)
        val remaining = document.totalWords - current
        val remainingMs = (remainingCosts[current] * 60_000.0 / wpm).toLong()

        val remainingMinutes = if (remaining == 0) 0L else ceil(remainingMs / 60_000.0).toLong().coerceAtLeast(1)
        val completionTime = if (remaining == 0) null else SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(Date(nowMillis + remainingMs))
        return ReadingTimeEstimate(document.totalWords, current, remaining, remainingMinutes, completionTime, remainingMs)
    }
}

class ReadingTimeEstimator(
    private val smartPauseCalculator: SmartPauseCalculator = SmartPauseCalculator()
) {
    internal suspend fun precompute(
        document: ParsedDocument,
        smartPauseLevel: String,
        longWordDelayEnabled: Boolean,
        paragraphDelayLevel: String
    ): ReadingTimeCosts? = withContext(Dispatchers.Default) {
        if (document.totalWords <= 0) return@withContext null

        val remainingCosts = DoubleArray(document.totalWords + 1)
        val paragraphCost = smartPauseCalculator.getParagraphDelayMultiplier(paragraphDelayLevel)
        var nextWord: String? = null
        for (index in document.totalWords - 1 downTo 0) {
            ensureActive()
            val word = document.getWordAt(index)?.text ?: return@withContext null
            val wordCost = smartPauseCalculator.getDelayMultiplier(
                word,
                nextWord,
                smartPauseLevel,
                longWordDelayEnabled,
                paragraphDelayLevel
            )
            val extra = if (index in document.paragraphEndWordIndices) paragraphCost else 0f
            remainingCosts[index] = remainingCosts[index + 1] + wordCost + extra
            nextWord = word
        }
        ReadingTimeCosts(document, remainingCosts)
    }

    companion object {
        fun formatDuration(minutes: Long): String = when {
            minutes <= 0 -> "0 dk"
            minutes < 60 -> "$minutes dk"
            else -> "${minutes / 60} sa ${minutes % 60} dk"
        }
    }
}
