package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassAppearance
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.GlassButton
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.glass.glasmioMenuAnchor
import io.github.lladlam.winglass.glass.rememberGlasmioMenuAnchorState
import io.github.lladlam.winglass.ui.GlasmioMenu
import io.github.lladlam.winglass.ui.GlasmioMenuItem
import kotlinx.coroutines.delay

@Composable
internal fun MenuAnchorFixture(dark: Boolean, rtl: Boolean, reduced: Boolean) =
    WinGlassTheme(dark = dark, appearance = GlassAppearance(reduceTransparency = reduced)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            val anchorState = rememberGlasmioMenuAnchorState()
            var open by remember { mutableStateOf(false) }
            var round by remember { mutableIntStateOf(0) }
            var phase by remember { mutableIntStateOf(0) }
            var picked by remember { mutableStateOf("Ready") }
            val startingScroll = with(LocalDensity.current) { 146.dp.roundToPx() }
            val scroll = rememberScrollState(startingScroll)
            LaunchedEffect(round) {
                if (round == 1) {
                    delay(3000); phase = 1
                    scroll.animateScrollTo(0)
                    delay(3600); phase = 2
                    delay(3300); scroll.scrollTo(startingScroll); phase = 3
                }
            }
            LaunchedEffect(phase, open, picked) { println("ANCHOR_PHASE $phase $open $picked") }
            GlassBackdropHost(Modifier.fillMaxSize(), sampledContent = {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(if (dark) Color(0xff1b1635) else Color(0xffe6ebf4))
                    val step = 58.dp.toPx()
                    for (i in 0..(size.width / step).toInt()) drawLine(
                        if (dark) Color(0xff8e6e67) else Color(0xffafc6e6),
                        Offset(i * step, 0f), Offset(i * step, size.height), 12.dp.toPx(),
                    )
                }
                Text(picked, Modifier.align(Alignment.TopCenter).offset(y = 20.dp))
            }, overlayContent = {
                // The popup is composed separately; its placement must follow the actual button.
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val bodyHeight = maxHeight + 170.dp
                    Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                        Box(Modifier.fillMaxWidth().height(bodyHeight)) {
                            if (phase != 2) Box(Modifier.align(Alignment.TopEnd).offset(
                                x = if (phase == 1) (-72).dp else (-18).dp, y = 216.dp,
                            )) {
                                GlassButton(
                                    onClick = { open = true; round++ },
                                    modifier = Modifier.size(128.dp, 44.dp)
                                        .onGloballyPositioned {
                                            val r = it.boundsInWindow()
                                            println("ANCHOR_BUTTON ${r.left} ${r.top} ${r.right} ${r.bottom}")
                                        }.glasmioMenuAnchor(anchorState),
                                ) { Text("Anchor") }
                            }
                        }
                    }
                }
                GlasmioMenu(open, { open = it }, itemCount = 4, alignToAnchorStart = true,
                    menuAnchorState = anchorState, anchor = {},
                ) { _, close ->
                    listOf("Rename item", "Copy item", "Move item", "Remove item").forEach { title ->
                        GlasmioMenuItem(title, { picked = title; close() })
                    }
                }
            })
        }
    }
