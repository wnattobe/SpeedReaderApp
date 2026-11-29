package com.speedreader.app.domain.reader

import com.speedreader.app.domain.rsvp.SmartPauseCalculator

/**
 * The part of a word placed on a measured text line, in real text coordinates (px).
 *
 * [weight] is the relative time this word needs: 1.0 is a plain baseline word and punctuation /
 * long words raise it, using exactly the same coefficients the RSVP engine uses for smart pauses,
 * so the guide and the word player agree on how long a word "takes". A wrapped word's fragments
 * share [tokenIndex] and divide its weight over [startFraction] through [endFraction].
 */
data class ReadingGuideWord(
    val leftPx: Float,
    val rightPx: Float,
    val weight: Float,
    val tokenIndex: Int = -1,
    val startFraction: Float = 0f,
    val endFraction: Float = 1f
)

/**
 * One measured text line.
 *
 * [words] may be empty (blank line or paragraph gap). The entry is still kept so that
 * [ReadingGuideCursor.lineIndex] always equals the `TextLayoutResult` line index, which keeps
 * scrolling and highlighting aligned with the real layout.
 */
data class ReadingGuideLine(
    val topPx: Float,
    val bottomPx: Float,
    val leftPx: Float,
    val rightPx: Float,
    val words: List<ReadingGuideWord>
) {
    val wordCount: Int get() = words.size
    val weight: Float = words.sumOf { it.weight.toDouble() }.toFloat()
}

/** Geometry of a whole page, in the coordinate space of its `TextLayoutResult`. */
data class ReadingGuidePlan(val lines: List<ReadingGuideLine>) {
    private data class Fragment(
        val lineIndex: Int,
        val tokenIndex: Int,
        val word: ReadingGuideWord,
        val startWeight: Float,
        val endWeight: Float
    )

    private val lineStartWeights = FloatArray(lines.size)
    private val previousWeightedLines = IntArray(lines.size)
    private val fragments = buildList {
        var accumulated = 0.0
        var previousLine = -1
        var tokenIndex = -1
        for ((lineIndex, line) in lines.withIndex()) {
            lineStartWeights[lineIndex] = accumulated.toFloat()
            previousWeightedLines[lineIndex] = previousLine
            if (line.weight > 0f) previousLine = lineIndex
            for (word in line.words) {
                tokenIndex = if (word.tokenIndex >= 0) word.tokenIndex else tokenIndex + 1
                val startWeight = accumulated.toFloat()
                accumulated += word.weight
                add(Fragment(lineIndex, tokenIndex, word, startWeight, accumulated.toFloat()))
            }
        }
    }

    val totalWeight: Float = fragments.lastOrNull()?.endWeight ?: 0f
    val totalWords: Int = (fragments.lastOrNull()?.tokenIndex ?: -1) + 1

    internal fun consumedWeightAt(wordPosition: Float): Float {
        val target = wordPosition.coerceIn(0f, totalWords.toFloat())
        if (target >= totalWords) return totalWeight
        val fragment = fragmentAfter(target) { it.tokenIndex + it.word.endFraction }
        val word = fragment.word
        val portion = (target - fragment.tokenIndex - word.startFraction) / (word.endFraction - word.startFraction)
        return fragment.startWeight + (fragment.endWeight - fragment.startWeight) * portion.coerceIn(0f, 1f)
    }

    internal fun cursorAt(consumedWeight: Float): ReadingGuideCursor? {
        if (totalWeight <= 0f) return null
        val consumed = consumedWeight.coerceIn(0f, totalWeight)
        val fragment = fragmentAfter(consumed) { it.endWeight }
        val word = fragment.word
        val fragmentWeight = fragment.endWeight - fragment.startWeight
        val fraction = when {
            consumed >= totalWeight -> 1f
            fragmentWeight <= 0f -> 0f
            else -> ((consumed - fragment.startWeight) / fragmentWeight).coerceIn(0f, 1f)
        }
        val line = lines[fragment.lineIndex]
        val lineFraction = if (consumed >= totalWeight) 1f
            else ((consumed - lineStartWeights[fragment.lineIndex]) / line.weight).coerceIn(0f, 1f)
        val previous = lines.getOrNull(previousWeightedLines[fragment.lineIndex])
        val y = if (previous != null && lineFraction < ReadingGuide.TRANSITION_FRACTION) {
            previous.bottomPx + (line.bottomPx - previous.bottomPx) * (lineFraction / ReadingGuide.TRANSITION_FRACTION)
        } else line.bottomPx
        return ReadingGuideCursor(
            lineIndex = fragment.lineIndex,
            wordIndex = fragment.tokenIndex,
            xPx = word.leftPx + (word.rightPx - word.leftPx) * fraction,
            yPx = y,
            lineFraction = lineFraction,
            wordFraction = word.startFraction + (word.endFraction - word.startFraction) * fraction,
            consumedWeight = consumed,
            alpha = ReadingGuide.transitionAlpha(lineFraction)
        )
    }

    /** Find the first segment that still has time/text left after [target]. */
    private inline fun fragmentAfter(target: Float, end: (Fragment) -> Float): Fragment {
        var low = 0
        var high = fragments.lastIndex
        while (low < high) {
            val mid = (low + high) ushr 1
            if (end(fragments[mid]) <= target) low = mid + 1 else high = mid
        }
        return fragments[low]
    }
}

/**
 * Where the reading guide sits for a given amount of consumed reading time.
 *
 * [consumedWeight] is measured in "baseline words" (one unit = `60_000 / wpm` ms), [xPx] is the
 * leading tip of the guide inside [lineIndex], and [yPx] is the vertical position just below that
 * line. [alpha] fades the guide in/out at line boundaries so the hand-off looks natural.
 */
data class ReadingGuideCursor(
    val lineIndex: Int,
    val wordIndex: Int,
    val xPx: Float,
    val yPx: Float,
    /** Progress inside the current line (0..1). */
    val lineFraction: Float,
    /** Progress inside the current word (0..1), used to keep the word-based page progress exact. */
    val wordFraction: Float,
    val consumedWeight: Float,
    val alpha: Float
)

/**
 * Pure, framework-free timing and geometry model for the animated reading guide.
 *
 * The model contains no coroutines and no Compose types, so every rule below is unit testable:
 * - a line lasts as long as the sum of its word weights, scaled by WPM;
 * - punctuation and long words stretch that line (they carry a bigger weight);
 * - the tip only moves left to right inside a line and then continues on the next one;
 * - pausing simply stops feeding time, resuming continues from the same consumed weight;
 * - a WPM change re-anchors the consumed weight, so the speed changes instantly without a jump.
 */
object ReadingGuide {

    /** Fraction of a line spent fading in at its start and fading out at its end. */
    const val FADE_FRACTION = 0.05f

    /** Fraction of a line used to move vertically from the previous line. */
    const val TRANSITION_FRACTION = 0.08f

    /** Same pause coefficients as the RSVP engine (Normal smart pause, long word delay on). */
    private val pauseCalculator = SmartPauseCalculator()

    /** Relative time a word needs; mirrors the RSVP smart-pause multiplier (1.0 .. 3.5). */
    fun wordWeight(word: String, nextWord: String?): Float =
        pauseCalculator.getDelayMultiplier(
            word = word,
            nextWord = nextWord,
            smartPauseLevel = "Normal",
            longWordDelayEnabled = true,
            paragraphDelayLevel = "Kapalı"
        ).coerceIn(1f, 3.5f)

    /** Duration of one line at [wpm]. */
    fun lineDurationMs(line: ReadingGuideLine, wpm: Int): Long =
        (line.weight.toDouble() * 60_000.0 / wpm.coerceAtLeast(1)).toLong()

    /** Duration of the whole page at [wpm]. */
    fun planDurationMs(plan: ReadingGuidePlan, wpm: Int): Long =
        (plan.totalWeight.toDouble() * 60_000.0 / wpm.coerceAtLeast(1)).toLong()

    /**
     * Consumed weight at a fractional word position (0 .. totalWords) across the page.
     *
     * Used both to re-anchor after pause/WPM change/seek and to convert the word based
     * `pageProgress` into guide time.
     */
    fun consumedWeightAt(plan: ReadingGuidePlan, wordPosition: Float): Float = plan.consumedWeightAt(wordPosition)

    /**
     * Resolves the guide position for [consumedWeight] (in baseline words).
     * Returns `null` for an empty plan so callers can simply skip drawing.
     */
    fun cursorAt(plan: ReadingGuidePlan, consumedWeight: Float): ReadingGuideCursor? = plan.cursorAt(consumedWeight)

    /** Soft fade at line boundaries; 1.0 everywhere in the middle of a line. */
    fun transitionAlpha(lineFraction: Float): Float {
        val fraction = lineFraction.coerceIn(0f, 1f)
        return when {
            fraction <= 0f -> 0f
            fraction < FADE_FRACTION -> fraction / FADE_FRACTION
            fraction > 1f - FADE_FRACTION -> (1f - fraction) / FADE_FRACTION
            else -> 1f
        }
    }

    /** Smooth ease so the tip decelerates at the end of a line instead of stopping abruptly. */
    fun easedLineFraction(lineFraction: Float): Float {
        val f = lineFraction.coerceIn(0f, 1f)
        return if (f <= 0f) 0f else if (f >= 1f) 1f else (f * f * (3f - 2f * f))
    }
}
