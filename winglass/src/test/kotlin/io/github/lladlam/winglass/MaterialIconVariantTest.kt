package io.github.lladlam.winglass

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import io.github.lladlam.winglass.icons.MaterialGlasmioIconResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MaterialIconVariantTest {
    @Test
    fun heartAndFilledHeartRemainDistinctWithoutAHostTypeface() {
        val outline = MaterialGlasmioIconResolver.resolve("heart")
        val filled = MaterialGlasmioIconResolver.resolve("heart.fill")
        assertEquals(Icons.Default.FavoriteBorder, outline)
        assertEquals(Icons.Default.Favorite, filled)
        assertNotEquals(outline, filled)
    }

    @Test
    fun logicalDisclosureUsesMirroringChevronWithoutReplacingArrowForward() {
        val disclosure = MaterialGlasmioIconResolver.resolve("chevron.forward")
        val arrow = MaterialGlasmioIconResolver.resolve("arrow.forward")
        assertEquals(Icons.AutoMirrored.Filled.KeyboardArrowRight, disclosure)
        assertEquals(Icons.AutoMirrored.Filled.ArrowForward, arrow)
        assertTrue(disclosure.autoMirror)
        assertNotEquals(disclosure, arrow)
    }
}
