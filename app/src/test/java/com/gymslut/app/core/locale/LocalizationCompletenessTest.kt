package com.gymslut.app.core.locale

import com.gymslut.app.core.academy.AcademyFallbackPromptBuilder
import com.gymslut.app.core.academy.AcademyIntervalFormatter
import com.gymslut.app.core.gamification.GamificationAchievementCategory
import com.gymslut.app.core.gamification.GamificationAchievementId
import com.gymslut.app.core.gamification.GamificationDomain
import com.gymslut.app.core.gamification.GamificationRankTier
import com.gymslut.app.core.gamification.localizedDescription
import com.gymslut.app.core.gamification.localizedLabel
import com.gymslut.app.core.gamification.localizedTitle
import com.gymslut.app.core.media.AssetFeedbackItemType
import com.gymslut.app.core.media.AssetFeedbackReason
import com.gymslut.app.core.time.WeekdayLabels
import com.gymslut.app.core.workout.ExerciseHistoryMetric
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.local.localization.AcademyLocalization
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.FoodLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.local.localization.localizedSymbol
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.filterCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LocalizationCompletenessTest {

    private val en = Locale.ENGLISH
    private val pt = Locale.forLanguageTag("pt-BR")

    @Test
    fun appLanguage_parsesTagsAndFallsBackSafely() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags(""))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromLanguageTags("pt-BR"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromLanguageTags("pt"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTags("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTags("en-US"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTags("en-GB,pt-BR"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags("ja-JP"))
        assertTrue(AppLanguage.SYSTEM.toLocaleListCompat().isEmpty)
        assertEquals("en", AppLanguage.ENGLISH.toLocaleListCompat().toLanguageTags())
        assertEquals("pt-BR", AppLanguage.PORTUGUESE.toLocaleListCompat().toLanguageTags())
    }

    @Test
    fun catalogSeed_hasCompleteEnglishTranslations() {
        val (missingEq, missingEx) = CatalogLocalization.verifySeedCoverage()
        assertEquals("Missing equipment translations: $missingEq", emptyList<String>(), missingEq)
        assertEquals("Missing exercise translations: $missingEx", emptyList<String>(), missingEx)
    }

    @Test
    fun foodSeed_hasCompleteEnglishTranslations() {
        val missingFoods = FoodLocalization.verifySeedCoverage()
        assertEquals("Missing food translations: $missingFoods", emptyList<String>(), missingFoods)
    }

    @Test
    fun academySeeds_haveCompleteEnglishTranslations() {
        val (missingAcc, missingAnat, missingTerms) = AcademyLocalization.verifySeedCoverage()
        assertEquals("Missing accessory translations: $missingAcc", emptyList<String>(), missingAcc)
        assertEquals("Missing anatomy translations: $missingAnat", emptyList<String>(), missingAnat)
        assertEquals("Missing terminology translations: $missingTerms", emptyList<String>(), missingTerms)
    }

    @Test
    fun bilingualExerciseSearch_matchesPtAndEnWithoutDuplicatesOrDiacriticIssues() {
        val squat = ExerciseWithEquipment(
            exercise = ExerciseEntity(
                id = 1L,
                name = "Agachamento Livre",
                primaryMuscle = MuscleGroup.QUADS,
                secondaryMuscle = MuscleGroup.GLUTES,
                equipmentId = 10L,
                isCustom = false,
                defaultImageKey = "ex_agachamento_livre"
            ),
            equipmentName = "Barra Reta",
            equipmentCategory = EquipmentCategory.FREE_WEIGHT,
            equipmentDefaultImageKey = "eq_barra_reta",
            equipmentIsCustom = false
        )
        val bench = ExerciseWithEquipment(
            exercise = ExerciseEntity(
                id = 2L,
                name = "Supino Reto com Barra",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscle = MuscleGroup.TRICEPS,
                equipmentId = 11L,
                isCustom = false,
                defaultImageKey = "ex_supino_reto_com_barra"
            ),
            equipmentName = "Supino Reto",
            equipmentCategory = EquipmentCategory.BENCH_RACK,
            equipmentDefaultImageKey = "eq_supino_reto",
            equipmentIsCustom = false
        )
        val customSameName = ExerciseWithEquipment(
            exercise = ExerciseEntity(
                id = 3L,
                name = "Agachamento Livre",
                primaryMuscle = MuscleGroup.QUADS,
                equipmentId = 12L,
                isCustom = true,
                defaultImageKey = null
            ),
            equipmentName = "Barra Especial",
            equipmentCategory = EquipmentCategory.FREE_WEIGHT,
            equipmentIsCustom = true
        )
        val catalog = listOf(squat, bench, customSameName)

        // PT query finds default and custom with matching PT name (no duplicates)
        val ptResult = catalog.filterCatalog("AGACHAMENTO", null)
        assertEquals(listOf(1L, 3L), ptResult.map { it.exercise.id })

        // EN query finds ONLY default exercise, NEVER custom exercise even with identical PT name
        val enResult = catalog.filterCatalog("squat", null)
        assertEquals(listOf(1L), enResult.map { it.exercise.id })

        // Equipment bilingual search works in EN and PT
        assertEquals(listOf(1L), catalog.filterCatalog("straight barbell", null).map { it.exercise.id })
        assertEquals(listOf(2L), catalog.filterCatalog("flat bench", null).map { it.exercise.id })

        // Display name respects locale and custom protection
        assertEquals("Squat (Barbell Back Squat)", CatalogLocalization.localizeExerciseName(squat.exercise, en))
        assertEquals("Agachamento Livre", CatalogLocalization.localizeExerciseName(squat.exercise, pt))
        assertEquals("Agachamento Livre", CatalogLocalization.localizeExerciseName(customSameName.exercise, en))
    }

    @Test
    fun renamedDefaultEquipmentExerciseAndFood_areNeverAutoTranslated() {
        val renamedExercise = ExerciseEntity(
            id = 5L,
            name = "Agachamento da Academia",
            primaryMuscle = MuscleGroup.QUADS,
            equipmentId = 1L,
            isCustom = false,
            defaultImageKey = "ex_agachamento_livre",
            notes = "Minha nota pessoal"
        )
        assertEquals("Agachamento da Academia", CatalogLocalization.localizeExerciseName(renamedExercise, en))
        assertEquals("Minha nota pessoal", CatalogLocalization.localizeExerciseNotes(renamedExercise, en))

        val customEquipment = EquipmentEntity(
            id = 6L,
            name = "Supino Reto",
            category = EquipmentCategory.BENCH_RACK,
            isCustom = true,
            notes = "Pegadores na linha do meio do peito"
        )
        assertEquals("Supino Reto", CatalogLocalization.localizeEquipmentName(customEquipment, en))
        assertEquals("Pegadores na linha do meio do peito", CatalogLocalization.localizeEquipmentNotes(customEquipment, en))
        assertEquals(listOf("supino reto"), CatalogLocalization.equipmentSearchTerms(customEquipment))

        val defaultFood = FoodSeedData.defaultFoods.first { it.stableKey == "frango" }
        assertEquals("Chicken", FoodLocalization.localizedName(defaultFood, en))
        assertEquals("Frango", FoodLocalization.localizedName(defaultFood, pt))
        assertTrue(FoodLocalization.searchTerms(defaultFood).contains("chicken"))
        assertTrue(FoodLocalization.searchTerms(defaultFood).contains("frango"))

        val renamedFood = defaultFood.copy(name = "Frango caipira local", notes = "Da feira")
        assertEquals("Frango caipira local", FoodLocalization.localizedName(renamedFood, en))
        assertEquals("Da feira", FoodLocalization.localizedNotes(renamedFood, en))

        val customFood = FoodItemEntity(
            id = 99L,
            stableKey = "custom_frango",
            name = "Frango",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 120.0,
            proteinGrams = 20.0,
            carbsGrams = 0.0,
            fatGrams = 3.0
        )
        assertEquals("Frango", FoodLocalization.localizedName(customFood, en))
    }

    @Test
    fun allDomainEnumsAndHelpers_provideNonBlankEnglishLabels() {
        EquipmentCategory.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        MuscleGroup.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        ExerciseTrackingType.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        FoodUnit.entries.forEach {
            assertTrue(it.localizedLabel(en).isNotBlank())
            assertTrue(it.localizedSymbol(en).isNotBlank())
        }
        FoodPrepState.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        FoodCategory.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        MealType.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        MealPracticality.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        ShoppingPriority.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        AcademyCardCategory.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        AcademyCardSourceType.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        GamificationDomain.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        GamificationRankTier.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        GamificationAchievementCategory.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        GamificationAchievementId.entries.forEach {
            assertTrue(it.localizedTitle(en).isNotBlank())
            assertTrue(it.localizedDescription(en).isNotBlank())
        }
        AssetFeedbackItemType.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        AssetFeedbackReason.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        ExerciseHistoryMetric.entries.forEach { assertTrue(it.localizedLabel(en).isNotBlank()) }
        (1..7).forEach {
            assertTrue(WeekdayLabels.fullName(it, en).isNotBlank())
            assertTrue(WeekdayLabels.shortName(it, en).isNotBlank())
        }
        assertEquals("Monday", WeekdayLabels.fullName(1, en))
        assertEquals("Segunda-feira", WeekdayLabels.fullName(1, pt))
    }

    @Test
    fun academyHelpers_localizeContentAndIntervalsInEnglish() {
        assertEquals("1 day", AcademyIntervalFormatter.formatDays(1, en))
        assertEquals("5 days", AcademyIntervalFormatter.formatDays(5, en))
        assertEquals("2 months", AcademyIntervalFormatter.formatDays(60, en))
        assertEquals("1.5 years", AcademyIntervalFormatter.formatDays(548, en))
        assertEquals("1 dia", AcademyIntervalFormatter.formatDays(1, pt))

        val term = AcademyTerminologySeedData.defaultTerms.first()
        val cardContentEn = AcademyFallbackPromptBuilder.buildTerminologyContent(term, en)
        assertEquals("Set", cardContentEn.answerTitle)
        assertEquals("Terminology", cardContentEn.categoryLabelPtBr)
        assertFalse(cardContentEn.questionTitle.contains("Responda"))

        val anatomy = AcademyAnatomySeedData.defaultEntries.first { it.muscleGroup == MuscleGroup.CHEST }
        val anatEn = AcademyFallbackPromptBuilder.buildAnatomyContent(anatomy, locale = en)
        assertEquals("Chest", anatEn.answerTitle)
        assertTrue(anatEn.fallbackClues.any { it.startsWith("Location:") })

        val accessory = AcademyAccessoryGuideSeedData.defaultGuides.first()
        val localizedAcc = AcademyLocalization.localize(accessory, en)
        assertTrue(localizedAcc.purpose.contains("compound", ignoreCase = true))
        assertEquals(CatalogSeedData.defaultEquipment.size, CatalogLocalization.equipmentEntries.size)
    }
}
