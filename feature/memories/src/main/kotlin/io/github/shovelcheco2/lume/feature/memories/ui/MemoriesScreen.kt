package io.github.shovelcheco2.lume.feature.memories.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBarDefaults
import io.github.shovelcheco2.lume.core.designsystem.chrome.PushedTopBar
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.feature.memories.R

@Composable
fun MemoriesRoute(onBack: () -> Unit, onPlay: (Long) -> Unit, viewModel: MemoriesViewModel = hiltViewModel()) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val export by viewModel.exportState.collectAsStateWithLifecycle()
    val share by viewModel.shareUri.collectAsStateWithLifecycle()
    val actions = remember(viewModel, onPlay) {
        object : MemoryActions by viewModel {
            override fun play(id: Long) = onPlay(id)
        }
    }
    MemoriesScreen(ui, actions, onBack)
    MemoryExportAlert(export, onCancel = viewModel::cancelExport, onDismiss = viewModel::dismissExport)
    ShareExportEffect(share, viewModel::onShared)
}

@Composable
fun MemoriesScreen(
    ui: MemoriesUi,
    actions: MemoryActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialFilter: MemoriesFilter = MemoriesFilter.All,
    listState: LazyListState = rememberLazyListState(),
    animate: Boolean = true,
) {
    val colors = LumeTheme.colors
    var filter by rememberSaveable { mutableStateOf(initialFilter) }
    var menuOpen by remember { mutableStateOf(false) }
    val menu = rememberMemoryMenuState()
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val shown = if (filter == MemoriesFilter.Favorites) ui.favorites else ui.memories
    val title = stringResource(if (filter == MemoriesFilter.Favorites) R.string.memories_ui_favorites else R.string.memories_ui_title)
    val leading by remember { derivedStateOf { (listState.firstVisibleItemIndex - 1).coerceAtLeast(0) } }

    GlassBackdropHost(
        modifier = modifier,
        content = { m ->
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = status + LargeTitleTopBarDefaults.TitleRowHeight, bottom = nav + 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = m.fillMaxSize().background(colors.background),
            ) {
                item(key = "title", contentType = "title") {
                    BasicText(
                        title,
                        style = LumeTheme.typography.largeTitle.copy(color = colors.label),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() },
                    )
                }
                if (shown.isEmpty()) {
                    item(key = "empty", contentType = "empty") {
                        if (filter == MemoriesFilter.Favorites) {
                            EmptyFavorites(Modifier.padding(horizontal = 20.dp))
                        } else {
                            MemoriesEmptyCard(ui.generating, Modifier.padding(horizontal = 20.dp))
                        }
                    }
                }
                items(shown, key = { it.id }, contentType = { "memory" }) { memory ->
                    MemoryTile(
                        memory = memory,
                        actions = actions,
                        menu = menu,
                        large = true,
                        drift = animate && shown.indexOf(memory) == leading,
                        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateItem(),
                    )
                }
            }
        },
        chrome = {
            Box(Modifier.fillMaxSize()) {
                PushedTopBar(
                    title = title,
                    scrolledPx = {
                        if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE else listState.firstVisibleItemScrollOffset.toFloat()
                    },
                    onBack = onBack,
                ) {
                    LumeMenuBox(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        sections = filterMenu(filter) { filter = it },
                    ) {
                        GlassCircleButton(
                            icon = LumeIcons.Ellipsis,
                            contentDescription = stringResource(R.string.memories_ui_more),
                            onClick = { menuOpen = true },
                        )
                    }
                }
            }
        },
    )
    MemoryDialogs(menu, actions)
}

@Composable
private fun filterMenu(current: MemoriesFilter, onSelect: (MemoriesFilter) -> Unit): List<LumeMenuSection> = listOf(
    LumeMenuSection(
        listOf(
            LumeMenuItem(stringResource(R.string.memories_ui_all), checked = current == MemoriesFilter.All) {
                onSelect(MemoriesFilter.All)
            },
            LumeMenuItem(
                stringResource(R.string.memories_ui_favorites),
                icon = LumeIcons.Heart,
                checked = current == MemoriesFilter.Favorites,
            ) { onSelect(MemoriesFilter.Favorites) },
        ),
    ),
)

@Composable
private fun EmptyFavorites(modifier: Modifier = Modifier) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Column(modifier.fillMaxWidth().padding(top = 120.dp)) {
        BasicText(
            stringResource(R.string.memories_ui_no_favorites),
            style = type.title3.copy(color = colors.label, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        BasicText(
            stringResource(R.string.memories_ui_no_favorites_body),
            style = type.subheadline.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 24.dp, end = 24.dp),
        )
    }
}
