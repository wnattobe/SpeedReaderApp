package com.speedreader.app.presentation.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.domain.training.ExerciseConfig
import com.speedreader.app.domain.training.ExerciseDifficulty
import com.speedreader.app.domain.training.ExerciseEngine
import com.speedreader.app.domain.training.ExerciseState
import com.speedreader.app.domain.training.ExerciseType
import com.speedreader.app.domain.training.strategy.PeripheralVisionStrategy
import com.speedreader.app.domain.training.ExerciseContentSource
import com.speedreader.app.domain.training.ExerciseContentProvider
import com.speedreader.app.domain.training.strategy.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class EyeTrainingViewModel @Inject constructor(
    private val contentProvider: ExerciseContentProvider
) : ViewModel() {

    private var engine: ExerciseEngine? = null
    private var engineStateJob: Job? = null

    private val _state = MutableStateFlow(ExerciseState())
    val state: StateFlow<ExerciseState> = _state

    private var _currentConfig: ExerciseConfig? = null
    private var _completedSteps = 0

    fun startExercise(
        typeStr: String, 
        difficultyStr: String, 
        wpm: Int, 
        durationMs: Long,
        sourceUri: String,
        locationType: String = "NONE",
        locationIndex: Int = -1
    ) {
        val type = try { ExerciseType.valueOf(typeStr) } catch (e: Exception) { ExerciseType.PERIPHERAL_VISION }
        val difficulty = try { ExerciseDifficulty.valueOf(difficultyStr) } catch (e: Exception) { ExerciseDifficulty.BEGINNER }
        
        val source = if (sourceUri == "BUILT_IN") {
            ExerciseContentSource.BuiltIn
        } else {
            val location = when (locationType) {
                "PDF" -> com.speedreader.app.domain.training.ExerciseSourceLocation.PdfPage(locationIndex)
                "EPUB" -> com.speedreader.app.domain.training.ExerciseSourceLocation.EpubSection(locationIndex)
                else -> null
            }
            ExerciseContentSource.Book(sourceUri, location)
        }

        val config = ExerciseConfig(
            type = type,
            source = source,
            difficulty = difficulty,
            initialWpm = wpm,
            durationMs = durationMs
        )
        
        _currentConfig = config
        
        viewModelScope.launch {
            engineStateJob?.cancel()
            engineStateJob = null
            engine?.stop()
            engine = null
            // Setup loading state
            _state.value = ExerciseState(
                type = type,
                difficulty = difficulty,
                currentWpm = wpm,
                targetDurationMs = durationMs,
                presentation = com.speedreader.app.domain.training.ExercisePresentation.Loading,
                isRunning = true
            )
            
            val words = try {
                withContext(Dispatchers.IO) {
                    if (type == ExerciseType.PHRASE_FLASH) {
                        contentProvider.getPhrases(source)
                    } else {
                        contentProvider.getWords(source)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isRunning = false,
                    presentation = com.speedreader.app.domain.training.ExercisePresentation.Error(
                        "Egzersiz içeriği yüklenemedi. Kaynağı kontrol edip yeniden deneyin."
                    )
                )
                return@launch
            }

            if (words.none(String::isNotBlank)) {
                _state.value = _state.value.copy(
                    isRunning = false,
                    isPaused = false,
                    correctAnswers = 0,
                    wrongAnswers = 0,
                    elapsedTimeMs = 0L,
                    currentStep = 0,
                    presentation = com.speedreader.app.domain.training.ExercisePresentation.Error(
                        "Bu kaynakta egzersiz için kullanılabilir metin bulunamadı. Başka bir kitap veya bölüm seçin."
                    )
                )
                return@launch
            }

            val finalWords = words.filter(String::isNotBlank)

            val strategy = when (type) {
                ExerciseType.PERIPHERAL_VISION -> PeripheralVisionStrategy(config, finalWords)
                ExerciseType.WIDTH_EXPANSION -> WidthExpansionStrategy(config, finalWords)
                ExerciseType.TACHISTOSCOPE -> TachistoscopeStrategy(config, finalWords)
                // placeholders for new ones
                ExerciseType.CHUNKING -> ChunkingStrategy(config, finalWords)
                ExerciseType.FIXATION_TRAINING -> FixationTrainingStrategy(config, finalWords)
                ExerciseType.SACCADE_TRAINING -> SaccadeTrainingStrategy(config, finalWords)
                ExerciseType.PHRASE_FLASH -> PhraseFlashStrategy(config, finalWords)
                ExerciseType.WORD_FLASH -> WordFlashStrategy(config, finalWords)
                ExerciseType.VISUAL_SEARCH -> VisualSearchStrategy(config, finalWords)
            }

            engine?.stop()

            engine = ExerciseEngine(
                scope = viewModelScope,
                config = config,
                strategy = strategy
            )

            val activeEngine = engine ?: return@launch
            engineStateJob = launch {
                activeEngine.state.collect { newState ->
                    _state.value = newState
                    _completedSteps = newState.currentStep
                }
            }

            activeEngine.start()
        }
    }

    fun pause() {
        engine?.pause()
    }

    fun resume() {
        engine?.resume()
    }
    
    fun changeWpm(newWpm: Int) {
        engine?.setWpm(newWpm)
    }

    fun answerVisualSearch(choice: String) {
        engine?.answerVisualSearch(choice)
    }

    fun restart() {
        engine?.restart()
    }

    fun exit() {
        engineStateJob?.cancel()
        engineStateJob = null
        engine?.stop()
        engine = null
    }

    fun getResult(): com.speedreader.app.domain.training.ExerciseResult? {
        val conf = _currentConfig ?: return null
        return com.speedreader.app.domain.training.ExerciseResult(
            exerciseType = conf.type,
            source = conf.source,
            difficulty = conf.difficulty,
            initialWpm = conf.initialWpm,
            finalWpm = _state.value.currentWpm,
            requestedDurationMs = conf.durationMs,
            actualDurationMs = _state.value.elapsedTimeMs,
            completedSteps = _completedSteps,
            correctAnswers = _state.value.correctAnswers,
            wrongAnswers = _state.value.wrongAnswers
        )
    }

    override fun onCleared() {
        super.onCleared()
        engineStateJob?.cancel()
        engine?.stop()
    }
}
