package com.speedreader.app.di

import com.speedreader.app.domain.training.DocumentExerciseContentProvider
import com.speedreader.app.domain.training.ExerciseContentProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class TrainingModule {

    @Binds
    abstract fun bindExerciseContentProvider(
        documentExerciseContentProvider: DocumentExerciseContentProvider
    ): ExerciseContentProvider
}
