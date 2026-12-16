// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.segmentedControlBackground
import io.github.lladlam.winglass.scaffold.glasmioHorizontalContentPadding
import io.github.lladlam.winglass.scaffold.glasmioHorizontalEdgeToEdge

/** Scrollable capsule tabs. Selection is controlled by the caller and exposed to accessibility. */
@Composable
fun <T> GlasmioScrollableTabRow(
    items: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val colors = LocalGlassColors.current
    LazyRow(
        modifier = modifier.selectableGroup().glasmioHorizontalEdgeToEdge(),
        contentPadding = glasmioHorizontalContentPadding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Items have no per-item state. Positional keys also allow generic values whose toString collides.
        items(items) { (value, label) ->
            val isSelected = value == selected
            Text(
                text = label,
                color = if (isSelected) Color.White else colors.content,
                style = IosTypography.subheadline,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .background(
                        if (isSelected) colors.prominentContainer.copy(alpha = 1f)
                        else colors.segmentedControlBackground,
                        Capsule(),
                    )
                    .selectable(
                        selected = isSelected,
                        interactionSource = null,
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelected(value) },
                    )
                    .padding(horizontal = 15.dp, vertical = 7.dp),
            )
        }
    }
}
