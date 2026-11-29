package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.test.runTest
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
    fun estimatesRemainingWordsAndNominalSpeed() = runTest {
        val doc = document(List(1000) { "word" })
        val costs = ReadingTimeEstimator().precompute(doc, "Kapalı", false, "Kapalı")!!
        val slow = costs.estimate(500, 250, 0)!!
        val fast = costs.estimate(500, 500, 0)!!
        assertEquals(1000, slow.totalWords)
        assertEquals(500, slow.remainingWords)
        assertEquals(2L, slow.remainingMinutes)
        assertEquals(1L, fast.remainingMinutes)
        assertEquals(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(120_000)), slow.completionTime)
    }

    @Test
    fun punctuationLongWordsAndParagraphBoundariesIncreaseEstimate() = runTest {
        val estimator = ReadingTimeEstimator()
        val plain = document(List(100) { "word" })
        val paused = document(List(100) { "extraordinarily," }, setOf(49, 99))
        val plainEstimate = estimator.precompute(plain, "Kapalı", false, "Kapalı")!!.estimate(0, 300, 0)!!
        val pausedEstimate = estimator.precompute(paused, "Normal", true, "Normal")!!.estimate(0, 300, 0)!!
        assertTrue(pausedEstimate.estimatedDurationMs > plainEstimate.estimatedDurationMs)
    }

    @Test
    fun cachedCostsSupportRepeatedSeeksAndWpmChanges() = runTest {
        val doc = document(listOf("bir", "iki", "üç", "dört"), setOf(1, 3))
        val costs = ReadingTimeEstimator().precompute(doc, "Kapalı", false, "Kısa")!!

        assertEquals(800L, costs.estimate(1, 450, 0)!!.estimatedDurationMs)
        assertEquals(1_400L, costs.estimate(-10, 300, 0)!!.estimatedDurationMs)
        assertEquals(500L, costs.estimate(3, 300, 0)!!.estimatedDurationMs)
        assertEquals(0L, costs.estimate(100, 300, 0)!!.estimatedDurationMs)
    }

    @Test
    fun completedAndInvalidDocumentsAreHandledSafely() = runTest {
        val estimator = ReadingTimeEstimator()
        val doc = document(listOf("finished"))
        val costs = estimator.precompute(doc, "Normal", true, "Normal")!!
        assertEquals(0L, costs.estimate(1, 300, 0)!!.remainingMinutes)
        assertNull(costs.estimate(0, 0, 0))
        assertNull(estimator.precompute(document(emptyList()), "Normal", true, "Normal"))
        assertNotNull(costs.estimate(500, 300, 0))
        assertEquals("1 sa 5 dk", ReadingTimeEstimator.formatDuration(65))
    }
}
