package com.gymslut.app.core.media

import androidx.annotation.DrawableRes
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import java.io.File

/**
 * Fonte visual resolvida em camadas para aparelhos e exercícios.
 */
sealed interface ResolvedCatalogImage {
    val isRealOrEmbedded: Boolean
        get() = this is LocalFile || this is EmbeddedDrawable

    val isInheritedFromEquipment: Boolean
        get() = when (this) {
            is LocalFile -> inherited
            is EmbeddedDrawable -> inherited
            else -> false
        }

    data class LocalFile(
        val file: File,
        val inherited: Boolean = false
    ) : ResolvedCatalogImage

    data class EmbeddedDrawable(
        @DrawableRes val resId: Int,
        val inherited: Boolean = false
    ) : ResolvedCatalogImage

    data class EquipmentPlaceholder(
        val category: EquipmentCategory
    ) : ResolvedCatalogImage

    data class MusclePlaceholder(
        val muscle: MuscleGroup
    ) : ResolvedCatalogImage
}

/**
 * Resolvedor determinístico de mídia em camadas com fallback silencioso.
 */
object CatalogImageResolver {

    fun resolveEquipment(
        equipment: EquipmentEntity,
        fileResolver: (String?) -> File?
    ): ResolvedCatalogImage {
        return resolveEquipment(
            customImagePath = equipment.customImagePath,
            defaultImageKey = equipment.defaultImageKey,
            category = equipment.category,
            fileResolver = fileResolver
        )
    }

    fun resolveEquipment(
        customImagePath: String?,
        defaultImageKey: String?,
        category: EquipmentCategory,
        fileResolver: (String?) -> File?
    ): ResolvedCatalogImage {
        fileResolver(customImagePath)?.let { file ->
            return ResolvedCatalogImage.LocalFile(file = file, inherited = false)
        }
        CatalogAssetRegistry.resolveDrawableRes(defaultImageKey)?.let { resId ->
            return ResolvedCatalogImage.EmbeddedDrawable(resId = resId, inherited = false)
        }
        return ResolvedCatalogImage.EquipmentPlaceholder(category)
    }

    fun resolveExercise(
        item: ExerciseWithEquipment,
        fileResolver: (String?) -> File?
    ): ResolvedCatalogImage {
        return resolveExercise(
            exerciseCustomPath = item.exercise.customImagePath,
            exerciseDefaultKey = item.exercise.defaultImageKey,
            equipmentCustomPath = item.equipmentCustomImagePath,
            equipmentDefaultKey = item.equipmentDefaultImageKey,
            primaryMuscle = item.exercise.primaryMuscle,
            fileResolver = fileResolver
        )
    }

    fun resolveExercise(
        exerciseCustomPath: String?,
        exerciseDefaultKey: String?,
        equipmentCustomPath: String?,
        equipmentDefaultKey: String?,
        primaryMuscle: MuscleGroup?,
        fileResolver: (String?) -> File?
    ): ResolvedCatalogImage {
        resolveExerciseOwnOrNull(exerciseCustomPath, exerciseDefaultKey, fileResolver)?.let {
            return it
        }
        resolveInheritedEquipmentOrNull(equipmentCustomPath, equipmentDefaultKey, fileResolver)?.let {
            return it
        }
        return ResolvedCatalogImage.MusclePlaceholder(primaryMuscle ?: MuscleGroup.FULL_BODY)
    }

    fun resolveExerciseOwnOrNull(
        exerciseCustomPath: String?,
        exerciseDefaultKey: String?,
        fileResolver: (String?) -> File?
    ): ResolvedCatalogImage? {
        fileResolver(exerciseCustomPath)?.let { file ->
            return ResolvedCatalogImage.LocalFile(file = file, inherited = false)
        }
        CatalogAssetRegistry.resolveDrawableRes(exerciseDefaultKey)?.let { resId ->
            return ResolvedCatalogImage.EmbeddedDrawable(resId = resId, inherited = false)
        }
        return null
    }

    fun resolveInheritedEquipmentOrNull(
        equipmentCustomPath: String?,
        equipmentDefaultKey: String?,
        fileResolver: (String?) -> File?
    ): ResolvedCatalogImage? {
        fileResolver(equipmentCustomPath)?.let { file ->
            return ResolvedCatalogImage.LocalFile(file = file, inherited = true)
        }
        CatalogAssetRegistry.resolveDrawableRes(equipmentDefaultKey)?.let { resId ->
            return ResolvedCatalogImage.EmbeddedDrawable(resId = resId, inherited = true)
        }
        return null
    }
}
