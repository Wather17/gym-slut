package com.gymslut.app.feature.catalog

import androidx.annotation.StringRes
import com.gymslut.app.R
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment

enum class CatalogTab(val labelPtBr: String, @StringRes val labelRes: Int) {
    EXERCISES("Exercícios", R.string.catalog_tab_exercises), // i18n-ignore: legacy labelPtBr property
    EQUIPMENT("Aparelhos", R.string.catalog_tab_equipment)
}

data class CatalogUiState(
    val activeTab: CatalogTab = CatalogTab.EXERCISES,
    val searchQuery: String = "",
    val selectedMuscle: MuscleGroup? = null,
    val selectedEquipmentId: Long? = null,
    val selectedCategory: EquipmentCategory? = null,
    val exercises: List<ExerciseWithEquipment> = emptyList(),
    val allExercises: List<ExerciseWithEquipment> = emptyList(),
    val allEquipment: List<EquipmentEntity> = emptyList(),
    val filteredEquipment: List<EquipmentEntity> = emptyList(),
    val academyDueCount: Int = 0,
    val feedbackMessage: String? = null,
    val formError: String? = null
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() || activeFilterCount > 0

    val activeFilterCount: Int
        get() = when (activeTab) {
            CatalogTab.EXERCISES -> listOfNotNull(selectedMuscle, selectedEquipmentId).size
            CatalogTab.EQUIPMENT -> if (selectedCategory != null) 1 else 0
        }
}
