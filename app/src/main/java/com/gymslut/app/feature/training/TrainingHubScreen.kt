package com.gymslut.app.feature.training

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.annotation.StringRes
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutSubTabBar
import com.gymslut.app.core.designsystem.components.GymSlutSubTabBarMode
import com.gymslut.app.core.designsystem.components.GymSlutSubTabItem
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.feature.academy.AcademyDashboardScreen
import com.gymslut.app.feature.catalog.CatalogScreen
import com.gymslut.app.feature.plans.PlansScreen
import kotlinx.coroutines.launch

enum class TrainingHubTab(
    val usageEvent: UsageEventType,
    @StringRes val labelRes: Int
) {
    PLANS(UsageEventType.SCREEN_PLANS_OPENED, R.string.training_hub_tab_plans),
    LIBRARY(UsageEventType.SCREEN_CATALOG_OPENED, R.string.training_hub_tab_library),
    ACADEMY(UsageEventType.SCREEN_ACADEMY_OPENED, R.string.training_hub_tab_academy)
}

/**
 * Hub fino da aba **Treino** ("Meus treinos e biblioteca").
 *
 * Reúne Planos, Biblioteca (antigo Catálogo) e Gym Academy reutilizando as telas existentes
 * sem duplicar estado de domínio nem criar NavHost aninhado.
 */
@Composable
fun TrainingHubScreen(
    onOpenPlan: (Long) -> Unit,
    onOpenAcademyStudy: () -> Unit,
    onOpenAcademySettings: () -> Unit,
    onSubTabViewed: suspend (UsageEventType) -> Unit = {},
    initialTab: TrainingHubTab = TrainingHubTab.PLANS
) {
    val spacing = GymSlutTheme.spacing
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }

    val selectTab: (TrainingHubTab) -> Unit = { newTab ->
        if (newTab != selectedTab) {
            selectedTab = newTab
            scope.launch { onSubTabViewed(newTab.usageEvent) }
        }
    }

    val tabs = TrainingHubTab.entries.map { tab ->
        GymSlutSubTabItem(id = tab.name, label = stringResource(tab.labelRes))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GymSlutSubTabBar(
            items = tabs,
            selectedId = selectedTab.name,
            onSelect = { id -> TrainingHubTab.entries.firstOrNull { it.name == id }?.let(selectTab) },
            mode = GymSlutSubTabBarMode.SEGMENTED,
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm)
        )

        when (selectedTab) {
            TrainingHubTab.PLANS -> PlansScreen(onOpenPlan = onOpenPlan)
            TrainingHubTab.LIBRARY -> CatalogScreen(
                onOpenAcademy = { selectTab(TrainingHubTab.ACADEMY) }
            )
            TrainingHubTab.ACADEMY -> AcademyDashboardScreen(
                onStartStudy = onOpenAcademyStudy,
                onOpenSettings = onOpenAcademySettings
            )
        }
    }
}
