package com.gymslut.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.media.CatalogAssetRegistry
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CatalogSeedDataTest {

    @Test
    fun allDefaultExercisesHaveValidCuratedYouTubeUrls() {
        assertTrue(CatalogSeedData.defaultExercises.isNotEmpty())
        CatalogSeedData.defaultExercises.forEach { seed ->
            assertNotNull("Exercício sem youtubeUrl: ${seed.name}", seed.youtubeUrl)
            val result = YouTubeLinkHelper.normalizeAndValidateUrl(seed.youtubeUrl)
            assertTrue("URL inválida em ${seed.name}: ${seed.youtubeUrl}", result.isSuccess)
            assertEquals(seed.youtubeUrl, result.getOrNull())
        }
    }

    @Test
    fun seedIfNeeded_backfillsMissingYouTubeUrlsWithoutOverwritingCustomOrDeletedItems() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val eqId = db.equipmentDao().insert(
                EquipmentEntity(name = "Supino Reto", category = EquipmentCategory.BENCH_RACK, isCustom = false)
            )
            val poliaId = db.equipmentDao().insert(
                EquipmentEntity(name = "Polia Alta", category = EquipmentCategory.CABLE, isCustom = false)
            )

            // Exercício padrão antigo com youtubeUrl = null -> deve receber backfill
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Supino Reto com Barra",
                    primaryMuscle = MuscleGroup.CHEST,
                    secondaryMuscle = MuscleGroup.TRICEPS,
                    equipmentId = eqId,
                    isCustom = false,
                    youtubeUrl = null
                )
            )
            // Exercício padrão antigo com link personalizado pelo usuário -> deve preservar
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Puxada Frontal Aberta",
                    primaryMuscle = MuscleGroup.BACK,
                    secondaryMuscle = MuscleGroup.BICEPS,
                    equipmentId = poliaId,
                    isCustom = false,
                    youtubeUrl = "https://youtu.be/userCustom123"
                )
            )
            // Exercício customizado sem link -> não deve receber backfill
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Exercício Customizado",
                    primaryMuscle = MuscleGroup.CHEST,
                    equipmentId = eqId,
                    isCustom = true,
                    youtubeUrl = null
                )
            )
            // Nota: "Puxada Triângulo" (introducedInVersion = 1) foi propositalmente omitido (simula exclusão do usuário)

            CatalogSeedData.seedIfNeeded(
                equipmentDao = db.equipmentDao(),
                exerciseDao = db.exerciseDao(),
                fromVersion = 3
            )

            val allExercises = db.exerciseDao().getAll()
            val supino = allExercises.first { it.name == "Supino Reto com Barra" }
            assertNotNull(supino.youtubeUrl)

            val puxada = allExercises.first { it.name == "Puxada Frontal Aberta" }
            assertEquals("https://youtu.be/userCustom123", puxada.youtubeUrl)

            val custom = allExercises.first { it.name == "Exercício Customizado" }
            assertNull(custom.youtubeUrl)

            assertTrue(allExercises.none { it.name == "Puxada Triângulo" })
        } finally {
            db.close()
        }
    }

    @Test
    fun defaultExercises_classifyTrackingTypesAndIncludeNewBodyweightAndCardioSeeds() {
        val byName = CatalogSeedData.defaultExercises.associateBy { it.name }
        assertEquals(ExerciseTrackingType.BODYWEIGHT_REPS, byName.getValue("Flexão de Braço").trackingType)
        assertEquals(ExerciseTrackingType.DURATION, byName.getValue("Prancha Isométrica").trackingType)
        assertEquals(ExerciseTrackingType.CARDIO_TIME_DISTANCE, byName.getValue("Caminhada / Trote na Esteira").trackingType)

        listOf(
            "Agachamento Livre (Peso Corporal)" to ExerciseTrackingType.BODYWEIGHT_REPS,
            "Afundo (Peso Corporal)" to ExerciseTrackingType.BODYWEIGHT_REPS,
            "Elevação Pélvica no Solo" to ExerciseTrackingType.BODYWEIGHT_REPS,
            "Panturrilha em Pé (Peso Corporal)" to ExerciseTrackingType.BODYWEIGHT_REPS,
            "Flexão Inclinada" to ExerciseTrackingType.BODYWEIGHT_REPS,
            "Polichinelo" to ExerciseTrackingType.BODYWEIGHT_REPS,
            "Corrida / Caminhada ao Ar Livre" to ExerciseTrackingType.CARDIO_TIME_DISTANCE
        ).forEach { (name, expectedType) ->
            val seed = byName[name]
            assertNotNull("Exercício v5 ausente: $name", seed)
            assertEquals(5, seed!!.introducedInVersion)
            assertEquals(expectedType, seed.trackingType)
        }
    }

    @Test
    fun seedIfNeeded_backfillsTrackingTypeWithoutOverwritingCustomOrDeletedItems() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val bwEqId = db.equipmentDao().insert(
                EquipmentEntity(name = "Peso Corporal", category = EquipmentCategory.BODYWEIGHT, isCustom = false)
            )
            // Exercício padrão antigo com WEIGHT_REPS (default da migração 6->7) -> deve receber backfill para BODYWEIGHT_REPS
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Flexão de Braço",
                    primaryMuscle = MuscleGroup.CHEST,
                    secondaryMuscle = MuscleGroup.TRICEPS,
                    equipmentId = bwEqId,
                    isCustom = false,
                    trackingType = ExerciseTrackingType.WEIGHT_REPS
                )
            )
            // Exercício customizado -> deve preservar WEIGHT_REPS
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Flexão Customizada",
                    primaryMuscle = MuscleGroup.CHEST,
                    equipmentId = bwEqId,
                    isCustom = true,
                    trackingType = ExerciseTrackingType.WEIGHT_REPS
                )
            )

            CatalogSeedData.seedIfNeeded(
                equipmentDao = db.equipmentDao(),
                exerciseDao = db.exerciseDao(),
                fromVersion = 4
            )

            val allExercises = db.exerciseDao().getAll()
            assertEquals(ExerciseTrackingType.BODYWEIGHT_REPS, allExercises.first { it.name == "Flexão de Braço" }.trackingType)
            assertEquals(ExerciseTrackingType.WEIGHT_REPS, allExercises.first { it.name == "Flexão Customizada" }.trackingType)
            assertTrue(allExercises.any { it.name == "Agachamento Livre (Peso Corporal)" })
        } finally {
            db.close()
        }
    }

    @Test
    fun seedIfNeeded_upgradesV5ToV6ReplacingDeprecatedWrongUrlsWhilePreservingUserEdits() = runTest {
        val expectedCorrectedUrls = mapOf(
            "Pullover com Halter" to "https://www.youtube.com/watch?v=UicU0kXYKTI",
            "Face Pull na Polia" to "https://www.youtube.com/watch?v=Wv8mD-TahHA",
            "Encolhimento com Halteres" to "https://www.youtube.com/watch?v=RhGjwIUe16E",
            "Agachamento Pêndulo" to "https://www.youtube.com/watch?v=PMEuhRzu28M",
            "Stiff com Barra" to "https://www.youtube.com/watch?v=u1E3_u2gJYE",
            "Elevação de Pernas Suspenso" to "https://www.youtube.com/watch?v=d9kN1MePflw",
            "Polichinelo" to "https://www.youtube.com/watch?v=S2uqQ9zHZMc"
        )
        expectedCorrectedUrls.forEach { (name, expectedUrl) ->
            val seed = CatalogSeedData.defaultExercises.first { it.name == name }
            assertEquals(expectedUrl, seed.youtubeUrl)
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val halteresId = db.equipmentDao().insert(
                EquipmentEntity(name = "Halteres", category = EquipmentCategory.FREE_WEIGHT, isCustom = false)
            )
            val barraId = db.equipmentDao().insert(
                EquipmentEntity(name = "Barra Reta", category = EquipmentCategory.FREE_WEIGHT, isCustom = false)
            )

            // Banco já na v5 com URL errada antiga -> deve atualizar para URL correta na v6
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Stiff com Barra",
                    primaryMuscle = MuscleGroup.HAMSTRINGS,
                    secondaryMuscle = MuscleGroup.GLUTES,
                    equipmentId = barraId,
                    isCustom = false,
                    youtubeUrl = "https://www.youtube.com/watch?v=thg6cGXSlvY"
                )
            )
            // Banco na v5 onde usuário editou manualmente a URL -> deve preservar
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Pullover com Halter",
                    primaryMuscle = MuscleGroup.BACK,
                    secondaryMuscle = MuscleGroup.CHEST,
                    equipmentId = halteresId,
                    isCustom = false,
                    youtubeUrl = "https://www.youtube.com/watch?v=customUser123"
                )
            )

            CatalogSeedData.seedIfNeeded(
                equipmentDao = db.equipmentDao(),
                exerciseDao = db.exerciseDao(),
                fromVersion = 5
            )

            val all = db.exerciseDao().getAll()
            assertEquals(
                "https://www.youtube.com/watch?v=u1E3_u2gJYE",
                all.first { it.name == "Stiff com Barra" }.youtubeUrl
            )
            assertEquals(
                "https://www.youtube.com/watch?v=customUser123",
                all.first { it.name == "Pullover com Halter" }.youtubeUrl
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun pilotEmbeddedAssets_resolveInRegistryAndBackfillWithoutOverwritingCustomOrDeletedItems() = runTest {
        assertEquals(8, CatalogSeedData.SEED_VERSION)

        val equipmentWithKeys = CatalogSeedData.defaultEquipment.filter { it.defaultImageKey != null }
        val exercisesWithKeys = CatalogSeedData.defaultExercises.filter { it.defaultImageKey != null }
        assertEquals(33, equipmentWithKeys.size)
        assertEquals(4, exercisesWithKeys.size)

        (equipmentWithKeys.mapNotNull { it.defaultImageKey } +
            exercisesWithKeys.mapNotNull { it.defaultImageKey }).forEach { key ->
            assertNotNull(
                "Chave defaultImageKey não registrada em CatalogAssetRegistry: $key",
                CatalogAssetRegistry.resolveDrawableRes(key)
            )
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val legPressId = db.equipmentDao().insert(
                EquipmentEntity(
                    name = "Leg Press 45°",
                    category = EquipmentCategory.MACHINE,
                    isCustom = false,
                    defaultImageKey = null,
                    customImagePath = "equipment/user_custom_leg_press.jpg"
                )
            )
            // Mesa Flexora aparelho propositalmente omitido (simula exclusão do usuário)

            val poliaId = db.equipmentDao().insert(
                EquipmentEntity(
                    name = "Polia Regulável",
                    category = EquipmentCategory.CABLE,
                    isCustom = false,
                    defaultImageKey = null,
                    customImagePath = null
                )
            )
            // Exercício padrão com defaultImageKey = null e customImagePath -> recebe key e preserva foto própria
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Leg Press 45°",
                    primaryMuscle = MuscleGroup.QUADS,
                    secondaryMuscle = MuscleGroup.GLUTES,
                    equipmentId = legPressId,
                    isCustom = false,
                    defaultImageKey = null,
                    customImagePath = "exercises/user_photo.jpg"
                )
            )
            // Exercício customizado com mesmo nome -> não deve receber backfill
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Face Pull na Polia",
                    primaryMuscle = MuscleGroup.SHOULDERS,
                    equipmentId = poliaId,
                    isCustom = true,
                    defaultImageKey = null
                )
            )

            CatalogSeedData.seedIfNeeded(
                equipmentDao = db.equipmentDao(),
                exerciseDao = db.exerciseDao(),
                fromVersion = 6
            )

            val equipment = db.equipmentDao().getAll()
            val legPressEq = equipment.first { it.name == "Leg Press 45°" }
            assertEquals("eq_leg_press_45", legPressEq.defaultImageKey)
            assertEquals("equipment/user_custom_leg_press.jpg", legPressEq.customImagePath)

            val poliaEq = equipment.first { it.name == "Polia Regulável" }
            assertEquals("eq_polia_regulavel", poliaEq.defaultImageKey)

            assertTrue(equipment.none { it.name == "Mesa Flexora" })

            val exercises = db.exerciseDao().getAll()
            val legPressEx = exercises.first { it.name == "Leg Press 45°" }
            assertEquals("ex_leg_press_45", legPressEx.defaultImageKey)
            assertEquals("exercises/user_photo.jpg", legPressEx.customImagePath)

            val customFacePull = exercises.first { it.name == "Face Pull na Polia" }
            assertNull(customFacePull.defaultImageKey)
        } finally {
            db.close()
        }
    }
}
