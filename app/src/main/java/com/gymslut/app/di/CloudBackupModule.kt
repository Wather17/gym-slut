package com.gymslut.app.di

import com.gymslut.app.core.cloud.AndroidKeyStoreCipher
import com.gymslut.app.core.cloud.CloudBackupClient
import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.DataStoreCloudBackupPreferencesStore
import com.gymslut.app.core.cloud.R2S3Client
import com.gymslut.app.core.cloud.SecretCipher
import com.gymslut.app.core.cloud.WorkManagerCloudBackupScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CloudBackupModule {

    @Binds
    @Singleton
    abstract fun bindSecretCipher(
        impl: AndroidKeyStoreCipher
    ): SecretCipher

    @Binds
    @Singleton
    abstract fun bindCloudBackupClient(
        impl: R2S3Client
    ): CloudBackupClient

    @Binds
    @Singleton
    abstract fun bindCloudBackupPreferencesStore(
        impl: DataStoreCloudBackupPreferencesStore
    ): CloudBackupPreferencesStore

    @Binds
    @Singleton
    abstract fun bindCloudBackupScheduler(
        impl: WorkManagerCloudBackupScheduler
    ): CloudBackupScheduler
}
