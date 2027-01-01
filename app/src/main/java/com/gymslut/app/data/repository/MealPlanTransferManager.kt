package com.gymslut.app.data.repository

import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.model.MealPlanTransferFoodDto
import com.gymslut.app.data.model.MealPlanTransferItemDto
import com.gymslut.app.data.model.MealPlanTransferMealDto
import com.gymslut.app.data.model.MealPlanTransferOptionDto
import com.gymslut.app.data.model.MealPlanTransferPayload
import com.gymslut.app.data.model.MealPlanTransferPlanDto
import com.gymslut.app.data.model.MealPlanTransferValidationException
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.model.normalizePtBrUniqueKey
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

sealed interface MealPlanImportItemAction {
    data class UseLocalFood(val food: FoodItemEntity) : MealPlanImportItemAction
    data class CreateNewFood(val foodDto: MealPlanTransferFoodDto) : MealPlanImportItemAction
    data object PendingResolution : MealPlanImportItemAction
    data object IgnoreItem : MealPlanImportItemAction
}

data class MealPlanImportItemPreview(
    val key: String,
    val sourceFoodKey: String?,
    val sourceFoodName: String,
    val sourceFoodVariant: String?,
    val quantity: Double,
    val unit: FoodUnit,
    val prepState: FoodPrepState,
    val resolution: FoodCatalogMatcher.FoodResolution,
    val action: MealPlanImportItemAction
)

data class MealPlanImportOptionPreview(
    val name: String,
    val occurrencesPerWeek: Int,
    val prepTimeMinutes: Int?,
    val practicalityLevel: MealPracticality?,
    val yieldServings: Double?,
    val notes: String,
    val assignedDays: List<Int>? = null,
    val items: List<MealPlanImportItemPreview>
)

data class MealPlanImportMealPreview(
    val mealType: MealType,
    val label: String,
    val options: List<MealPlanImportOptionPreview>
)

data class MealPlanImportPreview(
    val planName: String,
    val planNotes: String,
    val meals: List<MealPlanImportMealPreview>,
    val targetKcal: Double? = null,
    val targetProteinGrams: Double? = null,
    val targetCarbsGrams: Double? = null,
    val targetFatGrams: Double? = null
) {
    val allItems: List<MealPlanImportItemPreview>
        get() = meals.flatMap { meal -> meal.options.flatMap { it.items } }

    val unresolvedCount: Int
        get() = allItems.count { it.action is MealPlanImportItemAction.PendingResolution }

    val matchedLocalCount: Int
        get() = allItems.count { it.action is MealPlanImportItemAction.UseLocalFood }

    val newFoodCount: Int
        get() = allItems
            .mapNotNull { (it.action as? MealPlanImportItemAction.CreateNewFood)?.foodDto }
            .map { dto ->
                dto.name.normalizePtBrUniqueKey() to (dto.variant ?: "").normalizePtBrUniqueKey()
            }
            .distinct()
            .size

    val ignoredCount: Int
        get() = allItems.count { it.action is MealPlanImportItemAction.IgnoreItem }

    val hasEmptyOption: Boolean
        get() = meals.any { meal ->
            meal.options.any { option ->
                option.items.none {
                    it.action is MealPlanImportItemAction.UseLocalFood ||
                        it.action is MealPlanImportItemAction.CreateNewFood
                }
            }
        }

    val canConfirm: Boolean
        get() = planName.trim().isNotEmpty() &&
            meals.isNotEmpty() &&
            unresolvedCount == 0 &&
            !hasEmptyOption
}

object FoodCatalogMatcher {

    sealed interface FoodResolution {
        data class MatchedLocal(val food: FoodItemEntity) : FoodResolution
        data class Ambiguous(val candidates: List<FoodItemEntity>) : FoodResolution
        data class Missing(val embeddedFood: MealPlanTransferFoodDto? = null) : FoodResolution
    }

    fun resolve(
        foodKey: String?,
        foodName: String,
        foodVariant: String?,
        localFoods: List<FoodItemEntity>,
        embeddedFoods: List<MealPlanTransferFoodDto> = emptyList()
    ): FoodResolution {
        val cleanKey = foodKey?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanKey != null) {
            // Prefer the persisted key exactly. Legacy data may contain keys
            // that differ only by case, so a folded match must be explicit.
            localFoods.firstOrNull { it.stableKey == cleanKey }?.let {
                return FoodResolution.MatchedLocal(it)
            }
            val foldedMatches = localFoods.filter { it.stableKey.equals(cleanKey, ignoreCase = true) }
            when {
                foldedMatches.size == 1 -> return FoodResolution.MatchedLocal(foldedMatches.first())
                foldedMatches.size > 1 -> return FoodResolution.Ambiguous(foldedMatches)
            }
        }

        val normalizedName = foodName.normalizePtBrUniqueKey()
        val cleanVariant = foodVariant?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanVariant != null) {
            val normalizedVariant = cleanVariant.normalizePtBrUniqueKey()
            val exactMatches = localFoods.filter {
                it.name.normalizePtBrUniqueKey() == normalizedName &&
                    it.variant.normalizePtBrUniqueKey() == normalizedVariant
            }
            when {
                exactMatches.size == 1 -> return FoodResolution.MatchedLocal(exactMatches.first())
                exactMatches.size > 1 -> return FoodResolution.Ambiguous(exactMatches)
            }
        } else {
            val nameMatches = localFoods.filter { it.name.normalizePtBrUniqueKey() == normalizedName }
            when {
                nameMatches.size == 1 -> return FoodResolution.MatchedLocal(nameMatches.first())
                nameMatches.size > 1 -> return FoodResolution.Ambiguous(nameMatches)
            }
        }

        val embeddedMatch = findEmbeddedFood(
            cleanKey = cleanKey,
            normalizedName = normalizedName,
            normalizedVariant = cleanVariant?.normalizePtBrUniqueKey(),
            embeddedFoods = embeddedFoods
        )
        return FoodResolution.Missing(embeddedMatch)
    }

    private fun findEmbeddedFood(
        cleanKey: String?,
        normalizedName: String,
        normalizedVariant: String?,
        embeddedFoods: List<MealPlanTransferFoodDto>
    ): MealPlanTransferFoodDto? {
        if (cleanKey != null) {
            embeddedFoods.firstOrNull {
                it.stableKey?.trim()?.equals(cleanKey, ignoreCase = true) == true
            }?.let { return it }
        }
        if (normalizedVariant != null) {
            embeddedFoods.firstOrNull {
                it.name.normalizePtBrUniqueKey() == normalizedName &&
                    (it.variant ?: "").normalizePtBrUniqueKey() == normalizedVariant
            }?.let { return it }
        } else {
            val byName = embeddedFoods.filter { it.name.normalizePtBrUniqueKey() == normalizedName }
            if (byName.size == 1) return byName.first()
        }
        return null
    }
}

@Singleton
class MealPlanTransferManager @Inject constructor(
    private val foodRepository: FoodRepository,
    private val mealPlanRepository: MealPlanRepository,
    private val foodPriceRepository: FoodPriceRepository
) {
    private val parserJson = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    private val exportJson = Json {
        prettyPrint = true
        encodeDefaults = false
    }

    private val fencedBlockRegex = Regex("```([a-zA-Z0-9_-]*)\\s*([\\s\\S]*?)```")

    fun extractJsonPayload(rawInput: String): String {
        val bytes = rawInput.toByteArray(Charsets.UTF_8).size
        if (bytes > MAX_IMPORT_BYTES) {
            throw MealPlanTransferValidationException(
                "O conteúdo JSON excede o limite máximo de 1 MB."
            )
        }
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            throw MealPlanTransferValidationException(
                "Cole um JSON válido ou selecione um arquivo .json."
            )
        }
        val fencedMatches = fencedBlockRegex.findAll(trimmed).toList()
        val prioritizedBlocks = fencedMatches.sortedByDescending {
            it.groupValues[1].trim().equals("json", ignoreCase = true)
        }
        for (match in prioritizedBlocks) {
            val inner = match.groupValues[2].trim()
            extractBalancedJsonObject(inner)?.let { return it }
        }
        extractBalancedJsonObject(trimmed)?.let { return it }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start != -1 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        throw MealPlanTransferValidationException("Nenhum objeto JSON encontrado no texto informado.")
    }

    private fun extractBalancedJsonObject(text: String): String? {
        var depth = 0
        var startIdx = -1
        var inString = false
        var escaped = false
        for (i in text.indices) {
            val c = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') {
                    if (depth == 0) startIdx = i
                    depth++
                } else if (c == '}') {
                    if (depth > 0) {
                        depth--
                        if (depth == 0 && startIdx != -1) {
                            return text.substring(startIdx, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    fun parseAndValidate(rawInput: String): MealPlanTransferPayload {
        val jsonText = extractJsonPayload(rawInput)
        val payload = try {
            parserJson.decodeFromString(MealPlanTransferPayload.serializer(), jsonText)
        } catch (e: SerializationException) {
            throw MealPlanTransferValidationException(
                "JSON de plano alimentar inválido: ${e.message ?: "erro de sintaxe"}"
            )
        } catch (e: IllegalArgumentException) {
            throw MealPlanTransferValidationException(
                "JSON de plano alimentar inválido: ${e.message ?: "formato inválido"}"
            )
        }

        val version = payload.schemaVersion
            ?: throw MealPlanTransferValidationException(
                "Versão de schema (schemaVersion) ausente. Informe schemaVersion = ${MealPlanTransferPayload.CURRENT_SCHEMA_VERSION}."
            )
        if (version != MealPlanTransferPayload.CURRENT_SCHEMA_VERSION) {
            throw MealPlanTransferValidationException(
                "Versão de schema não suportada: $version. Versão suportada: ${MealPlanTransferPayload.CURRENT_SCHEMA_VERSION}."
            )
        }

        validateFoods(payload.foods)
        validatePlan(payload)
        return payload
    }

    private fun validateFoods(foods: List<MealPlanTransferFoodDto>) {
        val seenPairs = mutableSetOf<Pair<String, String>>()
        val seenStableKeys = mutableSetOf<String>()
        foods.forEach { food ->
            val cleanName = food.name.trim()
            if (cleanName.isEmpty()) {
                throw MealPlanTransferValidationException("Todo alimento em \"foods\" deve informar \"name\".")
            }
            val cleanVariant = (food.variant ?: "").trim()
            val pair = cleanName.normalizePtBrUniqueKey() to cleanVariant.normalizePtBrUniqueKey()
            if (!seenPairs.add(pair)) {
                val label = if (cleanVariant.isEmpty()) cleanName else "$cleanName ($cleanVariant)"
                throw MealPlanTransferValidationException("Alimento duplicado em \"foods\": \"$label\".")
            }
            val cleanKey = food.stableKey?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanKey != null && !seenStableKeys.add(cleanKey.lowercase(java.util.Locale.ROOT))) {
                throw MealPlanTransferValidationException("Chave stableKey duplicada em \"foods\": \"$cleanKey\".")
            }
            if (!food.referenceQuantity.isFinite() || food.referenceQuantity <= 0.0) {
                throw MealPlanTransferValidationException(
                    "\"referenceQuantity\" de \"$cleanName\" deve ser maior que zero."
                )
            }
            if (!food.kcal.isFinite() || food.kcal < 0.0 ||
                !food.proteinGrams.isFinite() || food.proteinGrams < 0.0 ||
                !food.carbsGrams.isFinite() || food.carbsGrams < 0.0 ||
                !food.fatGrams.isFinite() || food.fatGrams < 0.0
            ) {
                throw MealPlanTransferValidationException(
                    "Calorias e macronutrientes de \"$cleanName\" devem ser maiores ou iguais a zero."
                )
            }
            if (food.gramsPerUnit != null && (!food.gramsPerUnit.isFinite() || food.gramsPerUnit <= 0.0)) {
                throw MealPlanTransferValidationException(
                    "\"gramsPerUnit\" de \"$cleanName\" deve ser maior que zero."
                )
            }
            if (food.gramsPerMl != null && (!food.gramsPerMl.isFinite() || food.gramsPerMl <= 0.0)) {
                throw MealPlanTransferValidationException(
                    "\"gramsPerMl\" de \"$cleanName\" deve ser maior que zero."
                )
            }
            if (food.preparedPerRawFactor != null &&
                (!food.preparedPerRawFactor.isFinite() || food.preparedPerRawFactor <= 0.0)
            ) {
                throw MealPlanTransferValidationException(
                    "\"preparedPerRawFactor\" de \"$cleanName\" deve ser maior que zero."
                )
            }
        }
    }

    private fun validatePlan(payload: MealPlanTransferPayload) {
        val plan = payload.plan
        if (plan.name.trim().isEmpty()) {
            throw MealPlanTransferValidationException("O nome do plano alimentar não pode estar vazio.")
        }
        if (listOf(
                plan.targetKcal,
                plan.targetProteinGrams,
                plan.targetCarbsGrams,
                plan.targetFatGrams
            ).filterNotNull().any { !it.isFinite() || it < 0.0 }
        ) {
            throw MealPlanTransferValidationException(
                "As metas nutricionais devem ser valores finitos e maiores ou iguais a zero."
            )
        }
        if (plan.meals.isEmpty()) {
            throw MealPlanTransferValidationException("O plano deve conter ao menos 1 refeição em \"meals\".")
        }
        plan.meals.forEach { meal ->
            val mealLabel = meal.label.trim()
            if (mealLabel.isEmpty()) {
                throw MealPlanTransferValidationException("Toda refeição deve ter um nome (label) não vazio.")
            }
            if (meal.options.isEmpty()) {
                throw MealPlanTransferValidationException(
                    "A refeição \"$mealLabel\" deve conter ao menos 1 combinação em \"options\"."
                )
            }
            val assignedDayOwners = mutableMapOf<Int, String>()
            meal.options.forEach { option ->
                val optionName = option.name.trim()
                if (optionName.isEmpty()) {
                    throw MealPlanTransferValidationException(
                        "Toda combinação em \"$mealLabel\" deve ter um nome não vazio."
                    )
                }
                if (option.occurrencesPerWeek !in 0..21) {
                    throw MealPlanTransferValidationException(
                        "Frequência semanal inválida (${option.occurrencesPerWeek}) em \"$optionName\". Use valores entre 0 e 21."
                    )
                }
                option.assignedDays?.forEach { day ->
                    if (day !in 1..7) {
                        throw MealPlanTransferValidationException("Dia da semana inválido em \"$optionName\". Use valores de 1 a 7.")
                    }
                    val previous = assignedDayOwners.putIfAbsent(day, optionName)
                    if (previous != null) {
                        throw MealPlanTransferValidationException("O dia $day está atribuído a mais de uma combinação em \"$mealLabel\".")
                    }
                }
                if (option.prepTimeMinutes != null && option.prepTimeMinutes < 0) {
                    throw MealPlanTransferValidationException(
                        "Tempo de preparo inválido em \"$optionName\"."
                    )
                }
                if (option.yieldServings != null &&
                    (!option.yieldServings.isFinite() || option.yieldServings <= 0.0)
                ) {
                    throw MealPlanTransferValidationException(
                        "Rendimento inválido em \"$optionName\"."
                    )
                }
                if (option.items.isEmpty()) {
                    throw MealPlanTransferValidationException(
                        "A combinação \"$optionName\" deve conter ao menos 1 alimento em \"items\"."
                    )
                }
                option.items.forEach { item ->
                    val foodName = item.foodName.trim()
                    if (foodName.isEmpty()) {
                        throw MealPlanTransferValidationException(
                            "Todo item de \"$optionName\" deve informar \"foodName\"."
                        )
                    }
                    if (!item.quantity.isFinite() || item.quantity <= 0.0) {
                        throw MealPlanTransferValidationException(
                            "A quantidade de \"$foodName\" em \"$optionName\" deve ser maior que zero."
                        )
                    }
                }
            }
        }
    }

    fun buildPreview(rawInput: String, localFoods: List<FoodItemEntity>): MealPlanImportPreview {
        val payload = parseAndValidate(rawInput)
        val mealPreviews = payload.plan.meals.mapIndexed { mealIdx, mealDto ->
            val optionPreviews = mealDto.options.mapIndexed { optIdx, optDto ->
                val itemPreviews = optDto.items.mapIndexed { itemIdx, itemDto ->
                    val resolution = FoodCatalogMatcher.resolve(
                        foodKey = itemDto.foodKey,
                        foodName = itemDto.foodName,
                        foodVariant = itemDto.foodVariant,
                        localFoods = localFoods,
                        embeddedFoods = payload.foods
                    )
                    val initialAction = when (resolution) {
                        is FoodCatalogMatcher.FoodResolution.MatchedLocal ->
                            MealPlanImportItemAction.UseLocalFood(resolution.food)
                        is FoodCatalogMatcher.FoodResolution.Missing ->
                            if (resolution.embeddedFood != null) {
                                MealPlanImportItemAction.CreateNewFood(resolution.embeddedFood)
                            } else {
                                MealPlanImportItemAction.PendingResolution
                            }
                        is FoodCatalogMatcher.FoodResolution.Ambiguous ->
                            MealPlanImportItemAction.PendingResolution
                    }
                    MealPlanImportItemPreview(
                        key = "m${mealIdx}_o${optIdx}_i${itemIdx}",
                        sourceFoodKey = itemDto.foodKey?.trim()?.takeIf { it.isNotEmpty() },
                        sourceFoodName = itemDto.foodName.trim(),
                        sourceFoodVariant = itemDto.foodVariant?.trim()?.takeIf { it.isNotEmpty() },
                        quantity = itemDto.quantity,
                        unit = itemDto.unit,
                        prepState = itemDto.prepState,
                        resolution = resolution,
                        action = initialAction
                    )
                }
                MealPlanImportOptionPreview(
                    name = optDto.name.trim(),
                    occurrencesPerWeek = optDto.occurrencesPerWeek,
                    prepTimeMinutes = optDto.prepTimeMinutes,
                    practicalityLevel = optDto.practicalityLevel,
                    yieldServings = optDto.yieldServings,
                    notes = (optDto.notes ?: "").trim(),
                    assignedDays = optDto.assignedDays,
                    items = itemPreviews
                )
            }
            MealPlanImportMealPreview(
                mealType = mealDto.mealType,
                label = mealDto.label.trim(),
                options = optionPreviews
            )
        }
        return MealPlanImportPreview(
            planName = payload.plan.name.trim(),
            planNotes = (payload.plan.notes ?: "").trim(),
            meals = mealPreviews,
            targetKcal = payload.plan.targetKcal,
            targetProteinGrams = payload.plan.targetProteinGrams,
            targetCarbsGrams = payload.plan.targetCarbsGrams,
            targetFatGrams = payload.plan.targetFatGrams
        )
    }

    suspend fun analyzeJson(rawInput: String): MealPlanImportPreview {
        val localFoods = foodRepository.getAllFoods()
        return buildPreview(rawInput, localFoods)
    }

    suspend fun exportPlanToJson(mealPlanId: Long): String {
        val plan = mealPlanRepository.getPlanById(mealPlanId)
            ?: throw IllegalArgumentException("Plano alimentar não encontrado.")
        val slots = mealPlanRepository.getSlotsForPlan(mealPlanId)
        require(slots.isNotEmpty()) {
            "O plano alimentar não possui refeições para exportar."
        }
        val localFoodsById = foodRepository.getAllFoods().associateBy { it.id }
        val schedulesBySlot = mealPlanRepository.getDaySchedulesForPlan(mealPlanId)
            .groupBy { it.mealSlotId }
        val usedFoods = linkedMapOf<Long, FoodItemEntity>()

        val meals = slots.mapNotNull { slot ->
            val options = mealPlanRepository.getOptionsForSlot(slot.id)
            if (options.isEmpty()) return@mapNotNull null
            val slotSchedules = schedulesBySlot[slot.id].orEmpty()
            val transferOptions = options.map { option ->
                val items = mealPlanRepository.getItemsForOption(option.id)
                require(items.isNotEmpty()) {
                    "A combinação \"${option.name}\" não possui alimentos e não pode ser exportada."
                }
                val transferItems = items.map { item ->
                    val food = localFoodsById[item.foodItemId]
                        ?: throw IllegalArgumentException(
                            "O alimento da combinação \"${option.name}\" não existe mais no catálogo."
                        )
                    usedFoods[food.id] = food
                    MealPlanTransferItemDto(
                        foodKey = food.stableKey,
                        foodName = food.name,
                        foodVariant = food.variant.takeIf { it.isNotBlank() },
                        quantity = item.quantity,
                        unit = item.unit,
                        prepState = item.prepState
                    )
                }
                MealPlanTransferOptionDto(
                    name = option.name,
                    occurrencesPerWeek = option.occurrencesPerWeek,
                    prepTimeMinutes = option.prepTimeMinutes,
                    practicalityLevel = option.practicalityLevel,
                    yieldServings = option.yieldServings,
                    notes = option.notes.takeIf { it.isNotBlank() },
                    assignedDays = slotSchedules.takeIf { it.isNotEmpty() }
                        ?.filter { it.mealOptionId == option.id }
                        ?.map { it.dayOfWeek }
                        ?.sorted(),
                    items = transferItems
                )
            }
            MealPlanTransferMealDto(
                mealType = slot.mealType,
                label = slot.label,
                options = transferOptions
            )
        }
        require(meals.isNotEmpty()) {
            "O plano alimentar não possui combinações com alimentos para exportar."
        }

        val payload = MealPlanTransferPayload(
            schemaVersion = MealPlanTransferPayload.CURRENT_SCHEMA_VERSION,
            plan = MealPlanTransferPlanDto(
                name = plan.name,
                notes = plan.notes.takeIf { it.isNotBlank() },
                meals = meals,
                targetKcal = plan.targetKcal,
                targetProteinGrams = plan.targetProteinGrams,
                targetCarbsGrams = plan.targetCarbsGrams,
                targetFatGrams = plan.targetFatGrams
            ),
            foods = usedFoods.values.map { it.toTransferFoodDto() }
        )
        return exportJson.encodeToString(MealPlanTransferPayload.serializer(), payload)
    }

    suspend fun buildAiPrompt(): String {
        val plan = mealPlanRepository.observeAllPlans().first().firstOrNull { it.isActive }
        val profile = mealPlanRepository.observeMetabolicProfile().first()
        val prices = foodPriceRepository.getAllPrices().associateBy { it.foodItemId }
        return MealPlanAiPromptBuilder.buildPrompt(
            localFoods = foodRepository.getAllFoods(),
            pricesByFoodId = prices,
            metabolicProfile = profile,
            activePlan = plan
        )
    }

    suspend fun commitImport(preview: MealPlanImportPreview, activateOnImport: Boolean): Long {
        if (!preview.canConfirm) {
            throw MealPlanTransferValidationException(
                "Resolva todas as pendências de alimentos e garanta que nenhuma combinação fique vazia antes de importar."
            )
        }
        return mealPlanRepository.importMealPlanTransactional(
            preview = preview,
            activate = activateOnImport
        )
    }

    companion object {
        const val MAX_IMPORT_BYTES = 1_048_576

        fun suggestExportFileName(planName: String): String {
            val slug = planName.normalizePtBrSearch()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(64)
                .trim('-')
                .ifEmpty { "plano" }
            return "gym-slut-dieta-$slug.json"
        }
    }
}

private fun FoodItemEntity.toTransferFoodDto() = MealPlanTransferFoodDto(
    stableKey = stableKey,
    name = name,
    variant = variant.takeIf { it.isNotBlank() },
    category = category,
    referenceQuantity = referenceQuantity,
    referenceUnit = referenceUnit,
    referencePrepState = referencePrepState,
    kcal = kcal,
    proteinGrams = proteinGrams,
    carbsGrams = carbsGrams,
    fatGrams = fatGrams,
    gramsPerUnit = gramsPerUnit,
    gramsPerMl = gramsPerMl,
    preparedPerRawFactor = preparedPerRawFactor,
    notes = notes.takeIf { it.isNotBlank() }
)
