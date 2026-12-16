package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.scaffold.GlasmioPullToRefreshBox
import io.github.lladlam.winglass.scaffold.rememberGlasmioHeaderCollapse
import io.github.lladlam.winglass.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun GlasmioListDemo() {
    var reordered by remember { mutableStateOf(listOf("First", "Second", "Third")) }
    var grid by rememberSaveable { mutableStateOf(false) }
    var entries by remember { mutableStateOf((1..24).toList()) }
    var refreshing by remember { mutableStateOf(false) }
    var month by rememberSaveable { mutableStateOf("June 2024") }
    var time by rememberSaveable { mutableStateOf("9:41 AM") }
    var swipeRevealed by remember { mutableStateOf(false) }
    var swipeVisible by rememberSaveable { mutableStateOf(true) }
    var result by rememberSaveable { mutableStateOf("") }
    var listOptions by remember { mutableStateOf(false) }
    val colors = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val listCollapse = rememberGlasmioHeaderCollapse(listState)
    val gridCollapse = rememberGlasmioHeaderCollapse(gridState)
    val collapse = if (grid) gridCollapse else listCollapse
    val refresh: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                try {
                    delay(1400)
                    entries = entries.drop(1) + entries.first()
                    swipeRevealed = false
                    swipeVisible = true
                } finally {
                    refreshing = false
                }
            }
        }
    }
    val pageControls = LocalPortHeaderActionBinding.current
    LaunchedEffect(pageControls?.active) { if (pageControls?.active == false) listOptions = false }
    val headerActions: PortHeaderActions = { interactive ->
        val folded = LocalPortHeaderFolded.current
        GlasmioRetainedToolbarActions(buildList {
            if (!folded) {
                add(GlasmioToolbarSlot("lists.refresh") {
                    GlasmioIconButton("arrow.clockwise", "Refresh", refresh,
                        modifier = Modifier.testTag("port-lists-refresh"), enabled = interactive && !refreshing)
                })
                add(GlasmioToolbarSlot("lists.layout", visualKey = grid) {
                    GlasmioToolbarVisualIconButton(
                        if (grid) "list.bullet" else "rectangle.grid.2x2",
                        if (grid) "Show list" else "Show grid", { grid = !grid },
                        modifier = Modifier.testTag("port-lists-layout"), enabled = interactive,
                    )
                })
            }
            add(GlasmioToolbarSlot("lists.options") {
                if (!interactive) GlasmioButton({}, Modifier.height(44.dp), enabled = false, size = GlasmioButtonSize.Small) { Text("List Options") }
                else GlasmioCascadingMenu(listOptions, { listOptions = it }, title = "List Options",
                    headerActions = listOf(
                        GlasmioCascadingMenuItem("Refresh", systemName = "arrow.clockwise",
                            enabled = !refreshing, onClick = refresh),
                    ), items = listOf(
                        GlasmioCascadingMenuItem("List", systemName = "list.bullet", checked = !grid,
                            subtitle = "Rows and grouped sections", onClick = { grid = false }),
                        GlasmioCascadingMenuItem("Grid", systemName = "rectangle.grid.2x2",
                            checked = grid, subtitle = "Adaptive cards", onClick = { grid = true }),
                        GlasmioCascadingMenuItem("Unavailable", separatorBefore = true,
                            subtitle = "Disabled example", enabled = false),
                    )) {
                    GlasmioButton({ listOptions = true }, Modifier.height(44.dp), size = GlasmioButtonSize.Small) {
                        Text("List Options")
                    }
                }
            })
        })
    }
    val toolbarBound = bindPortHeaderActions(headerActions)
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Lists", style = lerp(IosTypography.largeTitle, IosTypography.headline, collapse.coerceIn(0f, 1f)))
            if (!toolbarBound) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { headerActions(true) }
        }
        if (result.isNotEmpty()) GlasmioGroupedTableFooter(result)
        GlasmioPullToRefreshBox(refreshing, refresh, Modifier.fillMaxSize()) {
            if (grid) {
                LazyVerticalGrid(columns = GridCells.Adaptive(150.dp), state = gridState, modifier = Modifier.fillMaxSize().portObservedScroll(gridState).testTag("lists-demo-grid"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)) {
                    items(entries, key = { it }) { index ->
                        GlasmioCard(Modifier.fillMaxWidth().height(120.dp)) {
                            Text("Item $index", style = IosTypography.headline, modifier = Modifier.padding(20.dp))
                        }
                    }
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize().portObservedScroll(listState),
                    contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item("reorderable") {
                        GlasmioReorderableGroup(reordered, { reordered = it }, "Reorder", "Move up", "Move down") {
                            Text(it, style = IosTypography.body, modifier = Modifier.weight(1f))
                        }
                    }
                    item("grouped") {
                        GlasmioSectionTitle("Grouped")
                        GlasmioGroupedList {
                            GlasmioListRow("Simple row", showTopSeparator = false)
                            GlasmioListRow("Title", subtitle = "Subtitle", detail = "Detail", leading = {
                                Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(colors.accent),
                                    contentAlignment = Alignment.Center) { SfIcon("house.fill", null, size = 16.dp, tint = Color.White) }
                            }, trailing = {
                                SfIcon("star", null, size = 22.dp, tint = colors.accent)
                                SfIcon("chevron.forward", null, size = 15.dp, tint = colors.tertiaryContent)
                            })
                            GlasmioListRow("Value", detail = "Detail")
                            GlasmioListRow("Selection", trailing = { SfIcon("checkmark", "Selected", size = 22.dp, tint = colors.accent) })
                            GlasmioListRow("Information", trailing = { SfIcon("info.circle", "Information", size = 22.dp, tint = colors.accent) })
                            GlasmioListRow("Date and Time", trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    GlasmioListValuePill(month, { month = if (month == "June 2024") "July 2024" else "June 2024" })
                                    GlasmioListValuePill(time, { time = if (time == "9:41 AM") "10:41 AM" else "9:41 AM" })
                                }
                            })
                            val longTitle = "A long row title stays inside its layout and truncates cleanly"
                            GlasmioListRow(titleContent = { Text(longTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = { result = longTitle })
                        }
                        GlasmioGroupedTableFooter("Footer")
                    }
                    item("flat-actions") {
                        GlasmioGroupedList {
                            for ((title, color) in listOf("Action" to colors.accent, "Delete" to colors.destructive)) {
                                GlasmioListRow(titleContent = {
                                    Text(title, Modifier.fillMaxWidth(), color = color, textAlign = TextAlign.Center)
                                }, onClick = { result = title }, trailing = {}, showTopSeparator = title != "Action")
                            }
                            GlasmioListRow("Unavailable", onClick = {}, enabled = false, trailing = {})
                        }
                    }
                    if (swipeVisible) {
                        item("swipe-actions") {
                            GlasmioListSwipeActions(swipeRevealed, { swipeRevealed = it }, actions = {
                                GlasmioListSwipeAction("circle.dashed", { swipeRevealed = false; result = "Action" },
                                    if (colors.isDark) Color(0xFF636366) else Color(0xFFAEAEB2), label = "Action")
                                GlasmioListSwipeAction("circle.dashed", { swipeRevealed = false; result = "Action" },
                                    if (colors.isDark) Color(0xFF0091FF) else Color(0xFF0088FF), label = "Action")
                                GlasmioListSwipeAction("circle.dashed", { swipeRevealed = false; swipeVisible = false },
                                    if (colors.isDark) Color(0xFF30D158) else Color(0xFF34C759), label = "Action")
                            }) {
                                GlasmioListRow("Swipe Actions", subtitle = "Subtitle", detail = "Detail",
                                    showTopSeparator = false, onClick = { swipeRevealed = !swipeRevealed })
                            }
                        }
                    }
                    items(entries, key = { it }) { index ->
                        GlasmioCard(Modifier.fillMaxWidth()) {
                            GlasmioListRow("Item $index", showTopSeparator = false, onClick = { result = "Item $index" })
                        }
                    }
                }
            }
        }
    }
}
