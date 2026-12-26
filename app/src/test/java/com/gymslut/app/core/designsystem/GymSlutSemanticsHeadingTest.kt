package com.gymslut.app.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutErrorState
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.preferences.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GymSlutSemanticsHeadingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test
    fun sectionHeader_exposesHeadingSemanticsOnTitleOnly() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                GymSlutSectionHeader(title = "Resumo", subtitle = "Detalhes")
            }
        }
        composeRule.onNodeWithText("Resumo").assert(isHeading)
        composeRule.onNodeWithText("Detalhes").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Heading))
    }

    @Test
    fun emptyAndErrorStates_exposeHeadingSemanticsOnTitles() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                Column {
                    GymSlutErrorState(title = "Erro ao carregar", description = "Tente novamente")
                    GymSlutEmptyState(title = "Sem registros", description = "Comece agora")
                }
            }
        }
        composeRule.onNodeWithText("Erro ao carregar").assert(isHeading)
        composeRule.onNodeWithText("Sem registros").assert(isHeading)
        composeRule.onNodeWithText("Tente novamente").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Heading))
    }
}
