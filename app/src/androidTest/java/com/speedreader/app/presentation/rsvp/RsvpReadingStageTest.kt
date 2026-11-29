package com.speedreader.app.presentation.rsvp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import com.speedreader.app.domain.rsvp.RsvpDisplay
import com.speedreader.app.domain.rsvp.RsvpDisplayState
import com.speedreader.app.domain.rsvp.RsvpFocalGlyph
import com.speedreader.app.domain.rsvp.RsvpPageRange
import com.speedreader.app.domain.rsvp.SmartPauseCalculator
import com.speedreader.app.domain.rsvp.SpeedReadingEngine
import com.speedreader.app.presentation.utils.BionicLevel
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RsvpReadingStageTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun timedOutAutoFitDisplaysFallbackBeforeAdvancing() {
        val words = listOf(ParsedWord("başlangıç", 0), ParsedWord("devam", 1))
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        engine.applySettings(300, "Kapalı", false, "Kapalı", "Tek Kelime")
        engine.setDocument(ParsedDocument("Test", listOf(ParsedSection(0, words = words)), words.size))
        engine.setPagePlanRequirement(engine.display.value.revision, true, listOf(RsvpPageRange(0, 2)))
        engine.attachRenderer()

        val drawnFallback = AtomicReference<RsvpDisplay>()
        compose.setContent {
            val display by engine.display.collectAsState()
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                RsvpReadingStage(
                    display = display,
                    onDisplayRendered = { drawn ->
                        if (drawn.state == RsvpDisplayState.Fallback) drawnFallback.compareAndSet(null, drawn)
                    },
                    fallbackFontSizeSp = 36f,
                    chunkMode = "Tek Kelime",
                    alignmentMode = "Öbek merkezi",
                    baseStyle = TextStyle.Default,
                    bionicLevel = BionicLevel.NONE,
                    letterColor = Color.Red,
                    showOverflowTip = false,
                    planFallbackNotice = true
                )
            }
        }

        try {
            compose.onNodeWithText("Sayfa hazırlanıyor…").assertIsDisplayed()
            compose.onNodeWithText("başlangıç").assertDoesNotExist()
            engine.play()
            compose.waitUntil(timeoutMillis = 10_000) { drawnFallback.get() != null }

            compose.onNodeWithText("başlangıç").assertIsDisplayed()
            assertEquals(0, engine.currentWordIndex.value)
            assertEquals(engine.display.value, drawnFallback.get())

            engine.onDisplayRendered(drawnFallback.get())
            compose.waitUntil(timeoutMillis = 3_000) { engine.currentWordIndex.value == 1 }
            compose.onNodeWithText("devam").assertIsDisplayed()
        } finally {
            engine.detachRenderer()
        }
    }

    @Test
    fun centerGlyphUsesWholeGraphemesAndSkipsNonBreakingSpace() {
        compose.setContent {
            val measurer = rememberTextMeasurer()
            for (cluster in listOf("c\u0327", "🚀", "👍🏽", "🇹🇷", "👩‍💻")) {
                val text = " \u00a0$cluster "
                val layout = measurer.measure(AnnotatedString(text), TextStyle(fontSize = 32.sp), softWrap = false)
                assertEquals(RsvpFocalGlyph(2, 2 + cluster.length, cluster), layout.nearestVisibleGlyphToCenter(text).focalGlyph)
            }
        }
        compose.waitForIdle()
    }
}
