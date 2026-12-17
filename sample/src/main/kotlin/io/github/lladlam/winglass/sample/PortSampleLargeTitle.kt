package io.github.lladlam.winglass.sample

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography

/** Pinned Glasmio sample heading driven by the same state as the compact toolbar. */
@Composable
internal fun PortSampleLargeTitle(title: String, collapse: State<Float>) {
    val pivotX = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else 0f
    Text(
        title, style = IosTypography.largeTitle, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().graphicsLayer {
            val amount = collapse.value.coerceIn(0f, 1f)
            alpha = 1f - amount
            scaleX = 1f - .04f * amount
            scaleY = scaleX
            transformOrigin = TransformOrigin(pivotX, .5f)
            val radius = 6.dp.toPx() * amount
            clip = radius >= .5f
            renderEffect = if (clip) BlurEffect(radius, radius) else null
        }.offset(y = (-10).dp).padding(horizontal = 4.dp, vertical = 6.dp),
    )
}
