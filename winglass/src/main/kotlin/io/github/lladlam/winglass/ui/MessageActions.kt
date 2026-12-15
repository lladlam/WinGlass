package io.github.lladlam.winglass.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop

/** The host owns the emoji and the identity used to persist its reaction. */
@Immutable
data class GlasmioMessageReaction(val id: String, val label: String, val emoji: String)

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
) {
    val close = { onExpandedChange(false) }
    require(actions.none { it.children.isNotEmpty() }) { "Message context actions must be flat." }
    GlasmioMenu(
        expanded, onExpandedChange, actions.size + if (onReaction != null) 1 else 0, modifier,
        backdrop = backdrop, alignToAnchorStart = !outgoing, anchor = { anchor { onExpandedChange(true) } },
    ) { menuBackdrop, _ ->
        if ((onReaction != null && reactions.isNotEmpty()) || onMoreReactions != null) {
            Row(
                Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onReaction != null) {
                    reactions.forEach { reaction ->
                        Box(
                            Modifier.sizeIn(minWidth = 31.dp, minHeight = 33.dp)
                                .semantics { contentDescription = reaction.label }
                                .selectable(reaction.id == selectedReaction, role = Role.Button) {
                                    close()
                                    onReaction(reaction)
                                },
                            contentAlignment = Alignment.Center,
                        ) { Text(reaction.emoji, fontSize = 18.sp) }
                    }
                }
                if (onMoreReactions != null) {
                    GlasmioIconButton("plus", "More reactions", { close(); onMoreReactions() })
                }
            }
            if (actions.isNotEmpty()) GlasmioMenuSeparator()
        }
        actions.forEach { action ->
            GlasmioMenuItem(
                action.title, { close(); action.onClick?.invoke() },
                systemName = action.systemName, destructive = action.destructive, enabled = action.enabled,
                backdrop = menuBackdrop,
            )
        }
    }
}
