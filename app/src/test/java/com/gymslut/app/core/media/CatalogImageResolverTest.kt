package com.gymslut.app.core.media

import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogImageResolverTest {

    @Test
    fun resolveEquipment_prefersCustomFileThenPlaceholder() {
        val fakeFile = File("/tmp/fake_eq.jpg")
        val eqWithCustom = EquipmentEntity(
            id = 1L,
            name = "Leg Press",
            category = EquipmentCategory.MACHINE,
            customImagePath = "equipment/leg.jpg"
        )

        val resolvedCustom = CatalogImageResolver.resolveEquipment(eqWithCustom) { path ->
            if (path == "equipment/leg.jpg") fakeFile else null
        }
        assertEquals(ResolvedCatalogImage.LocalFile(fakeFile, inherited = false), resolvedCustom)

        // Arquivo ausente no disco faz fallback silencioso para placeholder da categoria
        val resolvedMissing = CatalogImageResolver.resolveEquipment(eqWithCustom) { null }
        assertEquals(
            ResolvedCatalogImage.EquipmentPlaceholder(EquipmentCategory.MACHINE),
            resolvedMissing
        )
    }

    @Test
    fun resolveExercise_followsHierarchyOwnThenInheritedEquipmentThenMusclePlaceholder() {
        val exFile = File("/tmp/ex.jpg")
        val eqFile = File("/tmp/eq.jpg")

        val itemWithBoth = ExerciseWithEquipment(
            exercise = ExerciseEntity(
                id = 10L,
                name = "Supino Máquina",
                primaryMuscle = MuscleGroup.CHEST,
                equipmentId = 1L,
                customImagePath = "exercises/supino.jpg"
            ),
            equipmentName = "Supino Máquina",
            equipmentCategory = EquipmentCategory.MACHINE,
            equipmentCustomImagePath = "equipment/supino_eq.jpg"
        )

        // 1. Foto própria do exercício tem prioridade máxima
        val own = CatalogImageResolver.resolveExercise(itemWithBoth) { path ->
            when (path) {
                "exercises/supino.jpg" -> exFile
                "equipment/supino_eq.jpg" -> eqFile
                else -> null
            }
        }
        assertTrue(own is ResolvedCatalogImage.LocalFile)
        assertFalse(own.isInheritedFromEquipment)
        assertEquals(exFile, (own as ResolvedCatalogImage.LocalFile).file)

        // 2. Sem foto do exercício no disco, herda foto do aparelho
        val inherited = CatalogImageResolver.resolveExercise(itemWithBoth) { path ->
            if (path == "equipment/supino_eq.jpg") eqFile else null
        }
        assertTrue(inherited is ResolvedCatalogImage.LocalFile)
        assertTrue(inherited.isInheritedFromEquipment)
        assertEquals(eqFile, (inherited as ResolvedCatalogImage.LocalFile).file)

        // 3. Sem nenhuma foto, faz fallback para placeholder do músculo principal
        val placeholder = CatalogImageResolver.resolveExercise(itemWithBoth) { null }
        assertEquals(ResolvedCatalogImage.MusclePlaceholder(MuscleGroup.CHEST), placeholder)
    }
}
