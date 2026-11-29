package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation

class PhraseFlashStrategy(
    private val config: ExerciseConfig,
    private val phrasesList: List<String>
) : ExerciseStrategy {

    private var currentStepIndex = -1
    private var currentPresentation: ExercisePresentation.Phrase? = null
    private var phraseIndex = 0
    private var accumulatedTimeMs = 0L
    private var isVisiblePhase = true
    
    // Total steps arbitrary to give progression logic
    override val totalSteps: Int = 40 

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        accumulatedTimeMs += dtMs

        val baseWordDuration = wordIntervalMs(currentWpm)
        val phrase = if (phrasesList.isEmpty()) "" else phrasesList[phraseIndex]
        val wordCount = phrase.split(Regex("\\s+")).count(String::isNotBlank).coerceAtLeast(1)
        
        val showDurationMs = maxOf(
            (baseWordDuration * wordCount * difficultyDurationFactor(config.difficulty)).toLong(),
            300L
        ) // Minimum 300ms clamp for phrases
        val intervalMs = 200L // Fixed interval between phrases

        val currentDurationLimit = if (isVisiblePhase) showDurationMs else intervalMs

        var advancePhase = currentPresentation == null
        if (!advancePhase) {
            if (accumulatedTimeMs >= currentDurationLimit) {
                advancePhase = true
                accumulatedTimeMs -= currentDurationLimit
                if (accumulatedTimeMs < 0) accumulatedTimeMs = 0
            }
        }

        if (advancePhase) {
            if (currentPresentation == null) {
                // Initial start
                currentStepIndex = 0
                isVisiblePhase = true
                accumulatedTimeMs = 0L
            } else {
                if (isVisiblePhase) {
                    // Switch to interval
                    isVisiblePhase = false
                } else {
                    // Switch to next phrase
                    isVisiblePhase = true
                    currentStepIndex++
                    phraseIndex++
                    if (phraseIndex >= phrasesList.size) phraseIndex = 0
                }
            }
            
            val nextPhrase = if (phrasesList.isEmpty()) "" else phrasesList[phraseIndex]
            currentPresentation = ExercisePresentation.Phrase(nextPhrase, isVisiblePhase)
        }
        
        return StrategyTickResult(currentPresentation!!, currentStepIndex)
    }

    override fun reset() {
        currentStepIndex = -1
        currentPresentation = null
        phraseIndex = 0
        accumulatedTimeMs = 0L
        isVisiblePhase = true
    }
}
