package com.gymslut.app.feature.workout

import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.core.workout.WorkoutSetProgressionEvaluator
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.feature.catalog.ExerciseReferenceUiData
import com.gymslut.app.feature.catalog.snapshotReferenceUiData

data class ActiveExerciseGroup(
    val exerciseOrderIndex: Int,
    val exerciseId: Long?,
    val exerciseName: String,
    val equipmentName: String,
    val restSeconds: Int,
    val trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
    val existsInTemplate: Boolean = false,
    val sets: List<SessionSetEntity>,
    val referenceData: ExerciseReferenceUiData = snapshotReferenceUiData(exerciseName, equipmentName),
    val progressionBySetId: Map<Long, WorkoutSetProgressionEvaluator.SetProgression> = emptyMap(),
    val targetSets: Int = sets.size,
    val targetReps: Int = 10,
    val targetRepsMin: Int? = null,
    val targetDurationSeconds: Int? = null,
    val progressionSuggestion: ProgressionSuggestionEngine.Suggestion? = null,
    val previousSessionSets: List<ExerciseHistoryRow> = emptyList(),
    val customLoadIncrementKg: Double? = null
) {
    val hasCompletedSets: Boolean get() = sets.any { it.completed }
    val completedSetsCount: Int get() = sets.count { it.completed }
    val hasDiscomfort: Boolean get() = sets.any { it.hasDiscomfort }
}

data class ActiveWorkoutUiState(
    val session: WorkoutSessionEntity? = null,
    val exerciseGroups: List<ActiveExerciseGroup> = emptyList(),
    val catalogExercises: List<ExerciseWithEquipment> = emptyList(),
    val pickerSearchQuery: String = "",
    val pickerMuscleFilter: MuscleGroup? = null,
    val workoutPreferences: WorkoutPreferences = WorkoutPreferences()
) {
    val totalSetsCount: Int get() = exerciseGroups.sumOf { it.sets.size }
    val completedSetsCount: Int get() = exerciseGroups.sumOf { group -> group.sets.count { it.completed } }
    val canDeleteExercise: Boolean get() = exerciseGroups.size > 1
}
