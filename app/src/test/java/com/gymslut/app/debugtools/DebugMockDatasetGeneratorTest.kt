package com.gymslut.app.debugtools

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.gamification.GamificationEngine
import com.gymslut.app.core.gamification.GamificationInput
import com.gymslut.app.core.gamification.GamificationRankTier
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.repository.RoomBackupRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DebugMockDatasetGeneratorTest {

    private lateinit var database: GymSlutDatabase
    private lateinit var backupRepository: RoomBackupRepository
    private val generator = DebugMockDatasetGenerator()
    private val refDate = LocalDate.of(2026, 11, 29)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupRepository = RoomBackupRepository(database.backupDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun allPresetsInsertCleanlyIntoRoomAndPassBackupValidation() = runTest {
        for (preset in DebugMockPreset.entries) {
            val snapshot = generator.generate(preset, refDate)
            database.backupDao().replaceAllData(
                equipment = snapshot.equipment,
                exercises = snapshot.exercises,
                plans = snapshot.plans,
                templates = snapshot.templates,
                workoutExercises = snapshot.workoutExercises,
                weeklySchedule = snapshot.weeklySchedule,
                sessions = snapshot.sessions,
                sessionSets = snapshot.sessionSets,
                bodyWeights = snapshot.bodyWeights,
                waistMeasurements = snapshot.waistMeasurements,
                foodItems = snapshot.foodItems,
                mealPlans = snapshot.mealPlans,
                mealSlots = snapshot.mealSlots,
                mealOptions = snapshot.mealOptions,
                mealOptionItems = snapshot.mealOptionItems,
                foodPrices = snapshot.foodPrices,
                foodShoppingPreferences = snapshot.foodShoppingPreferences,
                shoppingManualItems = snapshot.shoppingManualItems,
                shoppingCheckedStates = snapshot.shoppingCheckedStates,
                mealDaySchedules = snapshot.mealDaySchedules,
                mealCheckIns = snapshot.mealCheckIns,
                reminders = snapshot.reminders,
                metabolicProfile = snapshot.metabolicProfile,
                academyCards = snapshot.academyCards,
                academyReviewLogs = snapshot.academyReviewLogs
            )

            val json = backupRepository.exportToJson(exportedAtEpochMs = 1_760_000_000_000L)
            val validated = backupRepository.validateJson(json)
            assertEquals(CatalogSeedData.defaultEquipment.size, validated.equipment.size)
            assertEquals(CatalogSeedData.defaultExercises.size, validated.exercises.size)
            assertTrue(validated.trainingPlans.count { it.isActive } <= 1)
        }
    }

    @Test
    fun threeMonthsPresetHasProgressionAndExpectedCounts() {
        val snapshot = generator.generate(DebugMockPreset.THREE_MONTHS_HISTORY, refDate)
        assertEquals(3, snapshot.plans.size)
        assertEquals(1, snapshot.plans.count { it.isActive })
        assertEquals(36, snapshot.sessions.size)
        assertTrue(snapshot.sessions.all { it.finishedAtEpochMs != null })

        val benchSets = snapshot.sessionSets
            .filter { it.exerciseNameSnapshot.equals("Supino Reto com Barra", ignoreCase = true) }
            .sortedBy { it.sessionId }
        assertTrue("Supino deve ter progressão positiva de carga", benchSets.last().weightKg > benchSets.first().weightKg)
    }

    @Test
    fun oneYearStressPresetHas180SessionsAndLargeVolume() {
        val snapshot = generator.generate(DebugMockPreset.ONE_YEAR_STRESS, refDate)
        assertEquals(4, snapshot.plans.size)
        assertEquals(180, snapshot.sessions.size)
        assertTrue(snapshot.sessionSets.size >= 2000)
    }

    @Test
    fun inProgressPresetContainsOpenSessionWithDecimalWeight() {
        val snapshot = generator.generate(DebugMockPreset.IN_PROGRESS_EDGE_CASES, refDate)
        val openSessions = snapshot.sessions.filter { it.finishedAtEpochMs == null }
        assertEquals(1, openSessions.size)

        val openSets = snapshot.sessionSets.filter { it.sessionId == openSessions.first().id }
        assertTrue(openSets.any { it.completed })
        assertTrue(openSets.any { !it.completed })
        assertTrue(openSets.any { it.weightKg == 122.5 })

        val previousSessionId = snapshot.sessions
            .filter { it.finishedAtEpochMs != null && it.workoutTemplateId == openSessions.single().workoutTemplateId }
            .maxOf { it.id }
        val previousSets = snapshot.sessionSets.filter { it.sessionId == previousSessionId }
        val readySets = previousSets.filter { it.exerciseNameSnapshot == "Supino Reto com Barra" }
        val notReadySets = previousSets.filter { it.exerciseNameSnapshot == "Supino Inclinado com Halteres" }
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD,
            ProgressionSuggestionEngine.evaluate(
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                targetSets = 4,
                targetReps = 8,
                targetRepsMin = 6,
                previousSets = readySets
            )?.guidance
        )
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.Guidance.KEEP_WORKING,
            ProgressionSuggestionEngine.evaluate(
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                targetSets = 3,
                targetReps = 10,
                targetRepsMin = 8,
                previousSets = notReadySets
            )?.guidance
        )
    }

    @Test
    fun emptyFreshPresetHasNoPlansOrSessionsAndClearSessionsOnlyKeepsPlans() = runTest {
        val empty = generator.generate(DebugMockPreset.EMPTY_FRESH, refDate)
        assertTrue(empty.plans.isEmpty())
        assertTrue(empty.sessions.isEmpty())
        assertTrue(empty.sessionSets.isEmpty())

        val threeMonths = generator.generate(DebugMockPreset.THREE_MONTHS_HISTORY, refDate)
        database.backupDao().replaceAllData(
            equipment = threeMonths.equipment,
            exercises = threeMonths.exercises,
            plans = threeMonths.plans,
            templates = threeMonths.templates,
            workoutExercises = threeMonths.workoutExercises,
            weeklySchedule = threeMonths.weeklySchedule,
            sessions = threeMonths.sessions,
            sessionSets = threeMonths.sessionSets
        )
        assertNotNull(database.backupDao().getAllSessions().firstOrNull())

        database.backupDao().clearSessionsOnly()
        assertNull(database.backupDao().getAllSessions().firstOrNull())
        assertTrue(database.backupDao().getAllSessionSets().isEmpty())
        assertEquals(3, database.backupDao().getAllPlans().size)
    }

    @Test
    fun mixedTrackingModesPreset_containsAllFourTrackingTypesAndOpenSession() {
        val snapshot = generator.generate(DebugMockPreset.MIXED_TRACKING_MODES, refDate)
        assertEquals(1, snapshot.plans.size)
        assertTrue(snapshot.plans.first().isActive)
        assertEquals(5, snapshot.workoutExercises.size)
        assertEquals(3, snapshot.sessions.size)
        assertEquals(1, snapshot.sessions.count { it.finishedAtEpochMs == null })

        val types = snapshot.sessionSets.map { it.trackingTypeSnapshot }.toSet()
        assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.entries.toSet(), types)
        assertTrue(snapshot.sessionSets.any { it.durationSeconds == 45 })
        assertTrue(snapshot.sessionSets.any { it.durationSeconds == 1200 && it.distanceKm == 2.5 })
    }

    @Test
    fun gamificationConsistencyShowcasePreset_meetsV2EngineExpectations() {
        val dbSnapshot = generator.generate(DebugMockPreset.GAMIFICATION_CONSISTENCY_SHOWCASE, refDate)
        val activePlanId = dbSnapshot.plans.single { it.isActive }.id
        val activeSchedule = dbSnapshot.weeklySchedule.filter { it.planId == activePlanId }

        val gamification = GamificationEngine.calculate(
            GamificationInput(
                today = refDate,
                zoneId = ZoneOffset.UTC,
                workoutSessions = dbSnapshot.sessions,
                mealCheckIns = dbSnapshot.mealCheckIns,
                bodyWeights = dbSnapshot.bodyWeights,
                waistMeasurements = dbSnapshot.waistMeasurements,
                academyReviewLogs = dbSnapshot.academyReviewLogs,
                activeWeeklySchedule = activeSchedule
            )
        )

        assertTrue(
            "Expected rank >= CONSISTENT but got ${gamification.levelProgress.rankTier} (L${gamification.levelProgress.level}, ${gamification.totalXp} XP)",
            gamification.levelProgress.rankTier.minLevel >= GamificationRankTier.CONSISTENT.minLevel
        )
        assertTrue("Expected streak >= 30 but got ${gamification.streak.currentDays}", gamification.streak.currentDays >= 30)
        assertTrue(
            "Expected firm weeks >= 4 but got ${gamification.consistency.totalFirmWorkoutWeeks}",
            gamification.consistency.totalFirmWorkoutWeeks >= 4
        )
        assertTrue(
            "Expected completeDays >= 7 but got ${gamification.consistency.completeDaysCount}",
            gamification.consistency.completeDaysCount >= 7
        )
        assertTrue(
            "Expected OFF_PLAN days so registered (${gamification.consistency.dietRegisteredDaysCount}) > adherent (${gamification.consistency.dietAdherentDaysCount})",
            gamification.consistency.dietRegisteredDaysCount > gamification.consistency.dietAdherentDaysCount
        )

        // Confirms at least 1 measurement-only day exists in the showcase dataset
        val weightDates = dbSnapshot.bodyWeights.map {
            Instant.ofEpochMilli(it.measuredAtEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
        }.toSet()
        val nonMeasurementActiveDates = (
            dbSnapshot.sessions.mapNotNull { it.finishedAtEpochMs }.map {
                Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
            } +
                dbSnapshot.mealCheckIns.map { LocalDate.ofEpochDay(it.dateEpochDay) } +
                dbSnapshot.academyReviewLogs.map {
                    Instant.ofEpochMilli(it.reviewedAtEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
                }
            ).toSet()
        assertTrue(
            "Expected at least one measurement-only day",
            weightDates.any { it !in nonMeasurementActiveDates }
        )

        val unlocked = gamification.achievements.filter { it.unlocked }
        val locked = gamification.achievements.filterNot { it.unlocked }
        assertTrue(unlocked.map { it.category }.toSet().size >= 3)
        assertTrue(locked.map { it.category }.toSet().size >= 3)
        assertTrue(gamification.nextMilestones.isNotEmpty())
        assertTrue(gamification.nextMilestones.size <= 3)
    }
}
