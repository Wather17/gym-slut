package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.academy.AcademyFallbackPromptBuilder
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Scheduler
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.repository.AcademyCatalogSynchronizer
import com.gymslut.app.data.repository.RoomAcademyRepository
import com.gymslut.app.data.repository.RoomCatalogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AcademySeedDataTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var catalogRepository: RoomCatalogRepository
    private lateinit var academyRepository: RoomAcademyRepository
    private lateinit var synchronizer: AcademyCatalogSynchronizer
    private var currentEpochMs: Long = Instant.parse("2026-12-19T12:00:00Z").toEpochMilli()

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        val timeProvider = object : CurrentTimeProvider {
            override fun nowInstant(): Instant = Instant.ofEpochMilli(currentEpochMs)
        }
        val prefs = object : PreferencesRepository {
            override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DEFAULT)
            override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
            override val academyPreferences: Flow<AcademyPreferences> = MutableStateFlow(AcademyPreferences())
            override suspend fun setThemeMode(mode: ThemeMode) = Unit
            override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
            override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
            override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
            override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
        }
        catalogRepository = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao())
        academyRepository = RoomAcademyRepository(
            academyDao = db.academyDao(),
            transactionRunner = RoomDatabaseTransactionRunner(db),
            scheduler = Fsrs6Scheduler(),
            currentTimeProvider = timeProvider,
            preferencesRepository = prefs
        )
        synchronizer = AcademyCatalogSynchronizer(catalogRepository, academyRepository, timeProvider)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun terminologySeedData_contains18To20UniqueNonBlankTermsWithFixedStableKeys() {
        val terms = AcademyTerminologySeedData.defaultTerms
        assertTrue("Esperado entre 18 e 20 termos, encontrado ${terms.size}", terms.size in 18..20)

        val keyPattern = Regex("^term:[a-z0-9_]+$")
        assertEquals(terms.size, terms.map { it.stableKey }.toSet().size)
        assertEquals(
            terms.size,
            terms.map { AcademyFallbackPromptBuilder.normalizeForComparison(it.term) }.toSet().size
        )

        terms.forEach { entry ->
            assertTrue("stableKey inválida: ${entry.stableKey}", keyPattern.matches(entry.stableKey))
            assertTrue("term vazio em ${entry.stableKey}", entry.term.isNotBlank())
            assertTrue("question vazia em ${entry.stableKey}", entry.question.isNotBlank())
            assertTrue("definition vazia em ${entry.stableKey}", entry.definition.isNotBlank())
            entry.practicalExample?.let { example ->
                assertTrue("practicalExample vazio em ${entry.stableKey}", example.isNotBlank())
            }
            assertEquals(entry, AcademyTerminologySeedData.findByStableKey(entry.stableKey))
        }
        assertNull(AcademyTerminologySeedData.findByStableKey("term:inexistente"))
    }

    @Test
    fun accessoryGuideSeedData_matchesCatalogEquipmentWithoutDuplicationOrAnswerLeak() {
        val guides = AcademyAccessoryGuideSeedData.defaultGuides
        assertTrue(guides.isNotEmpty())

        val keyPattern = Regex("^accessory:[a-z0-9_]+$")
        assertEquals(guides.size, guides.map { it.stableKey }.toSet().size)
        assertEquals(
            guides.size,
            guides.map { AcademyFallbackPromptBuilder.normalizeForComparison(it.equipmentName) }.toSet().size
        )

        val catalogByNormalizedName = CatalogSeedData.defaultEquipment.associateBy {
            AcademyFallbackPromptBuilder.normalizeForComparison(it.name)
        }

        guides.forEach { guide ->
            assertTrue("stableKey inválida: ${guide.stableKey}", keyPattern.matches(guide.stableKey))
            assertTrue("equipmentName vazio em ${guide.stableKey}", guide.equipmentName.isNotBlank())
            assertTrue("frontCue vazia em ${guide.stableKey}", guide.frontCue.isNotBlank())
            assertTrue("purpose vazia em ${guide.stableKey}", guide.purpose.isNotBlank())
            assertTrue("safetyNote vazia em ${guide.stableKey}", guide.safetyNote.isNotBlank())
            assertTrue(
                "Categoria não elegível em ${guide.stableKey}: ${guide.expectedCategory}",
                guide.expectedCategory in AcademyAccessoryGuideSeedData.ELIGIBLE_CATEGORIES
            )

            val catalogSeed = catalogByNormalizedName[
                AcademyFallbackPromptBuilder.normalizeForComparison(guide.equipmentName)
            ]
            assertNotNull("Acessório '${guide.equipmentName}' não encontrado em CatalogSeedData", catalogSeed)
            assertEquals(guide.expectedCategory, catalogSeed!!.category)
            assertFalse(
                "frontCue vazou nome do acessório '${guide.equipmentName}': ${guide.frontCue}",
                AcademyFallbackPromptBuilder.leaksAnswerName(guide.frontCue, guide.equipmentName)
            )
            assertEquals(guide, AcademyAccessoryGuideSeedData.findByStableKey(guide.stableKey))
        }

        // All FREE_WEIGHT, OTHER and BODYWEIGHT items from defaultEquipment are covered
        val eligibleCatalogNames = CatalogSeedData.defaultEquipment
            .filter { it.category in AcademyAccessoryGuideSeedData.ELIGIBLE_CATEGORIES }
            .map { AcademyFallbackPromptBuilder.normalizeForComparison(it.name) }
            .toSet()
        val guidedNames = guides
            .map { AcademyFallbackPromptBuilder.normalizeForComparison(it.equipmentName) }
            .toSet()
        assertEquals(eligibleCatalogNames, guidedNames)
        assertNull(AcademyAccessoryGuideSeedData.findByStableKey("accessory:inexistente"))
    }

    @Test
    fun anatomySeedData_coversAll11MuscleGroupsWithRealCatalogExamplesAndExtensionKey() {
        val entries = AcademyAnatomySeedData.defaultEntries
        assertEquals(11, MuscleGroup.entries.size)
        assertEquals(MuscleGroup.entries.size, entries.size)
        assertEquals(MuscleGroup.entries.toSet(), entries.map { it.muscleGroup }.toSet())
        assertEquals(entries.size, entries.map { it.stableKey }.toSet().size)

        val seedExercisesByNormalizedName = CatalogSeedData.defaultExercises.associateBy {
            AcademyFallbackPromptBuilder.normalizeForComparison(it.name)
        }

        entries.forEach { entry ->
            assertEquals("anatomy:${entry.muscleGroup.name}", entry.stableKey)
            assertTrue("locationSummary vazia em ${entry.stableKey}", entry.locationSummary.isNotBlank())
            assertTrue("primaryFunction vazia em ${entry.stableKey}", entry.primaryFunction.isNotBlank())
            assertTrue("keyMuscles vazia em ${entry.stableKey}", entry.keyMuscles.isNotBlank())
            assertTrue("catalogExampleExercises vazia em ${entry.stableKey}", entry.catalogExampleExercises.isNotEmpty())
            assertNull("optionalAssetKey deve iniciar null sem SVG licenciado", entry.optionalAssetKey)

            assertFalse(
                "locationSummary vazou nome '${entry.muscleGroup.labelPtBr}'",
                AcademyFallbackPromptBuilder.leaksAnswerName(entry.locationSummary, entry.muscleGroup.labelPtBr)
            )
            assertFalse(
                "primaryFunction vazou nome '${entry.muscleGroup.labelPtBr}'",
                AcademyFallbackPromptBuilder.leaksAnswerName(entry.primaryFunction, entry.muscleGroup.labelPtBr)
            )

            entry.catalogExampleExercises.forEach { exampleName ->
                assertTrue(exampleName.isNotBlank())
                val matched = seedExercisesByNormalizedName[
                    AcademyFallbackPromptBuilder.normalizeForComparison(exampleName)
                ]
                assertNotNull("Exemplo '$exampleName' de ${entry.stableKey} deve existir no CatalogSeedData", matched)
                assertEquals(
                    "Exemplo '$exampleName' deve pertencer a ${entry.muscleGroup}",
                    entry.muscleGroup,
                    matched!!.primaryMuscle
                )
            }

            assertEquals(entry, AcademyAnatomySeedData.findByStableKey(entry.stableKey))
            assertEquals("anatomy_svg_key", entry.copy(optionalAssetKey = "anatomy_svg_key").optionalAssetKey)
        }
        assertNull(AcademyAnatomySeedData.findByStableKey("anatomy:UNKNOWN"))
    }

    @Test
    fun allCuratedSeedStableKeys_areGloballyUniqueAcrossDatasets() {
        val allKeys = AcademyTerminologySeedData.defaultTerms.map { it.stableKey } +
            AcademyAccessoryGuideSeedData.defaultGuides.map { it.stableKey } +
            AcademyAnatomySeedData.defaultEntries.map { it.stableKey }
        assertEquals(allKeys.size, allKeys.toSet().size)
    }

    @Test
    fun catalogSynchronizer_syncsAll6CategoriesIdempotentlyAndPreservesFsrsHistory() = runTest {
        CatalogSeedData.seedIfNeeded(
            equipmentDao = db.equipmentDao(),
            exerciseDao = db.exerciseDao(),
            fromVersion = 0,
            transactionRunner = RoomDatabaseTransactionRunner(db)
        )
        val initialEquipmentCount = db.equipmentDao().getAll().size

        val firstSync = synchronizer.syncCatalogCards()
        val expectedTotal = CatalogSeedData.defaultEquipment.size +
            CatalogSeedData.defaultExercises.size * 2 +
            AcademyAccessoryGuideSeedData.defaultGuides.size +
            AcademyAnatomySeedData.defaultEntries.size +
            AcademyTerminologySeedData.defaultTerms.size

        assertEquals(expectedTotal, firstSync.insertedCount)
        assertEquals(0, firstSync.archivedCount)
        assertEquals(0, firstSync.reactivatedCount)
        assertEquals(0, firstSync.reboundCount)
        // Must NOT duplicate rows in `equipment`
        assertEquals(initialEquipmentCount, db.equipmentDao().getAll().size)

        val allCards = academyRepository.getAllCards()
        assertEquals(AcademyCardCategory.entries.toSet(), allCards.map { it.category }.toSet())
        assertEquals(AcademyAccessoryGuideSeedData.defaultGuides.size, allCards.count { it.category == AcademyCardCategory.ACCESSORY })
        assertEquals(11, allCards.count { it.category == AcademyCardCategory.ANATOMY })
        assertEquals(AcademyTerminologySeedData.defaultTerms.size, allCards.count { it.category == AcademyCardCategory.TERMINOLOGY })

        // Review one card from each of the 3 new curated categories
        val termCard = requireNotNull(academyRepository.getCardByStableKey("term:sobrecarga_progressiva"))
        val anatomyCard = requireNotNull(academyRepository.getCardByStableKey("anatomy:CHEST"))
        val halteresAccessory = requireNotNull(academyRepository.getCardByStableKey("accessory:halteres"))
        val stepAccessory = requireNotNull(academyRepository.getCardByStableKey("accessory:step"))

        val termReview = academyRepository.recordReview(termCard.id, AcademyRating.EASY, "seed-rev-term")
        val anatomyReview = academyRepository.recordReview(anatomyCard.id, AcademyRating.GOOD, "seed-rev-anat")
        val halteresReview = academyRepository.recordReview(halteresAccessory.id, AcademyRating.EASY, "seed-rev-acc-1")
        val stepReview = academyRepository.recordReview(stepAccessory.id, AcademyRating.EASY, "seed-rev-acc-2")

        // Second sync (simulating app restart) is a 100% no-op and preserves FSRS state
        currentEpochMs += 60_000L
        val secondSync = synchronizer.syncCatalogCards()
        assertEquals(0, secondSync.insertedCount)
        assertEquals(0, secondSync.archivedCount)
        assertEquals(0, secondSync.reactivatedCount)
        assertEquals(0, secondSync.reboundCount)

        assertEquals(termReview.card.stability, academyRepository.getCardById(termCard.id)!!.stability, 1e-6)
        assertEquals(anatomyReview.card.dueEpochMs, academyRepository.getCardById(anatomyCard.id)!!.dueEpochMs)
        assertEquals(halteresReview.card.reps, academyRepository.getCardById(halteresAccessory.id)!!.reps)
        assertEquals(1, academyRepository.getReviewLogsForCard(termCard.id).size)

        // Rename "Halteres" -> accessory card remains ACTIVE with exact FSRS history intact
        val halteresEntity = requireNotNull(db.equipmentDao().getById(halteresAccessory.sourceId!!))
        db.equipmentDao().update(halteresEntity.copy(name = "Halteres Sextavados"))
        currentEpochMs += 60_000L
        val afterRenameSync = synchronizer.syncCatalogCards()
        assertEquals(0, afterRenameSync.archivedCount)
        assertEquals(0, afterRenameSync.insertedCount)
        val halteresAfterRename = requireNotNull(academyRepository.getCardByStableKey("accessory:halteres"))
        assertEquals(AcademyCardStatus.ACTIVE, halteresAfterRename.status)
        assertEquals(AcademyCardState.REVIEW, halteresAfterRename.state)
        assertEquals(halteresReview.card.stability, halteresAfterRename.stability, 1e-6)

        // Delete exercises referencing "Step" then delete "Step" -> accessory card is ARCHIVED preserving review logs;
        // recreating "Step" rebinds to the new equipment id without losing FSRS state
        val stepEntity = requireNotNull(db.equipmentDao().getById(stepAccessory.sourceId!!))
        db.exerciseDao().getAll()
            .filter { it.equipmentId == stepEntity.id }
            .forEach { db.exerciseDao().delete(it) }
        db.equipmentDao().delete(stepEntity)
        currentEpochMs += 60_000L
        val afterDeleteSync = synchronizer.syncCatalogCards()
        assertTrue(afterDeleteSync.archivedCount >= 2) // both equipment and accessory cards archived
        val stepArchived = requireNotNull(academyRepository.getCardByStableKey("accessory:step"))
        assertEquals(AcademyCardStatus.ARCHIVED, stepArchived.status)
        assertEquals(1, academyRepository.getReviewLogsForCard(stepArchived.id).size)

        val recreatedStepId = catalogRepository.createEquipment("Step", EquipmentCategory.OTHER)
        currentEpochMs += 60_000L
        val afterRecreateSync = synchronizer.syncCatalogCards()
        assertEquals(1, afterRecreateSync.reboundCount)
        val stepRebound = requireNotNull(academyRepository.getCardByStableKey("accessory:step"))
        assertEquals(AcademyCardStatus.ACTIVE, stepRebound.status)
        assertEquals(recreatedStepId, stepRebound.sourceId)
        assertEquals(stepReview.card.stability, stepRebound.stability, 1e-6)
        assertEquals(1, academyRepository.getReviewLogsForCard(stepRebound.id).size)
    }
}
