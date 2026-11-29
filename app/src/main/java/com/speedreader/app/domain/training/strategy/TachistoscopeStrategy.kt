package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation
import com.speedreader.app.domain.training.TachistoscopePhase
import com.speedreader.app.domain.training.TextCorpus

class TachistoscopeStrategy(
    private val config: ExerciseConfig,
    private val wordsList: List<String>
) : ExerciseStrategy {

    private val difficultyFactors = listOf(1.0f, 0.8f, 0.6f, 0.4f)
    
    // Loop through difficulty (4 factors) multiple times per cycle
    override val totalSteps: Int = difficultyFactors.size * 10 

    private var currentPresentation: ExercisePresentation.Tachistoscope? = null
    
    private var internalElapsedTime = 0L
    private var currentPhase = TachistoscopePhase.SHOW
    private var currentWord = ""
    private var wordIndex = 0
    private var stepsCompleted = 0

    override fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult {
        internalElapsedTime += dtMs

        val difficultyIndex = progressionLevel(stepsCompleted, 10, difficultyFactors.size, config.difficulty)
        val factor = difficultyFactors[difficultyIndex]

        val calculatedDuration = wordIntervalMs(currentWpm)
        val showDuration = maxOf((calculatedDuration * factor).toLong(), 100L)
        val hideDuration = maxOf((200L * factor).toLong(), 50L)
        val intervalDuration = maxOf((300L * factor).toLong(), 50L)

        if (currentWord.isEmpty()) {
            fetchNextWord()
        }

        val currentPhaseLimit = when (currentPhase) {
            TachistoscopePhase.SHOW -> showDuration
            TachistoscopePhase.HIDE -> hideDuration
            TachistoscopePhase.INTERVAL -> intervalDuration
            else -> 0L
        }

        if (currentPhase != TachistoscopePhase.NEXT && internalElapsedTime >= currentPhaseLimit) {
            internalElapsedTime -= currentPhaseLimit
            if (internalElapsedTime < 0) internalElapsedTime = 0
            
            currentPhase = when (currentPhase) {
                TachistoscopePhase.SHOW -> TachistoscopePhase.HIDE
                TachistoscopePhase.HIDE -> TachistoscopePhase.INTERVAL
                TachistoscopePhase.INTERVAL -> TachistoscopePhase.NEXT
                else -> TachistoscopePhase.NEXT
            }
        }

        if (currentPhase == TachistoscopePhase.NEXT) {
            stepsCompleted++
            currentPhase = TachistoscopePhase.SHOW
            fetchNextWord()
        }

        currentPresentation = ExercisePresentation.Tachistoscope(
            text = if (currentPhase == TachistoscopePhase.SHOW) currentWord else "",
            phase = currentPhase,
            showFixationPoint = true // Optional config
        )

        return StrategyTickResult(currentPresentation!!, stepsCompleted)
    }

    override fun reset() {
        internalElapsedTime = 0L
        currentPhase = TachistoscopePhase.SHOW
        currentWord = ""
        wordIndex = 0
        stepsCompleted = 0
        currentPresentation = null
    }

    private fun fetchNextWord() {
        if (wordIndex >= wordsList.size) wordIndex = 0
        currentWord = wordsList[wordIndex++]
    }
}
