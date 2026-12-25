package com.gymslut.app.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.gymSlutSegmentedButtonColors
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.feature.bodyweight.BodyWeightScreen
import com.gymslut.app.feature.gamification.GamificationScreen
import com.gymslut.app.feature.health.HealthScreen
import com.gymslut.app.feature.history.HistoryScreen

enum class ProgressHubTab(
    val labelPtBr: String,
    val accessibleLabelPtBr: String,
    @StringRes val labelRes: Int,
    @StringRes val accessibleLabelRes: Int,
    val usageEvent: UsageEventType
) {
    HISTORY(
        "Histórico", // i18n-ignore: legacy labelPtBr property
        "Histórico", // i18n-ignore: legacy labelPtBr property
        R.string.progress_tab_history,
        R.string.progress_tab_history_cd,
        UsageEventType.SCREEN_HISTORY_OPENED
    ),
    BODY_WEIGHT(
        "Medidas",
        "Medidas corporais",
        R.string.progress_tab_body_weight,
        R.string.progress_tab_body_weight_cd,
        UsageEventType.SCREEN_BODY_MEASUREMENTS_OPENED
    ),
    HEALTH(
        "Saúde", // i18n-ignore: legacy labelPtBr property
        "Saúde", // i18n-ignore: legacy labelPtBr property
        R.string.progress_tab_health,
        R.string.progress_tab_health_cd,
        UsageEventType.SCREEN_HEALTH_OPENED
    ),
    GAMIFICATION(
        "Nível", // i18n-ignore: legacy labelPtBr property
        "Gamificação e conquistas", // i18n-ignore: legacy labelPtBr property
        R.string.progress_tab_gamification,
        R.string.progress_tab_gamification_cd,
        UsageEventType.SCREEN_GAMIFICATION_OPENED
    )
}

/**
 * Hub fino da aba **Progresso** ("Estou evoluindo?").
 *
 * Reúne Histórico, Medidas, Saúde e Gamificação reutilizando as telas existentes
 * sem duplicar estado de domínio nem criar NavHost aninhado.
 */
@Composable
fun ProgressHubScreen(
    onOpenSessionDetail: (Long) -> Unit,
    onOpenExerciseHistory: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onSubTabViewed: suspend (UsageEventType) -> Unit = {},
    initialTab: ProgressHubTab = ProgressHubTab.HISTORY
) {
    val spacing = GymSlutTheme.spacing
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }

    LaunchedEffect(selectedTab) {
        if (selectedTab != ProgressHubTab.HISTORY) {
            onSubTabViewed(selectedTab.usageEvent)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.sm)
        ) {
            ProgressHubTab.entries.forEachIndexed { index, tab ->
                val accessibleLabel = stringResource(tab.accessibleLabelRes)
                SegmentedButton(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    modifier = Modifier.semantics {
                        contentDescription = accessibleLabel
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = ProgressHubTab.entries.size
                    ),
                    colors = gymSlutSegmentedButtonColors()
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        when (selectedTab) {
            ProgressHubTab.HISTORY -> HistoryScreen(
                onOpenSessionDetail = onOpenSessionDetail,
                onOpenExerciseHistory = onOpenExerciseHistory,
                onOpenBodyWeight = { selectedTab = ProgressHubTab.BODY_WEIGHT },
                onOpenHealth = { selectedTab = ProgressHubTab.HEALTH }
            )
            ProgressHubTab.BODY_WEIGHT -> BodyWeightScreen()
            ProgressHubTab.HEALTH -> HealthScreen(onOpenSettings = onOpenSettings)
            ProgressHubTab.GAMIFICATION -> GamificationScreen(onOpenSettings = onOpenSettings)
        }
    }
}
