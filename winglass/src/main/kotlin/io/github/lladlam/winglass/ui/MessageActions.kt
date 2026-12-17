package io.github.lladlam.winglass.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.scaffold.LocalGlasmioBottomOverlayInset
import io.github.lladlam.winglass.scaffold.LocalGlasmioMessageModalHost
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The host owns the emoji and the identity used to persist its reaction. */
@Immutable
data class GlasmioMessageReaction(
    val id: String,
    val label: String,
    val emoji: String,
    val artwork: GlasmioMessageReactionArtwork?,
) {
    constructor(id: String, label: String, emoji: String) : this(id, label, emoji, null)
}

@Composable
fun GlasmioMessageContextMenu(
    outgoing: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: List<GlasmioCascadingMenuItem>,
    modifier: Modifier = Modifier,
    reactions: List<GlasmioMessageReaction> = emptyList(),
    onReaction: ((GlasmioMessageReaction) -> Unit)? = null,
    selectedReaction: String? = null,
    onMoreReactions: (() -> Unit)? = null,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    anchor: @Composable (open: () -> Unit) -> Unit,
) = GlasmioMessageContextMenu(
    outgoing, expanded, onExpandedChange, actions, modifier, reactions, onReaction,
    selectedReaction, onMoreReactions, MessageBubbleDefaults.shape(outgoing), backdrop, anchor,
)

private data class DesktopMessageSource(val bounds: Rect, val viewport: Rect, val root: LayoutCoordinates)
private data class DesktopMessageSession(
    val source: DesktopMessageSource,
    val actions: List<GlasmioCascadingMenuItem>,
    val reactions: List<GlasmioMessageReaction>,
    val shape: Shape,
    val selectedReaction: String?,
    val hasMore: Boolean,
) {
    val showsPicker get() = reactions.isNotEmpty() || hasMore
}

/** Captures the exact painted anchor once and presents it in the app-owned overlay. */
@Composable
fun GlasmioMessageContextMenu(
    outgoing: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: List<GlasmioCascadingMenuItem>,
    modifier: Modifier = Modifier,
    reactions: List<GlasmioMessageReaction> = emptyList(),
    onReaction: ((GlasmioMessageReaction) -> Unit)? = null,
    selectedReaction: String? = null,
    onMoreReactions: (() -> Unit)? = null,
    shape: Shape,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    anchor: @Composable (open: () -> Unit) -> Unit,
) {
    require(actions.none { it.children.isNotEmpty() }) { "Message context actions must be flat." }
    val transition = remember { DesktopMessageContextTransition() }
    val currentExpandedChange by rememberUpdatedState(onExpandedChange)
    val currentReaction by rememberUpdatedState(onReaction)
    val currentMore by rememberUpdatedState(onMoreReactions)
    val density = LocalDensity.current
    val tailOnRight = outgoing == (LocalLayoutDirection.current == LayoutDirection.Ltr)
    val colors = LocalGlassColors.current
    val sourceLayer = rememberGraphicsLayer()
    var source by remember { mutableStateOf<DesktopMessageSource?>(null) }
    var retained by remember { mutableStateOf<DesktopMessageSession?>(null) }
    val anchorFocus = remember { FocusRequester() }
    var savedAnchorFocus by remember { mutableStateOf(false) }
    var restoreOnExit by remember { mutableStateOf(false) }
    fun close(action: (() -> Unit)?, viaEscape: Boolean = false) {
        if (expanded && transition.requestClose(action)) {
            // A chosen action may open a new dialog. Only keyboard dismissal
            // returns the saved focus; mouse/outside closes do not steal it.
            restoreOnExit = viaEscape && savedAnchorFocus
            currentExpandedChange(false)
        }
    }

    LaunchedEffect(expanded, source != null) {
        if (expanded) restoreOnExit = false
        val liveSource = source
        if (expanded && liveSource != null && !transition.mounted) {
            savedAnchorFocus = anchorFocus.saveFocusedChild()
            retained = DesktopMessageSession(
                liveSource, actions.toList(), if (currentReaction != null) reactions.toList() else emptyList(),
                shape, selectedReaction, currentMore != null,
            )
        }
        if (expanded && liveSource == null) return@LaunchedEffect
        val keepPicker = retained?.showsPicker == true
        transition.animate(expanded, keepPicker)
        if (!expanded) {
            retained = null
            if (restoreOnExit) {
                restoreOnExit = false
                // Let the obsolete focus scope leave before entering the source.
                withFrameNanos { }
                anchorFocus.restoreFocusedChild()
            }
        }
    }
    Box(modifier.focusRequester(anchorFocus).focusGroup()
        .onGloballyPositioned { coordinates ->
            if (!coordinates.isAttached) return@onGloballyPositioned
            val root = coordinates.findRootCoordinates()
            val bounds = Rect(coordinates.localToScreen(Offset.Zero), Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()))
            val viewport = Rect(root.localToScreen(Offset.Zero), Size(root.size.width.toFloat(), root.size.height.toFloat()))
            val next = if (bounds.isFinite && !bounds.isEmpty && viewport.isFinite && !viewport.isEmpty) DesktopMessageSource(bounds, viewport, root) else null
            source = next
            if (expanded && transition.mounted && retained?.source != next) close(null)
        }
        .drawWithContent {
            if (!transition.mounted || sourceLayer.size == IntSize.Zero) {
                sourceLayer.record { this@drawWithContent.drawContent() }
                if (!transition.mounted) drawLayer(sourceLayer)
            }
        },
    ) {
        anchor { if (!transition.mounted && source != null) currentExpandedChange(true) }
    }

    val captured = retained ?: return
    if (!transition.mounted) return
    val px = density.density
    val pickerScale = density.fontScale.coerceIn(.88f, 1.3f)
    val separators = captured.actions.indices.count { it > 0 && captured.actions[it].destructive && !captured.actions[it - 1].destructive }
    // Page overlay and navigation are separate planes. Clamp their placement against
    // the scaffold's current bottom reserve; do not shrink the scrim or anchor capture.
    val bottomOcclusion = with(density) { LocalGlasmioBottomOverlayInset.current.toPx() }
    val placement = remember(captured, tailOnRight, px, pickerScale, separators, bottomOcclusion) {
        placeDesktopMessageContext(
            captured.source.bounds, captured.source.viewport,
            (12 + captured.actions.size * 38 + separators * 7) * px,
            captured.showsPicker, tailOnRight, px, pickerScale, bottomOcclusion = bottomOcclusion,
        )
    }
    GlasmioOverlay(
        dismiss = { close(null) }.takeIf { expanded },
        pane = "Message actions",
        onEscapeDismiss = { close(null, viaEscape = true) },
        containTabFocus = true,
        // Lift just this pane above navigation; its source and optical backdrop
        // stay in the page. Do not portal a message out of an independent Popup.
        destination = LocalGlasmioMessageModalHost.current?.takeIf { it.owns(captured.source.root) }
            ?: LocalOverlays.current,
    ) {
        var overlayOrigin by remember { mutableStateOf<Offset?>(null) }
        Box(Modifier.fillMaxSize()
            .onGloballyPositioned { overlayOrigin = it.localToScreen(Offset.Zero).takeIf { pt -> pt.x.isFinite() && pt.y.isFinite() } }
            .drawWithContent {
                drawRect(Color.Black.copy(alpha = (if (colors.isDark) .48f else .20f) * transition.progress.coerceIn(0f, 1f)))
                drawContent()
            }
            .testTag("messageContextScrim"),
            // Placement uses screen-space rectangles, even when content reads RTL.
            contentAlignment = AbsoluteAlignment.TopLeft,
        ) {
            val origin = overlayOrigin ?: return@Box
            fun Modifier.at(rect: Rect) = absoluteOffset {
                IntOffset((rect.left - origin.x).roundToInt(), (rect.top - origin.y).roundToInt())
            }
            val sourceRect = captured.source.bounds
            val margin = 48.dp
            val marginPx = with(density) { margin.toPx() }
            Box(Modifier.at(placement.preview.translate(Offset(-marginPx, -marginPx)))
                // Keep the shadow's transparent overshoot in the outer backing layer,
                // rather than letting the source's rectangular bounds truncate it.
                .requiredSize(
                    with(density) { sourceRect.width.toDp() } + margin * 2,
                    with(density) { sourceRect.height.toDp() } + margin * 2,
                )
                .graphicsLayer {
                    val p = transition.progress
                    transformOrigin = TransformOrigin(marginPx / size.width, marginPx / size.height)
                    translationX = (sourceRect.left - placement.preview.left) * (1f - p)
                    translationY = (sourceRect.top - placement.preview.top) * (1f - p)
                    scaleX = (1f + (placement.previewScale - 1f) * p).coerceAtLeast(.001f)
                    scaleY = scaleX
                },
                contentAlignment = AbsoluteAlignment.TopLeft,
            ) {
                Box(Modifier.absoluteOffset(margin, margin)
                    .requiredSize(with(density) { sourceRect.width.toDp() }, with(density) { sourceRect.height.toDp() })
                    .testTag("messageContextPreview")
                    .dropShadow(captured.shape, Shadow(
                        radius = 24.dp, offset = DpOffset(0.dp, 8.dp),
                        color = Color.Black.copy(alpha = (if (colors.isDark) .48f else .28f) * transition.progress.coerceIn(0f, 1f)),
                    ))
                    .drawWithCache {
                        val silhouette = when (val outline = captured.shape.createOutline(size, layoutDirection, this)) {
                            is Outline.Generic -> outline.path
                            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                        }
                        // Source may contain a background/outline from a custom anchor;
                        // only the caller-selected bubble silhouette can be lifted.
                        onDrawWithContent { clipPath(silhouette) { drawLayer(sourceLayer) } }
                    },
                )
            }
            if (captured.actions.isNotEmpty()) {
                val progress = transition.progress.coerceIn(0f, 1f)
                GlasmioContextMenu(
                    visible = true,
                    modifier = Modifier.at(placement.menu).blockOutsideTap().testTag("messageContextActions"),
                    backdrop = backdrop, compact = true,
                    menuWidth = with(density) { placement.menu.width.toDp() },
                    heightOverride = with(density) { placement.menu.height.toDp() },
                    animationProgress = progress, transformOriginProgress = 0f,
                    initialTransformOrigin = TransformOrigin(if (tailOnRight) 1f else 0f, 0f),
                    exportChildBackdrop = false,
                ) {
                    captured.actions.forEachIndexed { index, action ->
                        if (index > 0 && action.destructive && !captured.actions[index - 1].destructive) GlasmioMenuSeparator()
                        GlasmioMenuItem(
                            action.title, { close(action.onClick) }, systemName = action.systemName,
                            destructive = action.destructive, enabled = action.enabled && expanded, backdrop = backdrop,
                        )
                    }
                }
            }
            placement.reactions?.let { bar ->
                val tailX = with(density) { ((if (tailOnRight) placement.preview.left - 28f * px else placement.preview.right + 28f * px) - bar.left).toDp().value }
                DesktopReactionPicker(
                    captured, transition, expanded, tailOnRight, tailX, pickerScale, backdrop,
                    Modifier.at(bar).requiredSize(with(density) { bar.width.toDp() }, with(density) { bar.height.toDp() }),
                    onPick = { reaction -> close(action = { currentReaction?.invoke(reaction) }) },
                    onMore = { currentMore?.let { close(it) } },
                )
            }
        }
    }
}

@Composable
private fun DesktopReactionPicker(
    retained: DesktopMessageSession,
    transition: DesktopMessageContextTransition,
    expanded: Boolean,
    tailOnRight: Boolean,
    tailX: Float,
    pickerScale: Float,
    backdrop: Backdrop,
    modifier: Modifier,
    onPick: (GlasmioMessageReaction) -> Unit,
    onMore: () -> Unit,
) {
    val colors = LocalGlassColors.current
    val density = LocalDensity.current
    val pillHeight = MessageContextMotion.PickerHeight * pickerScale
    val bridges = remember { ReactionBridgeBuilder() }
    fun p(c: MessageContextMotion.Channel) = transition.channel(c)
    fun blend(a: Float, b: Float, progress: Float) = a + (b - a) * progress
    BoxWithConstraints(
        modifier.testTag("messageContextReactions"),
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val width = maxWidth.value
        val x = tailX.coerceIn(0f, width)
        val startX = x + if (tailOnRight) 28f else -28f
        val startY = pillHeight + 5f
        val pill = p(MessageContextMotion.Channel.Pill)
        val stage = p(MessageContextMotion.Channel.StageSize).coerceAtLeast(0f)
        val bodyWidth = (pillHeight * stage + (width - pillHeight) * pill).coerceIn(0f, width)
        val bodyCenterX = blend(startX, width / 2f, pill)
        val bodyCenterY = blend(startY, pillHeight / 2f, pill)
        val bodyHeight = pillHeight * stage
        val stageX = blend(startX, x, p(MessageContextMotion.Channel.StageX))
        val stageY = blend(startY, pillHeight + 14.3f, p(MessageContextMotion.Channel.StageY))
        val mid = Math.toRadians(if (tailOnRight) 124.0 else 56.0)
        val small = Math.toRadians(if (tailOnRight) 127.0 else 53.0)
        val mx = x + 23.584f * cos(mid).toFloat()
        val my = pillHeight + 14.3f + 23.584f * sin(mid).toFloat()
        val sx = mx + 14.96f * cos(small).toFloat()
        val sy = my + 14.96f * sin(small).toFloat()
        val tail = p(MessageContextMotion.Channel.TailSize).coerceAtLeast(0f)
        val emojiX = blend(startX, x, p(MessageContextMotion.Channel.EmojiX))
        val emojiY = blend(startY, pillHeight + 14.3f, p(MessageContextMotion.Channel.EmojiY))
        val geometry = DesktopReactionGeometry(
            Rect(bodyCenterX - bodyWidth / 2f, bodyCenterY - bodyHeight / 2f,
                bodyCenterX + bodyWidth / 2f, bodyCenterY + bodyHeight / 2f),
            listOf(
                DesktopReactionLobe(Offset(emojiX, emojiY), 22f * p(MessageContextMotion.Channel.EmojiSize).coerceAtLeast(0f)),
                DesktopReactionLobe(Offset(blend(stageX, mx, p(MessageContextMotion.Channel.MediumX)),
                    blend(stageY, my, p(MessageContextMotion.Channel.MediumY))), 7.92f * tail),
                DesktopReactionLobe(Offset(blend(stageX, sx, p(MessageContextMotion.Channel.SmallX)),
                    blend(stageY, sy, p(MessageContextMotion.Channel.SmallY))), 3.96f * tail),
            ),
            blend(3.9f, 1.66f, p(MessageContextMotion.Channel.Smoothness)),
        )
        if (geometry.isNotEmpty) {
            GlassSurface(
                Modifier.matchParentSize(),
                backdrop, NavigationGlassMaterial.RegularMedium,
                shape = DesktopReactionBalloon(geometry, bridges, pillHeight),
            ) {}
        }
        val reactionsScroll = rememberScrollState()
        Row(
            Modifier.fillMaxWidth().height(pillHeight.dp).blockOutsideTap()
                .desktopReactionWheel(reactionsScroll, expanded)
                .graphicsLayer {
                    alpha = p(MessageContextMotion.Channel.Content).coerceIn(0f, 1f)
                    val radius = (3f * (1f - alpha)).dp.toPx()
                    clip = radius >= .5f
                    renderEffect = if (clip) BlurEffect(radius, radius, TileMode.Decal) else null
                }
                .horizontalScroll(reactionsScroll).padding(horizontal = (10.12f * pickerScale).dp),
            horizontalArrangement = Arrangement.spacedBy((5f * pickerScale).dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            retained.reactions.forEach { reaction ->
                val selected = reaction.id == retained.selectedReaction
                Box(
                    Modifier.size((44f * pickerScale).dp).clip(CircleShape)
                        .background(if (selected) colors.accent.copy(alpha = .20f) else Color.Transparent)
                        .semantics { contentDescription = reaction.label }
                        .selectable(selected, enabled = expanded, role = Role.Button) { onPick(reaction) },
                    contentAlignment = Alignment.Center,
                ) {
                    val stacked = '\n' in reaction.emoji
                    Text(
                        reaction.emoji,
                        modifier = reaction.artwork?.let { desktopTapbackArtwork(it) } ?: Modifier,
                        fontSize = ((if (stacked) 16f else 28f) * pickerScale / density.fontScale).sp,
                        lineHeight = ((if (stacked) 16f else 32f) * pickerScale / density.fontScale).sp,
                        fontWeight = if (stacked) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        color = if (stacked) Color(0xff00b9e7) else colors.content,
                        maxLines = 2,
                    )
                }
            }
        }
        // The extra action belongs to the animated emoji lobe, not the scrolling pill.
        // Keep the hit target in the layout position; animate only the glyph within it.
        val moreAlpha = p(MessageContextMotion.Channel.EmojiAlpha).coerceIn(0f, 1f)
        val moreEnabled = expanded && moreAlpha >= .5f
        Box(
            Modifier.absoluteOffset((emojiX - 22f).dp, (emojiY - 22f).dp)
                .requiredSize(44.dp).clip(CircleShape)
                .then(if (retained.hasMore && moreEnabled) {
                    Modifier.testTag("messageContextMoreReactions")
                        .semantics { contentDescription = "More reactions" }
                        .clickable(role = Role.Button, onClick = onMore)
                } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.graphicsLayer {
                alpha = moreAlpha
                val size = p(MessageContextMotion.Channel.EmojiSize)
                scaleX = (.5f + .5f * size).coerceAtLeast(0f)
                scaleY = scaleX
                val radius = (3f * (1f - p(MessageContextMotion.Channel.EmojiBlur)).coerceIn(0f, 1f)).dp.toPx()
                clip = radius >= .5f
                renderEffect = if (clip) BlurEffect(radius, radius, TileMode.Decal) else null
            }, contentAlignment = Alignment.Center) {
                SfIcon("face.smiling", null, size = 28.dp, fontSize = (28f / density.fontScale).sp, tint = colors.secondaryContent)
            }
        }
    }
}


/** A vertical mouse notch advances the clipped strip toward its logical end.
 * Native horizontal swipes/wheels retain Compose Foundation's normal behavior.
 */
internal fun desktopReactionWheelDelta(delta: Offset, stepPx: Float): Float =
    if (!delta.x.isFinite() || delta.x != 0f || !delta.y.isFinite() ||
        !stepPx.isFinite() || stepPx <= 0f) 0f
    else delta.y.coerceIn(-3f, 3f) * stepPx

private fun Modifier.desktopReactionWheel(state: ScrollState, expanded: Boolean): Modifier =
    if (!expanded) this else pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                if (event.type != PointerEventType.Scroll || event.changes.any { it.isConsumed } ||
                    state.maxValue <= 0 || state.maxValue == Int.MAX_VALUE || state.isScrollInProgress
                ) continue
                val delta = event.changes.fold(Offset.Zero) { sum, change -> sum + change.scrollDelta }
                val step = desktopReactionWheelDelta(delta, 38.dp.toPx())
                if (step == 0f) continue
                // This belongs to the overlay, even at either end of its lane.
                state.dispatchRawDelta(step)
                event.changes.forEach { it.consume() }
            }
        }
    }
