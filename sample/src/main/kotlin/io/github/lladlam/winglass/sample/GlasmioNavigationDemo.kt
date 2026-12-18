// Adapted from Glasmio c0c1950, Copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.sample

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosCardGroupSpacing
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.icons.SfSymbol
import io.github.lladlam.winglass.preference.GlasmioSwitchPreference
import io.github.lladlam.winglass.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.lladlam.winglass.scaffold.GlasmioPinnedListPage
import io.github.lladlam.winglass.ui.GlasmioGroupedList
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioListRowText
import io.github.lladlam.winglass.ui.GlasmioNavigationBarStyle
import io.github.lladlam.winglass.ui.GlasmioPopUpButton
import io.github.lladlam.winglass.ui.GlasmioTabItem
import io.github.lladlam.winglass.ui.GlasmioTopBar
import io.github.lladlam.winglass.ui.GlasmioTopBarStyle

private val DemoNavigationItems = listOf(
    GlasmioTabItem(0, "Home", SfSymbol.House),
    GlasmioTabItem(1, "Favorites", SfSymbol.Heart),
)
private val DemoSearchItem = GlasmioTabItem(2, "Search", SfSymbol.Search)

@Composable
internal fun GlasmioNavigationDemo(back: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(DemoNavigationItems.first().key) }
    var compact by rememberSaveable { mutableStateOf(false) }
    var styleIndex by rememberSaveable { mutableIntStateOf(GlasmioTopBarStyle.Default.ordinal) }
    val style = GlasmioTopBarStyle.entries[styleIndex]
    val progress = animateFloatAsState(
        targetValue = if (compact) 1f else 0f,
        animationSpec = spring(dampingRatio = .8f, stiffness = 438.64908f, visibilityThreshold = .0001f),
        label = "Navigation compact progress",
    )
    if (TraceNavigationDemo) LaunchedEffect(selected, compact, style) {
        println("WG_NAV_DEMO selected=$selected compact=$compact style=${style.name}")
    }
    val pageActive = LocalPortHeaderActionBinding.current?.active != false
    val scroll = rememberLazyListState()
    GlasmioPinnedListPage("Navigation", modifier = Modifier.portObservedScroll(scroll), listState = scroll,
        onNavigateBack = back, verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing)) {
        item(key = "compact") {
            GlasmioGroupedList {
                GlasmioSwitchPreference(
                    title = { GlasmioListRowText("Compact Tab Bar", modifier = Modifier.fillMaxWidth()) },
                    checked = compact,
                    onCheckedChange = { compact = it },
                    showTopSeparator = false,
                )
            }
        }
        item(key = "navigation") {
            GlasmioNavigationBarWithTrailingItem(
                items = DemoNavigationItems, trailingItem = DemoSearchItem, selectedKey = selected,
                onSelected = { selected = it }, onExpand = { compact = false },
                compactProgress = progress, style = GlasmioNavigationBarStyle.Portrait,
                detachTrailingItem = false, compactSize = 48.dp, modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "toolbars") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Toolbars", style = IosTypography.headline, color = LocalGlassColors.current.secondaryContent,
                    modifier = Modifier.padding(horizontal = 20.dp))
                // A shared-scene liquid menu must return keyboard focus to its own launcher.
                GlasmioPopUpButton(
                    GlasmioTopBarStyle.entries, style, { styleIndex = it.ordinal },
                    restoreLauncherFocus = pageActive, label = { it.name },
                )
                GlasmioTopBar("Title", subtitle = "Subtitle", style = style,
                    actions = { GlasmioIconButton("ellipsis", "More", {}) })
            }
        }
    }
}

private val TraceNavigationDemo = java.lang.Boolean.getBoolean("winglass.qa.traceNavigationDemo")
