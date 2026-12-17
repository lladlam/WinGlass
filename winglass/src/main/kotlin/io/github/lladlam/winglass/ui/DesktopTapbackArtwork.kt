package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/** An optional, one-shot entrance for the glyph in a preset reaction cell. */
enum class GlasmioMessageReactionArtwork { Heart, ThumbsUp, ThumbsDown, Laugh, Exclamation, Question }

internal data class DesktopTapbackPose(
    val scaleX: Float,
    val scaleY: Float = scaleX,
    val x: Float = 0f,
    val y: Float = 0f,
    val turn: Float = 0f,
    val opacity: Float = 1f,
)

private data class Beat(val atMs: Int, val pose: DesktopTapbackPose)
private data class Entrance(val duration: Int, val beats: List<Beat>)
private val rest = DesktopTapbackPose(1f)
private val hidden = DesktopTapbackPose(.1f, opacity = 0f)

// Original motion for the host's existing glyphs, not the native sprite art.
// Offsets are fractions of the glyph layer, not the measured button/hit box.
private fun entrance(duration: Int, vararg beats: Beat) =
    Entrance(duration, listOf(Beat(0, hidden)) + beats + Beat(duration, rest))

private val entrances = mapOf(
    GlasmioMessageReactionArtwork.Heart to entrance(1817,
        Beat(110, DesktopTapbackPose(.54f, .48f, y = .10f, opacity = .95f)),
        Beat(295, DesktopTapbackPose(1.20f, 1.13f, turn = -5f)),
        Beat(525, DesktopTapbackPose(.90f, 1.02f, y = -.04f, turn = 3f)),
        Beat(785, DesktopTapbackPose(1.08f, 1.04f, turn = -1.5f)),
        Beat(1080, DesktopTapbackPose(.98f, 1.01f))),
    GlasmioMessageReactionArtwork.ThumbsUp to entrance(1233,
        Beat(95, DesktopTapbackPose(.68f, x = -.23f, y = .15f, turn = -33f)),
        Beat(285, DesktopTapbackPose(1.17f, x = -.03f, y = -.15f, turn = 14f)),
        Beat(475, DesktopTapbackPose(.94f, y = .035f, turn = -6f)),
        Beat(710, DesktopTapbackPose(1.04f, y = -.02f, turn = 2f))),
    GlasmioMessageReactionArtwork.ThumbsDown to entrance(1167,
        Beat(105, DesktopTapbackPose(.65f, x = .23f, y = -.14f, turn = 32f)),
        Beat(325, DesktopTapbackPose(1.16f, x = .05f, y = .15f, turn = -14f)),
        Beat(515, DesktopTapbackPose(.96f, y = -.04f, turn = 5f)),
        Beat(735, DesktopTapbackPose(1.035f, y = .015f, turn = -2f))),
    GlasmioMessageReactionArtwork.Laugh to entrance(1917,
        Beat(110, DesktopTapbackPose(.55f, .45f, x = -.10f, y = -.06f, turn = -12f)),
        Beat(290, DesktopTapbackPose(1.13f, 1.08f, y = -.07f, turn = 9f)),
        Beat(460, DesktopTapbackPose(.98f, .90f, y = .105f, turn = -7f)),
        Beat(660, DesktopTapbackPose(1.07f, 1.04f, y = -.055f, turn = 5f)),
        Beat(850, DesktopTapbackPose(.98f, .97f, y = .025f, turn = -3f)),
        Beat(1090, DesktopTapbackPose(1.025f, 1.02f, turn = 1.5f))),
    GlasmioMessageReactionArtwork.Exclamation to entrance(1733,
        Beat(115, DesktopTapbackPose(.55f, .32f, y = .26f, turn = -11f)),
        Beat(285, DesktopTapbackPose(1.08f, 1.20f, x = -.06f, y = -.095f, turn = -7f)),
        Beat(490, DesktopTapbackPose(.94f, .89f, x = .045f, y = .06f, turn = 7f)),
        Beat(715, DesktopTapbackPose(1.03f, 1.055f, y = -.03f, turn = -3f)),
        Beat(1010, DesktopTapbackPose(1f, .99f, turn = 1.5f))),
    GlasmioMessageReactionArtwork.Question to entrance(1350,
        Beat(120, DesktopTapbackPose(.49f, .63f, x = .09f, y = .19f, turn = 25f)),
        Beat(325, DesktopTapbackPose(1.10f, 1.16f, x = -.045f, y = -.09f, turn = -13f)),
        Beat(520, DesktopTapbackPose(.95f, y = .04f, turn = 6f)),
        Beat(750, DesktopTapbackPose(1.04f, y = -.025f, turn = -2.75f))),
)

internal fun desktopTapbackDuration(artwork: GlasmioMessageReactionArtwork): Int =
    entrances.getValue(artwork).duration

internal fun desktopTapbackPose(artwork: GlasmioMessageReactionArtwork, elapsedMs: Float): DesktopTapbackPose {
    val entrance = entrances.getValue(artwork)
    if (!elapsedMs.isFinite() || elapsedMs >= entrance.duration) return rest
    if (elapsedMs <= 0f) return hidden
    val next = entrance.beats.indexOfFirst { it.atMs >= elapsedMs }
    val a = entrance.beats[next - 1]
    val b = entrance.beats[next]
    val t = (elapsedMs - a.atMs) / (b.atMs - a.atMs)
    val k = t * t * (3f - 2f * t)
    fun blend(x: Float, y: Float) = x + (y - x) * k
    return DesktopTapbackPose(
        blend(a.pose.scaleX, b.pose.scaleX), blend(a.pose.scaleY, b.pose.scaleY),
        blend(a.pose.x, b.pose.x), blend(a.pose.y, b.pose.y),
        blend(a.pose.turn, b.pose.turn), blend(a.pose.opacity, b.pose.opacity),
    )
}

@Composable
internal fun desktopTapbackArtwork(artwork: GlasmioMessageReactionArtwork): Modifier {
    val clock = remember(artwork) { Animatable(0f) }
    val mirror = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    LaunchedEffect(artwork) {
        val ms = desktopTapbackDuration(artwork)
        // Compose applies MotionDurationScale: zero finishes immediately.
        // This effect belongs to the mounted picker, not expanded; it survives
        // dismissal until the visual leaves, then its coroutine is cancelled.
        clock.animateTo(ms.toFloat(), tween(ms, easing = LinearEasing))
    }
    return Modifier.graphicsLayer {
        // Read the clock in this local render layer, not composition, the
        // reaction strip layout, or the backdrop's sampling instruction.
        val pose = desktopTapbackPose(artwork, clock.value)
        alpha = pose.opacity
        scaleX = pose.scaleX
        scaleY = pose.scaleY
        translationX = pose.x * size.width * mirror
        translationY = pose.y * size.height
        rotationZ = pose.turn * mirror
    }
}
