package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation

class SaccadeTrainingStrategy(
    private val config: ExerciseConfig,
    private val wordsList: List<String>
) : ExerciseStrategy {



    private val positionLayouts = listOf(
        listOf(0, 1, 2),
        listOf(0, 2, 4, 6, 8),
        listOf(0, 1, 2, 3, 4, 5, 7),
        (0..8).toList()
    )
    override val totalSteps: Int = positionLayouts.size * 20

    private var currentStepIndex = -1
    private var currentPresentation: ExercisePresentation.MultiPosition? = null
    private var wordIndex = 0
    private var accumulatedTimeMs = 0L

    // Alternate from the outer edges inward, ending at the center for odd-sized layouts.
    private fun getNextSaccadePosition(totalPos: Int, step: Int): Int {
        val cyclePosition = step % totalPos
        return if (cyclePosition % 2 == 0) cyclePosition / 2 else totalPos - 1 - cyclePosition / 2
    }

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        accumulatedTimeMs += dtMs

        val calculatedDuration = wordIntervalMs(currentWpm)
        // Saccade involves fast eye jumps.
        val displayDurationMs = maxOf(calculatedDuration, 150L) // Saccade needs a tight minimum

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
            
            val phaseIndex = progressionLevel(currentStepIndex, 20, positionLayouts.size, config.difficulty)
            val layout = positionLayouts[phaseIndex]
            val totalPositions = layout.size

            val positionIndex = layout[getNextSaccadePosition(totalPositions, currentStepIndex)]

            if (wordIndex >= wordsList.size) wordIndex = 0
            val word = wordsList[wordIndex++]

            currentPresentation = ExercisePresentation.MultiPosition(
                text = word,
                positionIndex = positionIndex,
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
        accumulatedTimeMs = 0L
    }
}
