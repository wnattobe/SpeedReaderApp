package com.speedreader.app.presentation.reader

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.speedreader.app.domain.reader.ReadingGuide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReadingGuideLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun wrappedWordKeepsOneTokenIdAndOneWordsWorthOfTime() {
        val longWord = "olağanüstüleştirilemeyeceklerden"
        val text = "$longWord ev"
        compose.setContent {
            val measurer = rememberTextMeasurer()
            val style = TextStyle(fontSize = 20.sp)
            val width = measurer.measure(AnnotatedString("olağanüstü"), style).size.width
            val layout = measurer.measure(AnnotatedString(text), style, constraints = Constraints(maxWidth = width))
            val plan = ReadingGuidePlanBuilder.build(layout, text)

            assertTrue("The layout must wrap the first token", layout.getLineEnd(0) < longWord.length)
            assertEquals(2, plan.totalWords)
            val firstWordWeight = ReadingGuide.wordWeight(longWord, "ev")
            assertEquals(firstWordWeight + ReadingGuide.wordWeight("ev", null), plan.totalWeight, 0.0001f)

            val wrappedLineStart = plan.lines.first().weight
            val continued = ReadingGuide.cursorAt(plan, wrappedLineStart + 0.01f)!!
            assertEquals(1, continued.lineIndex)
            assertEquals(0, continued.wordIndex)
            assertTrue(continued.wordFraction in 0.01f..0.99f)
            val nextWord = ReadingGuide.cursorAt(plan, ReadingGuide.consumedWeightAt(plan, 1f))!!
            assertEquals(1, nextWord.wordIndex)
            assertEquals(0f, nextWord.wordFraction, 0.0001f)
        }
        compose.waitForIdle()
    }
}
