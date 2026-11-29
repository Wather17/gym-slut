package com.gymslut.app.di

import com.gymslut.app.core.debug.DebugToolsEntry
import com.gymslut.app.core.debug.NoOpDebugToolsEntry
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.SystemCurrentDateProvider
import com.gymslut.app.core.workout.DefaultRestTimerDurationResolver
import com.gymslut.app.core.workout.RestTimerDurationResolver
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BuildVariantModule {

    @Binds
    @Singleton
    abstract fun bindCurrentDateProvider(
        impl: SystemCurrentDateProvider
    ): CurrentDateProvider

    @Binds
    @Singleton
    abstract fun bindRestTimerDurationResolver(
        impl: DefaultRestTimerDurationResolver
    ): RestTimerDurationResolver

    companion object {
        @Provides
        @Singleton
        fun provideDebugToolsEntry(): DebugToolsEntry = NoOpDebugToolsEntry
    }
}
