package com.gymslut.app.data.repository

import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.FoodDao
import com.gymslut.app.data.local.dao.MealPlanDao
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.model.normalizePtBrUniqueKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class MealOptionItemDraft(
    val foodItemId: Long,
    val quantity: Double,
    val unit: FoodUnit,
    val prepState: FoodPrepState
)

interface MealPlanRepository {
    fun observeAllPlans(): Flow<List<MealPlanEntity>>
    fun observeActivePlan(): Flow<MealPlanEntity?>
    fun observePlanById(planId: Long): Flow<MealPlanEntity?>
    fun observeSlotsForPlan(planId: Long): Flow<List<MealSlotEntity>>
    fun observeOptionsForPlan(planId: Long): Flow<List<MealOptionEntity>>
    fun observeItemsForPlan(planId: Long): Flow<List<MealOptionItemEntity>>
    fun observeDaySchedulesForPlan(planId: Long): Flow<List<MealDayScheduleEntity>> =
        kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeMetabolicProfile(): Flow<MetabolicProfileEntity?> =
        kotlinx.coroutines.flow.flowOf(null)
    suspend fun saveMetabolicProfile(profile: MetabolicProfileEntity): Unit =
        error("Perfil metabólico não suportado por este repositório.")
    suspend fun updateNutritionTargets(
        planId: Long,
        targetKcal: Double?,
        targetProteinGrams: Double?,
        targetCarbsGrams: Double?,
        targetFatGrams: Double?
    ): Unit = error("Metas nutricionais não suportadas por este repositório.")

    suspend fun getPlanById(planId: Long): MealPlanEntity?
    suspend fun getSlotById(slotId: Long): MealSlotEntity?
    suspend fun getSlotsForPlan(planId: Long): List<MealSlotEntity>
    suspend fun getOptionsForSlot(slotId: Long): List<MealOptionEntity> =
        error("Leitura de combinações não suportada por este repositório.")
    suspend fun getDaySchedulesForPlan(planId: Long): List<MealDayScheduleEntity> = emptyList()
    fun observeAllMealCheckIns(): Flow<List<MealCheckInEntity>> = flowOf(emptyList())
    fun observeMealCheckIns(
        planId: Long,
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<MealCheckInEntity>> = flowOf(emptyList())
    suspend fun saveMealCheckIn(checkIn: MealCheckInEntity): Unit =
        error("Check-ins alimentares não suportados por este repositório.")
    suspend fun deleteMealCheckIn(dateEpochDay: Long, mealSlotId: Long): Unit = Unit
    suspend fun getOptionById(optionId: Long): MealOptionEntity?
    suspend fun getItemsForOption(optionId: Long): List<MealOptionItemEntity>
    suspend fun assignOptionToDay(slotId: Long, dayOfWeek: Int, optionId: Long?): Unit =
        error("Cardápio semanal não suportado por este repositório.")
    suspend fun autoDistributeSlotOptions(slotId: Long): Unit =
        error("Cardápio semanal não suportado por este repositório.")

    suspend fun createPlan(
        name: String,
        notes: String = "",
        activate: Boolean = false,
        createdAtEpochMs: Long = System.currentTimeMillis()
    ): Long

    suspend fun updatePlan(planId: Long, name: String, notes: String)
    suspend fun activatePlan(planId: Long)
    suspend fun deletePlan(planId: Long)

    suspend fun addSlot(mealPlanId: Long, mealType: MealType, label: String): Long
    suspend fun deleteSlot(slotId: Long)

    suspend fun saveOption(
        optionId: Long?,
        mealSlotId: Long,
        name: String,
        occurrencesPerWeek: Int,
        prepTimeMinutes: Int?,
        practicalityLevel: MealPracticality?,
        yieldServings: Double?,
        notes: String,
        items: List<MealOptionItemDraft>
    ): Long

    suspend fun updateOptionOccurrences(optionId: Long, occurrencesPerWeek: Int)
    suspend fun swapOptionOccurrences(fromOptionId: Long, toOptionId: Long, count: Int = 1)
    suspend fun duplicateOptionToSlot(sourceOptionId: Long, targetSlotId: Long, newName: String? = null): Long
    suspend fun replaceOptionItem(
        optionId: Long,
        itemId: Long,
        newFoodId: Long,
        newQuantity: Double,
        newUnit: FoodUnit,
        newPrepState: FoodPrepState
    )

    suspend fun duplicateOptionWithReplacedItem(
        sourceOptionId: Long,
        itemId: Long,
        newFoodId: Long,
        newQuantity: Double,
        newUnit: FoodUnit,
        newPrepState: FoodPrepState,
        newName: String? = null
    ): Long

    suspend fun deleteOption(optionId: Long)

    suspend fun importMealPlanTransactional(
        preview: MealPlanImportPreview,
        activate: Boolean,
        createdAtEpochMs: Long = System.currentTimeMillis()
    ): Long
}

@Singleton
class RoomMealPlanRepository @Inject constructor(
    private val mealPlanDao: MealPlanDao,
    private val foodDao: FoodDao,
    private val transactionRunner: DatabaseTransactionRunner
) : MealPlanRepository {

    override fun observeAllPlans(): Flow<List<MealPlanEntity>> = mealPlanDao.observeAllPlans()
    override fun observeActivePlan(): Flow<MealPlanEntity?> = mealPlanDao.observeActivePlan()
    override fun observePlanById(planId: Long): Flow<MealPlanEntity?> = mealPlanDao.observePlanById(planId)
    override fun observeSlotsForPlan(planId: Long): Flow<List<MealSlotEntity>> = mealPlanDao.observeSlotsForPlan(planId)
    override fun observeOptionsForPlan(planId: Long): Flow<List<MealOptionEntity>> = mealPlanDao.observeOptionsForPlan(planId)
    override fun observeItemsForPlan(planId: Long): Flow<List<MealOptionItemEntity>> = mealPlanDao.observeItemsForPlan(planId)
    override fun observeDaySchedulesForPlan(planId: Long): Flow<List<MealDayScheduleEntity>> =
        mealPlanDao.observeDaySchedulesForPlan(planId)
    override fun observeMetabolicProfile(): Flow<MetabolicProfileEntity?> =
        mealPlanDao.observeMetabolicProfile()

    override suspend fun saveMetabolicProfile(profile: MetabolicProfileEntity) {
        require(profile.id == MetabolicProfileEntity.SINGLETON_ID) {
            "O perfil metabólico deve usar o identificador único 1."
        }
        require(profile.ageYears in 14..100) { "A idade deve estar entre 14 e 100 anos." }
        require(profile.heightCm in 100..250) { "A altura deve estar entre 100 e 250 cm." }
        require(profile.updatedAtEpochMs >= 0L) { "Data de atualização do perfil inválida." }
        mealPlanDao.upsertMetabolicProfile(profile)
    }

    override suspend fun updateNutritionTargets(
        planId: Long,
        targetKcal: Double?,
        targetProteinGrams: Double?,
        targetCarbsGrams: Double?,
        targetFatGrams: Double?
    ) {
        listOfNotNull(targetKcal, targetProteinGrams, targetCarbsGrams, targetFatGrams).forEach { target ->
            require(target.isFinite() && target >= 0.0) {
                "As metas nutricionais devem ser números válidos maiores ou iguais a zero."
            }
        }
        require(mealPlanDao.getPlanById(planId) != null) { "Plano alimentar não encontrado." }
        mealPlanDao.updatePlanTargets(planId, targetKcal, targetProteinGrams, targetCarbsGrams, targetFatGrams)
    }

    override suspend fun getPlanById(planId: Long): MealPlanEntity? = mealPlanDao.getPlanById(planId)
    override suspend fun getSlotById(slotId: Long): MealSlotEntity? = mealPlanDao.getSlotById(slotId)
    override suspend fun getSlotsForPlan(planId: Long): List<MealSlotEntity> = mealPlanDao.getSlotsForPlan(planId)
    override suspend fun getOptionsForSlot(slotId: Long): List<MealOptionEntity> =
        mealPlanDao.getOptionsForSlot(slotId)
    override suspend fun getDaySchedulesForPlan(planId: Long): List<MealDayScheduleEntity> =
        mealPlanDao.getDaySchedulesForPlan(planId)
    override fun observeAllMealCheckIns(): Flow<List<MealCheckInEntity>> =
        mealPlanDao.observeAllMealCheckIns()

    override fun observeMealCheckIns(
        planId: Long,
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<MealCheckInEntity>> =
        mealPlanDao.observeMealCheckIns(planId, startEpochDay, endEpochDay)

    override suspend fun saveMealCheckIn(checkIn: MealCheckInEntity) {
        require(checkIn.updatedAtEpochMs >= 0L) { "Data de atualização do check-in inválida." }
        val date = try {
            LocalDate.ofEpochDay(checkIn.dateEpochDay)
        } catch (_: Exception) {
            throw IllegalArgumentException("Data do check-in inválida.")
        }
        transactionRunner.runInTransaction {
            require(mealPlanDao.getPlanById(checkIn.mealPlanId) != null) {
                "Plano alimentar do check-in não encontrado."
            }
            val slot = mealPlanDao.getSlotById(checkIn.mealSlotId)
                ?: throw IllegalArgumentException("Refeição do check-in não encontrada.")
            require(slot.mealPlanId == checkIn.mealPlanId) {
                "A refeição não pertence ao plano do check-in."
            }
            val scheduledOptionId = mealPlanDao.getDaySchedulesForSlot(slot.id)
                .firstOrNull { it.dayOfWeek == date.dayOfWeek.value }
                ?.mealOptionId
            when (checkIn.status) {
                MealCheckInStatus.FOLLOWED_PLAN -> {
                    val selectedOptionId = checkIn.followedOptionId
                        ?: throw IllegalArgumentException("Combinação programada do check-in não encontrada.")
                    val selectedOption = mealPlanDao.getOptionById(selectedOptionId)
                        ?: throw IllegalArgumentException("Combinação do check-in não encontrada.")
                    require(selectedOption.mealSlotId == slot.id) {
                        "A combinação seguida não pertence a esta refeição."
                    }
                    require(selectedOptionId == scheduledOptionId) {
                        "O check-in Segui deve registrar a combinação programada para este dia."
                    }
                }
                MealCheckInStatus.SWAPPED_OPTION -> {
                    val selectedOptionId = checkIn.followedOptionId
                        ?: throw IllegalArgumentException("Selecione a combinação que substituiu a programada.")
                    val selectedOption = mealPlanDao.getOptionById(selectedOptionId)
                        ?: throw IllegalArgumentException("Combinação do check-in não encontrada.")
                    require(selectedOption.mealSlotId == slot.id) {
                        "A combinação substituta não pertence a esta refeição."
                    }
                    require(scheduledOptionId != null && selectedOptionId != scheduledOptionId) {
                        "Escolha uma combinação diferente da programada."
                    }
                }
                MealCheckInStatus.OFF_PLAN -> require(checkIn.followedOptionId == null) {
                    "Check-ins Fora do plano não podem referenciar uma combinação."
                }
            }
            val existing = mealPlanDao.getMealCheckIn(checkIn.dateEpochDay, slot.id)
            mealPlanDao.upsertMealCheckIn(checkIn.copy(id = existing?.id ?: 0L))
        }
    }

    override suspend fun deleteMealCheckIn(dateEpochDay: Long, mealSlotId: Long) {
        mealPlanDao.deleteMealCheckIn(dateEpochDay, mealSlotId)
    }
    override suspend fun getOptionById(optionId: Long): MealOptionEntity? = mealPlanDao.getOptionById(optionId)
    override suspend fun getItemsForOption(optionId: Long): List<MealOptionItemEntity> = mealPlanDao.getItemsForOption(optionId)

    override suspend fun assignOptionToDay(slotId: Long, dayOfWeek: Int, optionId: Long?) {
        require(dayOfWeek in 1..7)
        transactionRunner.runInTransaction {
            val slot = mealPlanDao.getSlotById(slotId) ?: error("Refeição não encontrada.")
            if (optionId != null) {
                val option = mealPlanDao.getOptionById(optionId) ?: error("Combinação não encontrada.")
                require(option.mealSlotId == slotId) { "A combinação não pertence a esta refeição." }
            }
            mealPlanDao.clearDaySchedule(slotId, dayOfWeek)
            mealPlanDao.upsertDaySchedule(
                MealDayScheduleEntity(
                    mealPlanId = slot.mealPlanId,
                    mealSlotId = slotId,
                    dayOfWeek = dayOfWeek,
                    mealOptionId = optionId
                )
            )
            syncSlotOccurrences(slotId)
        }
    }

    override suspend fun autoDistributeSlotOptions(slotId: Long) {
        transactionRunner.runInTransaction {
            val slot = mealPlanDao.getSlotById(slotId) ?: error("Refeição não encontrada.")
            val options = mealPlanDao.getOptionsForSlot(slotId)
            // Recreate deterministically: options in display order occupy their requested number of days.
            val schedules = mutableListOf<MealDayScheduleEntity>()
            var day = 1
            options.forEach { option ->
                repeat(option.occurrencesPerWeek.coerceIn(0, 7).coerceAtMost(7 - day + 1)) {
                    schedules += MealDayScheduleEntity(
                        mealPlanId = slot.mealPlanId,
                        mealSlotId = slotId,
                        dayOfWeek = day++,
                        mealOptionId = option.id
                    )
                }
            }
            // Ensure the slot now has a complete 7-day grid, including explicit free days.
            while (day <= 7) {
                schedules += MealDayScheduleEntity(
                    mealPlanId = slot.mealPlanId,
                    mealSlotId = slotId,
                    dayOfWeek = day++,
                    mealOptionId = null
                )
            }
            mealPlanDao.deleteDaySchedulesForSlot(slotId)
            mealPlanDao.insertDaySchedules(schedules)
            syncSlotOccurrences(slotId)
        }
    }

    private suspend fun syncSlotOccurrences(slotId: Long) {
        val counts = mealPlanDao.getDaySchedulesForSlot(slotId)
            .mapNotNull { it.mealOptionId }
            .groupingBy { it }.eachCount()
        mealPlanDao.getOptionsForSlot(slotId).forEach { option ->
            mealPlanDao.updateOption(option.copy(occurrencesPerWeek = counts[option.id] ?: 0))
        }
    }

    private suspend fun rebuildSlotSchedules(slotId: Long) {
        val slot = mealPlanDao.getSlotById(slotId) ?: return
        val options = mealPlanDao.getOptionsForSlot(slotId)
        require(options.sumOf { it.occurrencesPerWeek } <= 7) {
            "As combinações da refeição somam mais de 7 dias e não cabem no cardápio semanal."
        }
        val rows = mutableListOf<MealDayScheduleEntity>()
        var day = 1
        options.forEach { option ->
            repeat(option.occurrencesPerWeek.coerceAtLeast(0)) {
                rows += MealDayScheduleEntity(
                    mealPlanId = slot.mealPlanId,
                    mealSlotId = slotId,
                    dayOfWeek = day++,
                    mealOptionId = option.id
                )
            }
        }
        while (day <= 7) {
            rows += MealDayScheduleEntity(
                mealPlanId = slot.mealPlanId,
                mealSlotId = slotId,
                dayOfWeek = day++,
                mealOptionId = null
            )
        }
        mealPlanDao.deleteDaySchedulesForSlot(slotId)
        mealPlanDao.insertDaySchedules(rows)
    }

    override suspend fun createPlan(
        name: String,
        notes: String,
        activate: Boolean,
        createdAtEpochMs: Long
    ): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do plano alimentar." }
        return transactionRunner.runInTransaction {
            val existing = mealPlanDao.getAllPlans()
            val normalized = cleanName.normalizePtBrUniqueKey()
            if (existing.any { it.name.normalizePtBrUniqueKey() == normalized }) {
                throw DuplicateResourceException("Já existe um plano alimentar chamado \"$cleanName\".")
            }
            if (activate) {
                mealPlanDao.clearAllActiveFlags()
            }
            val planId = mealPlanDao.insertPlan(
                MealPlanEntity(
                    name = cleanName,
                    isActive = activate,
                    notes = notes.trim(),
                    createdAtEpochMs = createdAtEpochMs
                )
            )
            listOf(
                MealType.BREAKFAST to "Café da manhã",
                MealType.LUNCH to "Almoço",
                MealType.SNACK to "Lanche",
                MealType.DINNER to "Jantar"
            ).forEachIndexed { index, (type, label) ->
                mealPlanDao.insertSlot(
                    MealSlotEntity(
                        mealPlanId = planId,
                        mealType = type,
                        label = label,
                        orderIndex = index
                    )
                )
            }
            planId
        }
    }

    override suspend fun updatePlan(planId: Long, name: String, notes: String) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do plano alimentar." }
        transactionRunner.runInTransaction {
            val current = mealPlanDao.getPlanById(planId)
                ?: throw IllegalArgumentException("Plano alimentar não encontrado.")
            val normalized = cleanName.normalizePtBrUniqueKey()
            val existing = mealPlanDao.getAllPlans()
            if (existing.any { it.id != planId && it.name.normalizePtBrUniqueKey() == normalized }) {
                throw DuplicateResourceException("Já existe um plano alimentar chamado \"$cleanName\".")
            }
            mealPlanDao.updatePlan(current.copy(name = cleanName, notes = notes.trim()))
        }
    }

    override suspend fun activatePlan(planId: Long) {
        transactionRunner.runInTransaction {
            mealPlanDao.getPlanById(planId)
                ?: throw IllegalArgumentException("Plano alimentar não encontrado.")
            mealPlanDao.clearAllActiveFlags()
            mealPlanDao.markPlanActive(planId)
        }
    }

    override suspend fun deletePlan(planId: Long) {
        transactionRunner.runInTransaction {
            mealPlanDao.deletePlanById(planId)
        }
    }

    override suspend fun addSlot(mealPlanId: Long, mealType: MealType, label: String): Long {
        val cleanLabel = label.trim()
        require(cleanLabel.isNotEmpty()) { "Informe o nome da refeição." }
        return transactionRunner.runInTransaction {
            mealPlanDao.getPlanById(mealPlanId)
                ?: throw IllegalArgumentException("Plano alimentar não encontrado.")
            val nextOrder = (mealPlanDao.getSlotsForPlan(mealPlanId).maxOfOrNull { it.orderIndex } ?: -1) + 1
            mealPlanDao.insertSlot(
                MealSlotEntity(
                    mealPlanId = mealPlanId,
                    mealType = mealType,
                    label = cleanLabel,
                    orderIndex = nextOrder
                )
            )
        }
    }

    override suspend fun deleteSlot(slotId: Long) {
        transactionRunner.runInTransaction {
            mealPlanDao.deleteSlotById(slotId)
        }
    }

    override suspend fun saveOption(
        optionId: Long?,
        mealSlotId: Long,
        name: String,
        occurrencesPerWeek: Int,
        prepTimeMinutes: Int?,
        practicalityLevel: MealPracticality?,
        yieldServings: Double?,
        notes: String,
        items: List<MealOptionItemDraft>
    ): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome da combinação." }
        require(occurrencesPerWeek in 0..21) { "Ocorrências semanais devem estar entre 0 e 21." }
        if (prepTimeMinutes != null) {
            require(prepTimeMinutes >= 0) { "Tempo de preparo não pode ser negativo." }
        }
        if (yieldServings != null) {
            require(yieldServings.isFinite() && yieldServings > 0.0) {
                "Rendimento em porções deve ser maior que zero."
            }
        }
        require(items.isNotEmpty()) { "Adicione pelo menos um alimento à combinação." }
        items.forEach { draft ->
            require(draft.quantity.isFinite() && draft.quantity > 0.0) {
                "A quantidade de cada ingrediente deve ser maior que zero."
            }
        }

        return transactionRunner.runInTransaction {
            mealPlanDao.getSlotById(mealSlotId)
                ?: throw IllegalArgumentException("Refeição não encontrada.")
            items.forEach { draft ->
                foodDao.getById(draft.foodItemId)
                    ?: throw IllegalArgumentException("Alimento selecionado não encontrado no catálogo.")
            }

            val savedOptionId = if (optionId == null) {
                val nextOrder = (mealPlanDao.getOptionsForSlot(mealSlotId).maxOfOrNull { it.orderIndex } ?: -1) + 1
                mealPlanDao.insertOption(
                    MealOptionEntity(
                        mealSlotId = mealSlotId,
                        name = cleanName,
                        orderIndex = nextOrder,
                        occurrencesPerWeek = occurrencesPerWeek,
                        prepTimeMinutes = prepTimeMinutes,
                        practicalityLevel = practicalityLevel,
                        yieldServings = yieldServings,
                        notes = notes.trim()
                    )
                )
            } else {
                val current = mealPlanDao.getOptionById(optionId)
                    ?: throw IllegalArgumentException("Combinação não encontrada.")
                require(current.mealSlotId == mealSlotId) {
                    "Combinação não pertence à refeição informada."
                }
                mealPlanDao.updateOption(
                    current.copy(
                        name = cleanName,
                        occurrencesPerWeek = occurrencesPerWeek,
                        prepTimeMinutes = prepTimeMinutes,
                        practicalityLevel = practicalityLevel,
                        yieldServings = yieldServings,
                        notes = notes.trim()
                    )
                )
                optionId
            }

            val entities = items.mapIndexed { index, draft ->
                MealOptionItemEntity(
                    mealOptionId = savedOptionId,
                    foodItemId = draft.foodItemId,
                    orderIndex = index,
                    quantity = draft.quantity,
                    unit = draft.unit,
                    prepState = draft.prepState
                )
            }
            mealPlanDao.replaceOptionItems(savedOptionId, entities)
            if (mealPlanDao.getDaySchedulesForSlot(mealSlotId).isNotEmpty()) {
                syncSlotOccurrences(mealSlotId)
            }
            savedOptionId
        }
    }

    override suspend fun updateOptionOccurrences(optionId: Long, occurrencesPerWeek: Int) {
        require(occurrencesPerWeek in 0..21) { "Ocorrências semanais devem estar entre 0 e 21." }
        transactionRunner.runInTransaction {
            val current = mealPlanDao.getOptionById(optionId)
                ?: throw IllegalArgumentException("Combinação não encontrada.")
            if (mealPlanDao.getDaySchedulesForSlot(current.mealSlotId).isNotEmpty()) {
                require(occurrencesPerWeek <= 7) { "Uma combinação do cardápio pode ocupar no máximo 7 dias." }
            }
            mealPlanDao.updateOption(current.copy(occurrencesPerWeek = occurrencesPerWeek))
            if (mealPlanDao.getDaySchedulesForSlot(current.mealSlotId).isNotEmpty()) {
                rebuildSlotSchedules(current.mealSlotId)
            }
        }
    }

    override suspend fun swapOptionOccurrences(fromOptionId: Long, toOptionId: Long, count: Int) {
        require(count >= 1) { "Quantidade de trocas deve ser pelo menos 1." }
        require(fromOptionId != toOptionId) { "Selecione uma combinação diferente para transferir." }
        transactionRunner.runInTransaction {
            val from = mealPlanDao.getOptionById(fromOptionId)
                ?: throw IllegalArgumentException("Combinação de origem não encontrada.")
            val to = mealPlanDao.getOptionById(toOptionId)
                ?: throw IllegalArgumentException("Combinação de destino não encontrada.")
            require(from.mealSlotId == to.mealSlotId) {
                "Só é possível trocar ocorrências entre combinações da mesma refeição."
            }
            require(from.occurrencesPerWeek >= count) {
                "A combinação de origem não possui ocorrências suficientes para transferir."
            }
            require(to.occurrencesPerWeek + count <= 21) {
                "O destino ultrapassaria o limite de 21 ocorrências semanais."
            }
            mealPlanDao.updateOption(from.copy(occurrencesPerWeek = from.occurrencesPerWeek - count))
            mealPlanDao.updateOption(to.copy(occurrencesPerWeek = to.occurrencesPerWeek + count))
            if (mealPlanDao.getDaySchedulesForSlot(from.mealSlotId).isNotEmpty()) {
                rebuildSlotSchedules(from.mealSlotId)
            }
        }
    }

    override suspend fun duplicateOptionToSlot(
        sourceOptionId: Long,
        targetSlotId: Long,
        newName: String?
    ): Long {
        return transactionRunner.runInTransaction {
            val source = mealPlanDao.getOptionById(sourceOptionId)
                ?: throw IllegalArgumentException("Combinação de origem não encontrada.")
            mealPlanDao.getSlotById(targetSlotId)
                ?: throw IllegalArgumentException("Refeição de destino não encontrada.")
            val sourceItems = mealPlanDao.getItemsForOption(sourceOptionId)
            val nextOrder = (mealPlanDao.getOptionsForSlot(targetSlotId).maxOfOrNull { it.orderIndex } ?: -1) + 1
            val finalName = newName?.trim()?.takeIf { it.isNotEmpty() } ?: "${source.name} (cópia)"

            val newOptionId = mealPlanDao.insertOption(
                source.copy(
                    id = 0L,
                    mealSlotId = targetSlotId,
                    name = finalName,
                    orderIndex = nextOrder,
                    occurrencesPerWeek = 0
                )
            )
            if (sourceItems.isNotEmpty()) {
                mealPlanDao.insertOptionItems(
                    sourceItems.map { item ->
                        item.copy(id = 0L, mealOptionId = newOptionId)
                    }
                )
            }
            newOptionId
        }
    }

    override suspend fun deleteOption(optionId: Long) {
        transactionRunner.runInTransaction {
            val slotId = mealPlanDao.getOptionById(optionId)?.mealSlotId
            mealPlanDao.deleteOptionById(optionId)
            if (slotId != null && mealPlanDao.getDaySchedulesForSlot(slotId).isNotEmpty()) {
                syncSlotOccurrences(slotId)
            }
        }
    }

    override suspend fun replaceOptionItem(
        optionId: Long,
        itemId: Long,
        newFoodId: Long,
        newQuantity: Double,
        newUnit: FoodUnit,
        newPrepState: FoodPrepState
    ) {
        require(newQuantity.isFinite() && newQuantity > 0.0) {
            "A quantidade do substituto deve ser maior que zero."
        }
        transactionRunner.runInTransaction {
            mealPlanDao.getOptionById(optionId)
                ?: throw IllegalArgumentException("Combinação não encontrada.")
            foodDao.getById(newFoodId)
                ?: throw IllegalArgumentException("Alimento substituto não encontrado.")
            val currentItems = mealPlanDao.getItemsForOption(optionId)
            require(currentItems.any { it.id == itemId }) {
                "Ingrediente selecionado não pertence à combinação."
            }
            val updated = currentItems.map { item ->
                if (item.id == itemId) {
                    item.copy(
                        foodItemId = newFoodId,
                        quantity = newQuantity,
                        unit = newUnit,
                        prepState = newPrepState
                    )
                } else {
                    item
                }
            }
            mealPlanDao.replaceOptionItems(optionId, updated)
        }
    }

    override suspend fun duplicateOptionWithReplacedItem(
        sourceOptionId: Long,
        itemId: Long,
        newFoodId: Long,
        newQuantity: Double,
        newUnit: FoodUnit,
        newPrepState: FoodPrepState,
        newName: String?
    ): Long {
        require(newQuantity.isFinite() && newQuantity > 0.0) {
            "A quantidade do substituto deve ser maior que zero."
        }
        return transactionRunner.runInTransaction {
            val source = mealPlanDao.getOptionById(sourceOptionId)
                ?: throw IllegalArgumentException("Combinação de origem não encontrada.")
            foodDao.getById(newFoodId)
                ?: throw IllegalArgumentException("Alimento substituto não encontrado.")
            val sourceItems = mealPlanDao.getItemsForOption(sourceOptionId)
            require(sourceItems.any { it.id == itemId }) {
                "Ingrediente selecionado não pertence à combinação."
            }
            val nextOrder = (mealPlanDao.getOptionsForSlot(source.mealSlotId).maxOfOrNull { it.orderIndex } ?: -1) + 1
            val finalName = newName?.trim()?.takeIf { it.isNotEmpty() } ?: "${source.name} (variação)"
            val newOptionId = mealPlanDao.insertOption(
                source.copy(
                    id = 0L,
                    name = finalName,
                    orderIndex = nextOrder,
                    occurrencesPerWeek = 0
                )
            )
            val newItems = sourceItems.map { item ->
                val base = item.copy(id = 0L, mealOptionId = newOptionId)
                if (item.id == itemId) {
                    base.copy(
                        foodItemId = newFoodId,
                        quantity = newQuantity,
                        unit = newUnit,
                        prepState = newPrepState
                    )
                } else {
                    base
                }
            }
            if (newItems.isNotEmpty()) {
                mealPlanDao.insertOptionItems(newItems)
            }
            newOptionId
        }
    }

    override suspend fun importMealPlanTransactional(
        preview: MealPlanImportPreview,
        activate: Boolean,
        createdAtEpochMs: Long
    ): Long {
        val cleanPlanName = preview.planName.trim()
        require(cleanPlanName.isNotEmpty()) { "Informe o nome do plano alimentar." }
        require(preview.canConfirm) {
            "Resolva todas as pendências de alimentos antes de confirmar a importação."
        }

        return transactionRunner.runInTransaction {
            val existingPlans = mealPlanDao.getAllPlans()
            val normalizedPlanName = cleanPlanName.normalizePtBrUniqueKey()
            if (existingPlans.any { it.name.normalizePtBrUniqueKey() == normalizedPlanName }) {
                throw DuplicateResourceException("Já existe um plano alimentar chamado \"$cleanPlanName\".")
            }

            val existingFoods = foodDao.getAll()
            val existingKeys = existingFoods.map { it.stableKey }.toMutableSet()
            val existingPairs = existingFoods.associateBy {
                it.name.normalizePtBrUniqueKey() to it.variant.normalizePtBrUniqueKey()
            }
            val createdFoodIdByPair = mutableMapOf<Pair<String, String>, Long>()

            preview.allItems.forEach { item ->
                val action = item.action
                if (action is MealPlanImportItemAction.CreateNewFood) {
                    val dto = action.foodDto
                    val cleanName = dto.name.trim()
                    val cleanVariant = (dto.variant ?: "").trim()
                    val pair = cleanName.normalizePtBrUniqueKey() to cleanVariant.normalizePtBrUniqueKey()
                    if (pair !in createdFoodIdByPair) {
                        val existingConflict = existingPairs[pair]
                        if (existingConflict != null) {
                            throw DuplicateResourceException(
                                "Já existe um alimento cadastrado como \"$cleanName\"."
                            )
                        }
                        val requestedKey = dto.stableKey?.trim()?.takeIf { it.isNotEmpty() }
                        val stableKey = if (
                            requestedKey != null &&
                            existingKeys.none { it.equals(requestedKey, ignoreCase = true) }
                        ) {
                            requestedKey
                        } else {
                            generateUniqueFoodStableKey(cleanName, cleanVariant, existingKeys)
                        }
                        existingKeys.add(stableKey)
                        val newFoodId = foodDao.insert(
                            FoodItemEntity(
                                stableKey = stableKey,
                                name = cleanName,
                                variant = cleanVariant,
                                category = dto.category,
                                referenceQuantity = dto.referenceQuantity,
                                referenceUnit = dto.referenceUnit,
                                referencePrepState = dto.referencePrepState,
                                kcal = dto.kcal,
                                proteinGrams = dto.proteinGrams,
                                carbsGrams = dto.carbsGrams,
                                fatGrams = dto.fatGrams,
                                gramsPerUnit = dto.gramsPerUnit,
                                gramsPerMl = dto.gramsPerMl,
                                preparedPerRawFactor = dto.preparedPerRawFactor,
                                notes = (dto.notes ?: "").trim()
                            )
                        )
                        createdFoodIdByPair[pair] = newFoodId
                    }
                }
            }

            if (activate) {
                mealPlanDao.clearAllActiveFlags()
            }

            val planId = mealPlanDao.insertPlan(
                MealPlanEntity(
                    name = cleanPlanName,
                    isActive = activate,
                    notes = preview.planNotes.trim(),
                    createdAtEpochMs = createdAtEpochMs,
                    targetKcal = preview.targetKcal,
                    targetProteinGrams = preview.targetProteinGrams,
                    targetCarbsGrams = preview.targetCarbsGrams,
                    targetFatGrams = preview.targetFatGrams
                )
            )

            preview.meals.forEachIndexed { mealIdx, meal ->
                val slotId = mealPlanDao.insertSlot(
                    MealSlotEntity(
                        mealPlanId = planId,
                        mealType = meal.mealType,
                        label = meal.label.trim(),
                        orderIndex = mealIdx
                    )
                )
                val hasAssignedDays = meal.options.any { it.assignedDays != null }
                val assignedOptionByDay = mutableMapOf<Int, Long>()
                meal.options.forEachIndexed { optIdx, option ->
                    val validItems = option.items.filter {
                        it.action is MealPlanImportItemAction.UseLocalFood ||
                            it.action is MealPlanImportItemAction.CreateNewFood
                    }
                    require(validItems.isNotEmpty()) {
                        "A combinação \"${option.name}\" não possui nenhum alimento válido."
                    }
                    val optionId = mealPlanDao.insertOption(
                        MealOptionEntity(
                            mealSlotId = slotId,
                            name = option.name.trim(),
                            orderIndex = optIdx,
                            occurrencesPerWeek = if (hasAssignedDays) option.assignedDays.orEmpty().size else option.occurrencesPerWeek,
                            prepTimeMinutes = option.prepTimeMinutes,
                            practicalityLevel = option.practicalityLevel,
                            yieldServings = option.yieldServings,
                            notes = option.notes.trim()
                        )
                    )
                    option.assignedDays.orEmpty().forEach { day ->
                        assignedOptionByDay[day] = optionId
                    }
                    val entities = validItems.mapIndexed { itemIdx, item ->
                        val foodId = when (val action = item.action) {
                            is MealPlanImportItemAction.UseLocalFood -> action.food.id
                            is MealPlanImportItemAction.CreateNewFood -> {
                                val pair = action.foodDto.name.trim().normalizePtBrUniqueKey() to
                                    (action.foodDto.variant ?: "").trim().normalizePtBrUniqueKey()
                                createdFoodIdByPair[pair]
                                    ?: throw IllegalStateException("Alimento recém-criado não encontrado.")
                            }
                            MealPlanImportItemAction.PendingResolution,
                            MealPlanImportItemAction.IgnoreItem ->
                                error("Estado de item inválido durante gravação.")
                        }
                        MealOptionItemEntity(
                            mealOptionId = optionId,
                            foodItemId = foodId,
                            orderIndex = itemIdx,
                            quantity = item.quantity,
                            unit = item.unit,
                            prepState = item.prepState
                        )
                    }
                    mealPlanDao.insertOptionItems(entities)
                }
                if (hasAssignedDays) {
                    mealPlanDao.insertDaySchedules((1..7).map { day ->
                        MealDayScheduleEntity(
                            mealPlanId = planId,
                            mealSlotId = slotId,
                            dayOfWeek = day,
                            mealOptionId = assignedOptionByDay[day]
                        )
                    })
                }
            }

            planId
        }
    }

    private fun generateUniqueFoodStableKey(
        name: String,
        variant: String,
        existingKeys: Set<String>
    ): String {
        val baseRaw = if (variant.isBlank()) name else "$name $variant"
        val baseSlug = baseRaw.normalizePtBrSearch()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "alimento" }
        if (existingKeys.none { it.equals(baseSlug, ignoreCase = true) }) return baseSlug
        var suffix = 2
        while (existingKeys.any { it.equals("${baseSlug}_$suffix", ignoreCase = true) }) {
            suffix++
        }
        return "${baseSlug}_$suffix"
    }
}
