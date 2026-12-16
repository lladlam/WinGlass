package io.github.lladlam.winglass.sample

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll

/** The visible NavEntry lends its real scroll owner to the surrounding navigation. */
internal class PortScrollRegistry {
    private val owners = mutableStateMapOf<PortCatalogDestination, ScrollableState>()
    fun current(page: PortCatalogDestination): ScrollableState? = owners[page]
    fun attach(page: PortCatalogDestination, owner: ScrollableState) { owners[page] = owner }
    fun detach(page: PortCatalogDestination, owner: ScrollableState) {
        if (owners[page] === owner) owners.remove(page)
    }
}

internal data class PortScrollBinding(
    val registry: PortScrollRegistry,
    val page: PortCatalogDestination,
    val driver: NestedScrollConnection?,
)

internal val LocalPortScrollBinding = compositionLocalOf<PortScrollBinding?> { null }

@Composable internal fun Modifier.portObservedScroll(owner: ScrollableState): Modifier {
    val binding = LocalPortScrollBinding.current ?: return this
    DisposableEffect(binding.registry, binding.page, owner) {
        binding.registry.attach(binding.page, owner)
        onDispose { binding.registry.detach(binding.page, owner) }
    }
    return binding.driver?.let { nestedScroll(it) } ?: this
}
