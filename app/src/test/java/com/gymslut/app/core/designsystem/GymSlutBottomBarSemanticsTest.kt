package com.gymslut.app.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.ui.semantics.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodes
import androidx.compose.ui.test.onNodeWithText
import com.gymslut.app.core.designsystem.components.GymSlutBottomBar
import com.gymslut.app.core.designsystem.components.GymSlutBottomNavItem
import com.gymslut.app.core.preferences.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GymSlutBottomBarSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomBar_exposesEachTabLabelWithoutDuplicatedIconDescription() {
        val labels = listOf("Hoje", "Planos", "Catálogo", "Histórico")
        val items = listOf(
            GymSlutBottomNavItem("today", labels[0], Icons.Outlined.CalendarToday, true) {},
            GymSlutBottomNavItem("plans", labels[1], Icons.AutoMirrored.Outlined.ListAlt, false) {},
            GymSlutBottomNavItem("catalog", labels[2], Icons.Outlined.FitnessCenter, false) {},
            GymSlutBottomNavItem("history", labels[3], Icons.Outlined.History, false) {}
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                GymSlutBottomBar(items = items)
            }
        }

        labels.forEach { label ->
            composeRule.onAllNodes(hasContentDescription(label), useUnmergedTree = true)
                .assertCountEquals(0)
            composeRule.onNodeWithText(label)
                .assertExists()
                .assert(SemanticsMatcher("tab label has no duplicated content description") {
                    !it.config.contains(SemanticsProperties.ContentDescription)
                })
        }
    }
}
