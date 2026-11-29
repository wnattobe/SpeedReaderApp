package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExercisePresentation

data class StrategyTickResult(
    val presentation: ExercisePresentation,
    val step: Int,
    val completed: Boolean = false
)

/**
 * Common interface for all exercise strategies.
 */
interface ExerciseStrategy {
    val totalSteps: Int
    
    /**
     * Called by the engine on every tick to evaluate the current state.
     * @param elapsedTimeMs Total elapsed time since the exercise started (excluding pauses).
     * @param dtMs Time passed since the last tick.
     * @param currentWpm Current Words-Per-Minute selected by the user.
     * @return A StrategyTickResult containing the updated presentation state.
     */
    fun tick(elapsedTimeMs: Long, dtMs: Long, currentWpm: Int): StrategyTickResult
    
    /**
     * Called to reset internal state when the exercise is restarted.
     */
    fun reset()
}
