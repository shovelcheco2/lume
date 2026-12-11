package io.github.shovelcheco2.lume.feature.collections

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.duplicates.DuplicateGroup
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage

private val Thumb = 110.dp

@Composable
internal fun DuplicatesRoute(onBack: () -> Unit, viewModel: DuplicatesViewModel = hiltViewModel()) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onConfirmResult(it.resultCode == android.app.Activity.RESULT_OK)
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is DetailEvent.Confirm) confirm.launch(IntentSenderRequest.Builder(event.sender).build())
        }
    }
    DuplicatesScreen(ui, onMerge = viewModel::merge, onMergeAll = viewModel::mergeAll, onBack = onBack)
}

@Composable
internal fun DuplicatesScreen(
    ui: DuplicatesUi,
    onMerge: (DuplicateGroup) -> Unit,
    onBack: () -> Unit,
    onMergeAll: () -> Unit = {},
) {
    val colors = LumeTheme.colors
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val state = rememberLazyListState()
    val groups = ui.groups.orEmpty()
    var menuOpen by remember { mutableStateOf(false) }
    val title = stringResource(R.string.duplicates_title)
    GlassBackdropHost(
        content = { m ->
            if (ui.groups != null && groups.isEmpty()) {
                Column(
                    m.fillMaxSize().background(colors.background).padding(horizontal = 40.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BasicText(
                        stringResource(R.string.duplicates_empty_title),
                        style = LumeTheme.typography.title3.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                    )
                    BasicText(
                        stringResource(R.string.duplicates_empty_body),
                        style = LumeTheme.typography.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            } else {
                LazyColumn(
                    state = state,
                    contentPadding = PaddingValues(top = status + TitleRowHeight, bottom = nav + 32.dp),
                    modifier = m.fillMaxSize().background(colors.background),
                ) {
                    item(key = "title") {
                        BasicText(
                            title,
                            style = LumeTheme.typography.largeTitle.copy(color = colors.label),
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp).semantics { heading() },
                        )
                    }
                    item(key = "explainer") {
                        BasicText(
                            stringResource(R.string.duplicates_explainer),
                            style = LumeTheme.typography.subheadline.copy(color = colors.secondaryLabel),
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                        )
                    }
                    items(groups, key = { it.key }) { group -> GroupBlock(group, onMerge = { onMerge(group) }) }
                }
            }
        },
        chrome = {
            PushedTopBar(title, scrolledPx = { if (state.firstVisibleItemIndex > 0) Float.MAX_VALUE else state.firstVisibleItemScrollOffset.toFloat() }, onBack = onBack) {
                if (groups.isNotEmpty()) {
                    LumeMenuBox(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        sections = listOf(
                            LumeMenuSection(listOf(LumeMenuItem(stringResource(R.string.duplicates_merge_all), onClick = onMergeAll))),
                        ),
                    ) {
                        GlassCircleButton(LumeIcons.Ellipsis, stringResource(R.string.duplicates_more), { menuOpen = true })
                    }
                }
            }
        },
    )
}

@Composable
private fun GroupBlock(group: DuplicateGroup, onMerge: () -> Unit) {
    val colors = LumeTheme.colors
    Column(Modifier.padding(top = 12.dp, bottom = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                dayTitle(group.keep.localDay),
                style = LumeTheme.typography.headline.copy(color = colors.label),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Not a glass button: this row is inside the content the bar's glass samples, and glass sampling
            // itself draws an endlessly nested render tree.
            Box(
                Modifier.height(28.dp).clip(Capsule()).background(colors.tertiaryFill).pressable(onMerge)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    stringResource(R.string.duplicates_merge),
                    style = LumeTheme.typography.subheadline.copy(color = colors.tint, fontWeight = FontWeight.SemiBold),
                )
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(group.items, key = { it.id }) { item -> Copy(item, kept = item.id == group.keep.id) }
        }
    }
}

@Composable
private fun Copy(item: MediaItem, kept: Boolean) {
    val colors = LumeTheme.colors
    val context = LocalContext.current
    val tint = if (kept) colors.label else colors.secondaryLabel
    Column(Modifier.width(Thumb)) {
        Box(Modifier.size(Thumb).clip(RoundedRectangle(10.dp)).background(colors.secondaryFill)) {
            LocalMediaImage.current(item, ContentScale.Crop, Modifier.fillMaxSize())
        }
        BasicText(
            stringResource(R.string.duplicates_dimensions, item.displayWidth, item.displayHeight),
            style = LumeTheme.typography.caption1.copy(color = tint),
            maxLines = 1,
            modifier = Modifier.padding(top = 4.dp),
        )
        BasicText(
            Formatter.formatShortFileSize(context, item.sizeBytes),
            style = LumeTheme.typography.caption2.copy(color = colors.secondaryLabel),
            maxLines = 1,
        )
    }
}
