package com.gymslut.app.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.gymslut.app.core.designsystem.GymSlutTheme

enum class GymSlutSubTabBarMode {
    /** Ideal para 2–3 sub-abas curtas dentro de um hub ou tela. */
    SEGMENTED,

    /** Ideal para 4+ sub-abas ou rótulos mais longos em `fontScale = 1.5f`. */
    SCROLLABLE_CHIPS
}

data class GymSlutSubTabItem(
    val id: String,
    val label: String,
    val contentDescription: String? = null
)

/**
 * Barra unificada de sub-abas intra-hub do Gym Slut.
 *
 * - [GymSlutSubTabBarMode.SEGMENTED] reutiliza [gymSlutSegmentedButtonColors] e shape consistente.
 * - [GymSlutSubTabBarMode.SCROLLABLE_CHIPS] reutiliza [GymSlutFilterChip] em [LazyRow].
 */
@Composable
fun GymSlutSubTabBar(
    items: List<GymSlutSubTabItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    mode: GymSlutSubTabBarMode = if (items.size <= 3) {
        GymSlutSubTabBarMode.SEGMENTED
    } else {
        GymSlutSubTabBarMode.SCROLLABLE_CHIPS
    },
    contentPadding: PaddingValues = PaddingValues(
        horizontal = GymSlutTheme.spacing.lg,
        vertical = GymSlutTheme.spacing.sm
    ),
    segmentedBaseShape: CornerBasedShape = MaterialTheme.shapes.small,
    labelStyle: TextStyle? = MaterialTheme.typography.labelMedium,
    barTestTag: String? = null
) {
    val spacing = GymSlutTheme.spacing
    val rowModifier = if (barTestTag != null) {
        modifier.testTag(barTestTag)
    } else {
        modifier
    }

    when (mode) {
        GymSlutSubTabBarMode.SEGMENTED -> {
            SingleChoiceSegmentedButtonRow(
                modifier = rowModifier.fillMaxWidth()
            ) {
                items.forEachIndexed { index, item ->
                    val cdModifier = if (item.contentDescription != null) {
                        Modifier.semantics { contentDescription = item.contentDescription }
                    } else {
                        Modifier
                    }
                    SegmentedButton(
                        selected = item.id == selectedId,
                        onClick = { onSelect(item.id) },
                        modifier = cdModifier,
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = items.size,
                            baseShape = segmentedBaseShape
                        ),
                        colors = gymSlutSegmentedButtonColors()
                    ) {
                        Text(
                            text = item.label,
                            style = labelStyle ?: LocalTextStyle.current,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        GymSlutSubTabBarMode.SCROLLABLE_CHIPS -> {
            LazyRow(
                modifier = rowModifier.fillMaxWidth(),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                items(items, key = { it.id }) { item ->
                    val cdModifier = if (item.contentDescription != null) {
                        Modifier.semantics { contentDescription = item.contentDescription }
                    } else {
                        Modifier
                    }
                    GymSlutFilterChip(
                        selected = item.id == selectedId,
                        onClick = { onSelect(item.id) },
                        label = item.label,
                        modifier = cdModifier
                    )
                }
            }
        }
    }
}
