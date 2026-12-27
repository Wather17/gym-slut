package com.gymslut.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.dao.PlanDao
import com.gymslut.app.data.local.dao.ScheduleDao
import com.gymslut.app.data.local.dao.SessionDao
import com.gymslut.app.data.local.dao.ShoppingDao
import com.gymslut.app.data.local.dao.WaistMeasurementDao
import com.gymslut.app.data.local.dao.UsageEventDao
import com.gymslut.app.data.local.dao.ReminderDao
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.ReminderEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.local.entity.UsageEventEntity

/**
 * Banco de dados Room offline-first do Gym Slut.
 */
@Database(
    entities = [
        EquipmentEntity::class,
        ExerciseEntity::class,
        TrainingPlanEntity::class,
        WorkoutTemplateEntity::class,
        WorkoutExerciseEntity::class,
        WeeklyScheduleEntity::class,
        WorkoutSessionEntity::class,
        SessionSetEntity::class,
        BodyWeightEntity::class,
        WaistMeasurementEntity::class,
        FoodItemEntity::class,
        MealPlanEntity::class,
        MealSlotEntity::class,
        MealOptionEntity::class,
        MealOptionItemEntity::class,
        MealDayScheduleEntity::class,
        MealCheckInEntity::class,
        FoodPriceEntity::class,
        FoodShoppingPreferenceEntity::class,
        ShoppingManualItemEntity::class,
        ShoppingCheckedStateEntity::class,
        ReminderEntity::class,
        MetabolicProfileEntity::class,
        AcademyCardEntity::class,
        AcademyReviewLogEntity::class,
        DailyHealthMetricEntity::class,
        UsageEventEntity::class,
        HydrationEntryEntity::class
    ],
    version = 24,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class GymSlutDatabase : RoomDatabase() {
    abstract fun equipmentDao(): EquipmentDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun planDao(): PlanDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun sessionDao(): SessionDao
    abstract fun bodyWeightDao(): BodyWeightDao
    abstract fun waistMeasurementDao(): WaistMeasurementDao
    abstract fun foodDao(): FoodDao
    abstract fun foodPriceDao(): FoodPriceDao
    abstract fun mealPlanDao(): MealPlanDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun backupDao(): BackupDao
    abstract fun reminderDao(): ReminderDao
    abstract fun academyDao(): AcademyDao
    abstract fun healthMetricDao(): HealthMetricDao
    abstract fun usageEventDao(): UsageEventDao
    abstract fun hydrationEntryDao(): HydrationEntryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `body_weights` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `weightKg` REAL NOT NULL,
                        `measuredAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_body_weights_measuredAtEpochMs` ON `body_weights` (`measuredAtEpochMs`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `session_sets` ADD COLUMN `restSeconds` INTEGER")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `waist_measurements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `circumferenceCm` REAL NOT NULL,
                        `measuredAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_waist_measurements_measuredAtEpochMs` ON `waist_measurements` (`measuredAtEpochMs`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `youtubeUrl` TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `equipment` ADD COLUMN `defaultImageKey` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `equipment` ADD COLUMN `customImagePath` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `defaultImageKey` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `customImagePath` TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `trackingType` TEXT NOT NULL DEFAULT 'WEIGHT_REPS'")
                db.execSQL("ALTER TABLE `workout_exercises` ADD COLUMN `targetDurationSeconds` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `workout_exercises` ADD COLUMN `targetDistanceKm` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `session_sets` ADD COLUMN `trackingTypeSnapshot` TEXT NOT NULL DEFAULT 'WEIGHT_REPS'")
                db.execSQL("ALTER TABLE `session_sets` ADD COLUMN `durationSeconds` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `session_sets` ADD COLUMN `distanceKm` REAL DEFAULT NULL")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `food_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `stableKey` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `variant` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `referenceQuantity` REAL NOT NULL,
                        `referenceUnit` TEXT NOT NULL,
                        `referencePrepState` TEXT NOT NULL,
                        `kcal` REAL NOT NULL,
                        `proteinGrams` REAL NOT NULL,
                        `carbsGrams` REAL NOT NULL,
                        `fatGrams` REAL NOT NULL,
                        `gramsPerUnit` REAL DEFAULT NULL,
                        `gramsPerMl` REAL DEFAULT NULL,
                        `preparedPerRawFactor` REAL DEFAULT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_food_items_stableKey` ON `food_items` (`stableKey`)"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_plans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_slots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mealPlanId` INTEGER NOT NULL,
                        `mealType` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        FOREIGN KEY(`mealPlanId`) REFERENCES `meal_plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_meal_slots_mealPlanId` ON `meal_slots` (`mealPlanId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_options` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mealSlotId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `occurrencesPerWeek` INTEGER NOT NULL,
                        `prepTimeMinutes` INTEGER DEFAULT NULL,
                        `practicalityLevel` TEXT DEFAULT NULL,
                        `yieldServings` REAL DEFAULT NULL,
                        `notes` TEXT NOT NULL,
                        FOREIGN KEY(`mealSlotId`) REFERENCES `meal_slots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_meal_options_mealSlotId` ON `meal_options` (`mealSlotId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_option_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mealOptionId` INTEGER NOT NULL,
                        `foodItemId` INTEGER NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `quantity` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        `prepState` TEXT NOT NULL,
                        FOREIGN KEY(`mealOptionId`) REFERENCES `meal_options`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`foodItemId`) REFERENCES `food_items`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_meal_option_items_mealOptionId` ON `meal_option_items` (`mealOptionId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_meal_option_items_foodItemId` ON `meal_option_items` (`foodItemId`)"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `food_prices` (
                        `foodItemId` INTEGER NOT NULL,
                        `priceCents` INTEGER NOT NULL,
                        `packageQuantity` REAL NOT NULL,
                        `packageUnit` TEXT NOT NULL,
                        `packagePrepState` TEXT NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`foodItemId`),
                        FOREIGN KEY(`foodItemId`) REFERENCES `food_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `food_shopping_preferences` (
                        `foodItemId` INTEGER NOT NULL,
                        `priority` TEXT NOT NULL,
                        PRIMARY KEY(`foodItemId`),
                        FOREIGN KEY(`foodItemId`) REFERENCES `food_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shopping_manual_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `foodItemId` INTEGER NOT NULL,
                        `quantity` REAL DEFAULT NULL,
                        `unit` TEXT DEFAULT NULL,
                        `prepState` TEXT DEFAULT NULL,
                        `checked` INTEGER NOT NULL,
                        FOREIGN KEY(`foodItemId`) REFERENCES `food_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_shopping_manual_items_foodItemId` ON `shopping_manual_items` (`foodItemId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shopping_checked_states` (
                        `entryKey` TEXT NOT NULL,
                        `checked` INTEGER NOT NULL,
                        PRIMARY KEY(`entryKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `workout_exercises` ADD COLUMN `targetRepsMin` INTEGER DEFAULT NULL"
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `food_items` ADD COLUMN `purchaseUnit` TEXT")
                db.execSQL("ALTER TABLE `food_items` ADD COLUMN `purchasePrepState` TEXT")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_day_schedules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mealPlanId` INTEGER NOT NULL,
                        `mealSlotId` INTEGER NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `mealOptionId` INTEGER,
                        FOREIGN KEY(`mealPlanId`) REFERENCES `meal_plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`mealSlotId`) REFERENCES `meal_slots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`mealOptionId`) REFERENCES `meal_options`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_meal_day_schedules_mealSlotId_dayOfWeek` ON `meal_day_schedules` (`mealSlotId`, `dayOfWeek`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_day_schedules_mealPlanId` ON `meal_day_schedules` (`mealPlanId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_day_schedules_mealSlotId` ON `meal_day_schedules` (`mealSlotId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_day_schedules_mealOptionId` ON `meal_day_schedules` (`mealOptionId`)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminders` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `domainKey` TEXT NOT NULL,
                        `route` TEXT NOT NULL,
                        `recurrence` TEXT NOT NULL,
                        `anchorDateEpochDay` INTEGER NOT NULL,
                        `localTime` TEXT NOT NULL,
                        `weekdays` TEXT NOT NULL,
                        `intervalDays` INTEGER NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `snoozeEnabled` INTEGER NOT NULL,
                        `snoozedUntilEpochMs` INTEGER,
                        `lastNotifiedDateEpochDay` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `suppressIfSatisfiedToday` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `meal_plans` ADD COLUMN `targetKcal` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `meal_plans` ADD COLUMN `targetProteinGrams` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `meal_plans` ADD COLUMN `targetCarbsGrams` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `meal_plans` ADD COLUMN `targetFatGrams` REAL DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `metabolic_profile` (
                        `id` INTEGER NOT NULL,
                        `biologicalSex` TEXT NOT NULL,
                        `ageYears` INTEGER NOT NULL,
                        `heightCm` INTEGER NOT NULL,
                        `activityLevel` TEXT NOT NULL,
                        `goal` TEXT NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_check_ins` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `mealPlanId` INTEGER NOT NULL,
                        `mealSlotId` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `followedOptionId` INTEGER,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        FOREIGN KEY(`mealPlanId`) REFERENCES `meal_plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`mealSlotId`) REFERENCES `meal_slots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`followedOptionId`) REFERENCES `meal_options`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_meal_check_ins_dateEpochDay_mealSlotId` ON `meal_check_ins` (`dateEpochDay`, `mealSlotId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_meal_check_ins_mealPlanId` ON `meal_check_ins` (`mealPlanId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_meal_check_ins_mealSlotId` ON `meal_check_ins` (`mealSlotId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_meal_check_ins_followedOptionId` ON `meal_check_ins` (`followedOptionId`)"
                )
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `academy_cards` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `stableKey` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceId` INTEGER,
                        `category` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `state` TEXT NOT NULL,
                        `stability` REAL NOT NULL,
                        `difficulty` REAL NOT NULL,
                        `reps` INTEGER NOT NULL,
                        `lapses` INTEGER NOT NULL,
                        `lastReviewEpochMs` INTEGER,
                        `dueEpochMs` INTEGER NOT NULL,
                        `schedulerVersion` TEXT NOT NULL,
                        `parametersJson` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_academy_cards_stableKey` ON `academy_cards` (`stableKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_academy_cards_status_dueEpochMs` ON `academy_cards` (`status`, `dueEpochMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_academy_cards_sourceType_sourceId` ON `academy_cards` (`sourceType`, `sourceId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `academy_review_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cardId` INTEGER NOT NULL,
                        `requestKey` TEXT NOT NULL,
                        `rating` TEXT NOT NULL,
                        `reviewedAtEpochMs` INTEGER NOT NULL,
                        `previousState` TEXT NOT NULL,
                        `nextState` TEXT NOT NULL,
                        `previousIntervalDays` REAL NOT NULL,
                        `nextIntervalDays` REAL NOT NULL,
                        `stabilityBefore` REAL NOT NULL,
                        `stabilityAfter` REAL NOT NULL,
                        `difficultyBefore` REAL NOT NULL,
                        `difficultyAfter` REAL NOT NULL,
                        `elapsedDays` REAL NOT NULL,
                        `scheduledDays` REAL NOT NULL,
                        `desiredRetention` REAL NOT NULL,
                        FOREIGN KEY(`cardId`) REFERENCES `academy_cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_academy_review_logs_requestKey` ON `academy_review_logs` (`requestKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_academy_review_logs_cardId` ON `academy_review_logs` (`cardId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_academy_review_logs_reviewedAtEpochMs` ON `academy_review_logs` (`reviewedAtEpochMs`)"
                )
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_health_metrics` (
                        `dateEpochDay` INTEGER NOT NULL,
                        `sleepDurationMinutes` INTEGER,
                        `sleepStartEpochMs` INTEGER,
                        `sleepEndEpochMs` INTEGER,
                        `sleepDeepMinutes` INTEGER,
                        `sleepRemMinutes` INTEGER,
                        `sleepLightMinutes` INTEGER,
                        `sleepAwakeMinutes` INTEGER,
                        `stepsCount` INTEGER,
                        `hydrationMl` INTEGER,
                        `syncedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`dateEpochDay`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `usage_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `occurredAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_usage_events_eventType_occurredAtEpochMs` ON `usage_events` (`eventType`, `occurredAtEpochMs`)"
                )
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hydration_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `volumeMl` INTEGER NOT NULL,
                        `recordedAtEpochMs` INTEGER,
                        `source` TEXT NOT NULL,
                        `externalId` TEXT,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_hydration_entries_dateEpochDay` ON `hydration_entries` (`dateEpochDay`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_hydration_entries_externalId` ON `hydration_entries` (`externalId`)"
                )
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `sleepScore` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `sleepEfficiencyPercent` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `activeCaloriesKcal` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `restCaloriesKcal` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `exerciseCaloriesKcal` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `activeTimeMinutes` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `exerciseTimeMinutes` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `dynamicActiveTimeMinutes` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `floorsClimbed` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `minHeartRateBpm` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `daily_health_metrics` ADD COLUMN `avgHeartRateBpm` INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `session_sets` ADD COLUMN `rir` INTEGER")
                db.execSQL("ALTER TABLE `session_sets` ADD COLUMN `setType` TEXT NOT NULL DEFAULT 'WORKING'")
                db.execSQL("ALTER TABLE `session_sets` ADD COLUMN `hasDiscomfort` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `equipment` ADD COLUMN `loadIncrementKg` REAL")
                db.execSQL("ALTER TABLE `workout_sessions` ADD COLUMN `readiness` TEXT")
            }
        }
    }
}
