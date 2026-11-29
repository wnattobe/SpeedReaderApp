package com.speedreader.app.domain.training

import android.os.SystemClock
import com.speedreader.app.domain.training.strategy.ExerciseStrategy
import com.speedreader.app.domain.training.strategy.VisualSearchStrategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ExerciseEngine(
    private val scope: CoroutineScope,
    private val config: ExerciseConfig,
    private val strategy: ExerciseStrategy
) {
    private val _state = MutableStateFlow(
        ExerciseState(
            type = config.type,
            difficulty = config.difficulty,
            currentWpm = config.initialWpm,
            targetDurationMs = config.durationMs
        )
    )
    val state: StateFlow<ExerciseState> = _state.asStateFlow()

    private var engineJob: Job? = null
    private var lastTickTimeMs: Long = 0L

    fun start() {
        if (_state.value.isRunning && !_state.value.isPaused) return
        
        _state.update { 
            it.copy(isRunning = true, isPaused = false) 
        }
        
        lastTickTimeMs = SystemClock.elapsedRealtime()
        startLoop()
    }

    fun pause() {
        _state.update { it.copy(isPaused = true) }
        engineJob?.cancel()
        engineJob = null
    }

    fun setWpm(newWpm: Int) {
        if (newWpm in 50..1000) {
            _state.update { it.copy(currentWpm = newWpm) }
        }
    }

    fun answerVisualSearch(choice: String): Boolean? {
        val visualSearch = strategy as? VisualSearchStrategy ?: return null
        val current = _state.value.presentation as? ExercisePresentation.ChoiceGrid ?: return null
        if (current.answered) return null
        val correct = visualSearch.answer(choice) ?: return null
        _state.update {
            it.copy(
                presentation = visualSearch.currentAnswerPresentation() ?: current,
                correctAnswers = it.correctAnswers + if (correct == true) 1 else 0,
                wrongAnswers = it.wrongAnswers + if (correct == false) 1 else 0
            )
        }
        return correct
    }

    fun resume() {
        if (!_state.value.isRunning || _state.value.isPaused) {
            _state.update { it.copy(isPaused = false) }
            lastTickTimeMs = SystemClock.elapsedRealtime()
            startLoop()
        }
    }

    fun restart() {
        engineJob?.cancel()
        engineJob = null
        strategy.reset()
        _state.update { 
            it.copy(
                elapsedTimeMs = 0L,
                currentStep = 0,
                isRunning = true,
                isPaused = false,
                presentation = ExercisePresentation.Loading
            )
        }
        lastTickTimeMs = SystemClock.elapsedRealtime()
        startLoop()
    }
    
    fun stop() {
        engineJob?.cancel()
        engineJob = null
        _state.update { it.copy(isRunning = false) }
    }

    private fun startLoop() {
        engineJob?.cancel()
        engineJob = scope.launch {
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val dtMs = now - lastTickTimeMs
                lastTickTimeMs = now

                val currentElapsed = _state.value.elapsedTimeMs + dtMs

                if (config.durationMs > 0L && currentElapsed >= config.durationMs) {
                    // Exercise finished
                    _state.update {
                        it.copy(
                            elapsedTimeMs = config.durationMs,
                            isRunning = false,
                            isPaused = false,
                            presentation = ExercisePresentation.Finished
                        )
                    }
                    break
                }

                val previousPresentation = _state.value.presentation
                val tickResult = strategy.tick(currentElapsed, dtMs, _state.value.currentWpm)
                val timedOut = tickResult.presentation is ExercisePresentation.ChoiceGrid &&
                    tickResult.presentation.timedOut &&
                    (previousPresentation as? ExercisePresentation.ChoiceGrid)?.timedOut != true

                _state.update {
                    it.copy(
                        elapsedTimeMs = currentElapsed,
                        currentStep = tickResult.step,
                        presentation = tickResult.presentation,
                        wrongAnswers = it.wrongAnswers + if (timedOut) 1 else 0
                    )
                }

                delay(16L) // ~60 FPS tick rate. Safe for UI without overworking.
            }
        }
    }
}
