package com.gymslut.app.di

import com.gymslut.app.core.cloud.AesGcmSecretCipher
import com.gymslut.app.core.cloud.AndroidKeyStoreKeyProvider
import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.DataStoreCloudBackupPreferencesStore
import com.gymslut.app.core.cloud.SecretCipher
import com.gymslut.app.core.cloud.SecretKeyProvider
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
    abstract fun bindSecretKeyProvider(
        impl: AndroidKeyStoreKeyProvider
    ): SecretKeyProvider

    @Binds
    @Singleton
    abstract fun bindSecretCipher(
        impl: AesGcmSecretCipher
    ): SecretCipher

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
