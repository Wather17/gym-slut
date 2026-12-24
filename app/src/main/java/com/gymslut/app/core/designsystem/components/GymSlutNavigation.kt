package com.gymslut.app.core.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme

data class GymSlutBottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymSlutTopBar(
    title: @Composable () -> Unit,
    showBackButton: Boolean,
    backContentDescription: String,
    onBackClick: () -> Unit,
    showSettingsAction: Boolean,
    settingsContentDescription: String,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = GymSlutTheme.colors
    Column(modifier = modifier) {
        TopAppBar(
            title = title,
            navigationIcon = {
                if (showBackButton) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = backContentDescription
                        )
                    }
                }
            },
            actions = {
                if (showSettingsAction) {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = settingsContentDescription
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colors.background,
                scrolledContainerColor = colors.background,
                navigationIconContentColor = colors.onBackground,
                titleContentColor = colors.onBackground,
                actionIconContentColor = colors.onSurfaceVariant
            )
        )
        HorizontalDivider(
            thickness = GymSlutTheme.spacing.hairline,
            color = colors.outlineVariant
        )
    }
}

@Composable
fun GymSlutBottomBar(
    items: List<GymSlutBottomNavItem>,
    modifier: Modifier = Modifier
) {
    val colors = GymSlutTheme.colors
    Column(modifier = modifier) {
        HorizontalDivider(
            thickness = GymSlutTheme.spacing.hairline,
            color = colors.outlineVariant
        )
        NavigationBar(
            containerColor = colors.background,
            contentColor = colors.onBackground,
            tonalElevation = 0.dp
        ) {
            items.forEach { item ->
                NavigationBarItem(
                    selected = item.selected,
                    onClick = item.onClick,
                    icon = {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null
                        )
                    },
                    label = {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant
                    )
                )
            }
        }
    }
}
