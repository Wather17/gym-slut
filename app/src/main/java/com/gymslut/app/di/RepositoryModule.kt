package com.gymslut.app.di

import com.gymslut.app.core.academy.fsrs.Fsrs6Scheduler
import com.gymslut.app.core.academy.fsrs.SpacedRepetitionScheduler
import com.gymslut.app.core.health.AndroidHealthConnectGateway
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.media.AndroidCatalogMediaStorage
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.notification.AcademyReminderEligibilityChecker
import com.gymslut.app.core.notification.AndroidRestTimerNotifier
import com.gymslut.app.core.notification.AndroidRestTimerServiceController
import com.gymslut.app.core.notification.AlarmManagerReminderScheduler
import com.gymslut.app.core.notification.ReminderScheduler
import com.gymslut.app.core.notification.BodyWeightReminderEligibilityChecker
import com.gymslut.app.core.notification.WaistReminderEligibilityChecker
import com.gymslut.app.core.notification.ReminderEligibilityChecker
import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.RestTimerServiceController
import com.gymslut.app.core.preferences.DataStorePreferencesRepository
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.telemetry.RoomUsageTelemetry
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.feature.workout.ElapsedTimeProvider
import com.gymslut.app.feature.workout.SystemElapsedTimeProvider
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.BackupRepository
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.FoodPriceRepository
import com.gymslut.app.data.repository.HealthMetricRepository
import com.gymslut.app.data.repository.HydrationEntryRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.RoomAcademyRepository
import com.gymslut.app.data.repository.RoomBackupRepository
import com.gymslut.app.data.repository.RoomBodyWeightRepository
import com.gymslut.app.data.repository.RoomCatalogRepository
import com.gymslut.app.data.repository.RoomFoodRepository
import com.gymslut.app.data.repository.RoomFoodPriceRepository
import com.gymslut.app.data.repository.RoomHealthMetricRepository
import com.gymslut.app.data.repository.RoomHydrationEntryRepository
import com.gymslut.app.data.repository.RoomMealPlanRepository
import com.gymslut.app.data.repository.RoomPlanRepository
import com.gymslut.app.data.repository.RoomSessionRepository
import com.gymslut.app.data.repository.RoomShoppingRepository
import com.gymslut.app.data.repository.RoomWaistMeasurementRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.data.repository.ShoppingRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import com.gymslut.app.data.repository.ReminderRepository
import com.gymslut.app.data.repository.RoomReminderRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.Multibinds
import dagger.multibindings.IntoSet
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Multibinds
    abstract fun reminderEligibilityCheckers(): Set<com.gymslut.app.core.notification.ReminderEligibilityChecker>

    @Binds
    @IntoSet
    abstract fun bindBodyWeightReminderEligibilityChecker(
        impl: BodyWeightReminderEligibilityChecker
    ): ReminderEligibilityChecker

    @Binds
    @IntoSet
    abstract fun bindWaistReminderEligibilityChecker(
        impl: WaistReminderEligibilityChecker
    ): ReminderEligibilityChecker

    @Binds
    @IntoSet
    abstract fun bindAcademyReminderEligibilityChecker(
        impl: AcademyReminderEligibilityChecker
    ): ReminderEligibilityChecker

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(
        impl: DataStorePreferencesRepository
    ): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindUsageTelemetry(
        impl: RoomUsageTelemetry
    ): UsageTelemetry

    @Binds
    @Singleton
    abstract fun bindRestAlertNotifier(
        impl: AndroidRestTimerNotifier
    ): RestAlertNotifier

    @Binds
    @Singleton
    abstract fun bindRestTimerServiceController(
        impl: AndroidRestTimerServiceController
    ): RestTimerServiceController

    @Binds
    @Singleton
    abstract fun bindElapsedTimeProvider(
        impl: SystemElapsedTimeProvider
    ): ElapsedTimeProvider

    @Binds
    @Singleton
    abstract fun bindCatalogRepository(
        impl: RoomCatalogRepository
    ): CatalogRepository

    @Binds
    @Singleton
    abstract fun bindFoodRepository(
        impl: RoomFoodRepository
    ): FoodRepository

    @Binds
    @Singleton
    abstract fun bindFoodPriceRepository(
        impl: RoomFoodPriceRepository
    ): FoodPriceRepository

    @Binds
    @Singleton
    abstract fun bindShoppingRepository(
        impl: RoomShoppingRepository
    ): ShoppingRepository

    @Binds
    @Singleton
    abstract fun bindMealPlanRepository(
        impl: RoomMealPlanRepository
    ): MealPlanRepository

    @Binds
    @Singleton
    abstract fun bindPlanRepository(
        impl: RoomPlanRepository
    ): PlanRepository

    @Binds
    @Singleton
    abstract fun bindSessionRepository(
        impl: RoomSessionRepository
    ): SessionRepository

    @Binds
    @Singleton
    abstract fun bindBodyWeightRepository(
        impl: RoomBodyWeightRepository
    ): BodyWeightRepository

    @Binds
    @Singleton
    abstract fun bindWaistMeasurementRepository(
        impl: RoomWaistMeasurementRepository
    ): WaistMeasurementRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(
        impl: RoomBackupRepository
    ): BackupRepository

    @Binds
    @Singleton
    abstract fun bindReminderRepository(impl: RoomReminderRepository): ReminderRepository

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(impl: AlarmManagerReminderScheduler): ReminderScheduler

    @Binds
    @Singleton
    abstract fun bindCatalogMediaStorage(
        impl: AndroidCatalogMediaStorage
    ): CatalogMediaStorage

    @Binds
    @Singleton
    abstract fun bindSpacedRepetitionScheduler(
        impl: Fsrs6Scheduler
    ): SpacedRepetitionScheduler

    @Binds
    @Singleton
    abstract fun bindAcademyRepository(
        impl: RoomAcademyRepository
    ): AcademyRepository

    @Binds
    @Singleton
    abstract fun bindHealthMetricRepository(
        impl: RoomHealthMetricRepository
    ): HealthMetricRepository

    @Binds
    @Singleton
    abstract fun bindHydrationEntryRepository(
        impl: RoomHydrationEntryRepository
    ): HydrationEntryRepository

    @Binds
    @Singleton
    abstract fun bindHealthConnectGateway(
        impl: AndroidHealthConnectGateway
    ): HealthConnectGateway
}
