package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation
import com.speedreader.app.domain.training.TextCorpus

class WidthExpansionStrategy(
    private val config: ExerciseConfig,
    private val wordsList: List<String>
) : ExerciseStrategy {



    private val targetWidths = listOf(2, 4, 6, 8)
    
    // 4 steps per width level -> 16 steps per cycle
    override val totalSteps: Int = targetWidths.size * 4
    
    private var currentStepIndex = -1
    private var currentPresentation: ExercisePresentation.Width? = null

    private var wordIndex = 0
    private var accumulatedTimeMs = 0L

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        accumulatedTimeMs += dtMs

        val calculatedDuration = wordIntervalMs(currentWpm)
        // Width Expansion shows a chunk of words, so we can scale like Chunking
        val phaseIndexSafe = progressionLevel(currentStepIndex.coerceAtLeast(0), 4, targetWidths.size, config.difficulty)
        val currentWidthSafe = targetWidths[phaseIndexSafe]
        
        val displayDurationMs = maxOf(
            (calculatedDuration * currentWidthSafe * 8L * difficultyDurationFactor(config.difficulty)).toLong() / 10L,
            300L
        )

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
            
            val phaseIndex = progressionLevel(currentStepIndex, 4, targetWidths.size, config.difficulty)
            val currentWidth = targetWidths[phaseIndex]

            currentPresentation = generatePresentation(currentWidth)
        }
        
        return StrategyTickResult(currentPresentation!!, currentStepIndex)
    }

    override fun reset() {
        currentStepIndex = -1
        currentPresentation = null
        wordIndex = 0
        accumulatedTimeMs = 0L
    }

    private fun generatePresentation(width: Int): ExercisePresentation.Width {
        val chunk = mutableListOf<String>()
        for (i in 0 until width) {
            if (wordIndex >= wordsList.size) wordIndex = 0
            chunk.add(wordsList[wordIndex++])
        }
        return ExercisePresentation.Width(
            text = chunk.joinToString(" "),
            currentWidth = width
        )
    }
}
