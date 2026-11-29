package com.speedreader.app.domain.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class EyeGuideMotionTest {
    @Test fun defaultsToSmoothAndUnknownValues() {
        assertEquals(EyeGuideMotion.SMOOTH, EyeGuideMotion.fromDisplayName("Akıcı"))
        assertEquals(EyeGuideMotion.SMOOTH, EyeGuideMotion.fromDisplayName("unknown"))
    }

    @Test fun smoothProgressKeepsFractionalCoordinates() {
        assertEquals(0.25f, eyeGuideProgress(0f, 250, 1000, EyeGuideMotion.SMOOTH), 0.0001f)
        assertEquals(0.625f, eyeGuideProgress(0.5f, 250, 1000, EyeGuideMotion.SMOOTH), 0.0001f)
    }

    @Test fun jumpProgressIsDeliberatelyStepped() {
        assertEquals(0.25f, eyeGuideProgress(0f, 260, 1000, EyeGuideMotion.JUMP), 0.0001f)
        assertEquals(0.3f, eyeGuideProgress(0f, 310, 1000, EyeGuideMotion.WORD_STEP), 0.0001f)
    }

    @Test fun wordStepUsesDiscreteWordBoundaries() {
        assertEquals(0.3f, eyeGuideWordProgress(0.39f, 10), 0.0001f)
        assertEquals(0f, eyeGuideWordProgress(0.5f, 0), 0.0001f)
    }

    @Test fun lineProgressUsesWordCountsRatherThanRenderedLineWidths() {
        val lineCounts = listOf(8, 2, 0, 5)
        assertEquals(0, eyeGuideActiveLine(lineCounts, 0f))
        assertEquals(0, eyeGuideActiveLine(lineCounts, 0.53f))
        assertEquals(1, eyeGuideActiveLine(lineCounts, 0.62f))
        assertEquals(3, eyeGuideActiveLine(lineCounts, 0.8f))
        assertEquals(3, eyeGuideActiveLine(lineCounts, 1f))
        assertEquals(10f / 15f, eyeGuideProgressAtLineStart(lineCounts, 3), 0.0001f)
    }

    @Test fun seekingToALineStartPreservesItsExactWordBoundary() {
        val lineCounts = listOf(53, 47)
        val lineStart = eyeGuideProgressAtLineStart(lineCounts, 1)

        assertEquals(1, eyeGuideActiveLine(lineCounts, lineStart))
        assertEquals(lineStart, eyeGuideWordProgress(lineStart, 100), 0f)
        assertEquals(0, eyeGuideActiveLine(lineCounts, Math.nextDown(lineStart)))
    }

    @Test fun measuredTextLinesCountWordsAndIgnoreBlankLines() {
        val text = "first line\n\nsecond line"
        val counts = eyeGuideLineWordCounts(text, listOf(0..9, 10..11, 12..text.lastIndex))
        assertEquals(listOf(2, 0, 2), counts)
    }

    @Test fun smoothPositionInterpolatesBetweenMeasuredTargets() {
        val points = listOf(EyeGuidePoint(10f, 20f), EyeGuidePoint(110f, 20f), EyeGuidePoint(110f, 120f))
        assertEquals(EyeGuidePoint(60f, 20f), eyeGuidePosition(points, 0.25f, EyeGuideMotion.SMOOTH))
        assertEquals(EyeGuidePoint(110f, 70f), eyeGuidePosition(points, 0.75f, EyeGuideMotion.SMOOTH))
    }

    @Test fun jumpAndWordStepLandOnDiscreteMeasuredTargets() {
        val points = listOf(EyeGuidePoint(0f, 0f), EyeGuidePoint(20f, 0f), EyeGuidePoint(40f, 0f), EyeGuidePoint(60f, 0f))
        assertEquals(EyeGuidePoint(40f, 0f), eyeGuidePosition(points, 0.5f, EyeGuideMotion.JUMP))
        assertEquals(EyeGuidePoint(20f, 0f), eyeGuidePosition(points, 0.5f, EyeGuideMotion.WORD_STEP))
    }

    @Test fun linePathAlwaysMovesLeftToRightOnEachRow() {
        val rows = listOf(
            listOf(EyeGuidePoint(10f, 0f), EyeGuidePoint(0f, 0f)),
            listOf(EyeGuidePoint(10f, 10f), EyeGuidePoint(0f, 10f))
        )
        assertEquals(listOf(EyeGuidePoint(0f, 0f), EyeGuidePoint(10f, 0f), EyeGuidePoint(0f, 10f), EyeGuidePoint(10f, 10f)), eyeGuidePathPoints(rows, EyeGuidePath.LINE))
    }

    @Test fun columnPathAlwaysMovesTopToBottomInEachColumn() {
        val rows = listOf(
            listOf(EyeGuidePoint(10f, 10f), EyeGuidePoint(0f, 10f)),
            listOf(EyeGuidePoint(10f, 0f), EyeGuidePoint(0f, 0f))
        )
        assertEquals(listOf(EyeGuidePoint(10f, 0f), EyeGuidePoint(10f, 10f), EyeGuidePoint(0f, 0f), EyeGuidePoint(0f, 10f)), eyeGuidePathPoints(rows, EyeGuidePath.COLUMN))
    }

    @Test fun emptyAndSinglePointPathsAreStable() {
        assertEquals(null, eyeGuidePosition(emptyList(), 0.5f, EyeGuideMotion.SMOOTH))
        val only = EyeGuidePoint(12f, 34f)
        assertEquals(only, eyeGuidePosition(listOf(only), 0f, EyeGuideMotion.SMOOTH))
        assertEquals(only, eyeGuidePosition(listOf(only), 1f, EyeGuideMotion.SMOOTH))
    }

    @Test fun smoothPositionClampsProgressAtPathBoundaries() {
        val points = listOf(EyeGuidePoint(5f, 10f), EyeGuidePoint(25f, 10f))
        assertEquals(points.first(), eyeGuidePosition(points, -1f, EyeGuideMotion.SMOOTH))
        assertEquals(points.last(), eyeGuidePosition(points, 2f, EyeGuideMotion.SMOOTH))
    }

    @Test fun columnPathHandlesRowsWithDifferentWordCounts() {
        val rows = listOf(
            listOf(EyeGuidePoint(30f, 0f), EyeGuidePoint(10f, 0f), EyeGuidePoint(50f, 0f)),
            listOf(EyeGuidePoint(15f, 10f)),
            listOf(EyeGuidePoint(40f, 20f), EyeGuidePoint(5f, 20f))
        )
        assertEquals(
            listOf(
                EyeGuidePoint(30f, 0f), EyeGuidePoint(15f, 10f), EyeGuidePoint(40f, 20f),
                EyeGuidePoint(10f, 0f), EyeGuidePoint(5f, 20f), EyeGuidePoint(50f, 0f)
            ),
            eyeGuidePathPoints(rows, EyeGuidePath.COLUMN)
        )
    }

    @Test fun progressForWordStepIsBounded() {
        assertEquals(0f, eyeGuideWordProgress(-1f, 10), 0.0001f)
        assertEquals(1f, eyeGuideWordProgress(2f, 10), 0.0001f)
    }

    @Test fun activeRowTracksVariableLengthRowsInLineOrder() {
        val rows = listOf(
            listOf(EyeGuidePoint(0f, 10f), EyeGuidePoint(20f, 10f), EyeGuidePoint(40f, 10f)),
            listOf(EyeGuidePoint(0f, 20f)),
            listOf(EyeGuidePoint(0f, 30f), EyeGuidePoint(20f, 30f))
        )
        assertEquals(0, eyeGuideActiveRow(rows, 0f))
        assertEquals(0, eyeGuideActiveRow(rows, 0.4f))
        assertEquals(1, eyeGuideActiveRow(rows, 0.6f))
        assertEquals(2, eyeGuideActiveRow(rows, 1f))
        assertEquals(null, eyeGuideActiveRow(emptyList(), 0.5f))
    }

    @Test fun smoothRowSweepMovesMonotonicallyRightToLeftAndKeepsYFixed() {
        val start = EyeGuidePoint(300f, 42f)
        val end = EyeGuidePoint(20f, 42f)
        val samples = listOf(0L, 250L, 500L, 750L, 1000L).map {
            eyeGuideRowPosition(start, end, it, 1000L)
        }

        assertEquals(listOf(300f, 230f, 160f, 90f, 20f), samples.map { it.x })
        assertEquals(listOf(42f, 42f, 42f, 42f, 42f), samples.map { it.y })
        assertEquals(true, samples.zipWithNext().all { (a, b) -> b.x <= a.x })
    }

    @Test fun rowDurationTracksWpmAndWordCountOnlyOnce() {
        assertEquals(2140L, eyeGuideRowDurationMs(wordCount = 8, wpm = 240))
        assertEquals(1140L, eyeGuideRowDurationMs(wordCount = 8, wpm = 480))
        assertEquals(1740L, eyeGuideRowDurationMs(wordCount = 8, wpm = 300))
        assertEquals(140L, eyeGuideRowDurationMs(wordCount = 0, wpm = 300) - 60_000L / 300)
    }

}
