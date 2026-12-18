package io.github.lladlam.winglass.sample

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.glass.glasmioMenuAnchor
import io.github.lladlam.winglass.glass.rememberGlasmioMenuAnchorState
import io.github.lladlam.winglass.ui.*
import kotlinx.coroutines.launch

@Composable
internal fun GlasmioMenusDemo(dark: Boolean, onDark: (Boolean) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var selection by rememberSaveable { mutableStateOf("Default") }
    var result by rememberSaveable { mutableStateOf("") }
    var alert by rememberSaveable { mutableStateOf(false) }
    var inputAlert by rememberSaveable { mutableStateOf(false) }
    var nestedMenu by remember { mutableStateOf(false) }
    var appearancePopover by remember { mutableStateOf(false) }
    var appearanceBounds by remember { mutableStateOf<Rect?>(null) }
    var name by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

    val pageControls = LocalPortHeaderActionBinding.current
    val pageActive by rememberUpdatedState(pageControls?.active != false)
    val alertLauncher = remember { FocusRequester() }
    val nameLauncher = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val restoreLauncher: (FocusRequester) -> Unit = { launcher ->
        scope.launch {
            // Restore once the closing overlay is unmounted, not while it still owns focus.
            withFrameNanos { }
            if (pageActive && !alert && !inputAlert && !nestedMenu && !expanded && !appearancePopover)
                launcher.requestFocus()
        }
    }
    LaunchedEffect(pageControls?.active) {
        if (pageControls?.active == false) {
            expanded = false
            nestedMenu = false
            appearancePopover = false
            alert = false
            inputAlert = false
        }
    }
    val toolbarAnchor = rememberGlasmioMenuAnchorState()
    val headerActions: PortHeaderActions = { interactive ->
        val folded = LocalPortHeaderFolded.current
        GlasmioRetainedToolbarActions(buildList {
            if (!folded) add(GlasmioToolbarSlot("menus.appearance", visualKey = dark) {
                GlasmioToolbarVisualIconButton(
                    if (dark) "sun.max" else "moon", if (dark) "Light appearance" else "Dark appearance",
                    onClick = { onDark(!dark) }, modifier = Modifier.testTag("port-menus-appearance"), enabled = interactive,
                )
            })
            add(GlasmioToolbarSlot("menus.ellipsis") {
                if (!interactive) GlasmioIconButton("ellipsis", null, {}, enabled = false)
                else GlasmioMenu(expanded, { expanded = it }, itemCount = if (folded) 5 else 4, menuAnchorState = toolbarAnchor, anchor = {
                    GlasmioIconButton("ellipsis", "Menu", { expanded = true },
                        Modifier.glasmioMenuAnchor(toolbarAnchor).testTag("port-menus-toolbar-menu")
                            .glasmioMenuGesture(onOpenMenu = { expanded = true }, mouseLongPress = true))
                }) { backdrop, close ->
                    if (folded) GlasmioMenuItem(if (dark) "Light appearance" else "Dark appearance",
                        { onDark(!dark); close() }, systemName = if (dark) "sun.max" else "moon", backdrop = backdrop)
                    GlasmioMenuItem("Favorite", { result = "Favorite"; close() }, systemName = "heart", backdrop = backdrop)
                    GlasmioMenuItem("Duplicate", { result = "Duplicate"; close() }, systemName = "plus.square.on.square", backdrop = backdrop)
                    GlasmioMenuItem("Unavailable", {}, systemName = "nosign", enabled = false, backdrop = backdrop)
                    GlasmioMenuItem("Delete", { result = "Delete"; close() }, systemName = "trash", destructive = true, backdrop = backdrop)
                }
            })
        })
    }
    val toolbarBound = bindPortHeaderActions(headerActions)
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().portObservedScroll(scroll).verticalScroll(scroll).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Menus", style = IosTypography.largeTitle)
            if (!toolbarBound) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { headerActions(true) }
        }
        GlasmioGroupedList {
            MenusPopupRow(selection.takeIf { it in MenusPopupChoices } ?: MenusPopupChoices.first()) {
                selection = it
                result = it
            }
            GlasmioListRow("Alert", modifier = Modifier.focusRequester(alertLauncher), onClick = { alert = true })
            GlasmioListRow("Input Alert", modifier = Modifier.focusRequester(nameLauncher), onClick = { inputAlert = true })
        }
        // Keep both launchers at their content width when the window becomes too narrow.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlasmioCascadingMenu(nestedMenu, { nestedMenu = it }, items = listOf(
                GlasmioCascadingMenuItem("Sort By", systemName = "arrow.up.arrow.down", children = listOf(
                    GlasmioCascadingMenuItem("Name", checked = selection == "Name",
                        onClick = { selection = "Name"; result = "Name" }),
                    GlasmioCascadingMenuItem("Recent", checked = selection == "Recent",
                        onClick = { selection = "Recent"; result = "Recent" }),
                )),
                GlasmioCascadingMenuItem("Favorite", systemName = "heart", onClick = { result = "Favorite" }),
            ), headerActions = listOf(
                GlasmioCascadingMenuItem("Download", systemName = "arrow.down.circle.fill", onClick = { result = "Download" }),
                GlasmioCascadingMenuItem("Favorite", systemName = "star.fill", onClick = { result = "Favorite" }),
                GlasmioCascadingMenuItem("Share", systemName = "arrowshape.turn.up.forward.fill", onClick = { result = "Share" }),
            ), title = "Options") {
                GlasmioButton({ nestedMenu = true },
                    Modifier.glasmioMenuGesture(onOpenMenu = { nestedMenu = true }, mouseLongPress = true),
                    size = GlasmioButtonSize.Medium) { Text("Cascading Menu") }
            }
            GlasmioPopover(appearancePopover, { appearancePopover = false }, adaptToSheet = false,
                anchorBoundsInWindow = appearanceBounds, anchor = {
                    GlasmioTooltip("Change appearance") {
                        GlasmioButton({ appearancePopover = true }, modifier = Modifier.onGloballyPositioned {
                            appearanceBounds = it.boundsInWindow()
                        }, size = GlasmioButtonSize.Medium) { Text("Popover") }
                    }
                }) {
                Text("Appearance", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = IosTypography.headline)
                GlasmioMenuSwitchItem("Dark Mode", dark, onDark, Modifier.testTag("popover-dark-mode"))
            }
        }
        if (result.isNotEmpty()) GlasmioGroupedTableFooter(result)
    }
    GlasmioAlertDialog(visible = alert, onDismissRequest = { alert = false }, title = "Save Changes?",
        message = "Your changes will appear in this sample.", buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", { alert = false }, GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec("Save", { result = "Saved"; alert = false }),
        )) {
        RestoreMenuLauncherOnExit(alertLauncher, restoreLauncher)
    }
    GlasmioAlertDialog(visible = inputAlert, onDismissRequest = { inputAlert = false }, title = "Name",
        buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", { inputAlert = false }, GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec("Done", { result = name.text.trim(); inputAlert = false }, enabled = name.text.isNotBlank()),
        )) {
        RestoreMenuLauncherOnExit(nameLauncher, restoreLauncher)
        GlasmioAlertFieldGroup { GlasmioAlertTextField(name, { name = it }, "Name") }
    }
}

@Composable
private fun RestoreMenuLauncherOnExit(launcher: FocusRequester, restore: (FocusRequester) -> Unit) {
    val onExit by rememberUpdatedState(restore)
    DisposableEffect(launcher) {
        onDispose { onExit(launcher) }
    }
}

private val MenusPopupChoices = listOf("Default", "Recent", "Name")

@Composable
private fun MenusPopupRow(selected: String, onSelected: (String) -> Unit) {
    // Measure both children at the full available width rather than squeezing the title
    // beside the button. The same anchor node stays mounted when the row reflows, so the
    // active popup, chosen value and keyboard focus do not depend on the layout branch.
    Layout(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        content = {
            Text("Pop-up Button", style = IosTypography.body, color = LocalGlassColors.current.content)
            Box {
                GlasmioPopUpButton(MenusPopupChoices, selected, onSelected, restoreLauncherFocus = true, label = { it })
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val title = measurables[0].measure(loose)
        val selector = measurables[1].measure(loose)
        val width = constraints.maxWidth
        val inline = title.width + 12.dp.roundToPx() + selector.width <= width
        val inset = 8.dp.roundToPx()
        val contentHeight = if (inline) maxOf(52.dp.roundToPx(), title.height, selector.height)
            else 2 * inset + title.height + 4.dp.roundToPx() + selector.height
        val height = contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            title.placeRelative(0, if (inline) (height - title.height) / 2 else inset)
            selector.placeRelative(width - selector.width, if (inline) (height - selector.height) / 2
                else inset + title.height + 4.dp.roundToPx())
        }
    }
}
