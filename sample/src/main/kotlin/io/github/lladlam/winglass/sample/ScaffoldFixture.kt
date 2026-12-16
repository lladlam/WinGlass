package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.scaffold.GlasmioFloatingSearch
import io.github.lladlam.winglass.scaffold.GlasmioPinnedListPage
import io.github.lladlam.winglass.ui.GlasmioIconButton

@Composable
internal fun ScaffoldFixture(dark: Boolean) {
    WinGlassTheme(dark = dark) {
        val colors = LocalGlassColors.current
        var searchActive by remember { mutableStateOf(false) }
        var query by remember { mutableStateOf(TextFieldValue()) }
        var submitted by remember { mutableStateOf("") }
        val state = rememberLazyListState()
        GlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                GlasmioPinnedListPage(
                    title = "Archive",
                    subtitle = "Scroll to collapse the pinned heading",
                    listState = state,
                    actions = {
                        GlasmioIconButton("magnifyingglass", "Open floating search", {
                            submitted = ""
                            searchActive = true
                        })
                    },
                ) {
                    items(48, key = { it }) { index ->
                        Column(
                            Modifier.fillMaxWidth().background(
                                if (index % 2 == 0) colors.elevatedBackground else colors.groupedBackground,
                                RoundedCornerShape(12.dp),
                            ).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("Archive item ${index + 1}", color = colors.content, style = IosTypography.headline)
                            Text("Desktop scaffold, pinned title and overscroll", color = colors.secondaryContent)
                        }
                    }
                }
            },
            overlayContent = {
                GlasmioFloatingSearch(
                    active = searchActive,
                    query = query,
                    onQueryChange = { query = it; submitted = "" },
                    onSearch = { submitted = it },
                    onDismiss = { searchActive = false },
                    placeholder = "Search the archive",
                    cancelLabel = "Close floating search",
                    handleBack = true,
                    results = { padding ->
                        Box(
                            Modifier.fillMaxSize().background(if (dark) Color(0xDE101827) else Color(0xE6EDF6FD))
                                .padding(padding),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (submitted.isBlank()) "Results for ${query.text}" else "Submitted: $submitted",
                                color = colors.content,
                                style = IosTypography.title2,
                            )
                        }
                    },
                ) {}
            },
        )
    }
}
