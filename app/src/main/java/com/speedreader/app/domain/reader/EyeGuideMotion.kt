package com.speedreader.app.domain.reader

import kotlin.math.roundToInt

enum class EyeGuideMotion(val displayName: String) {
    SMOOTH("Akıcı"),
    JUMP("Zıplamalı"),
    WORD_STEP("Kelime Adımlı");

    companion object {
        fun fromDisplayName(name: String): EyeGuideMotion = entries.firstOrNull { it.displayName == name } ?: SMOOTH
    }
}

enum class EyeGuidePath { LINE, COLUMN }

data class EyeGuidePoint(val x: Float, val y: Float)

/** Uses monotonic elapsed time so recomposition never resets the interpolation. */
fun eyeGuideProgress(startProgress: Float, elapsedMs: Long, durationMs: Long, motion: EyeGuideMotion): Float {
    val fraction = (elapsedMs.toFloat() / durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val raw = (startProgress + (1f - startProgress) * fraction).coerceIn(0f, 1f)
    return when (motion) {
        EyeGuideMotion.SMOOTH -> raw
        EyeGuideMotion.JUMP -> (raw * 20f).toInt() / 20f
        EyeGuideMotion.WORD_STEP -> (raw * 30f).toInt() / 30f
    }
}

/** Smooth reading time for one row, plus a short transition allowance between rows. */
fun eyeGuideRowDurationMs(wordCount: Int, wpm: Int, transitionMs: Long = 140L): Long =
    (wordCount.coerceAtLeast(1) * 60_000.0 / wpm.coerceAtLeast(1)).toLong().coerceAtLeast(1L) + transitionMs.coerceAtLeast(0L)

/** Maps elapsed row time onto a right-to-left horizontal sweep, keeping Y fixed within the row. */
fun eyeGuideRowPosition(
    start: EyeGuidePoint,
    end: EyeGuidePoint,
    elapsedMs: Long,
    rowDurationMs: Long
): EyeGuidePoint {
    val fraction = (elapsedMs.toFloat() / rowDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    return EyeGuidePoint(
        x = start.x + (end.x - start.x) * fraction,
        y = start.y
    )
}

internal fun eyeGuideCompletedWords(progress: Float, wordCount: Int): Int {
    if (wordCount <= 0) return 0
    val boundedProgress = progress.coerceIn(0f, 1f)
    val nearestWord = (boundedProgress * wordCount).roundToInt()
    // Compare against the normalized boundary: converting it back to words can round below it.
    val boundary = nearestWord.toFloat() / wordCount
    return if (boundedProgress < boundary) nearestWord - 1 else nearestWord
}

fun eyeGuideWordProgress(progress: Float, wordCount: Int): Float =
    if (wordCount <= 0) 0f else eyeGuideCompletedWords(progress, wordCount).toFloat() / wordCount

/** Maps page-level word progress to the visual line that owns that word. */
fun eyeGuideActiveLine(lineWordCounts: List<Int>, progress: Float): Int? {
    val totalWords = lineWordCounts.sumOf { it.coerceAtLeast(0) }
    if (totalWords <= 0) return null
    val targetWord = eyeGuideCompletedWords(progress, totalWords).coerceAtMost(totalWords - 1)
    var wordsBeforeLine = 0
    lineWordCounts.forEachIndexed { line, count ->
        val safeCount = count.coerceAtLeast(0)
        if (safeCount > 0 && targetWord < wordsBeforeLine + safeCount) return line
        wordsBeforeLine += safeCount
    }
    return lineWordCounts.indexOfLast { it > 0 }.takeIf { it >= 0 }
}

/** Counts whitespace-delimited word starts assigned to each measured text line. */
fun eyeGuideLineWordCounts(text: String, lineRanges: List<IntRange>): List<Int> {
    if (text.isEmpty()) return List(lineRanges.size) { 0 }
    val wordStarts = text.indices.filter { index ->
        !text[index].isWhitespace() && text[index] != '\u00A0' &&
            (index == 0 || text[index - 1].isWhitespace() || text[index - 1] == '\u00A0')
    }
    return lineRanges.map { range ->
        if (range.isEmpty()) 0 else wordStarts.count { it >= range.first && it <= range.last }
    }
}

/** Progress at the start of a visual line, weighted by the words on preceding lines. */
fun eyeGuideProgressAtLineStart(lineWordCounts: List<Int>, lineIndex: Int): Float {
    val totalWords = lineWordCounts.sumOf { it.coerceAtLeast(0) }
    if (totalWords <= 0) return 0f
    val safeIndex = lineIndex.coerceIn(0, lineWordCounts.size)
    val wordsBeforeLine = lineWordCounts.take(safeIndex).sumOf { it.coerceAtLeast(0) }
    return wordsBeforeLine.toFloat() / totalWords
}

/** Resolves the current physical row for a path that visits every measured word in row order. */
fun eyeGuideActiveRow(pointsByRow: List<List<EyeGuidePoint>>, progress: Float): Int? {
    val rows = pointsByRow.withIndex().filter { it.value.isNotEmpty() }
    val pointCount = rows.sumOf { it.value.size }
    if (pointCount == 0) return null
    var target = (progress.coerceIn(0f, 1f) * (pointCount - 1)).toInt()
    for ((rowIndex, points) in rows) {
        if (target < points.size) return rowIndex
        target -= points.size
    }
    return rows.last().index
}

/** Interpolates between actual geometry points and returns exact endpoints at each segment. */
fun eyeGuidePosition(points: List<EyeGuidePoint>, progress: Float, motion: EyeGuideMotion): EyeGuidePoint? {
    if (points.isEmpty()) return null
    if (points.size == 1) return points[0]
    val p = progress.coerceIn(0f, 1f)
    val scaled = p * (points.size - 1)
    val index = scaled.toInt().coerceIn(0, points.lastIndex)
    if (motion != EyeGuideMotion.SMOOTH) {
        val target = when (motion) {
            EyeGuideMotion.SMOOTH -> scaled
            EyeGuideMotion.JUMP -> (p * 20f).toInt().toFloat() / 20f * (points.size - 1)
            EyeGuideMotion.WORD_STEP -> scaled.toInt().toFloat()
        }
        return points[target.roundToInt().coerceIn(0, points.lastIndex)]
    }
    if (index == points.lastIndex) return points.last()
    val start = points[index]
    val end = points[index + 1]
    val fraction = scaled - index
    return EyeGuidePoint(
        x = start.x + (end.x - start.x) * fraction,
        y = start.y + (end.y - start.y) * fraction
    )
}

/** Builds a monotonic left-to-right row path or top-to-bottom ordinal column path. */
fun eyeGuidePathPoints(lines: List<List<EyeGuidePoint>>, path: EyeGuidePath): List<EyeGuidePoint> {
    if (lines.isEmpty()) return emptyList()
    return when (path) {
        EyeGuidePath.LINE -> lines.flatMap { points -> points.sortedBy { it.x } }
        EyeGuidePath.COLUMN -> {
            val columns = lines.maxOfOrNull { it.size } ?: 0
            buildList {
                for (column in 0 until columns) {
                    val columnPoints = lines.mapNotNull { it.getOrNull(column) }
                    addAll(columnPoints.sortedBy { it.y })
                }
            }
        }
    }
}

private fun Float.roundToInt(): Int = kotlin.math.round(this).toInt()

