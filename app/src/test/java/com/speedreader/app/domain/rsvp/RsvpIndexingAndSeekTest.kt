package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for the three hardening areas: gap-free document indexing (binary search +
 * tiling), sentence-seek boundaries, and the engine's atomic settings snapshot / loop teardown.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RsvpIndexingAndSeekTest {

    private fun doc(vararg words: String, paragraphEnds: Set<Int> = emptySet()): ParsedDocument {
        val parsedWords = words.mapIndexed { index, text -> ParsedWord(text, index) }
        return ParsedDocument(
            title = "Test",
            sections = listOf(ParsedSection(0, words = parsedWords)),
            totalWords = words.size,
            paragraphEndWordIndices = paragraphEnds
        )
    }

    /** Section 0 ends at index 1, index 2..4 are a gap, section 2 resumes at index 5. */
    private fun gappedDoc(): ParsedDocument = ParsedDocument(
        title = "Gap",
        sections = listOf(
            ParsedSection(0, words = listOf(ParsedWord("bir", 0), ParsedWord("iki.", 1))),
            ParsedSection(1, words = emptyList()),
            ParsedSection(2, words = listOf(ParsedWord("üç", 5), ParsedWord("dört", 6)))
        ),
        totalWords = 7,
        paragraphEndWordIndices = setOf(1, 6, 99)
    )

    private fun TestScope.engine(): SpeedReadingEngine = SpeedReadingEngine(
        smartPauseCalculator = SmartPauseCalculator(),
        clock = RsvpClock { testScheduler.currentTime },
        playbackScope = backgroundScope
    )

    private fun SpeedReadingEngine.quietWordMode() {
        applySettings(300, "Kapalı", false, "Kapalı", "Tek Kelime")
    }

    @Test
    fun normalizedDocumentRemovesIndexGapsAndRemapsParagraphEnds() {
        val gapped = gappedDoc()
        assertNull(gapped.getWordAt(2))
        assertNull(gapped.getWordAt(4))

        val normalized = gapped.normalized()

        assertEquals(4, normalized.totalWords)
        assertEquals(
            listOf("bir", "iki.", "üç", "dört"),
            (0 until 4).map { normalized.getWordAt(it)?.text }
        )
        assertNull(normalized.getWordAt(4))
        assertEquals(setOf(1, 3), normalized.paragraphEndWordIndices)
        assertEquals(
            listOf(0, 1, 2, 3),
            normalized.sections.flatMap { it.words }.map { it.globalIndex }
        )
        assertEquals(2, normalized.getSectionAt(2)?.sectionIndex)
        assertSame(normalized, normalized.normalized())
    }

    @Test
    fun lookupDoesNotLeakAcrossSectionsOrGaps() {
        val normalized = gappedDoc().normalized()

        assertEquals("iki.", normalized.getWordAt(1)?.text)
        assertEquals(0, normalized.getSectionAt(0)?.sectionIndex)
        assertEquals(2, normalized.getSectionAt(3)?.sectionIndex)
        assertNull(normalized.getWordAt(-1))
        assertNull(normalized.getWordAt(4))
        assertEquals(4, normalized.sections.flatMap { it.words }.size)
    }

    @Test
    fun chunkingTilesEveryWordExactlyOnceInEveryMode() {
        val words = listOf("Bir", "güzel.", "İki", "uzun", "kelime", "grubu", "var.")
        val document = doc(*words.toTypedArray(), paragraphEnds = setOf(1, 6))

        for (mode in listOf("Tek Kelime", "İkili", "Üçlü", "Akıllı Grup")) {
            var index = 0
            val collected = mutableListOf<String>()
            while (index < document.totalWords) {
                val chunk = RsvpChunkManager.computeChunk(document, index, mode)
                assertTrue("$mode must advance from $index", chunk.endExclusiveIndex > index)
                assertEquals(index, chunk.startIndex)
                assertEquals(
                    "$mode must tile [$index, ${chunk.endExclusiveIndex})",
                    chunk.endExclusiveIndex - chunk.startIndex,
                    chunk.words.size
                )
                collected += chunk.words
                index = chunk.endExclusiveIndex
            }
            assertEquals("$mode must display every word exactly once", words, collected)
        }
    }

    @Test
    fun chunkingSkipsDocumentGapsWithoutBreakingTiling() {
        val gapped = ParsedDocument(
            title = "Gap",
            sections = listOf(
                ParsedSection(0, words = listOf(ParsedWord("bir", 0), ParsedWord("iki", 1))),
                ParsedSection(1, words = listOf(ParsedWord("üç", 3)))
            ),
            totalWords = 4,
            paragraphEndWordIndices = setOf(3)
        )

        // Starting inside a gap resolves to the next real word instead of emitting a broken chunk.
        val atGap = RsvpChunkManager.computeChunk(gapped, 2, "İkili")
        assertEquals(3, atGap.startIndex)
        assertEquals(4, atGap.endExclusiveIndex)
        assertEquals(listOf("üç"), atGap.words)
        assertEquals(atGap.endExclusiveIndex - atGap.startIndex, atGap.words.size)

        // A gap in the middle stops the group, so its span always equals its word count.
        val beforeGap = RsvpChunkManager.computeChunk(gapped, 0, "Üçlü")
        assertEquals(0, beforeGap.startIndex)
        assertEquals(2, beforeGap.endExclusiveIndex)
        assertEquals(listOf("bir", "iki"), beforeGap.words)
        assertEquals(beforeGap.endExclusiveIndex - beforeGap.startIndex, beforeGap.words.size)
    }

    @Test
    fun nextSentenceStopsAfterParagraphEndWithoutPunctuation() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        engine.setDocument(doc("Elma", "armut", "Kiraz", "vişne", paragraphEnds = setOf(1)))

        engine.seekTo(0)
        engine.seekToNextSentence()
        assertEquals(2, engine.currentWordIndex.value)

        // The last sentence has no boundary: stay put instead of jumping to the final word.
        engine.seekToNextSentence()
        assertEquals(2, engine.currentWordIndex.value)
    }

    @Test
    fun nextSentenceRespectsAbbreviationAndClosingQuoteRules() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        engine.setDocument(doc("Dr.", "Ahmet", "geldi.\"", "Sonra", "gitti."))

        engine.seekTo(0)
        engine.seekToNextSentence()
        // "Dr." is an abbreviation, "geldi.\"" closes the sentence with a quote.
        assertEquals(3, engine.currentWordIndex.value)

        // The boundary word is the last word of the document: no next sentence to move to.
        engine.seekTo(4)
        engine.seekToNextSentence()
        assertEquals(4, engine.currentWordIndex.value)
    }

    @Test
    fun previousSentenceMovesFromSentenceStartAndReturnsToGroupStart() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        engine.setDocument(doc("Bir", "iki.", "Üç", "dört.", "Beş"))

        // Mid-sentence (the boundary word itself): back to the start of that sentence.
        engine.seekTo(3)
        engine.seekToPreviousSentence()
        assertEquals(2, engine.currentWordIndex.value)

        // Already at the sentence start: step one sentence further back.
        engine.seekToPreviousSentence()
        assertEquals(0, engine.currentWordIndex.value)

        // At the document start there is nothing further back.
        engine.seekToPreviousSentence()
        assertEquals(0, engine.currentWordIndex.value)
    }

    @Test
    fun sentenceSeekUsesCurrentGroupBoundaryInsteadOfSkippingASentence() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        engine.setDocument(doc("Bir", "iki.", "Üç", "dört.", "Beş"))

        // Inside the second sentence, positioned before its boundary word.
        engine.seekTo(2)
        engine.seekToNextSentence()
        assertEquals(4, engine.currentWordIndex.value)
    }

    @Test
    fun repeatedPlayCallsDoNotStartASecondLoop() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç"))

        engine.play()
        engine.play()
        engine.play()
        runCurrent()
        advanceTimeBy(201)
        runCurrent()

        // A second loop would have advanced by two words instead of one.
        assertEquals(1, engine.currentWordIndex.value)
        assertTrue(engine.isPlaying.value)
        engine.pause()
    }

    @Test
    fun failedPlaybackStepLeavesAConsistentStoppedState() = runTest {
        val engine = SpeedReadingEngine(
            smartPauseCalculator = SmartPauseCalculator(),
            clock = RsvpClock { error("clock failure") },
            playbackScope = backgroundScope
        )
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki"))

        engine.play()
        runCurrent()

        assertFalse(engine.isPlaying.value)
        assertEquals(0, engine.currentWordIndex.value)

        // A later play attempt must not hit a dead loop or a stuck isPlaying flag.
        engine.play()
        runCurrent()
        assertFalse(engine.isPlaying.value)
    }

    @Test
    fun concurrentSettingsUpdatesAreNeverObservedPartially() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        val failure = AtomicReference<String?>(null)

        val modeA = arrayOf(300, "Kapalı", false, "Kapalı", "Tek Kelime")
        val modeB = arrayOf(600, "Belirgin", true, "Uzun", "Akıllı Grup")

        val writer = Thread {
            repeat(20_000) { i ->
                val values = if (i % 2 == 0) modeA else modeB
                engine.applySettings(
                    values[0] as Int,
                    values[1] as String,
                    values[2] as Boolean,
                    values[3] as String,
                    values[4] as String
                )
            }
        }
        // Establish a fully applied baseline before the racing reader starts, so the default
        // initial state is not mistaken for a torn snapshot.
        engine.applySettings(300, "Kapalı", false, "Kapalı", "Tek Kelime")
        writer.start()

        while (writer.isAlive) {
            val snapshot = engine.configSnapshot()
            val matchesA = snapshot.wpm == 300 && snapshot.smartPauseLevel == "Kapalı" &&
                !snapshot.longWordDelayEnabled && snapshot.paragraphDelayLevel == "Kapalı" &&
                snapshot.chunkMode == "Tek Kelime"
            val matchesB = snapshot.wpm == 600 && snapshot.smartPauseLevel == "Belirgin" &&
                snapshot.longWordDelayEnabled && snapshot.paragraphDelayLevel == "Uzun" &&
                snapshot.chunkMode == "Akıllı Grup"
            if (!matchesA && !matchesB) {
                failure.set("torn snapshot: $snapshot")
                break
            }
        }
        writer.join()

        assertNull(failure.get())
    }
}
