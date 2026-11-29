package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation

class WordFlashStrategy(
    private val config: ExerciseConfig,
    private val wordsList: List<String>
) : ExerciseStrategy {

    // Arbitrary total steps for progression cycle
    override val totalSteps: Int = 75 

    private var currentStepIndex = -1
    private var currentPresentation: ExercisePresentation.Text? = null
    private var wordIndex = 0
    private var accumulatedTimeMs = 0L

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        accumulatedTimeMs += dtMs

        val calculatedDuration = wordIntervalMs(currentWpm) * difficultyDurationFactor(config.difficulty)
        val displayDurationMs = maxOf(calculatedDuration.toLong(), 150L) // 150ms minimum clamp

        var advanceStep = currentPresentation == null
        if (!advanceStep) {
            if (accumulatedTimeMs >= displayDurationMs) {
                advanceStep = true
                accumulatedTimeMs -= displayDurationMs
                if (accumulatedTimeMs < 0) accumulatedTimeMs = 0
            }
        }

        if (advanceStep) {
            if (currentPresentation != null) {
                currentStepIndex++
            } else {
                currentStepIndex = 0
                accumulatedTimeMs = 0L
            }
            
            if (wordIndex >= wordsList.size) wordIndex = 0
            val word = wordsList[wordIndex++]
            
            currentPresentation = ExercisePresentation.Text(word)
        }
        
        return StrategyTickResult(currentPresentation!!, currentStepIndex)
    }

    override fun reset() {
        currentStepIndex = -1
        currentPresentation = null
        wordIndex = 0
        accumulatedTimeMs = 0L
    }
}
