package com.gymslut.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gymslut.app.data.local.CatalogSeedCoordinator
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.dao.AcademyDao
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.local.dao.BodyWeightDao
import com.gymslut.app.data.local.dao.EquipmentDao
import com.gymslut.app.data.local.dao.ExerciseDao
import com.gymslut.app.data.local.dao.FoodDao
import com.gymslut.app.data.local.dao.FoodPriceDao
import com.gymslut.app.data.local.dao.HealthMetricDao
import com.gymslut.app.data.local.dao.HydrationEntryDao
import com.gymslut.app.data.local.dao.MealPlanDao
import com.gymslut.app.data.local.dao.PlanDao
import com.gymslut.app.data.local.dao.ScheduleDao
import com.gymslut.app.data.local.dao.SessionDao
import com.gymslut.app.data.local.dao.ShoppingDao
import com.gymslut.app.data.local.dao.WaistMeasurementDao
import com.gymslut.app.data.local.dao.ReminderDao
import com.gymslut.app.data.local.dao.UsageEventDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideCatalogSeedCoordinator(
        @ApplicationContext context: Context,
        databaseProvider: Provider<GymSlutDatabase>
    ): CatalogSeedCoordinator = CatalogSeedCoordinator(
        context = context,
        databaseProvider = { databaseProvider.get() }
    )

    @Provides
    @Singleton
    fun provideGymSlutDatabase(
        @ApplicationContext context: Context,
        seedCoordinator: CatalogSeedCoordinator
    ): GymSlutDatabase {
        return Room.databaseBuilder(
            context,
            GymSlutDatabase::class.java,
            "gym_slut.db"
        )
            .addMigrations(
                GymSlutDatabase.MIGRATION_1_2,
                GymSlutDatabase.MIGRATION_2_3,
                GymSlutDatabase.MIGRATION_3_4,
                GymSlutDatabase.MIGRATION_4_5,
                GymSlutDatabase.MIGRATION_5_6,
                GymSlutDatabase.MIGRATION_6_7,
                GymSlutDatabase.MIGRATION_7_8,
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .addCallback(
                object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        seedCoordinator.triggerSeedIfNeeded()
                    }
                }
            )
            .build()
    }

    @Provides
    fun provideEquipmentDao(db: GymSlutDatabase): EquipmentDao = db.equipmentDao()

    @Provides
    fun provideExerciseDao(db: GymSlutDatabase): ExerciseDao = db.exerciseDao()

    @Provides
    fun providePlanDao(db: GymSlutDatabase): PlanDao = db.planDao()

    @Provides
    fun provideScheduleDao(db: GymSlutDatabase): ScheduleDao = db.scheduleDao()

    @Provides
    fun provideSessionDao(db: GymSlutDatabase): SessionDao = db.sessionDao()

    @Provides
    fun provideBodyWeightDao(db: GymSlutDatabase): BodyWeightDao = db.bodyWeightDao()

    @Provides
    fun provideWaistMeasurementDao(db: GymSlutDatabase): WaistMeasurementDao = db.waistMeasurementDao()

    @Provides
    fun provideFoodDao(db: GymSlutDatabase): FoodDao = db.foodDao()

    @Provides
    fun provideFoodPriceDao(db: GymSlutDatabase): FoodPriceDao = db.foodPriceDao()

    @Provides
    fun provideMealPlanDao(db: GymSlutDatabase): MealPlanDao = db.mealPlanDao()

    @Provides
    fun provideShoppingDao(db: GymSlutDatabase): ShoppingDao = db.shoppingDao()

    @Provides
    fun provideBackupDao(db: GymSlutDatabase): BackupDao = db.backupDao()

    @Provides
    fun provideReminderDao(db: GymSlutDatabase): ReminderDao = db.reminderDao()

    @Provides
    fun provideAcademyDao(db: GymSlutDatabase): AcademyDao = db.academyDao()

    @Provides
    fun provideHealthMetricDao(db: GymSlutDatabase): HealthMetricDao = db.healthMetricDao()

    @Provides
    fun provideUsageEventDao(db: GymSlutDatabase): UsageEventDao = db.usageEventDao()

    @Provides
    fun provideHydrationEntryDao(db: GymSlutDatabase): HydrationEntryDao = db.hydrationEntryDao()

    @Provides
    @Singleton
    fun provideDatabaseTransactionRunner(db: GymSlutDatabase): DatabaseTransactionRunner =
        RoomDatabaseTransactionRunner(db)
}
