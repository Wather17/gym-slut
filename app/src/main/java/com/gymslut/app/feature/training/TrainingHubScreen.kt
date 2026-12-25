package com.gymslut.app.feature.training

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
import androidx.annotation.StringRes
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.gymSlutSegmentedButtonColors
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.feature.academy.AcademyDashboardScreen
import com.gymslut.app.feature.catalog.CatalogScreen
import com.gymslut.app.feature.plans.PlansScreen

enum class TrainingHubTab(
    val labelPtBr: String,
    val usageEvent: UsageEventType,
    @StringRes val labelRes: Int
) {
    PLANS("Planos", UsageEventType.SCREEN_PLANS_OPENED, R.string.training_hub_tab_plans),
    LIBRARY("Biblioteca", UsageEventType.SCREEN_CATALOG_OPENED, R.string.training_hub_tab_library),
    ACADEMY("Academy", UsageEventType.SCREEN_ACADEMY_OPENED, R.string.training_hub_tab_academy)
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
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }

    LaunchedEffect(selectedTab) {
        if (selectedTab != TrainingHubTab.PLANS) {
            onSubTabViewed(selectedTab.usageEvent)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.sm)
        ) {
            TrainingHubTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = TrainingHubTab.entries.size
                    ),
                    colors = gymSlutSegmentedButtonColors()
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        when (selectedTab) {
            TrainingHubTab.PLANS -> PlansScreen(onOpenPlan = onOpenPlan)
            TrainingHubTab.LIBRARY -> CatalogScreen(
                onOpenAcademy = { selectedTab = TrainingHubTab.ACADEMY }
            )
            TrainingHubTab.ACADEMY -> AcademyDashboardScreen(
                onStartStudy = onOpenAcademyStudy,
                onOpenSettings = onOpenAcademySettings
            )
        }
    }
}
