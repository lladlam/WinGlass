package io.github.lladlam.winglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.ui.desktopTapbackArtwork
import org.jetbrains.skia.Bitmap
import kotlinx.coroutines.Dispatchers
import io.github.lladlam.winglass.ui.DesktopTapbackPose
import io.github.lladlam.winglass.ui.GlasmioMessageReaction
import io.github.lladlam.winglass.ui.GlasmioMessageReactionArtwork
import io.github.lladlam.winglass.ui.desktopTapbackDuration
import io.github.lladlam.winglass.ui.desktopTapbackPose
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class DesktopTapbackArtworkTest {
    @Test fun finishesEachPresetOnTheUnmodifiedGlyphWithoutLooping() {
        val durations = listOf(1817, 1233, 1167, 1917, 1733, 1350)
        for ((art, duration) in GlasmioMessageReactionArtwork.entries.zip(durations)) {
            assertEquals(duration, desktopTapbackDuration(art))
            assertEquals(0f, desktopTapbackPose(art, 0f).opacity)
            assertEquals(DesktopTapbackPose(1f), desktopTapbackPose(art, duration.toFloat()))
            assertEquals(DesktopTapbackPose(1f), desktopTapbackPose(art, duration * 2f))
            assertEquals(DesktopTapbackPose(1f), desktopTapbackPose(art, Float.NaN))
        }
    }

    @Test fun presetsFollowDistinctVisiblePathsAndKeepTheirGeometryBounded() {
        val opening = GlasmioMessageReactionArtwork.entries.map { desktopTapbackPose(it, 300f) }
        assertEquals(6, opening.toSet().size)
        assertTrue(opening.all { it.opacity > .85f && it != DesktopTapbackPose(1f) })
        for (art in GlasmioMessageReactionArtwork.entries) {
            for (t in 0..desktopTapbackDuration(art) step 7) {
                val pose = desktopTapbackPose(art, t.toFloat())
                assertTrue(pose.opacity in 0f..1f && pose.scaleX in .1f..1.20f && pose.scaleY in .1f..1.20f)
                assertTrue(pose.x in -.25f.. .25f && pose.y in -.25f.. .27f && pose.turn in -34f.. 34f)
            }
        }
    }

    @Test fun existingAndCustomGlyphsAreNotAutomaticallyAnimated() {
        assertNull(GlasmioMessageReaction("love", "Custom love", "♡").artwork)
        assertNull(GlasmioMessageReaction("custom:★", "Custom", "★").artwork)
        val reaction = GlasmioMessageReaction("love", "Love", "♡", GlasmioMessageReactionArtwork.Heart)
        assertEquals(GlasmioMessageReactionArtwork.Heart, reaction.copy(emoji = "♥").artwork)
    }
    @Test fun sceneHonorsDisabledMotionAndLiftDoesNotChangeCellLayout() {
        fun drawn(scale: Float): Int {
            var layoutSize = IntSize.Zero
            val durationScale = object : MotionDurationScale {
                override val scaleFactor: Float = scale
            }
            val scene = ImageComposeScene(80, 80, coroutineContext = Dispatchers.Unconfined + durationScale) {
                Box(Modifier.size(40.dp).onSizeChanged { layoutSize = it }) {
                    Box(Modifier.size(24.dp).then(desktopTapbackArtwork(GlasmioMessageReactionArtwork.Heart))
                        .background(Color.Red))
                }
            }
            try {
                repeat(5) { frame ->
                    scene.render(frame * 16_666_667L + 1_000_000L).close()
                }
                assertEquals(IntSize(40, 40), layoutSize)
                return scene.render(90_000_000L).use { image ->
                    Bitmap.makeFromImage(image).use { b ->
                        (0 until 32).sumOf { y -> (0 until 32).count { x -> b.getColor(x, y) ushr 24 >= 128 } }
                    }
                }
            } finally {
                scene.close()
            }
        }
        assertEquals(24 * 24, drawn(0f), "motion disabled should show the full resting glyph")
        assertTrue(drawn(1f) < 24 * 24, "normal speed should still be in the entrance")
    }
}
