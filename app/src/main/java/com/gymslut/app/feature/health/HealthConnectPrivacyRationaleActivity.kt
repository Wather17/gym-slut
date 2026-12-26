package com.gymslut.app.feature.health

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton

/**
 * Tela de justificativa e privacidade exigida pelo Android Health Connect
 * (Android 13 via `ACTION_SHOW_PERMISSIONS_RATIONALE` e Android 14+ via `VIEW_PERMISSION_USAGE`).
 */
class HealthConnectPrivacyRationaleActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GymSlutTheme {
                HealthConnectPrivacyRationaleScreen(onClose = { finish() })
            }
        }
    }
}

@Composable
internal fun HealthConnectPrivacyRationaleScreen(
    onClose: () -> Unit
) {
    val colors = GymSlutTheme.colors
    Scaffold(containerColor = colors.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GymSlutTheme.spacing.lg, vertical = GymSlutTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.lg)
        ) {
            Text(
                text = stringResource(R.string.health_connect_privacy_title),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary
            )
            Text(
                text = stringResource(R.string.health_connect_privacy_heading),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onBackground
            )
            Text(
                text = stringResource(R.string.health_connect_privacy_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )

            RationaleSectionCard(
                title = stringResource(R.string.health_connect_privacy_data_title),
                body = stringResource(R.string.health_connect_privacy_data_body)
            )
            RationaleSectionCard(
                title = stringResource(R.string.health_connect_privacy_storage_title),
                body = stringResource(R.string.health_connect_privacy_storage_body)
            )
            RationaleSectionCard(
                title = stringResource(R.string.health_connect_privacy_control_title),
                body = stringResource(R.string.health_connect_privacy_control_body)
            )

            Spacer(modifier = Modifier.height(8.dp))
            GymSlutPrimaryButton(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = stringResource(R.string.health_connect_privacy_close))
            }
        }
    }
}

@Composable
private fun RationaleSectionCard(
    title: String,
    body: String
) {
    val colors = GymSlutTheme.colors
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(GymSlutTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.sm)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}
