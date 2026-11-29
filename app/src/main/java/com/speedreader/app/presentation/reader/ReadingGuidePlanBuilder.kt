package com.speedreader.app.presentation.reader

import androidx.compose.ui.text.TextLayoutResult
import com.speedreader.app.domain.reader.ReadingGuide
import com.speedreader.app.domain.reader.ReadingGuideLine
import com.speedreader.app.domain.reader.ReadingGuidePlan
import com.speedreader.app.domain.reader.ReadingGuideWord
import com.speedreader.app.domain.text.isWhitespaceAt

/**
 * Builds a [ReadingGuidePlan] from the real laid-out text.
 *
 * Every word's horizontal bounds come from `TextLayoutResult` bounding boxes, so the guide follows
 * the actual glyph geometry instead of a proportional estimation. Line entries are emitted 1:1 with
 * layout lines (even empty ones) so a cursor's `lineIndex` can be used directly with
 * `getLineTop/getLineBottom` for highlighting and auto-scroll.
 */
object ReadingGuidePlanBuilder {

    fun build(layout: TextLayoutResult, text: String): ReadingGuidePlan {
        if (text.isEmpty() || layout.lineCount <= 0) return ReadingGuidePlan(emptyList())
        val lines = ArrayList<ReadingGuideLine>(layout.lineCount)
        val tokens = tokenRanges(text)
        val tokenTexts = tokens.map { text.substring(it) }
        val weights = tokenTexts.mapIndexed { index, token -> ReadingGuide.wordWeight(token, tokenTexts.getOrNull(index + 1)) }
        var tokenIndex = 0

        for (lineIndex in 0 until layout.lineCount) {
            val start = layout.getLineStart(lineIndex).coerceIn(0, text.length)
            val end = layout.getLineEnd(lineIndex, visibleEnd = false).coerceIn(start, text.length)
            val words = mutableListOf<ReadingGuideWord>()
            while (tokenIndex < tokens.size && tokens[tokenIndex].first < end) {
                val token = tokens[tokenIndex]
                val fragmentStart = maxOf(token.first, start)
                val tokenEnd = token.last + 1
                val fragmentEnd = minOf(tokenEnd, end)
                if (fragmentEnd > fragmentStart) {
                    words.add(fragment(layout, tokenIndex, token, fragmentStart, fragmentEnd, weights[tokenIndex]))
                }
                if (tokenEnd > end) break // The next visual line will continue this same token.
                tokenIndex++
            }
            lines.add(
                ReadingGuideLine(
                    topPx = layout.getLineTop(lineIndex),
                    bottomPx = layout.getLineBottom(lineIndex),
                    leftPx = layout.getLineLeft(lineIndex),
                    rightPx = layout.getLineRight(lineIndex),
                    words = words
                )
            )
        }
        return ReadingGuidePlan(lines)
    }

    private fun fragment(
        layout: TextLayoutResult,
        tokenIndex: Int,
        token: IntRange,
        start: Int,
        end: Int,
        weight: Float
    ): ReadingGuideWord {
        var left = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        for (offset in start until end) {
            val box = layout.getBoundingBox(offset)
            left = minOf(left, box.left)
            right = maxOf(right, box.right)
        }
        val length = (token.last - token.first + 1).toFloat()
        val startFraction = (start - token.first) / length
        val endFraction = (end - token.first) / length
        return ReadingGuideWord(left, right, weight * (endFraction - startFraction), tokenIndex, startFraction, endFraction)
    }

    private fun tokenRanges(text: String): List<IntRange> = buildList {
        var index = 0
        while (index < text.length) {
            while (index < text.length && text.isWhitespaceAt(index)) index++
            val start = index
            while (index < text.length && !text.isWhitespaceAt(index)) index += Character.charCount(text.codePointAt(index))
            if (index > start) add(start until index)
        }
    }
}
