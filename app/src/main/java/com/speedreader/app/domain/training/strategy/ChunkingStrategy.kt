package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation

class ChunkingStrategy(
    private val config: ExerciseConfig,
    private val wordsList: List<String>
) : ExerciseStrategy {

    private val chunkSizes = listOf(2, 3, 4, 5) // Diff progression
    override val totalSteps: Int = chunkSizes.size * 10 // 40 steps per cycle

    private var currentStepIndex = -1
    private var currentPresentation: ExercisePresentation.Text? = null
    private var wordIndex = 0
    private var accumulatedTimeMs = 0L

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        accumulatedTimeMs += dtMs

        val baseWordDuration = wordIntervalMs(currentWpm)
        
        // If currentPresentation is null, we need to generate one immediately.
        // Otherwise, check if we've reached the duration limit for the current step.
        var advanceStep = currentPresentation == null
        if (!advanceStep) {
            val phaseIndex = progressionLevel(currentStepIndex.coerceAtLeast(0), 10, chunkSizes.size, config.difficulty)
            val chunkSize = chunkSizes[phaseIndex]
            
            val displayDurationMs = maxOf(
                (baseWordDuration * chunkSize * 8L * difficultyDurationFactor(config.difficulty) / 10L).toLong(),
                300L
            )
            if (accumulatedTimeMs >= displayDurationMs) {
                advanceStep = true
                accumulatedTimeMs -= displayDurationMs // Keep remainder for smooth timing
                if (accumulatedTimeMs < 0) accumulatedTimeMs = 0 // Safety clamp
            }
        }

        if (advanceStep) {
            if (currentPresentation != null) {
                currentStepIndex++
            } else {
                currentStepIndex = 0
                accumulatedTimeMs = 0L
            }
            
            val phaseIndex = progressionLevel(currentStepIndex, 10, chunkSizes.size, config.difficulty)
            val chunkSize = chunkSizes[phaseIndex]

            val chunk = mutableListOf<String>()
            for (i in 0 until chunkSize) {
                if (wordIndex >= wordsList.size) wordIndex = 0
                chunk.add(wordsList[wordIndex++])
            }

            currentPresentation = ExercisePresentation.Text(chunk.joinToString(" "))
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
