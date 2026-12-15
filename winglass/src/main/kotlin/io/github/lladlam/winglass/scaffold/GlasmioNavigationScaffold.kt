package io.github.lladlam.winglass.scaffold

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlassColors
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import io.github.lladlam.winglass.glass.GlasmioMenuAnchorState
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.glasmioMenuAnchor
import io.github.lladlam.winglass.ui.GlasmioSearchBar
import io.github.lladlam.winglass.ui.GlasmioTopBarStyle

/** Navigation adapters publish play time separately from gesture progress. */
interface GlasmioHeaderMotion { val frame: State<GlasmioNavigationFrame> }

enum class GlasmioNavigationOperation { Push, Pop, Tab }
enum class GlasmioNavigationPhase { Idle, Tracking, Settling, Canceling }

data class GlasmioNavigationFrame(
    val transitionId: Long,
    val fromEntryKey: Any,
    val toEntryKey: Any,
    val operation: GlasmioNavigationOperation = GlasmioNavigationOperation.Push,
    val phase: GlasmioNavigationPhase = GlasmioNavigationPhase.Idle,
    val playTimeNanos: Long = 0L,
    val gestureProgress: Float = 0f,
    val gestureVelocity: Float = 0f,
)

class GlasmioHeaderScrollState(
    val collapseProgress: () -> Float,
    val scrollEdgeProgress: () -> Float = { 0f },
)

data class GlasmioHeaderSpec(
    val title: String,
    val subtitle: String? = null,
    val style: GlasmioTopBarStyle = GlasmioTopBarStyle.Default,
    val leading: List<GlasmioHeaderGroup> = emptyList(),
    val trailing: List<GlasmioHeaderGroup> = emptyList(),
    val scrollState: GlasmioHeaderScrollState? = null,
    val colors: GlassColors? = null,
)

enum class GlasmioToolbarActionStyle { Merged, Separated }

data class GlasmioHeaderGroup(
    val key: Any,
    val actions: List<GlasmioHeaderAction>,
    val style: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    val search: GlasmioHeaderSearchState? = null,
) {
    init { require(actions.map { it.key }.distinct().size == actions.size) { "Duplicate header action keys" } }
}

data class GlasmioHeaderAction(
    val key: Any,
    val visualKey: Any,
    val contentDescription: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val menuAnchor: GlasmioMenuAnchorState? = null,
    val overflowSystemName: String? = null,
    val onLongClick: (() -> Unit)? = null,
    val content: @Composable () -> Unit,
)

val LocalGlasmioSidebarInsets = staticCompositionLocalOf { WindowInsets(0, 0, 0, 0) }
private val LocalHeaderResolver = staticCompositionLocalOf<((Any) -> GlasmioHeaderSpec)? > { null }

@Composable
fun GlasmioPageTitle(entryKey: Any, modifier: Modifier = Modifier) {
    val spec = LocalHeaderResolver.current?.invoke(entryKey) ?: return
    Text(spec.title, modifier, style = IosTypography.largeTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun GlasmioNavigationScaffold(
    motion: GlasmioHeaderMotion,
    header: (Any) -> GlasmioHeaderSpec,
    modifier: Modifier = Modifier,
    bottomBar: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val frame by motion.frame
    val key = when (frame.phase) {
        GlasmioNavigationPhase.Tracking, GlasmioNavigationPhase.Canceling -> frame.fromEntryKey
        else -> frame.toEntryKey
    }
    val spec = header(key)
    val parentColors = LocalGlassColors.current
    val collapsed = (spec.scrollState?.collapseProgress?.invoke() ?: 1f).coerceIn(0f, 1f)
    GlasmioBackdropHost(
        modifier.fillMaxSize().windowInsetsPadding(LocalGlasmioSidebarInsets.current),
        sampledContent = {
            Box(Modifier.fillMaxSize().background(parentColors.groupedBackground)) {
                CompositionLocalProvider(LocalHeaderResolver provides header) { content() }
            }
        },
        overlayContent = {
            CompositionLocalProvider(LocalGlassColors provides (spec.colors ?: parentColors)) {
                GlassSurface(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    cornerRadius = 24.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HeaderGroups(spec.leading)
                        AnimatedContent(
                            key, modifier = Modifier.weight(1f),
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                        ) { entry ->
                            val value = header(entry)
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                val large = value.style == GlasmioTopBarStyle.LargeTitle && collapsed < .5f
                                Text(value.title, style = if (large) IosTypography.title2 else IosTypography.headline,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                value.subtitle?.let { Text(it, style = IosTypography.caption, maxLines = 1) }
                            }
                        }
                        HeaderGroups(spec.trailing)
                    }
                }
            }
            bottomBar()
        },
    )
}

@Composable
private fun HeaderGroups(groups: List<GlasmioHeaderGroup>) {
    groups.forEach { group ->
        val search = group.search
        if (search != null && search.configuration.value.active) {
            val config = search.configuration.value
            GlasmioSearchBar(
                search.query, search::updateQuery, active = true, onActiveChange = {},
                onClose = config.onDismiss, placeholder = config.placeholder,
                closeContentDescription = config.cancelLabel, onSearch = config.onSearch,
                modifier = Modifier.size(width = 245.dp, height = 42.dp),
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(if (group.style == GlasmioToolbarActionStyle.Merged) 0.dp else 5.dp)) {
                for (action in group.actions) {
                    androidx.compose.runtime.key(action.key, action.visualKey) {
                        val target = action.menuAnchor?.let { Modifier.glasmioMenuAnchor(it) } ?: Modifier
                        val longClick = action.onLongClick ?: action.menuAnchor?.let { action.onClick }
                        Box(
                            target.size(40.dp).semantics { contentDescription = action.contentDescription }
                                .combinedClickable(
                                    enabled = action.enabled, role = Role.Button,
                                    onClick = action.onClick, onLongClick = longClick,
                                ),
                            contentAlignment = Alignment.Center,
                        ) { action.content() }
                    }
                }
            }
        }
    }
}

@Composable
fun GlasmioPageBody(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 68.dp, bottom = 80.dp),
    content: LazyListScope.() -> Unit,
) = LazyColumn(modifier.fillMaxSize(), state = state, contentPadding = contentPadding, content = content)

@Stable
class GlasmioHeaderSearchState internal constructor(
    initialQuery: TextFieldValue,
    internal val configuration: State<HeaderSearchConfiguration>,
    private val transition: GlasmioSearchTransition,
) {
    val progress: State<Float> get() = transition.progressState
    var query by mutableStateOf(initialQuery)
        private set

    fun updateQuery(value: TextFieldValue) {
        query = value
        configuration.value.onQueryChange(value)
    }
}

internal data class HeaderSearchConfiguration(
    val active: Boolean,
    val onQueryChange: (TextFieldValue) -> Unit,
    val onSearch: (String) -> Unit,
    val onDismiss: () -> Unit,
    val placeholder: String,
    val cancelLabel: String,
    val autoFocus: Boolean,
)

@Composable
fun rememberGlasmioHeaderSearch(
    active: Boolean,
    initialQuery: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: (String) -> Unit,
    onDismiss: () -> Unit,
    placeholder: String,
    cancelLabel: String,
    autoFocus: Boolean = true,
): GlasmioHeaderSearchState {
    val config = rememberUpdatedState(HeaderSearchConfiguration(
        active, onQueryChange, onSearch, onDismiss, placeholder, cancelLabel, autoFocus,
    ))
    val transition = rememberGlasmioSearchTransition(active)
    return remember { GlasmioHeaderSearchState(initialQuery, config, transition) }
}
