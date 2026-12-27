package com.gymslut.app.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutSubTabBar
import com.gymslut.app.core.designsystem.components.GymSlutSubTabBarMode
import com.gymslut.app.core.designsystem.components.GymSlutSubTabItem
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.feature.bodyweight.BodyWeightScreen
import com.gymslut.app.feature.health.HealthScreen
import com.gymslut.app.feature.history.HistoryScreen
import kotlinx.coroutines.launch

enum class ProgressHubTab(
    @StringRes val labelRes: Int,
    @StringRes val accessibleLabelRes: Int,
    val usageEvent: UsageEventType
) {
    HISTORY(
        R.string.progress_tab_history,
        R.string.progress_tab_history_cd,
        UsageEventType.SCREEN_HISTORY_OPENED
    ),
    BODY_WEIGHT(
        R.string.progress_tab_body_weight,
        R.string.progress_tab_body_weight_cd,
        UsageEventType.SCREEN_BODY_MEASUREMENTS_OPENED
    ),
    HEALTH(
        R.string.progress_tab_health,
        R.string.progress_tab_health_cd,
        UsageEventType.SCREEN_HEALTH_OPENED
    )
}

/**
 * Hub fino da aba **Progresso** ("Estou evoluindo?").
 *
 * Reúne Histórico, Medidas e Saúde reutilizando as telas existentes
 * sem duplicar estado de domínio nem criar NavHost aninhado.
 * A seção de XP & Gamificação é acessada pelo pill da TopBar e pelo card discreto em Hoje.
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
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }

    val tabs = ProgressHubTab.entries.map { tab ->
        GymSlutSubTabItem(
            id = tab.name,
            label = stringResource(tab.labelRes),
            contentDescription = stringResource(tab.accessibleLabelRes)
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GymSlutSubTabBar(
            items = tabs,
            selectedId = selectedTab.name,
            onSelect = { id ->
                ProgressHubTab.entries.firstOrNull { it.name == id }?.let { newTab ->
                    if (newTab != selectedTab) {
                        selectedTab = newTab
                        scope.launch { onSubTabViewed(newTab.usageEvent) }
                    }
                }
            },
            mode = GymSlutSubTabBarMode.SEGMENTED,
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm)
        )

        when (selectedTab) {
            ProgressHubTab.HISTORY -> HistoryScreen(
                onOpenSessionDetail = onOpenSessionDetail,
                onOpenExerciseHistory = onOpenExerciseHistory
            )
            ProgressHubTab.BODY_WEIGHT -> BodyWeightScreen()
            ProgressHubTab.HEALTH -> HealthScreen(onOpenSettings = onOpenSettings)
        }
    }
}
