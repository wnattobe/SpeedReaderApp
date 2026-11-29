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

    private fun SpeedReadingEngine.requirePlans(vararg pages: RsvpPageRange) =
        setPagePlanRequirement(display.value.revision, true, pages.toList())

    private fun SpeedReadingEngine.submitPlans(vararg plans: RsvpPageTypographyPlan) =
        setTypographyPlans(display.value.revision, plans.toList())

    private val SpeedReadingEngine.isWaiting: Boolean
        get() = display.value.state == RsvpDisplayState.Waiting

    @Test
    fun futurePagePlanDoesNotRestartTheActiveGroup() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört"))
        val pageOne = RsvpPageRange(0, 2)
        val pageTwo = RsvpPageRange(2, 4)
        engine.requirePlans(pageOne, pageTwo)
        engine.submitPlans(plan(pageOne, listOf("bir", "iki")))

        engine.play()
        runCurrent()
        advanceTimeBy(100)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)

        // The next page finishes preparing halfway through the active group.
        engine.submitPlans(
            plan(pageOne, listOf("bir", "iki")),
            plan(pageTwo, listOf("üç", "dört"))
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
        engine.requirePlans(pageOne, pageTwo)
        engine.submitPlans(plan(pageOne, listOf("bir", "iki")))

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
        assertTrue(engine.isWaiting)

        // The wait is bounded: a plan that never arrives must not freeze playback forever.
        advanceTimeBy(4_000)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        assertTrue(engine.isWaiting)
        assertFalse(engine.planFallbackNotice.value)

        // Past the plan timeout the engine falls back to its own chunking and tells the UI.
        advanceTimeBy(2_000)
        runCurrent()
        assertFalse(engine.isWaiting)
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
        engine.requirePlans(pageOne)

        engine.play()
        runCurrent()
        assertTrue(engine.isWaiting)
        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)

        engine.submitPlans(plan(pageOne, listOf("bir", "iki")))
        runCurrent()
        assertFalse(engine.isWaiting)

        advanceTimeBy(199)
        runCurrent()
        assertEquals(0, engine.currentWordIndex.value)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun seekingToAnotherUnpreparedPageCancelsTheOldPlanDeadline() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört"))
        val originalPage = RsvpPageRange(0, 2)
        val destinationPage = RsvpPageRange(2, 4)
        engine.requirePlans(originalPage, destinationPage)
        val beforeSeek = engine.display.value.revision

        engine.play()
        runCurrent()
        assertTrue(engine.isWaiting)

        advanceTimeBy(4_999)
        runCurrent()
        engine.seekTo(2)
        runCurrent()
        assertEquals(2, engine.currentWordIndex.value)
        assertTrue(engine.isWaiting)

        val destinationPlan = plan(destinationPage, listOf("üç", "dört"))
        assertFalse(engine.setTypographyPlans(beforeSeek, listOf(destinationPlan)))

        // Only the abandoned page's wait has reached its deadline.
        advanceTimeBy(2)
        runCurrent()
        assertFalse("The abandoned wait must not trigger fallback", engine.planFallbackNotice.value)
        assertTrue(engine.isWaiting)
        assertEquals(2, engine.currentWordIndex.value)

        engine.submitPlans(destinationPlan)
        runCurrent()
        assertFalse(engine.isWaiting)
        advanceTimeBy(200)
        runCurrent()
        assertEquals(3, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun seekingToAPreparedPageDuringBoundaryWaitResumesImmediately() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört", "beş", "altı"))
        val firstPage = RsvpPageRange(0, 2)
        val skippedPage = RsvpPageRange(2, 4)
        val destinationPage = RsvpPageRange(4, 6)
        engine.requirePlans(firstPage, skippedPage, destinationPage)
        engine.submitPlans(
            plan(firstPage, listOf("bir", "iki")), plan(destinationPage, listOf("beş", "altı"))
        )

        engine.play()
        runCurrent()
        advanceTimeBy(400)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        assertTrue(engine.isWaiting)

        engine.seekTo(4)
        runCurrent()
        assertTrue(engine.isPlaying.value)
        assertFalse("The destination already has a plan", engine.isWaiting)
        assertEquals(4, engine.currentWordIndex.value)
        assertEquals(listOf("beş"), engine.display.value.chunk?.words)

        advanceTimeBy(199)
        runCurrent()
        assertEquals(4, engine.currentWordIndex.value)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(5, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun pauseAndResumeNearPlanTimeoutIgnoreTheCancelledWait() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki"))
        val page = RsvpPageRange(0, 2)
        engine.requirePlans(page)

        engine.play()
        runCurrent()
        assertTrue(engine.isWaiting)
        advanceTimeBy(4_999)
        runCurrent()

        engine.pause()
        assertFalse(engine.isPlaying.value)
        assertEquals(0, engine.currentWordIndex.value)
        // Resume before the previous loop gets a chance to finish cancelling.
        engine.play()
        runCurrent()
        assertTrue(engine.isPlaying.value)
        assertTrue(engine.isWaiting)

        advanceTimeBy(2)
        runCurrent()
        assertFalse("The cancelled wait must not trigger fallback after resume", engine.planFallbackNotice.value)
        assertTrue(engine.isWaiting)
        assertEquals(0, engine.currentWordIndex.value)

        engine.submitPlans(plan(page, listOf("bir", "iki")))
        runCurrent()
        assertFalse(engine.isWaiting)
        advanceTimeBy(200)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        engine.pause()
    }

    @Test
    fun latePlanForReplacedDocumentCannotUnblockOrReplaceTheNewDocument() = runTest {
        val engine = engine()
        engine.quietWordMode()
        val page = RsvpPageRange(0, 2)
        engine.setDocument(doc("eski", "metin"))
        engine.requirePlans(page)
        val oldRevision = engine.display.value.revision
        engine.play()
        runCurrent()
        advanceTimeBy(4_999)

        engine.setDocument(doc("yeni", "kitap"), startIndex = 1)
        engine.requirePlans(page)
        engine.play()
        runCurrent()
        assertFalse(engine.setTypographyPlans(oldRevision, listOf(plan(page, listOf("eski", "metin")))))
        advanceTimeBy(2)
        runCurrent()
        assertEquals(1, engine.display.value.index)
        assertTrue(engine.isWaiting)
        assertFalse(engine.planFallbackNotice.value)

        engine.submitPlans(plan(page, listOf("yeni", "kitap")))
        assertEquals("kitap", engine.display.value.chunk?.text)
        assertEquals(RsvpDisplayState.Planned, engine.display.value.state)
    }

    @Test
    fun pausingAtTimeoutKeepsFallbackUntilItIsDrawnAndCompletesItsDwell() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("ilk", "ikinci"))
        val firstPage = RsvpPageRange(0, 1)
        val secondPage = RsvpPageRange(1, 2)
        engine.requirePlans(firstPage, secondPage)
        engine.submitPlans(plan(firstPage, listOf("ilk")))
        engine.attachRenderer()
        engine.onDisplayRendered(engine.display.value)
        val completed = mutableListOf<String>()
        var exposureStarts = 0
        var exposureStops = 0
        engine.exposureListener = object : RsvpExposureListener {
            override fun onExposureStarted(document: ParsedDocument, index: Int) { exposureStarts++ }
            override fun onExposureStopped() { exposureStops++ }
            override fun onChunkCompleted(chunk: RsvpChunk) { completed += chunk.text }
        }

        engine.play()
        runCurrent()
        advanceTimeBy(200)
        runCurrent()
        val waiting = engine.display.value
        assertEquals(RsvpDisplayState.Waiting, waiting.state)
        assertEquals(0, waiting.index)
        assertEquals(1, waiting.waitingForIndex)
        assertEquals(1, exposureStops)

        advanceTimeBy(5_000)
        runCurrent()
        engine.pause()
        val fallback = engine.display.value
        assertEquals(RsvpDisplayState.Fallback, fallback.state)
        assertEquals("ikinci", fallback.chunk?.text)

        engine.submitPlans(plan(secondPage, listOf("ikinci")))
        engine.play()
        engine.onDisplayRendered(waiting)
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        assertEquals(1, exposureStarts)
        assertEquals(listOf("ilk"), completed)

        engine.onDisplayRendered(fallback)
        runCurrent()
        advanceTimeBy(199)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(2, engine.currentWordIndex.value)
        assertEquals(listOf("ilk", "ikinci"), completed)
        assertEquals(2, exposureStops)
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
        engine.submitPlans(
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
        assertEquals(listOf("bir"), engine.display.value.chunk?.words)

        engine.play()
        runCurrent()
        advanceTimeBy(200)
        runCurrent()
        assertEquals(1, engine.currentWordIndex.value)
        assertEquals(listOf("iki", "üç"), engine.display.value.chunk?.words)

        engine.seekTo(2)
        assertEquals(2, engine.currentWordIndex.value)
        assertEquals("Seeking into a split shows the remaining tokens in order", listOf("üç"), engine.display.value.chunk?.words)
        assertEquals(3, engine.display.value.chunk?.endExclusiveIndex)

        runCurrent()
        advanceTimeBy(199)
        runCurrent()
        assertEquals(2, engine.currentWordIndex.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals("The split group still ends at its original boundary", 3, engine.currentWordIndex.value)
        assertEquals(listOf("dört"), engine.display.value.chunk?.words)
        engine.pause()
    }

    @Test
    fun repeatedEquivalentPlanUpdatesNeverDuplicateWordAdvancement() = runTest {
        val engine = engine()
        engine.quietWordMode()
        engine.setDocument(doc("bir", "iki", "üç", "dört"))
        val pageOne = RsvpPageRange(0, 2)
        val pageTwo = RsvpPageRange(2, 4)
        engine.requirePlans(pageOne, pageTwo)
        engine.submitPlans(plan(pageOne, listOf("bir", "iki"), fontSizeSp = 40f))

        engine.play()
        runCurrent()
        advanceTimeBy(100)
        runCurrent()

        // A re-plan of the active page changes the plan object but not the displayed group.
        repeat(10) { attempt ->
            engine.submitPlans(
                plan(pageOne, listOf("bir", "iki"), fontSizeSp = 41f + attempt),
                plan(pageTwo, listOf("üç", "dört"), fontSizeSp = 41f + attempt)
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
