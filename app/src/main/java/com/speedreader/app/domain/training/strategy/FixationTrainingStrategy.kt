package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation

class FixationTrainingStrategy(
    private val config: ExerciseConfig,
    private val wordsList: List<String>
) : ExerciseStrategy {



    // Difficulty determines the number of positions (3 to 9)
    private val positionsCounts = listOf(3, 5, 7, 9)
    override val totalSteps: Int = positionsCounts.size * 5 

    private var currentStepIndex = -1
    private var currentPresentation: ExercisePresentation.MultiPosition? = null
    private var wordIndex = 0
    private val positionLayouts = listOf(
        listOf(1, 0, 2),
        listOf(1, 0, 2, 3, 5),
        listOf(1, 0, 2, 3, 5, 6, 8),
        listOf(1, 0, 2, 3, 4, 5, 6, 7, 8)
    )
    private var currentPositionIndex = 0
    private var accumulatedTimeMs = 0L

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        accumulatedTimeMs += dtMs

        val calculatedDuration = wordIntervalMs(currentWpm)
        // Fixation displays a single word, maybe wait a bit longer to let eyes fixate
        val displayDurationMs = maxOf(calculatedDuration, 300L) // Minimum 300ms clamp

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
            
            val phaseIndex = progressionLevel(currentStepIndex, 5, positionsCounts.size, config.difficulty)
            val layout = positionLayouts[phaseIndex]
            val totalPositions = layout.size
            currentPositionIndex = layout[currentStepIndex % totalPositions]

            if (wordIndex >= wordsList.size) wordIndex = 0
            val word = wordsList[wordIndex++]

            currentPresentation = ExercisePresentation.MultiPosition(
                text = word,
                positionIndex = currentPositionIndex,
                totalPositions = totalPositions,
                showFixationPoint = false
            )
        }
        
        return StrategyTickResult(currentPresentation!!, currentStepIndex)
    }

    override fun reset() {
        currentStepIndex = -1
        currentPresentation = null
        wordIndex = 0
        currentPositionIndex = 0
        accumulatedTimeMs = 0L
    }
}
