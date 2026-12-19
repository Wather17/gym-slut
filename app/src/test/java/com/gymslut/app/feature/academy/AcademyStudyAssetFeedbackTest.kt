package com.gymslut.app.feature.academy

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.BuildConfig
import com.gymslut.app.R
import com.gymslut.app.core.academy.AcademyCardContent
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.media.AssetFeedbackReason
import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AcademyStudyAssetFeedbackTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun menuIsHiddenForTextFallbackLocalPhotoAndPlaceholderCards() {
        // 1. Modo textual (sem imagem)
        val fallbackCard = sampleStudyCard(
            category = AcademyCardCategory.EXERCISE,
            mediaImage = null,
            isTextFallbackMode = true,
            defaultImageKey = "ex_supino_reto"
        )
        // 2. Foto customizada local (mesmo se defaultImageKey existir no banco — privacidade!)
        val localPhotoCard = sampleStudyCard(
            category = AcademyCardCategory.EQUIPMENT,
            mediaImage = ResolvedCatalogImage.LocalFile(File("/tmp/private_user_photo.jpg")),
            isTextFallbackMode = false,
            defaultImageKey = "eq_leg_press_45"
        )
        // 3. Placeholder de equipamento
        val placeholderCard = sampleStudyCard(
            category = AcademyCardCategory.EQUIPMENT,
            mediaImage = ResolvedCatalogImage.EquipmentPlaceholder(EquipmentCategory.MACHINE),
            isTextFallbackMode = false,
            defaultImageKey = "eq_leg_press_45"
        )
        // 4. EmbeddedDrawable com chave inválida (proteção contra path injection)
        val invalidKeyCard = sampleStudyCard(
            category = AcademyCardCategory.EQUIPMENT,
            mediaImage = ResolvedCatalogImage.EmbeddedDrawable(R.drawable.ic_launcher_foreground),
            isTextFallbackMode = false,
            defaultImageKey = "../invalid"
        )
        // 5. Categoria MUSCLE_GROUP
        val muscleCard = sampleStudyCard(
            category = AcademyCardCategory.MUSCLE_GROUP,
            mediaImage = ResolvedCatalogImage.EmbeddedDrawable(R.drawable.ic_launcher_foreground),
            isTextFallbackMode = false,
            defaultImageKey = "ex_supino_reto"
        )

        assertNull(fallbackCard.resolveAssetFeedbackTarget())
        assertNull(localPhotoCard.resolveAssetFeedbackTarget())
        assertNull(placeholderCard.resolveAssetFeedbackTarget())
        assertNull(invalidKeyCard.resolveAssetFeedbackTarget())
        assertNull(muscleCard.resolveAssetFeedbackTarget())

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                AcademyStudyScreenContent(
                    state = AcademyStudyUiState(
                        isLoading = false,
                        currentCard = localPhotoCard,
                        isAnswerRevealed = false,
                        remainingDueCount = 1,
                        remainingNewCount = 0
                    ),
                    onRevealAnswer = {},
                    onSubmitRating = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Mais opções do cartão").assertDoesNotExist()
    }

    @Test
    fun embeddedDrawableCard_opensReportDialogAndBuildsPrefilledGitHubUrlWithoutRevealingAnswer() {
        var revealClicked = false
        var openedUrl: String? = null

        val embeddedCard = sampleStudyCard(
            category = AcademyCardCategory.EXERCISE,
            mediaImage = ResolvedCatalogImage.EmbeddedDrawable(R.drawable.ic_launcher_foreground),
            isTextFallbackMode = false,
            defaultImageKey = "ex_puxada_frontal",
            answerTitle = "Puxada Frontal na Polia"
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                AcademyStudyScreenContent(
                    state = AcademyStudyUiState(
                        isLoading = false,
                        currentCard = embeddedCard,
                        isAnswerRevealed = false,
                        remainingDueCount = 2,
                        remainingNewCount = 3
                    ),
                    onRevealAnswer = { revealClicked = true },
                    onSubmitRating = {},
                    onOpenExternalUrl = { url ->
                        openedUrl = url
                        true
                    }
                )
            }
        }

        // Tocar no menu ⋮ não deve revelar a resposta do flashcard
        composeRule.onNodeWithContentDescription("Mais opções do cartão")
            .assertIsDisplayed()
            .performClick()
        assertFalse(revealClicked)

        composeRule.onNodeWithText("Reportar imagem")
            .assertIsDisplayed()
            .performClick()

        // Seleciona motivo e digita comentário
        composeRule.onNodeWithText(AssetFeedbackReason.WEIRD_POSTURE.optionLabel)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText("Comentário (opcional)")
            .performScrollTo()
            .performTextInput("Pegada invertida no desenho")

        composeRule.onNodeWithText("Abrir issue no GitHub")
            .performScrollTo()
            .performClick()

        val url = openedUrl
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://github.com/Wather17/gym-slut/issues/new?template=asset-feedback.yml&"))
        val decoded = URLDecoder.decode(url, StandardCharsets.UTF_8.name())
        assertTrue(decoded.contains("item_name=Puxada Frontal na Polia"))
        assertTrue(decoded.contains("item_type=exercise"))
        assertTrue(decoded.contains("default_image_key=ex_puxada_frontal"))
        assertTrue(
            decoded.contains(
                "asset_path=https://github.com/Wather17/gym-slut/blob/main/app/src/main/res/drawable-nodpi/ex_puxada_frontal.webp"
            )
        )
        assertTrue(decoded.contains("reason=Postura/execução estranha"))
        assertTrue(decoded.contains("app_version=${BuildConfig.VERSION_NAME}"))
        assertTrue(decoded.contains("comment=Pegada invertida no desenho"))

        // Dialog é fechado após abertura com sucesso
        composeRule.onNodeWithText("Abrir issue no GitHub").assertDoesNotExist()
    }

    @Test
    fun whenNoBrowserIsAvailable_showsFriendlyMessageAndAllowsCopyingReportToClipboard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val embeddedCard = sampleStudyCard(
            category = AcademyCardCategory.EQUIPMENT,
            mediaImage = ResolvedCatalogImage.EmbeddedDrawable(R.drawable.ic_launcher_foreground),
            isTextFallbackMode = false,
            defaultImageKey = "eq_leg_press_45",
            answerTitle = "Leg Press 45°"
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                AcademyStudyScreenContent(
                    state = AcademyStudyUiState(
                        isLoading = false,
                        currentCard = embeddedCard,
                        isAnswerRevealed = true,
                        remainingDueCount = 1,
                        remainingNewCount = 0
                    ),
                    onRevealAnswer = {},
                    onSubmitRating = {},
                    onOpenExternalUrl = { false } // simula ActivityNotFoundException
                )
            }
        }

        composeRule.onNodeWithContentDescription("Mais opções do cartão").performClick()
        composeRule.onNodeWithText("Reportar imagem").performClick()
        composeRule.onNodeWithText("Abrir issue no GitHub").performScrollTo().performClick()

        // Mensagem amigável exibida e dialog permanece aberto com opção de copiar relatório
        composeRule.onNodeWithText(
            "Nenhum navegador encontrado para abrir o GitHub",
            substring = true
        ).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Copiar relatório")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        // Snackbar de confirmação + conteúdo copiado no ClipboardManager real do Android
        composeRule.onNodeWithText("Relatório copiado para a área de transferência.")
            .assertIsDisplayed()

        val copiedText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        assertNotNull(copiedText)
        assertTrue(copiedText!!.contains("Leg Press 45°"))
        assertTrue(copiedText.contains("`eq_leg_press_45`"))
        assertTrue(
            copiedText.contains(
                "https://github.com/Wather17/gym-slut/blob/main/app/src/main/res/drawable-nodpi/eq_leg_press_45.webp"
            )
        )
        assertTrue(copiedText.contains(BuildConfig.VERSION_NAME))
    }

    @Test
    fun resolveReportableDefaultImageKey_returnsKeyOnlyForValidEmbeddedDrawable() {
        val equipment = EquipmentEntity(
            id = 10L,
            name = "Leg Press 45°",
            category = EquipmentCategory.MACHINE,
            defaultImageKey = "eq_leg_press_45",
            customImagePath = "equipment/private.jpg"
        )
        val exercise = ExerciseWithEquipment(
            exercise = ExerciseEntity(
                id = 20L,
                name = "Supino Reto",
                primaryMuscle = MuscleGroup.CHEST,
                equipmentId = 10L,
                defaultImageKey = "ex_supino_reto",
                customImagePath = "exercises/private.jpg"
            ),
            equipmentName = equipment.name,
            equipmentCategory = equipment.category
        )
        val equipmentById = mapOf(10L to equipment)
        val exercisesById = mapOf(20L to exercise)
        val embedded = ResolvedCatalogImage.EmbeddedDrawable(R.drawable.ic_launcher_foreground)
        val localFile = ResolvedCatalogImage.LocalFile(File("/tmp/private.jpg"))

        assertEquals(
            "eq_leg_press_45",
            resolveReportableDefaultImageKey(
                category = AcademyCardCategory.EQUIPMENT,
                sourceId = 10L,
                mediaImage = embedded,
                equipmentById = equipmentById,
                exercisesById = exercisesById
            )
        )
        assertEquals(
            "ex_supino_reto",
            resolveReportableDefaultImageKey(
                category = AcademyCardCategory.EXERCISE,
                sourceId = 20L,
                mediaImage = embedded,
                equipmentById = equipmentById,
                exercisesById = exercisesById
            )
        )
        // Nunca expõe para foto local, placeholder, null ou MUSCLE_GROUP
        assertNull(
            resolveReportableDefaultImageKey(
                category = AcademyCardCategory.EQUIPMENT,
                sourceId = 10L,
                mediaImage = localFile,
                equipmentById = equipmentById,
                exercisesById = exercisesById
            )
        )
        assertNull(
            resolveReportableDefaultImageKey(
                category = AcademyCardCategory.EQUIPMENT,
                sourceId = 10L,
                mediaImage = ResolvedCatalogImage.EquipmentPlaceholder(EquipmentCategory.MACHINE),
                equipmentById = equipmentById,
                exercisesById = exercisesById
            )
        )
        assertNull(
            resolveReportableDefaultImageKey(
                category = AcademyCardCategory.MUSCLE_GROUP,
                sourceId = 20L,
                mediaImage = embedded,
                equipmentById = equipmentById,
                exercisesById = exercisesById
            )
        )
        assertNull(
            resolveReportableDefaultImageKey(
                category = AcademyCardCategory.EQUIPMENT,
                sourceId = null,
                mediaImage = embedded,
                equipmentById = equipmentById,
                exercisesById = exercisesById
            )
        )
    }

    @Test
    fun openAssetFeedbackUrl_launchesActionViewAndHandlesActivityNotFoundOrUnsafeSchemes() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val startedIntents = mutableListOf<Intent>()
        val capturingContext = object : ContextWrapper(baseContext) {
            override fun startActivity(intent: Intent) {
                startedIntents += intent
            }
        }
        val failingContext = object : ContextWrapper(baseContext) {
            override fun startActivity(intent: Intent) {
                throw ActivityNotFoundException("No browser installed")
            }
        }

        val url = "https://github.com/Wather17/gym-slut/issues/new?template=asset-feedback.yml"
        assertTrue(openAssetFeedbackUrl(capturingContext, url))
        assertEquals(1, startedIntents.size)
        assertEquals(Intent.ACTION_VIEW, startedIntents.single().action)
        assertEquals(url, startedIntents.single().dataString)

        assertFalse(openAssetFeedbackUrl(failingContext, url))
        assertFalse(openAssetFeedbackUrl(capturingContext, "file:///etc/passwd"))
        assertFalse(openAssetFeedbackUrl(capturingContext, "javascript:alert(1)"))
    }

    private fun sampleStudyCard(
        category: AcademyCardCategory,
        mediaImage: ResolvedCatalogImage?,
        isTextFallbackMode: Boolean,
        defaultImageKey: String?,
        answerTitle: String = "Leg Press 45°"
    ): AcademyStudyCardUi = AcademyStudyCardUi(
        cardId = 42L,
        stableKey = "${category.name.lowercase()}:42",
        state = AcademyCardState.REVIEW,
        requestKey = "req-42",
        defaultImageKey = defaultImageKey,
        content = AcademyCardContent(
            category = category,
            categoryLabelPtBr = when (category) {
                AcademyCardCategory.EQUIPMENT -> "Aparelhos"
                AcademyCardCategory.EXERCISE -> "Exercícios"
                else -> "Grupos Musculares"
            },
            questionTitle = if (category == AcademyCardCategory.EQUIPMENT) {
                "Qual é este aparelho?"
            } else {
                "Qual é este exercício?"
            },
            mediaImage = mediaImage,
            isTextFallbackMode = isTextFallbackMode,
            answerTitle = answerTitle,
            answerDetails = listOf("Detalhe de teste")
        ),
        ratingOptions = listOf(
            AcademyRatingOptionUi(AcademyRating.AGAIN, "Errei", "1 min"),
            AcademyRatingOptionUi(AcademyRating.HARD, "Difícil", "1 dia"),
            AcademyRatingOptionUi(AcademyRating.GOOD, "Bom", "4 dias"),
            AcademyRatingOptionUi(AcademyRating.EASY, "Fácil", "7 dias")
        )
    )
}
