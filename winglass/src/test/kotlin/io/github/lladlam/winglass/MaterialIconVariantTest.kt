package io.github.lladlam.winglass

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import io.github.lladlam.winglass.icons.MaterialGlasmioIconResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MaterialIconVariantTest {
    @Test
    fun heartAndFilledHeartRemainDistinctWithoutAHostTypeface() {
        val outline = MaterialGlasmioIconResolver.resolve("heart")
        val filled = MaterialGlasmioIconResolver.resolve("heart.fill")
        assertEquals(Icons.Default.FavoriteBorder, outline)
        assertEquals(Icons.Default.Favorite, filled)
        assertNotEquals(outline, filled)
    }
}
