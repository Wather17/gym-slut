package com.gymslut.app.feature.today

import androidx.annotation.StringRes
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.feature.gamification.GamificationTodayCardState
import com.gymslut.app.feature.health.HealthTodayCardState
import java.time.LocalDate

data class WeekDaySummary(
    val dayOfWeek: Int,
    val shortLabel: String,
    val isToday: Boolean,
    val workoutName: String?,
    val isSelected: Boolean = isToday
)

data class TodayUiState(
    val activePlan: TrainingPlanEntity? = null,
    val todayDayOfWeek: Int = 1,
    val selectedDayOfWeek: Int = todayDayOfWeek,
    val weekDays: List<WeekDaySummary> = emptyList(),
    val scheduledTemplate: WorkoutTemplateEntity? = null,
    val scheduledExercises: List<WorkoutExerciseDetail> = emptyList(),
    val allTemplates: List<WorkoutTemplateEntity> = emptyList(),
    val templateExerciseCounts: Map<Long, Int> = emptyMap(),
    val inProgressSession: WorkoutSessionEntity? = null,
    val bodyWeightSummary: String? = null,
    val waistSummary: String? = null,
    val bodyWeights: List<BodyWeightEntity> = emptyList(),
    val waistMeasurements: List<WaistMeasurementEntity> = emptyList(),
    val effectiveToday: LocalDate? = null,
    val academyDueCount: Int = 0,
    val gamificationEnabled: Boolean = true,
    val gamificationCardState: GamificationTodayCardState? = null,
    val healthCardState: HealthTodayCardState? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null
) {
    val isPreviewingOtherDay: Boolean
        get() = selectedDayOfWeek != todayDayOfWeek
}
