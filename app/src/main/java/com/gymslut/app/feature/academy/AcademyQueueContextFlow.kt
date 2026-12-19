package com.gymslut.app.feature.academy

import com.gymslut.app.core.academy.AcademyNextWorkoutContext
import com.gymslut.app.core.academy.AcademyQueueBuilder
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.repository.PlanRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal data class ActivePlanScheduleSnapshot(
    val plan: TrainingPlanEntity? = null,
    val templates: List<WorkoutTemplateEntity> = emptyList(),
    val schedule: List<WeeklyScheduleEntity> = emptyList(),
    val exercisesByTemplateId: Map<Long, List<WorkoutExerciseDetail>> = emptyMap()
) {
    fun resolveNextWorkout(
        todayDayOfWeek: Int,
        exercisesById: Map<Long, ExerciseWithEquipment>
    ): AcademyNextWorkoutContext = AcademyQueueBuilder.resolveNextWorkoutContext(
        todayDayOfWeek = todayDayOfWeek,
        schedule = schedule,
        templates = templates,
        exercisesByTemplateId = exercisesByTemplateId,
        exercisesById = exercisesById
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeActivePlanScheduleSnapshot(
    planRepository: PlanRepository
): Flow<ActivePlanScheduleSnapshot> =
    planRepository.observeActivePlan().flatMapLatest { activePlan ->
        if (activePlan == null) {
            flowOf(ActivePlanScheduleSnapshot())
        } else {
            combine(
                planRepository.observeTemplatesForPlan(activePlan.id),
                planRepository.observeScheduleForPlan(activePlan.id)
            ) { templates, schedule ->
                templates to schedule
            }.flatMapLatest { (templates, schedule) ->
                if (templates.isEmpty()) {
                    flowOf(
                        ActivePlanScheduleSnapshot(
                            plan = activePlan,
                            templates = emptyList(),
                            schedule = schedule,
                            exercisesByTemplateId = emptyMap()
                        )
                    )
                } else {
                    combine(
                        templates.map { template ->
                            planRepository.observeWorkoutExercises(template.id)
                                .map { details -> template.id to details }
                        }
                    ) { pairs ->
                        ActivePlanScheduleSnapshot(
                            plan = activePlan,
                            templates = templates,
                            schedule = schedule,
                            exercisesByTemplateId = pairs.toMap()
                        )
                    }
                }
            }
        }
    }
