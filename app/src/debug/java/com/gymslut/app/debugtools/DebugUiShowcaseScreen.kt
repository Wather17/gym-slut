package com.gymslut.app.debugtools

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutBottomSheet
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutComponentShowcase
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutErrorState
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutWordmark
import com.gymslut.app.core.media.CatalogAssetRegistry
import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.feature.catalog.CatalogMediaThumbnail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugUiShowcaseScreen() {
    val spacing = GymSlutTheme.spacing
    val colors = GymSlutTheme.colors
    var showSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            GymSlutSectionHeader(
                title = "Paleta Cold Monochrome + Razor Pink",
                subtitle = if (colors.isDark) "Tema escuro (Obsidian #050608)" else "Tema claro (Cold Porcelain #F6F8FA)"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                PaletteSwatch("BG", colors.background, colors.onBackground, colors.outlineVariant, Modifier.weight(1f))
                PaletteSwatch("Surface", colors.surface, colors.onSurface, colors.outlineVariant, Modifier.weight(1f))
                PaletteSwatch("High", colors.surfaceContainerHigh, colors.onSurface, colors.outlineVariant, Modifier.weight(1f))
                PaletteSwatch("Primary", colors.primary, colors.onPrimary, colors.primary, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                PaletteSwatch("PrimaryC", colors.primaryContainer, colors.onPrimaryContainer, colors.primary, Modifier.weight(1f))
                PaletteSwatch("Secondary", colors.secondary, colors.onSecondary, colors.secondary, Modifier.weight(1f))
                PaletteSwatch("Outline", colors.outline, colors.pureWhiteFallback(), colors.outline, Modifier.weight(1f))
                PaletteSwatch("Error", colors.error, colors.onError, colors.error, Modifier.weight(1f))
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            GymSlutSectionHeader(
                title = "Wrappers Foundation",
                subtitle = "GymSlutBottomSheet e estados padrão (Empty, Error, Loading)."
            )
            GymSlutSecondaryButton(
                onClick = { showSheet = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Abrir GymSlutBottomSheet")
            }
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                GymSlutEmptyState(
                    title = "Nenhum registro ainda",
                    description = "Estado vazio padronizado em Compose Foundation.",
                    modifier = Modifier.height(180.dp)
                )
            }
            GymSlutErrorState(
                title = "Falha ao carregar dados",
                description = "Tente novamente em instantes.",
                retryLabel = "Tentar novamente",
                onRetry = {}
            )
            GymSlutLoadingState(rows = 2)
            com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    com.gymslut.app.core.designsystem.components.GymSlutInlineSpinner()
                    Text(
                        text = "GymSlutInsetSurface + GymSlutInlineSpinner",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            com.gymslut.app.core.designsystem.components.GymSlutSubTabBar(
                items = listOf(
                    com.gymslut.app.core.designsystem.components.GymSlutSubTabItem("a", "Planos"),
                    com.gymslut.app.core.designsystem.components.GymSlutSubTabItem("b", "Biblioteca"),
                    com.gymslut.app.core.designsystem.components.GymSlutSubTabItem("c", "Academy")
                ),
                selectedId = "a",
                onSelect = {},
                mode = com.gymslut.app.core.designsystem.components.GymSlutSubTabBarMode.SEGMENTED
            )
            com.gymslut.app.core.designsystem.components.GymSlutSubTabBar(
                items = listOf(
                    com.gymslut.app.core.designsystem.components.GymSlutSubTabItem("p", "Planos"),
                    com.gymslut.app.core.designsystem.components.GymSlutSubTabItem("s", "Compras"),
                    com.gymslut.app.core.designsystem.components.GymSlutSubTabItem("b", "Orçamento"),
                    com.gymslut.app.core.designsystem.components.GymSlutSubTabItem("f", "Alimentos")
                ),
                selectedId = "p",
                onSelect = {},
                mode = com.gymslut.app.core.designsystem.components.GymSlutSubTabBarMode.SCROLLABLE_CHIPS,
                contentPadding = androidx.compose.foundation.layout.PaddingValues()
            )
            com.gymslut.app.core.designsystem.components.GymSlutProgressBar(progress = { 0.65f })
        }

        Column(
            modifier = Modifier.padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            GymSlutSectionHeader(
                title = "Marca & Ícones",
                subtitle = "Wordmark gymslut. e monograma vetorial gs."
            )
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.xl),
                    contentAlignment = Alignment.Center
                ) {
                    GymSlutWordmark(fontSize = 34.sp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconMaskPreview("Círculo", CircleShape, Color(0xFF050608), R.drawable.ic_launcher_foreground, null)
                IconMaskPreview("Arredond.", RoundedCornerShape(14.dp), Color(0xFF050608), R.drawable.ic_launcher_foreground, null)
                IconMaskPreview(
                    "Themed",
                    CircleShape,
                    colors.secondaryContainer,
                    R.drawable.ic_launcher_monochrome,
                    ColorFilter.tint(colors.onSecondaryContainer)
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            GymSlutSectionHeader(
                title = "Mídia do Catálogo",
                subtitle = "Placeholders vetoriais Cold Monochrome (aparelhos e músculos)."
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CatalogMediaThumbnail(
                    resolvedImage = ResolvedCatalogImage.EquipmentPlaceholder(EquipmentCategory.MACHINE),
                    contentDescription = "Máquina"
                )
                CatalogMediaThumbnail(
                    resolvedImage = ResolvedCatalogImage.EquipmentPlaceholder(EquipmentCategory.CABLE),
                    contentDescription = "Polia"
                )
                CatalogMediaThumbnail(
                    resolvedImage = ResolvedCatalogImage.EquipmentPlaceholder(EquipmentCategory.FREE_WEIGHT),
                    contentDescription = "Peso livre"
                )
                CatalogMediaThumbnail(
                    resolvedImage = ResolvedCatalogImage.MusclePlaceholder(MuscleGroup.CHEST),
                    contentDescription = "Peito"
                )
                CatalogMediaThumbnail(
                    resolvedImage = ResolvedCatalogImage.MusclePlaceholder(MuscleGroup.CORE),
                    contentDescription = "Core"
                )
            }
        }

        val registeredKeys = CatalogAssetRegistry.registeredKeys.sorted()
        if (registeredKeys.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(horizontal = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                GymSlutSectionHeader(
                    title = "Ilustrações do Catálogo (${registeredKeys.size})",
                    subtitle = "Preview WebP transparente sobre fundo Dark e Light."
                )
                registeredKeys.forEach { key ->
                    val resId = CatalogAssetRegistry.resolveDrawableRes(key) ?: return@forEach
                    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                            ) {
                                EmbeddedAssetPreviewBox(
                                    label = "Dark",
                                    background = Color(0xFF050608),
                                    labelColor = Color(0xFFF1F5F9),
                                    drawableRes = resId,
                                    contentDescription = "$key em fundo escuro",
                                    modifier = Modifier.weight(1f)
                                )
                                EmbeddedAssetPreviewBox(
                                    label = "Light",
                                    background = Color(0xFFF6F8FA),
                                    labelColor = Color(0xFF0B0E14),
                                    drawableRes = resId,
                                    contentDescription = "$key em fundo claro",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        GymSlutComponentShowcase()
    }

    if (showSheet) {
        GymSlutBottomSheet(onDismissRequest = { showSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                Text(
                    text = "GymSlutBottomSheet",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
                Text(
                    text = "Casca flat em surfaceContainerHigh, raio superior 16.dp e handle 36×4.dp.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                GymSlutPrimaryButton(
                    onClick = { showSheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Fechar")
                }
            }
        }
    }
}

private fun com.gymslut.app.core.designsystem.GymSlutColorPalette.pureWhiteFallback(): Color = Color(0xFFFFFFFF)

@Composable
private fun PaletteSwatch(
    label: String,
    container: Color,
    content: Color,
    border: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(container)
            .border(GymSlutTheme.spacing.hairline, border, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = content
        )
    }
}

@Composable
private fun EmbeddedAssetPreviewBox(
    label: String,
    background: Color,
    labelColor: Color,
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(96.dp),
            contentScale = ContentScale.Fit
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor
        )
    }
}

@Composable
private fun IconMaskPreview(
    label: String,
    shape: Shape,
    background: Color,
    drawableRes: Int,
    colorFilter: ColorFilter?
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(shape)
                .background(background),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(drawableRes),
                contentDescription = label,
                modifier = Modifier.size(84.dp),
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GymSlutTheme.colors.onSurfaceVariant
        )
    }
}
