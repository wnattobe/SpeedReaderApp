package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation

class VisualSearchStrategy(
    private val config: ExerciseConfig,
    private val wordsList: List<String>
) : ExerciseStrategy {



    private val choicesCounts = listOf(3, 5, 7, 9)
    override val totalSteps: Int = choicesCounts.size * 5 

    private var currentStepIndex = -1
    private var currentPresentation: ExercisePresentation.ChoiceGrid? = null
    private var answerElapsedMs = 0L
    private var feedbackReady = false
    private var wordIndex = 0
    private var accumulatedTimeMs = 0L

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        val current = currentPresentation
        if (current?.timedOut == true && !feedbackReady) {
            answerElapsedMs += dtMs
            if (answerElapsedMs >= FEEDBACK_DURATION_MS) feedbackReady = true
        } else if (current?.answered == true) {
            answerElapsedMs += dtMs
            if (answerElapsedMs >= FEEDBACK_DURATION_MS) feedbackReady = true
        } else if (current != null) {
            accumulatedTimeMs += dtMs
            if (accumulatedTimeMs >= RESPONSE_TIMEOUT_MS) {
                accumulatedTimeMs = 0L
                currentPresentation = current.copy(
                    showFeedback = true,
                    isCorrect = false,
                    answered = true,
                    timedOut = true
                )
                answerElapsedMs = 0L
            }
        }

        var advanceStep = currentPresentation == null || feedbackReady

        if (advanceStep) {
            if (currentPresentation != null) {
                currentStepIndex++
            } else {
                currentStepIndex = 0
                accumulatedTimeMs = 0L
            }
            
            val phaseIndex = progressionLevel(currentStepIndex, 5, choicesCounts.size, config.difficulty)
            val numChoices = minOf(choicesCounts[phaseIndex], wordsList.distinct().size)

            if (wordIndex >= wordsList.size) wordIndex = 0
            val targetWord = wordsList[wordIndex++]

            val choices = mutableListOf<String>()
            choices.add(targetWord)
            
            // Fill with distractors of similar length if possible
            var distractorAttempts = 0
            var distractorIndex = (wordIndex + 10) % wordsList.size
            while (choices.size < numChoices && distractorAttempts < 100) {
                if (distractorIndex >= wordsList.size) distractorIndex = 0
                val candidate = wordsList[distractorIndex++]
                
                if (candidate != targetWord && !choices.contains(candidate)) {
                    // Try to pick words with similar length
                    if (Math.abs(candidate.length - targetWord.length) <= 3) {
                        choices.add(candidate)
                    }
                }
                distractorAttempts++
            }
            
            // Small book excerpts may not contain enough distinct words for the requested grid size.
            wordsList.asSequence().filter { it != targetWord && it !in choices }
                .forEach { candidate -> if (choices.size < numChoices) choices.add(candidate) }

            choices.shuffle()

            currentPresentation = ExercisePresentation.ChoiceGrid(
                targetWord = targetWord,
                choices = choices,
                showFeedback = false,
                isCorrect = false,
                timedOut = false
            )
            feedbackReady = false
            answerElapsedMs = 0L
        }
        
        return StrategyTickResult(currentPresentation!!, currentStepIndex)
    }

    override fun reset() {
        currentStepIndex = -1
        currentPresentation = null
        wordIndex = 0
        accumulatedTimeMs = 0L
        answerElapsedMs = 0L
        feedbackReady = false
    }

    fun answer(choice: String): Boolean? {
        val current = currentPresentation ?: return null
        if (current.answered || choice !in current.choices) return null
        val correct = choice == current.targetWord
        currentPresentation = current.copy(
            showFeedback = true,
            isCorrect = correct,
            answered = true,
            timedOut = false,
            selectedChoice = choice
        )
        accumulatedTimeMs = 0L
        answerElapsedMs = 0L
        feedbackReady = false
        return correct
    }

    fun currentAnswerPresentation(): ExercisePresentation.ChoiceGrid? = currentPresentation

    companion object {
        private const val RESPONSE_TIMEOUT_MS = 5_000L
        private const val FEEDBACK_DURATION_MS = 700L
    }
}
