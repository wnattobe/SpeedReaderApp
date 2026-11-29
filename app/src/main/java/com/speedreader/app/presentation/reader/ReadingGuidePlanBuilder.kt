package com.speedreader.app.presentation.reader

import androidx.compose.ui.text.TextLayoutResult
import com.speedreader.app.domain.reader.ReadingGuide
import com.speedreader.app.domain.reader.ReadingGuideLine
import com.speedreader.app.domain.reader.ReadingGuidePlan
import com.speedreader.app.domain.reader.ReadingGuideWord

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

        for (lineIndex in 0 until layout.lineCount) {
            val start = layout.getLineStart(lineIndex).coerceIn(0, text.length)
            val end = layout.getLineEnd(lineIndex, visibleEnd = false).coerceIn(start, text.length)
            val words = if (end > start) wordsOnLine(layout, text, start, end) else emptyList()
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

    private fun wordsOnLine(
        layout: TextLayoutResult,
        text: String,
        lineStart: Int,
        lineEnd: Int
    ): List<ReadingGuideWord> {
        val words = ArrayList<ReadingGuideWord>(8)
        var index = lineStart
        while (index < lineEnd) {
            if (text[index].isWhitespace() || text[index] == '\u00A0') {
                index++
                continue
            }
            val wordStart = index
            while (index < lineEnd && !text[index].isWhitespace() && text[index] != '\u00A0') index++
            val wordEnd = index // exclusive
            val word = text.substring(wordStart, wordEnd)
            val nextWord = nextWordAfter(text, wordEnd, lineEnd)
            val left = runCatching { layout.getBoundingBox(wordStart).left }.getOrNull()
            val right = runCatching { layout.getBoundingBox((wordEnd - 1).coerceAtLeast(wordStart)).right }.getOrNull()
            if (left == null || right == null || right <= left) continue
            words.add(
                ReadingGuideWord(
                    leftPx = left,
                    rightPx = right,
                    weight = ReadingGuide.wordWeight(word, nextWord)
                )
            )
        }
        return words
    }

    private fun nextWordAfter(text: String, from: Int, lineEnd: Int): String? {
        var index = from
        while (index < lineEnd && (text[index].isWhitespace() || text[index] == '\u00A0')) index++
        if (index >= lineEnd) return null
        var end = index
        while (end < lineEnd && !text[end].isWhitespace() && text[end] != '\u00A0') end++
        return if (end > index) text.substring(index, end) else null
    }
}
