package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExerciseDifficulty
import com.speedreader.app.domain.training.ExercisePresentation
import com.speedreader.app.domain.training.ExerciseType
import com.speedreader.app.domain.training.ExerciseContentSource
import com.speedreader.app.domain.training.TachistoscopePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseStrategyTest {

    private val testWords = listOf("word1", "word2", "word3", "word4", "word5", "word6", "word7", "word8", "word9", "word10")

    @Test
    fun testPeripheralVisionProgression() {
        val config = ExerciseConfig(
            type = ExerciseType.PERIPHERAL_VISION, 
            source = ExerciseContentSource.BuiltIn,
            difficulty = ExerciseDifficulty.BEGINNER, 
            initialWpm = 250,
            durationMs = 8000L
        )
        val strategy = PeripheralVisionStrategy(config, testWords)
        
        // 60,000 / 250 = 240 ms per word. 
        // Peripheral clamp: max(240 * 2, 250) = 480 ms per step.
        // It should progress steps when dtMs > 480.

        // Step 0: 0 ms (3 words)
        val tick1 = strategy.tick(0, 0, 250)
        assertTrue(tick1.presentation is ExercisePresentation.Peripheral)
        assertEquals(3, (tick1.presentation as ExercisePresentation.Peripheral).totalVisibleWords)
        assertEquals(0, tick1.step)

        // Step 1: dtMs = 480 ms -> should advance to step 1 (still 3 words as per cycle progression)
        val tick2 = strategy.tick(480, 480, 250)
        assertEquals(1, tick2.step)
        assertEquals(3, (tick2.presentation as ExercisePresentation.Peripheral).totalVisibleWords)
        
        // Let's tick it 4 more times to get to step 4 (starts 5 words)
        strategy.tick(960, 480, 250) // step 2
        strategy.tick(1440, 480, 250) // step 3
        val tick3 = strategy.tick(1920, 480, 250) // step 4
        
        assertEquals(4, tick3.step)
        assertEquals(5, (tick3.presentation as ExercisePresentation.Peripheral).totalVisibleWords)
    }

    @Test
    fun testWidthExpansionProgression() {
        val config = ExerciseConfig(
            type = ExerciseType.WIDTH_EXPANSION, 
            source = ExerciseContentSource.BuiltIn,
            difficulty = ExerciseDifficulty.BEGINNER, 
            initialWpm = 250,
            durationMs = 6000L
        )
        val strategy = WidthExpansionStrategy(config, testWords)

        // Step 0: 0 ms (2 words)
        val tick1 = strategy.tick(0, 0, 250)
        assertTrue(tick1.presentation is ExercisePresentation.Width)
        assertEquals(2, (tick1.presentation as ExercisePresentation.Width).currentWidth)

        // Width expansion duration for 2 words at 250 WPM:
        // duration = max(((60000/250) * 2 * 8)/10, 300)
        // 240 * 2 * 0.8 = 384 ms.
        val tick2 = strategy.tick(384, 384, 250)
        assertEquals(1, tick2.step) // Advanced
        
        strategy.tick(768, 384, 250) // Step 2
        strategy.tick(1152, 384, 250) // Step 3
        val tick3 = strategy.tick(1536, 384, 250) // Step 4 (Target width 4)
        
        assertEquals(4, tick3.step)
        assertEquals(4, (tick3.presentation as ExercisePresentation.Width).currentWidth)
    }

    @Test
    fun testTachistoscopePhases() {
        val config = ExerciseConfig(
            type = ExerciseType.TACHISTOSCOPE, 
            source = ExerciseContentSource.BuiltIn,
            difficulty = ExerciseDifficulty.BEGINNER, 
            initialWpm = 250,
            durationMs = 6000L
        )
        val strategy = TachistoscopeStrategy(config, testWords)

        // duration = 60,000 / 250 = 240.
        // factor = 1.0f (BEGINNER)
        // showDuration = max(240 * 1, 100) = 240ms
        // hideDuration = max(200 * 1, 50) = 200ms
        // intervalDuration = max(300 * 1, 50) = 300ms
        
        val tick1 = strategy.tick(0, 0, 250)
        assertTrue(tick1.presentation is ExercisePresentation.Tachistoscope)
        assertEquals(TachistoscopePhase.SHOW, (tick1.presentation as ExercisePresentation.Tachistoscope).phase)

        // 240ms passed -> HIDE
        val tick2 = strategy.tick(240, 240, 250)
        assertEquals(TachistoscopePhase.HIDE, (tick2.presentation as ExercisePresentation.Tachistoscope).phase)

        // 200ms more -> INTERVAL
        val tick3 = strategy.tick(440, 200, 250)
        assertEquals(TachistoscopePhase.INTERVAL, (tick3.presentation as ExercisePresentation.Tachistoscope).phase)
    }

    @Test
    fun selectedDifficultySetsStartingProgressionLevel() {
        val beginner = ExerciseConfig(
            type = ExerciseType.WIDTH_EXPANSION,
            difficulty = ExerciseDifficulty.BEGINNER
        )
        val advanced = beginner.copy(difficulty = ExerciseDifficulty.ADVANCED)

        val beginnerStart = WidthExpansionStrategy(beginner, testWords).tick(0, 0, 250)
            .presentation as ExercisePresentation.Width
        val advancedStart = WidthExpansionStrategy(advanced, testWords).tick(0, 0, 250)
            .presentation as ExercisePresentation.Width

        assertEquals(2, beginnerStart.currentWidth)
        assertEquals(6, advancedStart.currentWidth)

        val fixationStart = FixationTrainingStrategy(advanced.copy(type = ExerciseType.FIXATION_TRAINING), testWords)
            .tick(0, 0, 250).presentation as ExercisePresentation.MultiPosition
        assertEquals(7, fixationStart.totalPositions)
        assertEquals(1, fixationStart.positionIndex)
    }

    @Test
    fun visualSearchAnswersOnceAndShowsFeedbackBeforeNextRound() {
        val config = ExerciseConfig(
            type = ExerciseType.VISUAL_SEARCH,
            source = ExerciseContentSource.BuiltIn,
            difficulty = ExerciseDifficulty.BEGINNER,
            initialWpm = 250,
            durationMs = 30_000L
        )
        val strategy = VisualSearchStrategy(config, (1..20).map { "word$it" })

        val first = strategy.tick(0, 0, 250).presentation as ExercisePresentation.ChoiceGrid
        assertTrue(first.targetWord in first.choices)
        assertEquals(true, strategy.answer(first.targetWord))
        assertTrue(strategy.currentAnswerPresentation()!!.showFeedback)
        assertTrue(strategy.currentAnswerPresentation()!!.isCorrect)
        assertTrue(strategy.currentAnswerPresentation()!!.answered)
        assertNull(strategy.answer(first.choices.first { it != first.targetWord }))

        val next = strategy.tick(700, 700, 250)
        assertTrue(next.presentation is ExercisePresentation.ChoiceGrid)
        assertEquals(1, next.step)
        assertFalse((next.presentation as ExercisePresentation.ChoiceGrid).showFeedback)
    }

    @Test
    fun visualSearchTimeoutShowsAnswerAndAdvancesAfterFeedback() {
        val config = ExerciseConfig(
            type = ExerciseType.VISUAL_SEARCH,
            source = ExerciseContentSource.BuiltIn,
            difficulty = ExerciseDifficulty.BEGINNER
        )
        val strategy = VisualSearchStrategy(config, (1..10).map { "word$it" })
        val first = strategy.tick(0, 0, 250).presentation as ExercisePresentation.ChoiceGrid

        val timedOut = strategy.tick(5_000, 5_000, 250).presentation as ExercisePresentation.ChoiceGrid
        assertTrue(timedOut.answered)
        assertTrue(timedOut.timedOut)
        assertFalse(timedOut.isCorrect)
        assertEquals(first.targetWord, timedOut.targetWord)

        val next = strategy.tick(5_700, 700, 250)
        assertEquals(1, next.step)
        assertFalse((next.presentation as ExercisePresentation.ChoiceGrid).timedOut)
    }

    @Test
    fun visualSearchCountsWrongAnswerAndHandlesSmallWordLists() {
        val config = ExerciseConfig(
            type = ExerciseType.VISUAL_SEARCH,
            source = ExerciseContentSource.BuiltIn,
            difficulty = ExerciseDifficulty.BEGINNER
        )
        val strategy = VisualSearchStrategy(config, listOf("alpha", "bravo", "charlie"))
        val first = strategy.tick(0, 0, 250).presentation as ExercisePresentation.ChoiceGrid

        assertEquals(3, first.choices.size)
        val wrong = first.choices.first { it != first.targetWord }
        assertEquals(false, strategy.answer(wrong))
        assertFalse(strategy.currentAnswerPresentation()!!.isCorrect)
        assertNull(strategy.answer(first.targetWord))
    }
}
