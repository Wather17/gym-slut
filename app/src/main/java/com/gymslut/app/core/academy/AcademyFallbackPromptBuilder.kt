package com.gymslut.app.core.academy

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.media.CatalogAssetRegistry
import com.gymslut.app.core.media.CatalogImageResolver
import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.data.local.AcademyAccessoryGuide
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomyEntry
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologyEntry
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.localization.AcademyLocalization
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.normalizePtBrSearch
import java.io.File
import java.util.Locale

/**
 * Conteúdo pronto para exibição de frente e verso de um cartão da Gym Academy.
 *
 * Invariante de mídia: [mediaImage] só é preenchida quando existe uma imagem real do usuário
 * ([ResolvedCatalogImage.LocalFile]) ou um asset embutido ([ResolvedCatalogImage.EmbeddedDrawable]),
 * nunca placeholders nem foto herdada de aparelho em cartões de exercício.
 */
data class AcademyCardContent(
    val category: AcademyCardCategory,
    val categoryLabelPtBr: String,
    val questionTitle: String,
    val promptHeadline: String? = null,
    val mediaImage: ResolvedCatalogImage? = null,
    val isTextFallbackMode: Boolean = false,
    val fallbackClues: List<String> = emptyList(),
    val answerTitle: String,
    val answerDetails: List<String> = emptyList()
)

/**
 * Construtor puro de frente/verso e fallback textual inequívoco para cartões da Gym Academy,
 * aplicando política rígida de mídia, localização PT-BR/EN e sanitização contra vazamento do
 * nome do item na frente.
 */
object AcademyFallbackPromptBuilder {

    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val WORD_REGEX = Regex("[\\p{L}\\p{Nd}]+")

    private val GENERIC_TOKENS = setOf(
        "de", "da", "do", "das", "dos", "em", "na", "no", "nas", "nos", "com", "sem",
        "para", "por", "pela", "pelo", "ate", "uma", "uns", "umas", "que", "seu", "sua",
        "maquina", "banco", "barra", "polia", "cadeira", "mesa", "peso", "corporal",
        "halter", "halteres", "cabo", "reto", "inclinado", "declinado", "alta", "baixa",
        "horizontal", "vertical", "sentado", "sentada", "pe", "livre", "regulavel",
        "articulada", "unilateral", "bilateral", "duplo", "dupla", "simples", "fixa",
        "machine", "bench", "bar", "barbell", "cable", "pulley", "chair", "flat",
        "incline", "decline", "high", "low", "seated", "standing", "free", "adjustable",
        "single", "arm", "leg", "with", "for", "and", "the"
    )

    fun categoryLabelPtBr(
        category: AcademyCardCategory,
        locale: Locale = AppLocaleHelper.PT_BR
    ): String = category.localizedLabel(locale)

    fun buildCardContent(
        card: AcademyCardEntity,
        equipmentById: Map<Long, EquipmentEntity>,
        exercisesById: Map<Long, ExerciseWithEquipment>,
        exercisesByEquipmentId: Map<Long, List<ExerciseWithEquipment>>,
        fileResolver: (String?) -> File?
    ): AcademyCardContent? = buildCardContent(
        card = card,
        equipmentById = equipmentById,
        exercisesById = exercisesById,
        exercisesByEquipmentId = exercisesByEquipmentId,
        fileResolver = fileResolver,
        locale = AppLocaleHelper.PT_BR
    )

    fun buildCardContent(
        card: AcademyCardEntity,
        equipmentById: Map<Long, EquipmentEntity>,
        exercisesById: Map<Long, ExerciseWithEquipment>,
        exercisesByEquipmentId: Map<Long, List<ExerciseWithEquipment>>,
        fileResolver: (String?) -> File?,
        locale: Locale
    ): AcademyCardContent? {
        return when (card.category) {
            AcademyCardCategory.EQUIPMENT -> {
                val sourceId = card.sourceId ?: return null
                val equipment = equipmentById[sourceId] ?: return null
                buildEquipmentContent(
                    equipment = equipment,
                    linkedExercises = exercisesByEquipmentId[equipment.id].orEmpty(),
                    fileResolver = fileResolver,
                    locale = locale
                )
            }

            AcademyCardCategory.EXERCISE -> {
                val sourceId = card.sourceId ?: return null
                val exercise = exercisesById[sourceId] ?: return null
                buildExerciseContent(
                    item = exercise,
                    fileResolver = fileResolver,
                    locale = locale
                )
            }

            AcademyCardCategory.MUSCLE_GROUP -> {
                val sourceId = card.sourceId ?: return null
                val exercise = exercisesById[sourceId] ?: return null
                buildMuscleGroupContent(item = exercise, locale = locale)
            }

            AcademyCardCategory.ACCESSORY -> {
                val sourceId = card.sourceId ?: return null
                val equipment = equipmentById[sourceId] ?: return null
                val guide = AcademyAccessoryGuideSeedData.findByStableKey(card.stableKey) ?: return null
                buildAccessoryContent(
                    equipment = equipment,
                    guide = guide,
                    linkedExercises = exercisesByEquipmentId[equipment.id].orEmpty(),
                    fileResolver = fileResolver,
                    locale = locale
                )
            }

            AcademyCardCategory.ANATOMY -> {
                val entry = AcademyAnatomySeedData.findByStableKey(card.stableKey) ?: return null
                val catalogExercisesForMuscle = exercisesById.values
                    .filter { it.exercise.primaryMuscle == entry.muscleGroup }
                buildAnatomyContent(
                    entry = entry,
                    catalogExercisesForMuscle = catalogExercisesForMuscle,
                    locale = locale
                )
            }

            AcademyCardCategory.TERMINOLOGY -> {
                val entry = AcademyTerminologySeedData.findByStableKey(card.stableKey) ?: return null
                buildTerminologyContent(entry = entry, locale = locale)
            }
        }
    }

    fun buildEquipmentContent(
        equipment: EquipmentEntity,
        linkedExercises: List<ExerciseWithEquipment> = emptyList(),
        fileResolver: (String?) -> File?,
        locale: Locale = AppLocaleHelper.PT_BR
    ): AcademyCardContent {
        val en = AppLocaleHelper.isEnglish(locale)
        val displayName = CatalogLocalization.localizeEquipmentName(equipment, locale)
        val displayNotes = CatalogLocalization.localizeEquipmentNotes(equipment, locale)
        val categoryLabel = equipment.category.localizedLabel(locale)
        val resolved = CatalogImageResolver.resolveEquipment(equipment, fileResolver)
        val visualImage = resolved.takeIf { it.isRealOrEmbedded }

        val answerDetails = buildList {
            add(if (en) "Category: $categoryLabel" else "Categoria: $categoryLabel")
            if (displayNotes.isNotBlank()) {
                add(if (en) "Notes: ${displayNotes.trim()}" else "Observações: ${displayNotes.trim()}")
            }
            val muscles = linkedExercises
                .flatMap { listOfNotNull(it.exercise.primaryMuscle, it.exercise.secondaryMuscle) }
                .distinct()
                .take(4)
            if (muscles.isNotEmpty()) {
                val muscleList = muscles.joinToString(", ") { it.localizedLabel(locale) }
                add(if (en) "Muscles targeted: $muscleList" else "Músculos atendidos: $muscleList")
            }
        }

        if (visualImage != null) {
            return AcademyCardContent(
                category = AcademyCardCategory.EQUIPMENT,
                categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.EQUIPMENT, locale),
                questionTitle = if (en) "What equipment is this?" else "Qual é este aparelho?",
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = displayName,
                answerDetails = answerDetails
            )
        }

        val clues = buildList {
            if (!leaksAnswerName(categoryLabel, displayName)) {
                add(if (en) "Category: $categoryLabel" else "Categoria: $categoryLabel")
            } else {
                add(
                    if (en) "Type: Free-weight / non-machine setup"
                    else "Tipo: Treino livre sem máquina dedicada"
                )
            }

            val sanitizedNote = sanitizeHintText(
                rawText = displayNotes,
                forbiddenAnswer = displayName
            )
            if (sanitizedNote != null) {
                add(if (en) "Usage tip: $sanitizedNote" else "Dica de uso: $sanitizedNote")
            }

            val primaryMuscles = linkedExercises
                .map { it.exercise.primaryMuscle }
                .distinct()
                .take(3)
            if (primaryMuscles.isNotEmpty()) {
                val list = primaryMuscles.joinToString(", ") { it.localizedLabel(locale) }
                add(if (en) "Muscle focus: $list" else "Foco muscular: $list")
            }

            val safeExerciseNames = linkedExercises
                .asSequence()
                .map { CatalogLocalization.localizeExerciseName(it.exercise, locale) }
                .sorted()
                .filter { !leaksAnswerName(it, displayName) }
                .take(2)
                .toList()
            if (safeExerciseNames.isNotEmpty()) {
                val list = safeExerciseNames.joinToString(" • ")
                add(if (en) "Usage examples: $list" else "Exemplos de uso: $list")
            }

            if (size == 1) {
                add(
                    if (en) "No photo added — identify by category or add a photo/tip in the Catalog."
                    else "Sem foto cadastrada — identifique pela categoria ou adicione foto/dica no Catálogo."
                )
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.EQUIPMENT,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.EQUIPMENT, locale),
            questionTitle = if (en) "Identify the equipment" else "Identifique o aparelho",
            mediaImage = null,
            isTextFallbackMode = true,
            fallbackClues = clues,
            answerTitle = displayName,
            answerDetails = answerDetails
        )
    }

    fun buildExerciseContent(
        item: ExerciseWithEquipment,
        fileResolver: (String?) -> File?,
        locale: Locale = AppLocaleHelper.PT_BR
    ): AcademyCardContent {
        val en = AppLocaleHelper.isEnglish(locale)
        val exercise = item.exercise
        val displayName = CatalogLocalization.localizeExerciseName(exercise, locale)
        val displayNotes = CatalogLocalization.localizeExerciseNotes(exercise, locale)
        val displayEquipmentName = CatalogLocalization.localizeEquipmentSnapshotName(
            name = item.equipmentName,
            isCustom = item.equipmentIsCustom,
            defaultImageKey = item.equipmentDefaultImageKey,
            locale = locale
        )
        val displayEquipmentNotes = if (en) {
            CatalogLocalization.findEquipmentEntry(
                name = item.equipmentName,
                isCustom = item.equipmentIsCustom,
                defaultImageKey = item.equipmentDefaultImageKey
            )?.takeIf { it.ptNotes.isNotEmpty() && item.equipmentNotes.trim() == it.ptNotes }?.enNotes
                ?: item.equipmentNotes
        } else {
            item.equipmentNotes
        }
        val resolvedOwn = CatalogImageResolver.resolveExerciseOwnOrNull(
            exerciseCustomPath = exercise.customImagePath,
            exerciseDefaultKey = exercise.defaultImageKey,
            fileResolver = fileResolver
        )
        val visualImage = resolvedOwn?.takeIf { it.isRealOrEmbedded && !it.isInheritedFromEquipment }

        val answerDetails = buildList {
            add(
                if (en) "Primary muscle: ${exercise.primaryMuscle.localizedLabel(locale)}"
                else "Músculo principal: ${exercise.primaryMuscle.localizedLabel(locale)}"
            )
            exercise.secondaryMuscle?.let {
                add(
                    if (en) "Secondary muscle: ${it.localizedLabel(locale)}"
                    else "Músculo secundário: ${it.localizedLabel(locale)}"
                )
            }
            add(if (en) "Equipment: $displayEquipmentName" else "Aparelho: $displayEquipmentName")
            add(
                if (en) "Tracking: ${exercise.trackingType.localizedLabel(locale)}"
                else "Rastreamento: ${exercise.trackingType.localizedLabel(locale)}"
            )
            if (displayNotes.isNotBlank()) {
                add(if (en) "Notes: ${displayNotes.trim()}" else "Observações: ${displayNotes.trim()}")
            }
        }

        if (visualImage != null) {
            return AcademyCardContent(
                category = AcademyCardCategory.EXERCISE,
                categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.EXERCISE, locale),
                questionTitle = if (en) "What exercise is this?" else "Qual é este exercício?",
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = displayName,
                answerDetails = answerDetails
            )
        }

        val clues = buildList {
            add(
                if (en) "Primary muscle: ${exercise.primaryMuscle.localizedLabel(locale)}"
                else "Músculo principal: ${exercise.primaryMuscle.localizedLabel(locale)}"
            )
            exercise.secondaryMuscle?.let {
                add(
                    if (en) "Secondary muscle: ${it.localizedLabel(locale)}"
                    else "Músculo secundário: ${it.localizedLabel(locale)}"
                )
            }
            if (leaksAnswerName(displayEquipmentName, displayName)) {
                add(
                    if (en) "Equipment: ${item.equipmentCategory.localizedLabel(locale)}"
                    else "Aparelho: ${item.equipmentCategory.localizedLabel(locale)}"
                )
            } else {
                add(if (en) "Equipment: $displayEquipmentName" else "Aparelho: $displayEquipmentName")
            }
            add(
                if (en) "Tracking: ${exercise.trackingType.localizedLabel(locale)}"
                else "Rastreamento: ${exercise.trackingType.localizedLabel(locale)}"
            )

            val sanitizedExerciseNote = sanitizeHintText(
                rawText = displayNotes,
                forbiddenAnswer = displayName
            )
            if (sanitizedExerciseNote != null) {
                add(if (en) "Hint: $sanitizedExerciseNote" else "Dica: $sanitizedExerciseNote")
            } else {
                val sanitizedEquipNote = sanitizeHintText(
                    rawText = displayEquipmentNotes,
                    forbiddenAnswer = displayName
                )
                if (sanitizedEquipNote != null) {
                    add(
                        if (en) "Equipment tip: $sanitizedEquipNote"
                        else "Dica do aparelho: $sanitizedEquipNote"
                    )
                }
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.EXERCISE,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.EXERCISE, locale),
            questionTitle = if (en) "Identify the exercise" else "Identifique o exercício",
            mediaImage = null,
            isTextFallbackMode = true,
            fallbackClues = clues,
            answerTitle = displayName,
            answerDetails = answerDetails
        )
    }

    fun buildMuscleGroupContent(
        item: ExerciseWithEquipment,
        locale: Locale = AppLocaleHelper.PT_BR
    ): AcademyCardContent {
        val en = AppLocaleHelper.isEnglish(locale)
        val exercise = item.exercise
        val displayExerciseName = CatalogLocalization.localizeExerciseName(exercise, locale)
        val displayEquipmentName = CatalogLocalization.localizeEquipmentSnapshotName(
            name = item.equipmentName,
            isCustom = item.equipmentIsCustom,
            defaultImageKey = item.equipmentDefaultImageKey,
            locale = locale
        )
        val answerDetails = buildList {
            add(
                if (en) "Primary muscle: ${exercise.primaryMuscle.localizedLabel(locale)}"
                else "Músculo principal: ${exercise.primaryMuscle.localizedLabel(locale)}"
            )
            exercise.secondaryMuscle?.let {
                add(
                    if (en) "Secondary muscle: ${it.localizedLabel(locale)}"
                    else "Músculo secundário: ${it.localizedLabel(locale)}"
                )
            }
            add(if (en) "Equipment: $displayEquipmentName" else "Aparelho: $displayEquipmentName")
        }
        return AcademyCardContent(
            category = AcademyCardCategory.MUSCLE_GROUP,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.MUSCLE_GROUP, locale),
            questionTitle = if (en) {
                "Which muscle group does this exercise work?"
            } else {
                "Qual grupo muscular este exercício trabalha?"
            },
            promptHeadline = displayExerciseName,
            mediaImage = null,
            isTextFallbackMode = false,
            fallbackClues = emptyList(),
            answerTitle = exercise.primaryMuscle.localizedLabel(locale),
            answerDetails = answerDetails
        )
    }

    fun buildAccessoryContent(
        equipment: EquipmentEntity,
        guide: AcademyAccessoryGuide,
        linkedExercises: List<ExerciseWithEquipment> = emptyList(),
        fileResolver: (String?) -> File?,
        locale: Locale = AppLocaleHelper.PT_BR
    ): AcademyCardContent {
        val en = AppLocaleHelper.isEnglish(locale)
        val localizedGuide = AcademyLocalization.localize(guide, locale)
        val displayName = CatalogLocalization.localizeEquipmentName(equipment, locale)
        val displayNotes = CatalogLocalization.localizeEquipmentNotes(equipment, locale)
        val categoryLabel = equipment.category.localizedLabel(locale)
        val resolved = CatalogImageResolver.resolveEquipment(equipment, fileResolver)
        val visualImage = resolved.takeIf { it.isRealOrEmbedded }

        val answerDetails = buildList {
            add(if (en) "Purpose: ${localizedGuide.purpose}" else "Finalidade: ${localizedGuide.purpose}")
            add(if (en) "Safe use: ${localizedGuide.safetyNote}" else "Uso seguro: ${localizedGuide.safetyNote}")
            add(if (en) "Category: $categoryLabel" else "Categoria: $categoryLabel")
            if (displayNotes.isNotBlank()) {
                add(if (en) "Notes: ${displayNotes.trim()}" else "Observações: ${displayNotes.trim()}")
            }
            val exampleExercises = linkedExercises
                .asSequence()
                .map { CatalogLocalization.localizeExerciseName(it.exercise, locale) }
                .distinct()
                .sorted()
                .take(3)
                .toList()
            if (exampleExercises.isNotEmpty()) {
                val list = exampleExercises.joinToString(" • ")
                add(if (en) "Examples in catalog: $list" else "Exemplos no catálogo: $list")
            }
        }

        if (visualImage != null) {
            return AcademyCardContent(
                category = AcademyCardCategory.ACCESSORY,
                categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.ACCESSORY, locale),
                questionTitle = if (en) {
                    "What is this accessory and what is it for?"
                } else {
                    "Qual é este acessório e para que serve?"
                },
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = displayName,
                answerDetails = answerDetails
            )
        }

        val clues = buildList {
            val safeCue = if (leaksAnswerName(localizedGuide.frontCue, displayName)) {
                sanitizeHintText(localizedGuide.frontCue, displayName)
            } else {
                localizedGuide.frontCue.trim().takeIf { it.isNotEmpty() }
            }
            if (safeCue != null) {
                add(if (en) "Description: $safeCue" else "Descrição: $safeCue")
            }

            if (!leaksAnswerName(categoryLabel, displayName)) {
                add(if (en) "Category: $categoryLabel" else "Categoria: $categoryLabel")
            } else {
                add(
                    if (en) "Type: Training without external load"
                    else "Tipo: Treino sem carga externa"
                )
            }

            val primaryMuscles = linkedExercises
                .map { it.exercise.primaryMuscle }
                .distinct()
                .take(3)
            if (primaryMuscles.isNotEmpty()) {
                val list = primaryMuscles.joinToString(", ") { it.localizedLabel(locale) }
                add(if (en) "Muscle focus: $list" else "Foco muscular: $list")
            }

            val safeExerciseNames = linkedExercises
                .asSequence()
                .map { CatalogLocalization.localizeExerciseName(it.exercise, locale) }
                .distinct()
                .sorted()
                .filter { !leaksAnswerName(it, displayName) }
                .take(2)
                .toList()
            if (safeExerciseNames.isNotEmpty()) {
                val list = safeExerciseNames.joinToString(" • ")
                add(if (en) "Usage examples: $list" else "Exemplos de uso: $list")
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.ACCESSORY,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.ACCESSORY, locale),
            questionTitle = if (en) "Identify the accessory" else "Identifique o acessório",
            mediaImage = null,
            isTextFallbackMode = true,
            fallbackClues = clues,
            answerTitle = displayName,
            answerDetails = answerDetails
        )
    }

    fun buildAnatomyContent(
        entry: AcademyAnatomyEntry,
        catalogExercisesForMuscle: List<ExerciseWithEquipment> = emptyList(),
        locale: Locale = AppLocaleHelper.PT_BR
    ): AcademyCardContent {
        val en = AppLocaleHelper.isEnglish(locale)
        val localizedEntry = AcademyLocalization.localize(entry, locale)
        val visualImage = CatalogAssetRegistry.resolveDrawableRes(entry.optionalAssetKey)?.let { resId ->
            ResolvedCatalogImage.EmbeddedDrawable(resId = resId, inherited = false)
        }

        val catalogByNormalizedPtName = catalogExercisesForMuscle.associateBy {
            normalizeForComparison(it.exercise.name)
        }
        val preferredFromCatalog = entry.catalogExampleExercises.mapNotNull { ptExampleName ->
            catalogByNormalizedPtName[normalizeForComparison(ptExampleName)]?.let {
                CatalogLocalization.localizeExerciseName(it.exercise, locale)
            }
        }
        val extraFromCatalog = catalogExercisesForMuscle
            .map { CatalogLocalization.localizeExerciseName(it.exercise, locale) }
            .distinct()
            .sorted()
            .filter { it !in preferredFromCatalog }
        val resolvedExamples = (preferredFromCatalog + extraFromCatalog)
            .distinct()
            .take(3)
            .ifEmpty { localizedEntry.catalogExampleExercises.take(3) }

        val answerDetails = buildList {
            add(
                if (en) "Key muscles: ${localizedEntry.keyMuscles}"
                else "Principais músculos: ${localizedEntry.keyMuscles}"
            )
            add(
                if (en) "Primary function: ${localizedEntry.primaryFunction}"
                else "Função principal: ${localizedEntry.primaryFunction}"
            )
            if (resolvedExamples.isNotEmpty()) {
                val list = resolvedExamples.joinToString(" • ")
                add(if (en) "Exercise examples: $list" else "Exemplos de exercícios: $list")
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.ANATOMY,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.ANATOMY, locale),
            questionTitle = if (en) {
                "Which muscle group matches this description?"
            } else {
                "Qual grupo muscular corresponde a esta descrição?"
            },
            mediaImage = visualImage,
            isTextFallbackMode = false,
            fallbackClues = listOf(
                if (en) "Location: ${localizedEntry.locationSummary}"
                else "Localização: ${localizedEntry.locationSummary}",
                if (en) "Primary function: ${localizedEntry.primaryFunction}"
                else "Função principal: ${localizedEntry.primaryFunction}"
            ),
            answerTitle = entry.muscleGroup.localizedLabel(locale),
            answerDetails = answerDetails
        )
    }

    fun buildTerminologyContent(
        entry: AcademyTerminologyEntry,
        locale: Locale = AppLocaleHelper.PT_BR
    ): AcademyCardContent {
        val en = AppLocaleHelper.isEnglish(locale)
        val localizedEntry = AcademyLocalization.localize(entry, locale)
        val answerDetails = buildList {
            add(localizedEntry.definition)
            localizedEntry.practicalExample?.trim()?.takeIf { it.isNotEmpty() }?.let { example ->
                add(if (en) "Practical example: $example" else "Exemplo prático: $example")
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.TERMINOLOGY,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.TERMINOLOGY, locale),
            questionTitle = if (en) "Answer the concept" else "Responda ao conceito",
            promptHeadline = localizedEntry.question,
            mediaImage = null,
            isTextFallbackMode = false,
            fallbackClues = emptyList(),
            answerTitle = localizedEntry.term,
            answerDetails = answerDetails
        )
    }

    internal fun leaksAnswerName(candidateText: String, forbiddenAnswer: String): Boolean {
        val normCandidate = normalizeForComparison(candidateText)
        val normAnswer = normalizeForComparison(forbiddenAnswer)
        if (normCandidate.isEmpty() || normAnswer.isEmpty()) return false
        if (normCandidate == normAnswer) return true
        if (normCandidate.contains(normAnswer)) return true
        // Avoid leaking multi-word core names (e.g., equipment "Supino Reto" for "Supino Reto com Barra")
        val candidateWords = normCandidate.split(' ').filter { it.isNotEmpty() }
        if (candidateWords.size >= 2 && normAnswer.contains(normCandidate)) {
            return true
        }
        return false
    }

    internal fun sanitizeHintText(rawText: String, forbiddenAnswer: String): String? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null

        val normAnswer = normalizeForComparison(forbiddenAnswer)
        if (normAnswer.isEmpty()) return trimmed

        val distinctiveTokens = extractDistinctiveTokens(normAnswer)

        val cleaned = WORD_REGEX.replace(trimmed) { match ->
            val tokenNorm = normalizeForComparison(match.value)
            if (tokenNorm in distinctiveTokens) "[...]" else match.value
        }

        val collapsed = cleaned
            .replace(Regex("(?:\\[\\.\\.\\.\\](?:\\s+|[,;:-]+)?){2,}"), "[...] ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .trim(',', ';', '-', ':')
            .trim()

        val normCleaned = normalizeForComparison(collapsed)
        if (normCleaned.isEmpty() || normCleaned.contains(normAnswer)) {
            return null
        }

        val remainingWords = normCleaned.split(' ').filter { it.length >= 2 }
        return if (remainingWords.size >= 2) collapsed else null
    }

    internal fun normalizeForComparison(value: String): String =
        value.normalizePtBrSearch()
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

    private fun extractDistinctiveTokens(normalizedAnswer: String): Set<String> {
        val allTokens = normalizedAnswer.split(' ').filter { it.length >= 3 }
        val nonGeneric = allTokens.filter { it.length >= 4 && it !in GENERIC_TOKENS }.toSet()
        return nonGeneric.ifEmpty { allTokens.filter { it.length >= 3 }.toSet() }
    }
}
