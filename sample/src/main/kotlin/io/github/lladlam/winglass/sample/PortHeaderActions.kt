package io.github.lladlam.winglass.sample

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

internal typealias PortHeaderActions = @Composable RowScope.(interactive: Boolean) -> Unit

/** An entering/retiring NavEntry may still compose during a transition. Only the active key can export controls. */
internal class PortHeaderActionRegistry<T : Any> {
    private data class Owner<T>(val key: T, val token: Any, val actions: State<PortHeaderActions>)
    private val entries = mutableStateListOf<Owner<T>>()

    fun put(key: T, token: Any, actions: State<PortHeaderActions>) {
        val index = entries.indexOfFirst { it.key === key }
        val owner = Owner(key, token, actions)
        if (index >= 0) entries[index] = owner else entries.add(owner)
    }

    fun remove(key: T, token: Any) {
        val index = entries.indexOfFirst { it.key === key && it.token === token }
        if (index >= 0) entries.removeAt(index)
    }

    fun endpointFor(matches: (T) -> Boolean): Pair<T, PortHeaderActions>? =
        entries.lastOrNull { matches(it.key) }?.let { it.key to it.actions.value }

    fun actionsFor(page: T, active: T, searching: Boolean): PortHeaderActions? =
        if (!searching && page === active) entries.firstOrNull { it.key === page }?.actions?.value else null
}

internal class PortHeaderActionBinding(
    val registry: PortHeaderActionRegistry<PortCatalogDestination>,
    val page: PortCatalogDestination,
    val activePage: PortCatalogDestination,
    val searching: Boolean,
) {
    val active get() = page === activePage && !searching
}

private class PortHeaderIdentity(private val page: PortCatalogDestination) {
    override fun equals(other: Any?) = other is PortHeaderIdentity && other.page === page
    override fun hashCode() = System.identityHashCode(page)
}

internal val LocalPortHeaderFolded = compositionLocalOf { false }
internal val LocalPortHeaderActionBinding = compositionLocalOf<PortHeaderActionBinding?> { null }

/** Register one action row without moving the page's state or coroutine lifetime into the bar. */
@Composable
internal fun bindPortHeaderActions(actions: PortHeaderActions): Boolean {
    val binding = LocalPortHeaderActionBinding.current ?: return false
    val published = rememberUpdatedState(actions)
    val identity = PortHeaderIdentity(binding.page)
    val token = remember(binding.registry, identity) { Any() }
    DisposableEffect(binding.registry, identity, token) {
        binding.registry.put(binding.page, token, published)
        onDispose { binding.registry.remove(binding.page, token) }
    }
    return true
}
