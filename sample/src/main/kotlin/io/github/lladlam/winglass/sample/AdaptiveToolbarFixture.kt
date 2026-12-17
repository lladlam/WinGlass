package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.GlassBackdropHostWithTrackedSource
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.glass.render.LocalGlassAdaptiveLuminanceRange
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioMenu
import io.github.lladlam.winglass.ui.GlasmioMenuItem
import io.github.lladlam.winglass.ui.glasmioMenuGesture
import io.github.lladlam.winglass.ui.GlasmioToolbarActionGroup
import io.github.lladlam.winglass.scaffold.GlasmioToolbarActionStyle

internal class BackdropCaptureFixtureInput {
    var swatch by mutableIntStateOf(0)
        private set
    var translate by mutableIntStateOf(0)
        private set

    fun dispatch(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        return when (event.key) {
            Key.F6 -> { swatch = (swatch + 1) % 3; println("WG_SOURCE_SWATCH $swatch"); true }
            Key.F7 -> { translate = if (translate == 0) 1 else 0; println("WG_SOURCE_LAYER $translate"); true }
            else -> false
        }
    }
}

/** Exercises both member foregrounds and the contact shader without a mock backdrop. */
@Composable
internal fun AdaptiveToolbarFixture(
    dark: Boolean, rtl: Boolean, reduced: Boolean, separated: Boolean, menuTone: Boolean,
    captureInput: BackdropCaptureFixtureInput? = null,
) {
    var lane by remember { mutableIntStateOf(1) }
    var menu by remember { mutableStateOf(false) }
    val style = if (separated) GlasmioToolbarActionStyle.Separated else GlasmioToolbarActionStyle.Merged
    GlasmioTheme(isDark = dark, appearance = GlassAppearance(
        adaptiveColorScheme = true, reduceTransparency = reduced,
    )) {
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalGlassAdaptiveLuminanceRange provides (.2f.. .5f)) {
            val source: @Composable BoxScope.() -> Unit = {
                Canvas(Modifier.fillMaxSize()) {
                    val width = size.width / 3f
                    val middle = when (captureInput?.swatch) {
                        1 -> Color(0xffd52779)
                        2 -> Color(0xff35c695)
                        else -> Color(0xff555555)
                    }
                    listOf(Color(0xff181818), middle, Color(0xffdadada)).forEachIndexed { i, color ->
                        drawRect(color, Offset(width * i, 0f), Size(width + 1f, size.height))
                    }
                }
                if (captureInput != null) Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                    Box(Modifier.absoluteOffset(350.dp, 213.dp).size(220.dp, 28.dp)
                        .graphicsLayer { translationY = (captureInput.translate * 125).dp.toPx() }
                        .background(Color(0xff3032ef)))
                }
            }
            val overlay: @Composable BoxScope.() -> Unit = {
                Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                    GlasmioToolbarActionGroup(Modifier.absoluteOffset((100 + 300 * lane).dp, 115.dp), style) {
                        GlasmioIconButton(onClick = { println("WG_TOOLBAR_ACTION primary") }, size = 52.dp) {
                            Box(Modifier.size(13.dp).background(LocalContentColor.current))
                        }
                        val anchor: @Composable () -> Unit = {
                            GlasmioIconButton(onClick = {
                                if (menuTone) menu = true else println("WG_TOOLBAR_ACTION sibling")
                            }, size = 52.dp, modifier = if (menuTone && captureInput != null) {
                                Modifier.glasmioMenuGesture(onOpenMenu = { menu = true }, mouseLongPress = true)
                            } else Modifier) {
                                Box(Modifier.size(13.dp).background(LocalContentColor.current))
                                Box(Modifier.align(Alignment.BottomCenter).size(8.dp).background(Color(0xff29bb76)))
                            }
                        }
                        if (!menuTone) anchor() else GlasmioMenu(
                            expanded = menu, onExpandedChange = { menu = it }, itemCount = 3,
                            anchor = anchor, forceBelowAnchor = true,
                        ) { backdrop, close ->
                            GlasmioMenuItem("Favorite", { println("WG_TONE_PICK favorite"); close() }, backdrop = backdrop)
                            GlasmioMenuItem("Duplicate", { println("WG_TONE_PICK duplicate"); close() }, backdrop = backdrop)
                            GlasmioMenuItem("Delete", { println("WG_TONE_PICK delete"); close() }, backdrop = backdrop)
                        }
                    }
                    GlasmioToolbarActionGroup(Modifier.absoluteOffset(713.dp, 245.dp), style) {
                        GlasmioIconButton(onClick = {}, size = 52.dp) {
                            Box(Modifier.size(13.dp).background(LocalContentColor.current))
                        }
                    }
                    listOf("Dark", "Gray", "Light").forEachIndexed { i, name ->
                        Box(Modifier.absoluteOffset((25 + 94 * i).dp, 27.dp).size(83.dp, 34.dp)
                            .background(Color(0xfff6e4ad)).clickable { lane = i }, contentAlignment = Alignment.Center) {
                            Text(name, color = Color.Black)
                        }
                    }
                }
            }
            if (captureInput == null) GlassBackdropHost(Modifier.fillMaxSize(), source, overlay)
            else GlassBackdropHostWithTrackedSource(
                Modifier.fillMaxSize(), observeSourceMotion = { captureInput.translate },
                sampledContent = source, overlayContent = overlay,
            )
        }
    }
}
