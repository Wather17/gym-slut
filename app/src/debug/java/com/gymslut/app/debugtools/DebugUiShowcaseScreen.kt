package com.gymslut.app.debugtools

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutComponentShowcase
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutWordmark
import com.gymslut.app.core.media.CatalogAssetRegistry
import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.feature.catalog.CatalogMediaThumbnail

@Composable
fun DebugUiShowcaseScreen() {
    val spacing = GymSlutTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg)
    ) {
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
                IconMaskPreview("Círculo", CircleShape, Color.Black, R.drawable.ic_launcher_foreground, null)
                IconMaskPreview("Arredond.", RoundedCornerShape(14.dp), Color.Black, R.drawable.ic_launcher_foreground, null)
                IconMaskPreview(
                    "Themed",
                    CircleShape,
                    MaterialTheme.colorScheme.secondaryContainer,
                    R.drawable.ic_launcher_monochrome,
                    ColorFilter.tint(MaterialTheme.colorScheme.onSecondaryContainer)
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            GymSlutSectionHeader(
                title = "Mídia do Catálogo",
                subtitle = "Placeholders vetoriais Industrial Neon (aparelhos e músculos)."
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
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                            ) {
                                EmbeddedAssetPreviewBox(
                                    label = "Dark",
                                    background = Color(0xFF0D0D0F),
                                    labelColor = Color(0xFFE5E7EB),
                                    drawableRes = resId,
                                    contentDescription = "$key em fundo escuro",
                                    modifier = Modifier.weight(1f)
                                )
                                EmbeddedAssetPreviewBox(
                                    label = "Light",
                                    background = Color(0xFFF7F7FA),
                                    labelColor = Color(0xFF1F2937),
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
