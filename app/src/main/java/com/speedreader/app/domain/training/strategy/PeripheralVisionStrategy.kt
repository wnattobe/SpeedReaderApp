package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation
import com.speedreader.app.domain.training.TextCorpus
import kotlin.math.min

class PeripheralVisionStrategy(
    private val config: ExerciseConfig,
    private val wordsList: List<String>
) : ExerciseStrategy {



    private val maxVisibleCounts = listOf(3, 5, 7, 9)
    
    // Total steps for one complete cycle of difficulty
    override val totalSteps: Int = maxVisibleCounts.size * 4 // Example: 16 steps per cycle
    private var currentStepIndex = -1
    private var currentPresentation: ExercisePresentation.Peripheral? = null

    private var wordIndex = 0
    private var accumulatedTimeMs = 0L

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        accumulatedTimeMs += dtMs

        val calculatedDuration = wordIntervalMs(currentWpm)
        // Peripheral Vision shows a group of words and expands them.
        val displayDurationMs = maxOf(
            (calculatedDuration * 2L * difficultyDurationFactor(config.difficulty)).toLong(),
            250L
        ) // Minimum 250ms clamp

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
            
            // Loop progression: e.g., 3 -> 3 -> 3 -> 3 -> 5 -> 5...
            // currentStepIndex % totalSteps gives position in current cycle
            val phaseIndex = progressionLevel(currentStepIndex, 4, maxVisibleCounts.size, config.difficulty)
            val targetWordCount = maxVisibleCounts[phaseIndex]

            currentPresentation = generatePresentation(targetWordCount)
        }
        
        return StrategyTickResult(currentPresentation!!, currentStepIndex)
    }

    override fun reset() {
        currentStepIndex = -1
        currentPresentation = null
        wordIndex = 0 // Optionally shuffle again
        accumulatedTimeMs = 0L
    }

    private fun generatePresentation(targetWordCount: Int): ExercisePresentation.Peripheral {
        val sideCount = targetWordCount / 2 // e.g. for 5, sideCount = 2
        
        val leftWords = mutableListOf<String>()
        val rightWords = mutableListOf<String>()
        var centerWord = ""

        // Get total required words
        val wordsNeeded = targetWordCount
        val words = mutableListOf<String>()
        for (i in 0 until wordsNeeded) {
            if (wordIndex >= wordsList.size) wordIndex = 0
            words.add(wordsList[wordIndex++])
        }

        if (words.isNotEmpty()) {
            centerWord = words[sideCount] // Middle element
            for (i in 0 until sideCount) {
                leftWords.add(words[i])
            }
            for (i in sideCount + 1 until words.size) {
                rightWords.add(words[i])
            }
        }

        return ExercisePresentation.Peripheral(
            centerWord = centerWord,
            leftWords = leftWords.joinToString(" "),
            rightWords = rightWords.joinToString(" "),
            totalVisibleWords = targetWordCount
        )
    }
}
