package com.gymslut.app.core.academy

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
import com.gymslut.app.data.model.ExerciseWithEquipment
import java.io.File
import java.text.Normalizer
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
 * aplicando política rígida de mídia e sanitização contra vazamento do nome do item na frente.
 */
object AcademyFallbackPromptBuilder {

    private val DIACRITICS_REGEX = Regex("\\p{Mn}+")
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val WORD_REGEX = Regex("[\\p{L}\\p{Nd}]+")

    private val GENERIC_TOKENS = setOf(
        "de", "da", "do", "das", "dos", "em", "na", "no", "nas", "nos", "com", "sem",
        "para", "por", "pela", "pelo", "ate", "uma", "uns", "umas", "que", "seu", "sua",
        "maquina", "banco", "barra", "polia", "cadeira", "mesa", "peso", "corporal",
        "halter", "halteres", "cabo", "reto", "inclinado", "declinado", "alta", "baixa",
        "horizontal", "vertical", "sentado", "sentada", "pe", "livre", "regulavel",
        "articulada", "unilateral", "bilateral", "duplo", "dupla", "simples", "fixa"
    )

    fun categoryLabelPtBr(category: AcademyCardCategory): String = when (category) {
        AcademyCardCategory.EQUIPMENT -> "Aparelhos"
        AcademyCardCategory.EXERCISE -> "Exercícios"
        AcademyCardCategory.MUSCLE_GROUP -> "Grupos Musculares"
        AcademyCardCategory.ACCESSORY -> "Acessórios"
        AcademyCardCategory.ANATOMY -> "Anatomia"
        AcademyCardCategory.TERMINOLOGY -> "Terminologia"
    }

    fun buildCardContent(
        card: AcademyCardEntity,
        equipmentById: Map<Long, EquipmentEntity>,
        exercisesById: Map<Long, ExerciseWithEquipment>,
        exercisesByEquipmentId: Map<Long, List<ExerciseWithEquipment>>,
        fileResolver: (String?) -> File?
    ): AcademyCardContent? {
        return when (card.category) {
            AcademyCardCategory.EQUIPMENT -> {
                val sourceId = card.sourceId ?: return null
                val equipment = equipmentById[sourceId] ?: return null
                buildEquipmentContent(
                    equipment = equipment,
                    linkedExercises = exercisesByEquipmentId[equipment.id].orEmpty(),
                    fileResolver = fileResolver
                )
            }

            AcademyCardCategory.EXERCISE -> {
                val sourceId = card.sourceId ?: return null
                val exercise = exercisesById[sourceId] ?: return null
                buildExerciseContent(
                    item = exercise,
                    fileResolver = fileResolver
                )
            }

            AcademyCardCategory.MUSCLE_GROUP -> {
                val sourceId = card.sourceId ?: return null
                val exercise = exercisesById[sourceId] ?: return null
                buildMuscleGroupContent(item = exercise)
            }

            AcademyCardCategory.ACCESSORY -> {
                val sourceId = card.sourceId ?: return null
                val equipment = equipmentById[sourceId] ?: return null
                val guide = AcademyAccessoryGuideSeedData.findByStableKey(card.stableKey) ?: return null
                buildAccessoryContent(
                    equipment = equipment,
                    guide = guide,
                    linkedExercises = exercisesByEquipmentId[equipment.id].orEmpty(),
                    fileResolver = fileResolver
                )
            }

            AcademyCardCategory.ANATOMY -> {
                val entry = AcademyAnatomySeedData.findByStableKey(card.stableKey) ?: return null
                val catalogExercisesForMuscle = exercisesById.values
                    .filter { it.exercise.primaryMuscle == entry.muscleGroup }
                buildAnatomyContent(
                    entry = entry,
                    catalogExercisesForMuscle = catalogExercisesForMuscle
                )
            }

            AcademyCardCategory.TERMINOLOGY -> {
                val entry = AcademyTerminologySeedData.findByStableKey(card.stableKey) ?: return null
                buildTerminologyContent(entry = entry)
            }
        }
    }

    fun buildEquipmentContent(
        equipment: EquipmentEntity,
        linkedExercises: List<ExerciseWithEquipment> = emptyList(),
        fileResolver: (String?) -> File?
    ): AcademyCardContent {
        val resolved = CatalogImageResolver.resolveEquipment(equipment, fileResolver)
        val visualImage = resolved.takeIf { it.isRealOrEmbedded }

        val answerDetails = buildList {
            add("Categoria: ${equipment.category.labelPtBr}")
            if (equipment.notes.isNotBlank()) {
                add("Observações: ${equipment.notes.trim()}")
            }
            val muscles = linkedExercises
                .flatMap { listOfNotNull(it.exercise.primaryMuscle, it.exercise.secondaryMuscle) }
                .distinct()
                .take(4)
            if (muscles.isNotEmpty()) {
                add("Músculos atendidos: ${muscles.joinToString(", ") { it.labelPtBr }}")
            }
        }

        if (visualImage != null) {
            return AcademyCardContent(
                category = AcademyCardCategory.EQUIPMENT,
                categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.EQUIPMENT),
                questionTitle = "Qual é este aparelho?",
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = equipment.name,
                answerDetails = answerDetails
            )
        }

        val clues = buildList {
            if (!leaksAnswerName(equipment.category.labelPtBr, equipment.name)) {
                add("Categoria: ${equipment.category.labelPtBr}")
            } else {
                add("Tipo: Treino livre sem máquina dedicada")
            }

            val sanitizedNote = sanitizeHintText(
                rawText = equipment.notes,
                forbiddenAnswer = equipment.name
            )
            if (sanitizedNote != null) {
                add("Dica de uso: $sanitizedNote")
            }

            val primaryMuscles = linkedExercises
                .map { it.exercise.primaryMuscle }
                .distinct()
                .take(3)
            if (primaryMuscles.isNotEmpty()) {
                add("Foco muscular: ${primaryMuscles.joinToString(", ") { it.labelPtBr }}")
            }

            val safeExerciseNames = linkedExercises
                .asSequence()
                .map { it.exercise.name }
                .sorted()
                .filter { !leaksAnswerName(it, equipment.name) }
                .take(2)
                .toList()
            if (safeExerciseNames.isNotEmpty()) {
                add("Exemplos de uso: ${safeExerciseNames.joinToString(" • ")}")
            }

            if (size == 1) {
                add("Sem foto cadastrada — identifique pela categoria ou adicione foto/dica no Catálogo.")
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.EQUIPMENT,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.EQUIPMENT),
            questionTitle = "Identifique o aparelho",
            mediaImage = null,
            isTextFallbackMode = true,
            fallbackClues = clues,
            answerTitle = equipment.name,
            answerDetails = answerDetails
        )
    }

    fun buildExerciseContent(
        item: ExerciseWithEquipment,
        fileResolver: (String?) -> File?
    ): AcademyCardContent {
        val exercise = item.exercise
        val resolvedOwn = CatalogImageResolver.resolveExerciseOwnOrNull(
            exerciseCustomPath = exercise.customImagePath,
            exerciseDefaultKey = exercise.defaultImageKey,
            fileResolver = fileResolver
        )
        val visualImage = resolvedOwn?.takeIf { it.isRealOrEmbedded && !it.isInheritedFromEquipment }

        val answerDetails = buildList {
            add("Músculo principal: ${exercise.primaryMuscle.labelPtBr}")
            exercise.secondaryMuscle?.let { add("Músculo secundário: ${it.labelPtBr}") }
            add("Aparelho: ${item.equipmentName}")
            add("Rastreamento: ${exercise.trackingType.labelPtBr}")
            if (exercise.notes.isNotBlank()) {
                add("Observações: ${exercise.notes.trim()}")
            }
        }

        if (visualImage != null) {
            return AcademyCardContent(
                category = AcademyCardCategory.EXERCISE,
                categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.EXERCISE),
                questionTitle = "Qual é este exercício?",
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = exercise.name,
                answerDetails = answerDetails
            )
        }

        val clues = buildList {
            add("Músculo principal: ${exercise.primaryMuscle.labelPtBr}")
            exercise.secondaryMuscle?.let {
                add("Músculo secundário: ${it.labelPtBr}")
            }
            if (leaksAnswerName(item.equipmentName, exercise.name)) {
                add("Aparelho: ${item.equipmentCategory.labelPtBr}")
            } else {
                add("Aparelho: ${item.equipmentName}")
            }
            add("Rastreamento: ${exercise.trackingType.labelPtBr}")

            val sanitizedExerciseNote = sanitizeHintText(
                rawText = exercise.notes,
                forbiddenAnswer = exercise.name
            )
            if (sanitizedExerciseNote != null) {
                add("Dica: $sanitizedExerciseNote")
            } else {
                val sanitizedEquipNote = sanitizeHintText(
                    rawText = item.equipmentNotes,
                    forbiddenAnswer = exercise.name
                )
                if (sanitizedEquipNote != null) {
                    add("Dica do aparelho: $sanitizedEquipNote")
                }
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.EXERCISE,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.EXERCISE),
            questionTitle = "Identifique o exercício",
            mediaImage = null,
            isTextFallbackMode = true,
            fallbackClues = clues,
            answerTitle = exercise.name,
            answerDetails = answerDetails
        )
    }

    fun buildMuscleGroupContent(item: ExerciseWithEquipment): AcademyCardContent {
        val exercise = item.exercise
        val answerDetails = buildList {
            add("Músculo principal: ${exercise.primaryMuscle.labelPtBr}")
            exercise.secondaryMuscle?.let {
                add("Músculo secundário: ${it.labelPtBr}")
            }
            add("Aparelho: ${item.equipmentName}")
        }
        return AcademyCardContent(
            category = AcademyCardCategory.MUSCLE_GROUP,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.MUSCLE_GROUP),
            questionTitle = "Qual grupo muscular este exercício trabalha?",
            promptHeadline = exercise.name,
            mediaImage = null,
            isTextFallbackMode = false,
            fallbackClues = emptyList(),
            answerTitle = exercise.primaryMuscle.labelPtBr,
            answerDetails = answerDetails
        )
    }

    fun buildAccessoryContent(
        equipment: EquipmentEntity,
        guide: AcademyAccessoryGuide,
        linkedExercises: List<ExerciseWithEquipment> = emptyList(),
        fileResolver: (String?) -> File?
    ): AcademyCardContent {
        val resolved = CatalogImageResolver.resolveEquipment(equipment, fileResolver)
        val visualImage = resolved.takeIf { it.isRealOrEmbedded }

        val answerDetails = buildList {
            add("Finalidade: ${guide.purpose}")
            add("Uso seguro: ${guide.safetyNote}")
            add("Categoria: ${equipment.category.labelPtBr}")
            if (equipment.notes.isNotBlank()) {
                add("Observações: ${equipment.notes.trim()}")
            }
            val exampleExercises = linkedExercises
                .asSequence()
                .map { it.exercise.name }
                .distinct()
                .sorted()
                .take(3)
                .toList()
            if (exampleExercises.isNotEmpty()) {
                add("Exemplos no catálogo: ${exampleExercises.joinToString(" • ")}")
            }
        }

        if (visualImage != null) {
            return AcademyCardContent(
                category = AcademyCardCategory.ACCESSORY,
                categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.ACCESSORY),
                questionTitle = "Qual é este acessório e para que serve?",
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = equipment.name,
                answerDetails = answerDetails
            )
        }

        val clues = buildList {
            val safeCue = if (leaksAnswerName(guide.frontCue, equipment.name)) {
                sanitizeHintText(guide.frontCue, equipment.name)
            } else {
                guide.frontCue.trim().takeIf { it.isNotEmpty() }
            }
            if (safeCue != null) {
                add("Descrição: $safeCue")
            }

            if (!leaksAnswerName(equipment.category.labelPtBr, equipment.name)) {
                add("Categoria: ${equipment.category.labelPtBr}")
            } else {
                add("Tipo: Treino sem carga externa")
            }

            val primaryMuscles = linkedExercises
                .map { it.exercise.primaryMuscle }
                .distinct()
                .take(3)
            if (primaryMuscles.isNotEmpty()) {
                add("Foco muscular: ${primaryMuscles.joinToString(", ") { it.labelPtBr }}")
            }

            val safeExerciseNames = linkedExercises
                .asSequence()
                .map { it.exercise.name }
                .distinct()
                .sorted()
                .filter { !leaksAnswerName(it, equipment.name) }
                .take(2)
                .toList()
            if (safeExerciseNames.isNotEmpty()) {
                add("Exemplos de uso: ${safeExerciseNames.joinToString(" • ")}")
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.ACCESSORY,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.ACCESSORY),
            questionTitle = "Identifique o acessório",
            mediaImage = null,
            isTextFallbackMode = true,
            fallbackClues = clues,
            answerTitle = equipment.name,
            answerDetails = answerDetails
        )
    }

    fun buildAnatomyContent(
        entry: AcademyAnatomyEntry,
        catalogExercisesForMuscle: List<ExerciseWithEquipment> = emptyList()
    ): AcademyCardContent {
        val visualImage = CatalogAssetRegistry.resolveDrawableRes(entry.optionalAssetKey)?.let { resId ->
            ResolvedCatalogImage.EmbeddedDrawable(resId = resId, inherited = false)
        }

        val catalogByNormalizedName = catalogExercisesForMuscle.associateBy {
            normalizeForComparison(it.exercise.name)
        }
        val preferredFromCatalog = entry.catalogExampleExercises.mapNotNull { exampleName ->
            catalogByNormalizedName[normalizeForComparison(exampleName)]?.exercise?.name
        }
        val extraFromCatalog = catalogExercisesForMuscle
            .map { it.exercise.name }
            .distinct()
            .sorted()
            .filter { it !in preferredFromCatalog }
        val resolvedExamples = (preferredFromCatalog + extraFromCatalog)
            .distinct()
            .take(3)
            .ifEmpty { entry.catalogExampleExercises.take(3) }

        val answerDetails = buildList {
            add("Principais músculos: ${entry.keyMuscles}")
            add("Função principal: ${entry.primaryFunction}")
            if (resolvedExamples.isNotEmpty()) {
                add("Exemplos de exercícios: ${resolvedExamples.joinToString(" • ")}")
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.ANATOMY,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.ANATOMY),
            questionTitle = "Qual grupo muscular corresponde a esta descrição?",
            mediaImage = visualImage,
            isTextFallbackMode = false,
            fallbackClues = listOf(
                "Localização: ${entry.locationSummary}",
                "Função principal: ${entry.primaryFunction}"
            ),
            answerTitle = entry.muscleGroup.labelPtBr,
            answerDetails = answerDetails
        )
    }

    fun buildTerminologyContent(
        entry: AcademyTerminologyEntry
    ): AcademyCardContent {
        val answerDetails = buildList {
            add(entry.definition)
            entry.practicalExample?.trim()?.takeIf { it.isNotEmpty() }?.let { example ->
                add("Exemplo prático: $example")
            }
        }

        return AcademyCardContent(
            category = AcademyCardCategory.TERMINOLOGY,
            categoryLabelPtBr = categoryLabelPtBr(AcademyCardCategory.TERMINOLOGY),
            questionTitle = "Responda ao conceito",
            promptHeadline = entry.question,
            mediaImage = null,
            isTextFallbackMode = false,
            fallbackClues = emptyList(),
            answerTitle = entry.term,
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

    internal fun normalizeForComparison(value: String): String {
        val nfd = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(nfd, "")
            .lowercase(Locale.ROOT)
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    private fun extractDistinctiveTokens(normalizedAnswer: String): Set<String> {
        val allTokens = normalizedAnswer.split(' ').filter { it.length >= 3 }
        val nonGeneric = allTokens.filter { it.length >= 4 && it !in GENERIC_TOKENS }.toSet()
        return nonGeneric.ifEmpty { allTokens.filter { it.length >= 3 }.toSet() }
    }
}
