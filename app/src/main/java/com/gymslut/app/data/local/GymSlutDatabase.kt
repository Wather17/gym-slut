package com.gymslut.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.local.dao.BodyWeightDao
import com.gymslut.app.data.local.dao.EquipmentDao
import com.gymslut.app.data.local.dao.ExerciseDao
import com.gymslut.app.data.local.dao.PlanDao
import com.gymslut.app.data.local.dao.ScheduleDao
import com.gymslut.app.data.local.dao.SessionDao
import com.gymslut.app.data.local.dao.WaistMeasurementDao
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity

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
        WaistMeasurementEntity::class
    ],
    version = 7,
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
    abstract fun backupDao(): BackupDao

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
    }
}
