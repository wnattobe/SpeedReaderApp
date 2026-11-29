package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic playback timing tests.
 *
 * Every test drives virtual time through [runTest]; the engine receives both a virtual clock and
 * the test dispatcher scope, so no real-time sleeps are involved.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SpeedReadingEngineTimingTest {

    private fun doc(vararg words: String): ParsedDocument {
        val parsedWords = words.mapIndexed { index, text -> ParsedWord(text, index) }
        return ParsedDocument(
            title = "Timing",
            sections = listOf(ParsedSection(0, words = parsedWords)),
            totalWords = words.size
        )
    }

    private fun TestScope.engine(): SpeedReadingEngine = SpeedReadingEngine(
        smartPauseCalculator = SmartPauseCalculator(),
        clock = RsvpClock { testScheduler.currentTime },
        playbackScope = backgroundScope
    )

    private fun plan(
        range: RsvpPageRange,
        words: List<String>,
        fontSizeSp: Float = 40f
    ): RsvpPageTypographyPlan = RsvpPageTypographyPlan(
        pageRange = range,
        fontSizeSp = fontSizeSp,
        chunks = words.mapIndexed { offset, word ->
            RsvpChunk(range.startIndex + offset, listOf(word), range.startIndex + offset + 1)
        }
    )

    /** Unpunctuated, no-long-word-delay settings: every single-word group displays for 200 ms. */
    private fun SpeedReadingEngine.quietWordMode(wpm: Int = 300) {
        applySettings(wpm, "Kapalı", false, "Kapalı", "Tek Kelime")
    }

    @Test
    fun futurePagePlanDoesNotRestartTheActiveGroup() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört"))
        val pageOne = RsvpPageRange(0, 2)
        val pageTwo = RsvpPageRange(2, 4)
        engine.setPagePlanRequirement(true, listOf(pageOne, pageTwo))
        engine.setTypographyPlans(listOf(plan(pageOne, listOf("bir", "iki"))))

        engine.play()
        runCurrent()
        advanceTimeBy(100)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)

        // The next page finishes preparing halfway through the active group.
        engine.setTypographyPlans(
            listOf(
                plan(pageOne, listOf("bir", "iki")),
                plan(pageTwo, listOf("üç", "dört"))
            )
        )
        runCurrent()

        advanceTimeBy(99)
        runCurrent()
        assertEquals(
            "A cache-only plan update must not restart the active group",
            0,
            engine.currentWordIndex.value
        )

        advanceTimeBy(2)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun pageTransitionWaitsForTheNextPlanWithoutAdvancing() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört"))
        val pageOne = RsvpPageRange(0, 2)
        val pageTwo = RsvpPageRange(2, 4)
        engine.setPagePlanRequirement(true, listOf(pageOne, pageTwo))
        engine.setTypographyPlans(listOf(plan(pageOne, listOf("bir", "iki"))))

        engine.play()
        runCurrent()
        advanceTimeBy(200)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)

        // End of the prepared page: hold instead of moving into unprepared text.
        advanceTimeBy(200)
        runCurrent()
        assertEquals(
            "Playback must not advance into an unprepared page",
            1,
            engine.currentWordIndex.value
        )
        assertTrue(engine.waitingForPlan.value)

        // The wait is bounded: a plan that never arrives must not freeze playback forever.
        advanceTimeBy(4_000)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        assertTrue(engine.waitingForPlan.value)
        assertFalse(engine.planFallbackNotice.value)

        // Past the plan timeout the engine falls back to its own chunking and tells the UI.
        advanceTimeBy(2_000)
        runCurrent()
        assertFalse(engine.waitingForPlan.value)
        assertTrue(engine.planFallbackNotice.value)
        assertTrue(
            "After the timeout playback continues with unplanned text instead of stalling",
            engine.currentWordIndex.value >= 2
        )
        engine.pause()
    }

    @Test
    fun playbackWaitsForTheCurrentPagePlanBeforeStarting() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki"))
        val pageOne = RsvpPageRange(0, 2)
        engine.setPagePlanRequirement(true, listOf(pageOne))

        engine.play()
        runCurrent()
        assertTrue(engine.waitingForPlan.value)
        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)

        engine.setTypographyPlans(listOf(plan(pageOne, listOf("bir", "iki"))))
        runCurrent()
        assertFalse(engine.waitingForPlan.value)

        advanceTimeBy(199)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun pauseAndResumePreserveRemainingGroupTime() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki"))

        engine.play()
        runCurrent()
        advanceTimeBy(120)
        runCurrent()

        engine.pause()
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)

        engine.play()
        runCurrent()
        advanceTimeBy(79)
        runCurrent()
        assertEquals("The paused group must keep its 80 ms remainder", 0, engine.currentWordIndex.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun wpmChangeRescalesRemainingTimeWithoutSkippingOrDuplicatingWords() = runTest {
        val engine = engine()
        engine.quietWordMode(wpm = 300) // 200 ms per word
        engine.setDocument(doc("bir", "iki", "üç"))

        engine.play()
        runCurrent()
        advanceTimeBy(100)
        runCurrent()

        engine.setWpm(600) // 100 ms per word, 50% of the group is already displayed
        runCurrent()

        advanceTimeBy(49)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals("Exactly one deliberate advancement", 1, engine.currentWordIndex.value)

        // The next group runs for the full new duration (100 ms) from the moment it started.
        advanceTimeBy(45)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)

        advanceTimeBy(60)
        runCurrent()
        assertEquals(2, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun seekingInsideASplitGroupKeepsExactTokenOrder() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört"))
        engine.setTypographyPlans(
            listOf(
                RsvpPageTypographyPlan(
                    pageRange = RsvpPageRange(0, 4),
                    fontSizeSp = 40f,
                    chunks = listOf(
                        RsvpChunk(0, listOf("bir"), 1),
                        RsvpChunk(1, listOf("iki", "üç"), 3),
                        RsvpChunk(3, listOf("dört"), 4)
                    )
                )
            )
        )
        assertEquals(listOf("bir"), engine.currentChunk.value?.words)

        engine.play()
        runCurrent()
        advanceTimeBy(200)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        assertEquals(listOf("iki", "üç"), engine.currentChunk.value?.words)

        engine.seekTo(2)
        assertEquals(2, engine.currentWordIndex.value)
        assertEquals("Seeking into a split shows the remaining tokens in order", listOf("üç"), engine.currentChunk.value?.words)
        assertEquals(3, engine.currentChunk.value?.endExclusiveIndex)

        runCurrent()
        advanceTimeBy(199)
        runCurrent()
        assertEquals(2, engine.currentWordIndex.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals("The split group still ends at its original boundary", 3, engine.currentWordIndex.value)
        assertEquals(listOf("dört"), engine.currentChunk.value?.words)
        engine.pause()
    }

    @Test
    fun repeatedEquivalentPlanUpdatesNeverDuplicateWordAdvancement() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört"))
        val pageOne = RsvpPageRange(0, 2)
        val pageTwo = RsvpPageRange(2, 4)
        engine.setPagePlanRequirement(true, listOf(pageOne, pageTwo))
        engine.setTypographyPlans(listOf(plan(pageOne, listOf("bir", "iki"), fontSizeSp = 40f)))

        engine.play()
        runCurrent()
        advanceTimeBy(100)
        runCurrent()

        // A re-plan of the active page changes the plan object but not the displayed group.
        repeat(10) { attempt ->
            engine.setTypographyPlans(
                listOf(
                    plan(pageOne, listOf("bir", "iki"), fontSizeSp = 41f + attempt),
                    plan(pageTwo, listOf("üç", "dört"), fontSizeSp = 41f + attempt)
                )
            )
            runCurrent()
        }
        assertEquals(0, engine.currentWordIndex.value)

        advanceTimeBy(99)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)

        // Two more words in the next 400 ms: exactly one advancement per group.
        advanceTimeBy(400)
        runCurrent()
        assertEquals(3, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun twoWordGroupKeepsTheDocumentedTwoWordDuration() = runTest {
        val engine = engine()
        engine.applySettings(250, "Kapalı", false, "Kapalı", "İkili")
        engine.setDocument(doc("bir", "iki", "üç", "dört"))

        engine.play()
        runCurrent()
        advanceTimeBy(479)
        runCurrent()
        assertEquals("A neutral two-word group at 250 WPM still takes 480 ms", 0, engine.currentWordIndex.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(2, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun chunkModeChangeDoesNotLeaveResidualGroupTime() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört"))

        engine.play()
        runCurrent()
        advanceTimeBy(150)
        runCurrent()

        // A reshape must start the new chunk from its full duration, never from the old remainder.
        engine.applySettings(300, "Kapalı", false, "Kapalı", "İkili")
        runCurrent()
        advanceTimeBy(399)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(2, engine.currentWordIndex.value)
        engine.pause()
    }
}
