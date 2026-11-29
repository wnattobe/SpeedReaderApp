package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class ReadingProgressTest {
    @Test
    fun paragraphDelayUsesActualParagraphBoundariesRatherThanSectionBoundaries() {
        val words = listOf("First", "paragraph.", "Second", "paragraph.")
            .mapIndexed { index, text -> ParsedWord(text, index) }
        val document = ParsedDocument(
            title = "Test",
            sections = listOf(ParsedSection(0, words = words)),
            totalWords = words.size,
            paragraphEndWordIndices = setOf(1, 3)
        )
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        engine.setDocument(document)
        engine.applySettings(300, "Kapalı", false, "Normal", "Tek Kelime")

        engine.seekTo(1)
        assertEquals("paragraph.", engine.display.value.chunk?.text)
        assertTrue(engine.isParagraphEndAfter(0, 2))
        assertFalse(engine.isParagraphEndAfter(2, 3))

        engine.seekTo(2)
        assertEquals("Second", engine.display.value.chunk?.text)
    }

    @Test
    fun settingANewDocumentPausesAndResetsThePreviousDocumentState() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        val first = ParsedDocument(
            title = "First", sections = listOf(ParsedSection(0, words = listOf(ParsedWord("one", 0), ParsedWord("two", 1)))), totalWords = 2
        )
        val second = ParsedDocument(
            title = "Second", sections = listOf(ParsedSection(0, words = listOf(ParsedWord("fresh", 0)))), totalWords = 1
        )

        engine.setDocument(first, 1)
        engine.play()
        engine.setDocument(second)

        assertFalse(engine.isPlaying.value)
        assertEquals(0, engine.currentWordIndex.value)
        assertEquals("fresh", engine.display.value.chunk?.text)
    }
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun groupedDisplayAdvancesByChunkSizePerTimingStep() = runTest {
        val words = listOf("a", "ve", "uzun", "kelime")
            .mapIndexed { index, text -> ParsedWord(text, index) }
        val document = ParsedDocument(
            title = "Grouped",
            sections = listOf(ParsedSection(0, words = words)),
            totalWords = words.size
        )
        val engine = SpeedReadingEngine(SmartPauseCalculator(), RsvpClock { testScheduler.currentTime }, backgroundScope)
        engine.setDocument(document)
        engine.applySettings(528, "Kapalı", false, "Kapalı", "Üçlü")
        engine.play()

        runCurrent()
        assertEquals("a ve uzun", engine.display.value.chunk?.text)
        advanceTimeBy(3 * 113L)
        runCurrent()
        assertEquals(3, engine.display.value.index)
        assertEquals("kelime", engine.display.value.chunk?.text)
    }

    @Test
    fun wpmDelayUsesTheExpectedMillisecondDuration() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        assertEquals(240L, engine.baseDelayMs(250))
        assertEquals(120L, engine.baseDelayMs(500))
        assertEquals(113L, engine.baseDelayMs(528))
        assertEquals(300L, engine.baseDelayMs(200))
    }
}
