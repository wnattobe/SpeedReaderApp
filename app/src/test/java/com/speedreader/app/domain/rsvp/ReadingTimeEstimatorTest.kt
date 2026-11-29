package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTimeEstimatorTest {
    private fun document(words: List<String>, paragraphEnds: Set<Int> = emptySet()) = ParsedDocument(
        title = "Test",
        sections = listOf(ParsedSection(0, words = words.mapIndexed { index, word -> ParsedWord(word, index) })),
        totalWords = words.size,
        paragraphEndWordIndices = paragraphEnds
    )

    @Test
    fun estimatesRemainingWordsAndNominalSpeed() {
        val doc = document(List(1000) { "word" })
        val estimator = ReadingTimeEstimator()
        val slow = estimator.estimate(doc, 500, 250, "Kapalı", false, "Kapalı", 0)!!
        val fast = estimator.estimate(doc, 500, 500, "Kapalı", false, "Kapalı", 0)!!
        assertEquals(1000, slow.totalWords)
        assertEquals(500, slow.remainingWords)
        assertEquals(2L, slow.remainingMinutes)
        assertEquals(1L, fast.remainingMinutes)
        assertEquals("02:02", slow.completionTime)
    }

    @Test
    fun punctuationLongWordsAndParagraphBoundariesIncreaseEstimate() {
        val estimator = ReadingTimeEstimator()
        val plain = document(List(100) { "word" })
        val paused = document(List(100) { "extraordinarily," }, setOf(49, 99))
        val plainEstimate = estimator.estimate(plain, 0, 300, "Kapalı", false, "Kapalı", 0)!!
        val pausedEstimate = estimator.estimate(paused, 0, 300, "Normal", true, "Normal", 0)!!
        assertTrue(pausedEstimate.estimatedDurationMs > plainEstimate.estimatedDurationMs)
    }

    @Test
    fun completedAndInvalidDocumentsAreHandledSafely() {
        val estimator = ReadingTimeEstimator()
        val doc = document(listOf("finished"))
        assertEquals(0L, estimator.estimate(doc, 1, 300, "Normal", true, "Normal", 0)!!.remainingMinutes)
        assertNull(estimator.estimate(doc, 0, 0, "Normal", true, "Normal", 0))
        assertNull(estimator.estimate(document(emptyList()), 0, 300, "Normal", true, "Normal", 0))
        assertNotNull(estimator.estimate(doc, 500, 300, "Normal", true, "Normal", 0))
        assertEquals("1 sa 5 dk", ReadingTimeEstimator.formatDuration(65))
    }
}
