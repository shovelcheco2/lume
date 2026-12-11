package io.github.shovelcheco2.lume.feature.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import com.kyant.shapes.Capsule
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBarDefaults
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissionState
import kotlinx.coroutines.launch

val LibraryBottomBarSpace: Dp = 12.dp + 62.dp + 10.dp

internal val LimitedRowSpace: Dp = 52.dp

@Composable
fun LibraryContent(
    ui: LibraryUiState,
    selection: SelectionState,
    items: LazyPagingItems<MediaItem>,
    screen: LibraryScreenState,
    callbacks: LibraryCallbacks,
    onOpen: (MediaItem) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LumeTheme.colors
    if (ui.permission == MediaPermissionState.Denied) {
        DeniedState(onRequestPermission, onOpenSettings, modifier.fillMaxSize().background(colors.background))
        return
    }
    // Ignoring visibility: the viewer hides the status bar over the grid, which must not shift underneath it.
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val limited = if (ui.permission == MediaPermissionState.Partial) LimitedRowSpace else 0.dp
    val top = status + LargeTitleTopBarDefaults.contentTop(hasSubtitle = true) + limited
    val padding = PaddingValues(top = top, bottom = nav + LibraryBottomBarSpace)
    val scope = rememberCoroutineScope()

    AnimatedContent(
        targetState = screen.view,
        transitionSpec = { zoomTransition(initialState, targetState) },
        label = "libraryView",
        modifier = modifier.fillMaxSize().background(colors.background),
    ) { view ->
        when (view) {
            LibraryView.ALL -> if (ui.count == 0) {
                EmptyState(ui.filter != LibraryFilter.ALL, Modifier.padding(padding))
            } else {
                key(screen.landscape) {
                    LibraryGrid(items, positionKey(ui.filter, ui.sort), ui.aspectGrid, selection, screen, callbacks, padding, onOpen)
                }
            }
            LibraryView.YEARS -> CompositionLocalProvider(
                LocalThumbnailsSettled provides rememberScrollSettled(screen.yearsState),
            ) {
                YearsList(
                    years = ui.years,
                    state = screen.yearsState,
                    screen = screen,
                    contentPadding = padding,
                    onYear = { year ->
                        val index = ui.months.indexOfFirst { it.group.year == year.group.year }
                        if (index >= 0) {
                            screen.monthsPositioned = true
                            screen.monthsState.requestScrollToItem(index)
                        }
                        screen.view = LibraryView.MONTHS
                    },
                )
            }
            LibraryView.MONTHS -> CompositionLocalProvider(
                LocalThumbnailsSettled provides rememberScrollSettled(screen.monthsState),
            ) {
                MonthsList(
                    months = ui.months,
                    state = screen.monthsState,
                    screen = screen,
                    contentPadding = padding,
                    onDay = { day ->
                        scope.launch {
                            val position = callbacks.positionOfDay(day)
                            val columns = screen.columns
                            screen.gridState.requestScrollToItem((position - columns * 2).coerceAtLeast(0))
                            screen.positionedFor = positionKey(ui.filter, ui.sort)
                            screen.view = LibraryView.ALL
                        }
                    },
                )
            }
        }
    }
}

private fun zoomTransition(from: LibraryView, to: LibraryView): ContentTransform {
    val deeper = to.ordinal > from.ordinal
    val enterScale = if (deeper) 0.9f else 1.08f
    val exitScale = if (deeper) 1.08f else 0.9f
    return ContentTransform(
        targetContentEnter = fadeIn(LumeMotion.smooth()) + scaleIn(LumeMotion.smooth(), initialScale = enterScale),
        initialContentExit = fadeOut(LumeMotion.snappy()) + scaleOut(LumeMotion.smooth(), targetScale = exitScale),
    )
}

@Composable
private fun DeniedState(onRequest: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(modifier.padding(horizontal = 36.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LumeIcon(LumeIcons.Library, null, tint = colors.secondaryLabel, size = 64.dp)
            Spacer(Modifier.height(6.dp))
            BasicText(
                stringResource(R.string.library_denied_title),
                style = type.title2.copy(color = colors.label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            )
            BasicText(
                stringResource(R.string.library_denied_body),
                style = type.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(14.dp))
            BasicText(
                stringResource(R.string.library_denied_button),
                style = type.body.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .pressable(onRequest)
                    .clip(Capsule())
                    .background(colors.tint)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            )
            BasicText(
                stringResource(R.string.library_denied_settings),
                style = type.body.copy(color = colors.tint),
                modifier = Modifier.pressable(onOpenSettings).padding(12.dp),
            )
        }
    }
}

@Composable
private fun EmptyState(filtered: Boolean, modifier: Modifier) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(modifier.fillMaxSize().padding(horizontal = 36.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(
                stringResource(if (filtered) R.string.library_empty_filter else R.string.library_empty_title),
                style = type.title3.copy(color = colors.label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            )
            if (!filtered) {
                BasicText(
                    stringResource(R.string.library_empty_body),
                    style = type.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                )
            }
        }
    }
}
