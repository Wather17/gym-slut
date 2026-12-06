package com.gymslut.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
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
}
