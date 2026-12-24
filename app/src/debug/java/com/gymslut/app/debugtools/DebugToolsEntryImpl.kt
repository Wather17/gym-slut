package com.gymslut.app.debugtools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.debug.DebugToolsEntry
import com.gymslut.app.core.designsystem.GymSlutTheme
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

internal fun formatActiveOverridesBanner(
    simulatedDate: LocalDate?,
    timerOverrideSeconds: Int?,
    cloudMode: DebugCloudBackupMode = DebugCloudBackupMode.REAL,
    healthMode: DebugHealthSimulationMode = DebugHealthSimulationMode.REAL
): String? {
    val parts = buildList {
        if (simulatedDate != null) {
            add("Data: ${DebugDateFormatter.formatShort(simulatedDate)}")
        }
        if (timerOverrideSeconds != null) {
            add("Timer: ${timerOverrideSeconds}s")
        }
        if (cloudMode != DebugCloudBackupMode.REAL) {
            add("Nuvem: ${cloudMode.badgeLabel}")
        }
        if (healthMode != DebugHealthSimulationMode.REAL) {
            add("Saúde: ${healthMode.badgeLabel}")
        }
    }
    if (parts.isEmpty()) return null
    return if (parts.size == 1 && cloudMode == DebugCloudBackupMode.REAL && healthMode == DebugHealthSimulationMode.REAL) {
        when {
            simulatedDate != null -> "DEBUG • Data simulada: ${DebugDateFormatter.formatShort(simulatedDate)}"
            timerOverrideSeconds != null -> "DEBUG • Timer forçado: ${timerOverrideSeconds}s"
            else -> "DEBUG • ${parts.first()}"
        }
    } else {
        "DEBUG • ${parts.joinToString(" • ")}"
    }
}

@Singleton
class DebugToolsEntryImpl @Inject constructor(
    private val dateOverrideStore: DebugDateOverrideStore,
    private val timerOverrideStore: DebugTimerOverrideStore,
    private val cloudOverrideStore: DebugCloudBackupOverrideStore? = null,
    private val healthOverrideStore: DebugHealthOverrideStore? = null
) : DebugToolsEntry {

    override val isAvailable: Boolean = true

    @Composable
    override fun ActiveOverridesBanner(onOpenDebugTools: () -> Unit) {
        val simulatedDate by dateOverrideStore.overrideDate.collectAsStateWithLifecycle()
        val timerOverrideSeconds by timerOverrideStore.overrideSeconds.collectAsStateWithLifecycle()
        val cloudMode = cloudOverrideStore?.mode?.collectAsStateWithLifecycle()?.value
            ?: DebugCloudBackupMode.REAL
        val healthMode = healthOverrideStore?.mode?.collectAsStateWithLifecycle()?.value
            ?: DebugHealthSimulationMode.REAL
        val bannerText = formatActiveOverridesBanner(simulatedDate, timerOverrideSeconds, cloudMode, healthMode)
            ?: return

        val spacing = GymSlutTheme.spacing

        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenDebugTools)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            dateOverrideStore.clear()
                            timerOverrideStore.clear()
                            cloudOverrideStore?.clear()
                            healthOverrideStore?.clear()
                        }
                    ) {
                        Text(
                            text = "Resetar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                HorizontalDivider(
                    thickness = spacing.hairline,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }

    @Composable
    override fun DebugToolsScreen(onOpenUiShowcase: () -> Unit) {
        com.gymslut.app.debugtools.DebugToolsScreen(onOpenUiShowcase = onOpenUiShowcase)
    }

    @Composable
    override fun DebugUiShowcaseScreen() {
        com.gymslut.app.debugtools.DebugUiShowcaseScreen()
    }
}
