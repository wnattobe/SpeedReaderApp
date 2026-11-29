package com.speedreader.app.domain.training

enum class ExerciseType {
    PERIPHERAL_VISION,
    WIDTH_EXPANSION,
    TACHISTOSCOPE,
    CHUNKING,
    FIXATION_TRAINING,
    SACCADE_TRAINING,
    PHRASE_FLASH,
    WORD_FLASH,
    VISUAL_SEARCH
}

enum class ExerciseDifficulty {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED,
    EXPERT
}

sealed interface ExerciseSourceLocation {
    data class PdfPage(val pageIndex: Int) : ExerciseSourceLocation
    data class EpubSection(val sectionIndex: Int) : ExerciseSourceLocation
}

sealed class ExerciseContentSource {
    object BuiltIn : ExerciseContentSource()
    data class Book(
        val bookUri: String,
        val startLocation: ExerciseSourceLocation? = null
    ) : ExerciseContentSource()
}



data class ExerciseConfig(
    val type: ExerciseType,
    val source: ExerciseContentSource = ExerciseContentSource.BuiltIn,
    val difficulty: ExerciseDifficulty,
    val initialWpm: Int = 250,
    val durationMs: Long = 120_000L, // 0 for unlimited
    val extraOptions: Map<String, Boolean> = emptyMap()
)

enum class TachistoscopePhase {
    SHOW,
    HIDE,
    INTERVAL,
    NEXT
}

// Simple presentation states
sealed class ExercisePresentation {
    object Loading : ExercisePresentation()
    
    data class Peripheral(
        val centerWord: String,
        val leftWords: String,
        val rightWords: String,
        val totalVisibleWords: Int
    ) : ExercisePresentation()
    
    data class Width(
        val text: String,
        val currentWidth: Int
    ) : ExercisePresentation()
    
    data class Tachistoscope(
        val text: String,
        val phase: TachistoscopePhase,
        val showFixationPoint: Boolean
    ) : ExercisePresentation()
    
    data class Text(val content: String) : ExercisePresentation()
    
    data class Phrase(val content: String, val isVisible: Boolean) : ExercisePresentation()
    
    data class MultiPosition(
        val text: String,
        val positionIndex: Int, // e.g. 0: Left, 1: Center, 2: Right (depends on exercise)
        val totalPositions: Int,
        val showFixationPoint: Boolean
    ) : ExercisePresentation()
    
    data class ChoiceGrid(
        val targetWord: String,
        val choices: List<String>,
        val showFeedback: Boolean = false,
        val isCorrect: Boolean = false,
        val answered: Boolean = false,
        val timedOut: Boolean = false,
        val selectedChoice: String? = null
    ) : ExercisePresentation()

    data class Error(val message: String) : ExercisePresentation()
    
    object Finished : ExercisePresentation()
}

data class ExerciseState(
    val type: ExerciseType = ExerciseType.PERIPHERAL_VISION,
    val difficulty: ExerciseDifficulty = ExerciseDifficulty.BEGINNER,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedTimeMs: Long = 0L,
    val currentStep: Int = 0,
    val currentWpm: Int = 250,
    val targetDurationMs: Long = 120_000L, // 0 if infinite
    val presentation: ExercisePresentation = ExercisePresentation.Loading,
    val correctAnswers: Int = 0,
    val wrongAnswers: Int = 0
) {
    val progress: Float
        get() = if (targetDurationMs > 0) {
            (elapsedTimeMs.toFloat() / targetDurationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class ExerciseResult(
    val exerciseType: ExerciseType,
    val source: ExerciseContentSource,
    val difficulty: ExerciseDifficulty,
    val initialWpm: Int,
    val finalWpm: Int,
    val requestedDurationMs: Long,
    val actualDurationMs: Long,
    val completedSteps: Int,
    val correctAnswers: Int = 0,
    val wrongAnswers: Int = 0
)
