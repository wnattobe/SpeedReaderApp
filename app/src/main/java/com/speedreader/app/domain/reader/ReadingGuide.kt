package com.speedreader.app.domain.reader

import com.speedreader.app.domain.rsvp.SmartPauseCalculator

/**
 * One word placed on a measured text line, in real text coordinates (px).
 *
 * [weight] is the relative time this word needs: 1.0 is a plain baseline word and punctuation /
 * long words raise it, using exactly the same coefficients the RSVP engine uses for smart pauses,
 * so the guide and the word player agree on how long a word "takes".
 */
data class ReadingGuideWord(
    val leftPx: Float,
    val rightPx: Float,
    val weight: Float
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
    val weight: Float get() = words.sumOf { it.weight.toDouble() }.toFloat()
}

/** Geometry of a whole page, in the coordinate space of its `TextLayoutResult`. */
data class ReadingGuidePlan(val lines: List<ReadingGuideLine>) {
    val totalWeight: Float get() = lines.sumOf { it.weight.toDouble() }.toFloat()
    val totalWords: Int get() = lines.sumOf { it.words.size }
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
    fun consumedWeightAt(plan: ReadingGuidePlan, wordPosition: Float): Float {
        if (plan.totalWords <= 0) return 0f
        val target = wordPosition.coerceIn(0f, plan.totalWords.toFloat())
        var weightBase = 0f
        var wordBase = 0
        for (line in plan.lines) {
            if (line.words.isEmpty()) continue
            if (target >= wordBase + line.words.size) {
                weightBase += line.weight
                wordBase += line.words.size
                continue
            }
            var acc = weightBase
            for ((index, word) in line.words.withIndex()) {
                if (target >= (wordBase + index + 1).toFloat()) {
                    acc += word.weight
                    continue
                }
                val fraction = (target - (wordBase + index)).coerceIn(0f, 1f)
                return acc + word.weight * fraction
            }
        }
        return plan.totalWeight
    }

    /**
     * Resolves the guide position for [consumedWeight] (in baseline words).
     * Returns `null` for an empty plan so callers can simply skip drawing.
     */
    fun cursorAt(plan: ReadingGuidePlan, consumedWeight: Float): ReadingGuideCursor? {
        if (plan.lines.isEmpty()) return null
        val total = plan.totalWeight
        if (total <= 0f) return null
        val consumed = consumedWeight.coerceIn(0f, total)
        val lastWeightedIndex = plan.lines.indexOfLast { it.weight > 0f }
        if (lastWeightedIndex < 0) return null

        var remaining = consumed
        var wordBase = 0
        for ((lineIndex, line) in plan.lines.withIndex()) {
            val lineWeight = line.weight
            if (lineWeight <= 0f) continue
            val isLastWeighted = lineIndex == lastWeightedIndex
            if (!isLastWeighted && remaining >= lineWeight) {
                remaining -= lineWeight
                wordBase += line.words.size
                continue
            }
            var acc = 0f
            for ((index, word) in line.words.withIndex()) {
                val isLastWord = index == line.words.lastIndex
                // Consume whole words while the remaining budget covers them; the fraction
                // therefore always stays inside the word the guide is currently crossing.
                if (!isLastWord && remaining >= acc + word.weight) {
                    acc += word.weight
                    continue
                }
                val fraction = if (word.weight <= 0f) 0f else ((remaining - acc) / word.weight).coerceIn(0f, 1f)
                val x = word.leftPx + (word.rightPx - word.leftPx) * fraction
                val lineFraction = (remaining / lineWeight).coerceIn(0f, 1f)
                return ReadingGuideCursor(
                    lineIndex = lineIndex,
                    wordIndex = wordBase + index,
                    xPx = x,
                    yPx = guideY(plan, lineIndex, lineFraction),
                    lineFraction = lineFraction,
                    wordFraction = fraction,
                    consumedWeight = consumed,
                    alpha = transitionAlpha(lineFraction)
                )
            }
        }
        return null
    }

    private fun guideY(plan: ReadingGuidePlan, lineIndex: Int, lineFraction: Float): Float {
        val line = plan.lines.getOrNull(lineIndex) ?: return 0f
        if (lineFraction >= TRANSITION_FRACTION) return line.bottomPx
        val previous = (lineIndex - 1 downTo 0).firstNotNullOfOrNull { index ->
            plan.lines.getOrNull(index)?.takeIf { it.weight > 0f }
        } ?: return line.bottomPx
        val t = (lineFraction / TRANSITION_FRACTION).coerceIn(0f, 1f)
        return previous.bottomPx + (line.bottomPx - previous.bottomPx) * t
    }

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
