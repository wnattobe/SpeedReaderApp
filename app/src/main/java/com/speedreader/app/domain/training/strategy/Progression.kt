package com.speedreader.app.domain.training.strategy

import com.speedreader.app.domain.training.ExerciseDifficulty

/** Starts at the selected challenge level and advances without cycling back to easier levels. */
internal fun progressionLevel(
    step: Int,
    stepsPerLevel: Int,
    levelCount: Int,
    difficulty: ExerciseDifficulty
): Int {
    if (levelCount <= 0) return 0
    val startingLevel = difficulty.ordinal.coerceIn(0, levelCount - 1)
    val advancedLevels = step.coerceAtLeast(0) / stepsPerLevel.coerceAtLeast(1)
    return (startingLevel + advancedLevels).coerceAtMost(levelCount - 1)
}

internal fun wordIntervalMs(wpm: Int): Long = 60_000L / wpm.coerceAtLeast(1)

internal fun difficultyDurationFactor(difficulty: ExerciseDifficulty): Float = when (difficulty) {
    ExerciseDifficulty.BEGINNER -> 1f
    ExerciseDifficulty.INTERMEDIATE -> 0.9f
    ExerciseDifficulty.ADVANCED -> 0.8f
    ExerciseDifficulty.EXPERT -> 0.7f
}
