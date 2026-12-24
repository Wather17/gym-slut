package com.gymslut.app.di

import com.gymslut.app.core.cloud.CloudBackupClient
import com.gymslut.app.core.debug.DebugToolsEntry
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.workout.RestTimerDurationResolver
import com.gymslut.app.debugtools.DebugCloudBackupClient
import com.gymslut.app.debugtools.DebugCurrentDateProvider
import com.gymslut.app.debugtools.DebugCurrentTimeProvider
import com.gymslut.app.debugtools.DebugHealthConnectGateway
import com.gymslut.app.debugtools.DebugRestTimerDurationResolver
import com.gymslut.app.debugtools.DebugToolsEntryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BuildVariantModule {

    @Binds
    @Singleton
    abstract fun bindCurrentDateProvider(
        impl: DebugCurrentDateProvider
    ): CurrentDateProvider

    @Binds
    @Singleton
    abstract fun bindCurrentTimeProvider(
        impl: DebugCurrentTimeProvider
    ): CurrentTimeProvider

    @Binds
    @Singleton
    abstract fun bindRestTimerDurationResolver(
        impl: DebugRestTimerDurationResolver
    ): RestTimerDurationResolver

    @Binds
    @Singleton
    abstract fun bindDebugToolsEntry(
        impl: DebugToolsEntryImpl
    ): DebugToolsEntry

    @Binds
    @Singleton
    abstract fun bindCloudBackupClient(
        impl: DebugCloudBackupClient
    ): CloudBackupClient

    @Binds
    @Singleton
    abstract fun bindHealthConnectGateway(
        impl: DebugHealthConnectGateway
    ): HealthConnectGateway
}
