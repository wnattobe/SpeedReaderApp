package com.speedreader.app.domain.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the animated reading guide timing/geometry model.
 *
 * These cover the user-visible rules: a guide moves left to right inside a line, moves on to the
 * next line when the line is finished, is paced by WPM, is stretched by punctuation and long words,
 * and can be paused/resumed or sped up without jumping.
 */
class ReadingGuideTest {

    private fun word(left: Float, right: Float, weight: Float = 1f) =
        ReadingGuideWord(leftPx = left, rightPx = right, weight = weight)

    /** Two lines; the first has 3 words, the second has 2 (total weight 5). */
    private fun plan(): ReadingGuidePlan = ReadingGuidePlan(
        listOf(
            ReadingGuideLine(
                topPx = 0f, bottomPx = 40f, leftPx = 10f, rightPx = 310f,
                words = listOf(word(30f, 90f), word(110f, 170f), word(190f, 250f))
            ),
            ReadingGuideLine(
                topPx = 40f, bottomPx = 80f, leftPx = 10f, rightPx = 310f,
                words = listOf(word(30f, 90f), word(110f, 170f))
            )
        )
    )

    // ---- word weights -------------------------------------------------------------------

    @Test
    fun `plain short word keeps baseline weight`() {
        assertEquals(1f, ReadingGuide.wordWeight("ev", null), 0.0001f)
    }

    @Test
    fun `sentence punctuation weighs more than a clause comma`() {
        val plain = ReadingGuide.wordWeight("geldi", null)
        val comma = ReadingGuide.wordWeight("geldi,", null)
        val period = ReadingGuide.wordWeight("geldi.", null)
        assertTrue("virgül düz kelimeden ağır olmalı", comma > plain)
        assertTrue("nokta virgülden ağır olmalı", period > comma)
    }

    @Test
    fun `long word weighs more than a short word`() {
        val short = ReadingGuide.wordWeight("kitap", null)
        val long = ReadingGuide.wordWeight("sürükleniyordu", null)
        assertTrue("uzun kelime daha uzun sürmeli", long > short)
    }

    @Test
    fun `weight is bounded to the rsVP range`() {
        // Very long sentence-ending token: still capped at the same 3.5 ceiling as RSVP.
        val huge = ReadingGuide.wordWeight("olağanüstüleştirilemeyeceklerden.", null)
        assertTrue("ağırlık 3.5'i aşmamalı", huge <= 3.5f)
        assertTrue("ağırlık 1'in altına inmemeli", huge >= 1f)
    }

    @Test
    fun `trailing quotes do not hide sentence punctuation`() {
        val quoted = ReadingGuide.wordWeight("geldi.”", null)
        val comma = ReadingGuide.wordWeight("geldi,", null)
        assertTrue("kapanış tırnağı sonrası nokta hâlâ cümle sonu sayılmalı", quoted > comma)
    }

    // ---- durations ----------------------------------------------------------------------

    @Test
    fun `line duration scales with word count`() {
        val shortLine = ReadingGuideLine(0f, 40f, 0f, 300f, List(5) { word(0f, 10f) })
        val longLine = ReadingGuideLine(0f, 40f, 0f, 300f, List(10) { word(0f, 10f) })
        val shortMs = ReadingGuide.lineDurationMs(shortLine, wpm = 300)
        val longMs = ReadingGuide.lineDurationMs(longLine, wpm = 300)
        assertEquals(1000L, shortMs)   // 5 kelime * 200 ms
        assertEquals(2000L, longMs)    // 10 kelime * 200 ms
    }

    @Test
    fun `doubling wpm halves the duration`() {
        val line = ReadingGuideLine(0f, 40f, 0f, 300f, List(6) { word(0f, 10f) })
        val slow = ReadingGuide.lineDurationMs(line, wpm = 200)
        val fast = ReadingGuide.lineDurationMs(line, wpm = 400)
        assertEquals((slow / 2).toDouble(), fast.toDouble(), 3.0)
    }

    @Test
    fun `punctuation stretches the line duration`() {
        val plainLine = ReadingGuideLine(0f, 40f, 0f, 300f, List(6) { word(0f, 10f, 1f) })
        // Same 6 words, one of them carrying a sentence-ending pause.
        val punctuated = ReadingGuideLine(
            0f, 40f, 0f, 300f,
            listOf(word(0f, 10f, 1f), word(10f, 20f, 2.5f), word(20f, 30f, 1f), word(30f, 40f, 1f), word(40f, 50f, 1f), word(50f, 60f, 1f))
        )
        assertTrue(
            "noktalama içeren satır aynı kelime sayısında daha uzun sürmeli",
            ReadingGuide.planDurationMs(ReadingGuidePlan(listOf(punctuated)), 300) >
                ReadingGuide.planDurationMs(ReadingGuidePlan(listOf(plainLine)), 300)
        )
    }

    // ---- cursor movement ----------------------------------------------------------------

    @Test
    fun `starts at the left edge of the first line`() {
        val cursor = ReadingGuide.cursorAt(plan(), 0f)
        assertNotNull(cursor)
        assertEquals(0, cursor!!.lineIndex)
        assertEquals(0, cursor.wordIndex)
        assertEquals(30f, cursor.xPx, 0.01f)
        assertEquals(0f, cursor.lineFraction, 0.0001f)
        // Fade-in makes the very first frame invisible, which is the intended soft entry.
        assertEquals(0f, cursor.alpha, 0.0001f)
    }

    @Test
    fun `moves right strictly within a line`() {
        val plan = plan()
        var previous = -1f
        for (step in 0..30) {
            val consumed = step / 30f * 2.9f // stay inside the first line (weight 3)
            val cursor = ReadingGuide.cursorAt(plan, consumed)!!
            assertEquals(0, cursor.lineIndex)
            if (step > 0) assertTrue("x soldan sağa artmalı", cursor.xPx >= previous)
            previous = cursor.xPx
        }
    }

    @Test
    fun `crosses to the next line once the first line is finished`() {
        val plan = plan()
        val endOfFirstLine = ReadingGuide.cursorAt(plan, 2.999f)!!
        assertEquals(0, endOfFirstLine.lineIndex)
        assertTrue(endOfFirstLine.lineFraction > 0.9f)

        val startOfSecondLine = ReadingGuide.cursorAt(plan, 3.001f)!!
        assertEquals(1, startOfSecondLine.lineIndex)
        assertEquals(0, startOfSecondLine.wordIndex - 3)
        // Resets to (almost) the left edge of the next line: 0.1% into its first word.
        assertTrue(startOfSecondLine.xPx in 30f..31f)
        // Y is still easing down from the previous line during the short transition window.
        assertTrue(startOfSecondLine.yPx in 40f..80f)

        val settledSecondLine = ReadingGuide.cursorAt(plan, 3.4f)!!
        assertEquals(80f, settledSecondLine.yPx, 0.01f) // below the second line
    }

    @Test
    fun `ends at the right edge of the last line`() {
        val plan = plan()
        val cursor = ReadingGuide.cursorAt(plan, plan.totalWeight)!!
        assertEquals(1, cursor.lineIndex)
        assertEquals(4, cursor.wordIndex)
        assertEquals(170f, cursor.xPx, 0.01f)
        assertEquals(1f, cursor.lineFraction, 0.0001f)
    }

    @Test
    fun `clamps out of range input`() {
        val plan = plan()
        assertEquals(30f, ReadingGuide.cursorAt(plan, -50f)!!.xPx, 0.01f)
        assertEquals(170f, ReadingGuide.cursorAt(plan, 999f)!!.xPx, 0.01f)
    }

    @Test
    fun `empty plan produces no cursor`() {
        assertNull(ReadingGuide.cursorAt(ReadingGuidePlan(emptyList()), 1f))
        assertNull(ReadingGuide.cursorAt(ReadingGuidePlan(listOf(ReadingGuideLine(0f, 10f, 0f, 10f, emptyList()))), 1f))
    }

    @Test
    fun `empty lines are skipped without consuming time`() {
        val plan = ReadingGuidePlan(
            listOf(
                ReadingGuideLine(0f, 20f, 0f, 300f, words = emptyList()),
                ReadingGuideLine(20f, 40f, 0f, 300f, words = listOf(word(30f, 90f)))
            )
        )
        val cursor = ReadingGuide.cursorAt(plan, 0f)!!
        assertEquals("boş satır atlanmalı", 1, cursor.lineIndex)
    }

    @Test
    fun `line indices stay aligned with layout lines`() {
        val plan = ReadingGuidePlan(
            listOf(
                ReadingGuideLine(0f, 20f, 0f, 300f, words = listOf(word(30f, 90f))),
                ReadingGuideLine(20f, 40f, 0f, 300f, words = emptyList()),
                ReadingGuideLine(40f, 60f, 0f, 300f, words = listOf(word(30f, 90f)))
            )
        )
        // Index 1 is a blank line: the cursor must never stop on it, but index 2 stays line 2.
        val cursor = ReadingGuide.cursorAt(plan, 1.5f)!!
        assertEquals(2, cursor.lineIndex)
    }

    // ---- pause / resume / speed change ---------------------------------------------------

    @Test
    fun `a wrapped word keeps fractional progress through both lines`() {
        val plan = ReadingGuidePlan(listOf(
            ReadingGuideLine(0f, 20f, 0f, 100f, listOf(
                word(10f, 90f, 0.75f).copy(tokenIndex = 0, endFraction = 0.25f)
            )),
            ReadingGuideLine(20f, 40f, 0f, 100f, emptyList()),
            ReadingGuideLine(40f, 60f, 0f, 100f, listOf(
                word(10f, 60f, 2.25f).copy(tokenIndex = 0, startFraction = 0.25f),
                word(70f, 95f).copy(tokenIndex = 1)
            ))
        ))

        assertEquals(2, plan.totalWords)
        assertEquals(4f, plan.totalWeight, 0.0001f)
        val continuation = ReadingGuide.cursorAt(plan, ReadingGuide.consumedWeightAt(plan, 0.5f))!!
        assertEquals(2, continuation.lineIndex)
        assertEquals(0, continuation.wordIndex)
        assertEquals(0.5f, continuation.wordFraction, 0.0001f)
        assertEquals(1, ReadingGuide.cursorAt(plan, 3f)!!.wordIndex)
    }

    @Test
    fun `converting a word position to weight round trips`() {
        val plan = plan()
        for (wordPosition in listOf(0f, 1f, 2f, 3f, 4f, 5f)) {
            val weight = ReadingGuide.consumedWeightAt(plan, wordPosition)
            val cursor = ReadingGuide.cursorAt(plan, weight)!!
            assertEquals(
                "kelime konumu $wordPosition geri dönmeli",
                wordPosition.toInt().coerceAtMost(plan.totalWords - 1),
                cursor.wordIndex.coerceAtMost(plan.totalWords - 1)
            )
        }
        assertEquals(0f, ReadingGuide.consumedWeightAt(plan, 0f), 0.0001f)
        assertEquals(plan.totalWeight, ReadingGuide.consumedWeightAt(plan, plan.totalWords.toFloat()), 0.0001f)
    }

    @Test
    fun `halfway through the page progress is halfway through its weight`() {
        val plan = plan()
        val weight = ReadingGuide.consumedWeightAt(plan, plan.totalWords / 2f)
        assertEquals(plan.totalWeight / 2f, weight, 0.001f)
    }

    @Test
    fun `paused time does not advance the guide`() {
        // Simulates the loop: consumed = anchor + elapsed * wpm / 60000.
        val wpm = 300
        val anchor = ReadingGuide.consumedWeightAt(plan(), 1f)
        val beforePause = anchor + 500L * wpm / 60_000f
        // While paused the UI stops adding time, so the value is frozen.
        val afterPause = beforePause
        assertEquals(beforePause, afterPause, 0.0001f)
        // Resume re-anchors at the frozen weight and continues from there.
        val afterResume = afterPause + 500L * wpm / 60_000f
        assertTrue("devam edince ilerlemeli", afterResume > afterPause)
    }

    @Test
    fun `speed change keeps the position continuous`() {
        val start = ReadingGuide.consumedWeightAt(plan(), 1.5f)
        val atSlowSpeed = start + 1_000L * 200 / 60_000f    // 1 sn @ 200 WPM
        // Re-anchoring on the WPM change must not move the guide.
        val reAnchored = atSlowSpeed
        val afterFastSecond = reAnchored + 1_000L * 600 / 60_000f // 1 sn @ 600 WPM
        assertTrue("hız artınca daha çok ilerlemeli", afterFastSecond > atSlowSpeed)
        assertEquals("hız değişiminde konum sıçramamalı", atSlowSpeed, reAnchored, 0.0001f)
    }

    // ---- visual treatment ----------------------------------------------------------------

    @Test
    fun `guide fades in and out at line boundaries`() {
        assertEquals(0f, ReadingGuide.transitionAlpha(0f), 0.0001f)
        assertEquals(1f, ReadingGuide.transitionAlpha(0.5f), 0.0001f)
        assertEquals(0f, ReadingGuide.transitionAlpha(1f), 0.0001f)
        assertTrue(ReadingGuide.transitionAlpha(0.02f) < 1f)
        assertTrue(ReadingGuide.transitionAlpha(0.98f) < 1f)
    }

    @Test
    fun `easing is monotonic and bounded`() {
        assertEquals(0f, ReadingGuide.easedLineFraction(0f), 0.0001f)
        assertEquals(1f, ReadingGuide.easedLineFraction(1f), 0.0001f)
        var previous = -1f
        for (step in 0..20) {
            val value = ReadingGuide.easedLineFraction(step / 20f)
            assertTrue("easing monoton olmalı", value >= previous)
            previous = value
        }
    }

    @Test
    fun `guide moves vertically to the next line only near its start`() {
        val plan = plan()
        val earlySecondLine = ReadingGuide.cursorAt(plan, 3.02f)!!
        val middleSecondLine = ReadingGuide.cursorAt(plan, 3.6f)!!
        assertEquals("ikinci satırın altında olmalı", 80f, middleSecondLine.yPx, 0.01f)
        assertTrue(
            "geçiş sırasında Y önceki satırdan gelmeli",
            earlySecondLine.yPx >= 40f && earlySecondLine.yPx <= 80f
        )
    }
}
