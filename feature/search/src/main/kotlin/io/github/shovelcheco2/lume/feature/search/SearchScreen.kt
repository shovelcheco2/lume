package io.github.shovelcheco2.lume.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassSegmentedCapsule
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBar
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBarDefaults
import io.github.shovelcheco2.lume.core.designsystem.chrome.rememberLargeTitleScroll
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.ScrollEdge
import io.github.shovelcheco2.lume.core.designsystem.chrome.ScrollEdgeEffect
import io.github.shovelcheco2.lume.core.designsystem.components.CollectionCard
import io.github.shovelcheco2.lume.core.designsystem.components.MediaCell
import io.github.shovelcheco2.lume.core.designsystem.components.MemoryCard
import io.github.shovelcheco2.lume.core.designsystem.components.SectionHeader
import io.github.shovelcheco2.lume.core.designsystem.components.UtilityPill
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.people.Person
import io.github.shovelcheco2.lume.core.media.search.AlbumHit
import io.github.shovelcheco2.lume.core.media.search.PlaceGroup
import io.github.shovelcheco2.lume.core.media.search.SearchSuggestion
import io.github.shovelcheco2.lume.core.media.search.SearchText
import io.github.shovelcheco2.lume.core.media.search.SearchType
import io.github.shovelcheco2.lume.core.media.search.TypeHit
import io.github.shovelcheco2.lume.feature.collections.CollectionsRoutes
import io.github.shovelcheco2.lume.feature.collections.DetailKeys
import io.github.shovelcheco2.lume.feature.collections.PersonFace
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.library.rememberLibraryFormats

private val SideMargin = 24.dp
private val CardGap = 12.dp
private val SectionGap = 22.dp
private val FieldHeight = 48.dp
private val CellGap = 1.5.dp
private val SegmentHeight = 46.dp
private val SegmentTop = 8.dp
private val SegmentBottom = 14.dp
private const val GRID_COLUMNS = 3
private const val TOP_RESULTS = 9
private const val LIST_PREVIEW = 3
// iOS 26 Coleções results (IMG_0232): 81 pt covers, 15 pt type.
private val ListThumb = 81.dp

enum class ResultList { PHOTOS, TEXT }

@Composable
fun SearchScreen(
    ui: SearchUi,
    photos: LazyPagingItems<MediaItem>,
    textPhotos: LazyPagingItems<MediaItem>,
    callbacks: SearchCallbacks,
    onClose: () -> Unit,
    onNavigate: (String) -> Unit,
    onPlayMemory: (Long) -> Unit,
    onOpen: (ResultList, MediaItem, Int) -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    panel: CompletionPanelState = rememberSaveable(saver = CompletionPanelState.Saver) { CompletionPanelState() },
    initialSegment: Int = 0,
) {
    val colors = LumeTheme.colors
    val density = LocalDensity.current
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars)
    val bottom = bottomInsets.asPaddingValues().calculateBottomPadding()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var focusedOnce by rememberSaveable { mutableStateOf(false) }
    var segment by rememberSaveable { mutableIntStateOf(initialSegment) }
    var expanded by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val textIds = textPhotos.itemSnapshotList.items.mapTo(HashSet()) { it.id }
    val listState = rememberLazyListState()
    val scroll = rememberLargeTitleScroll(listState)

    LaunchedEffect(Unit) {
        if (autoFocus && !focusedOnce) {
            focusedOnce = true
            runCatching { focus.requestFocus() }
        }
    }
    LaunchedEffect(ui.text) { panel.onText(ui.text) }
    BackHandler(enabled = panel.focused && ui.searching) { focusManager.clearFocus() }

    val open: (String) -> Unit = { route ->
        callbacks.commit()
        focusManager.clearFocus()
        onNavigate(route)
    }
    val headerHeight = LargeTitleTopBarDefaults.TitleRowHeight + SegmentTop + SegmentHeight + SegmentBottom

    GlassBackdropHost(
        modifier = modifier,
        content = { m ->
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = status + if (ui.searching) headerHeight else 0.dp,
                    bottom = bottom + FieldHeight + 40.dp,
                ),
                modifier = m.fillMaxSize().background(colors.background),
            ) {
                if (ui.searching) {
                    val openItem: (ResultList, MediaItem, Int) -> Unit = { list, item, index ->
                        callbacks.commit()
                        focusManager.clearFocus()
                        onOpen(list, item, index)
                    }
                    if (segment == 0) {
                        photoResults(ui, photos, textIds, openItem)
                    } else {
                        collectionResults(ui, textPhotos, expanded, { expanded = expanded + it }, open, onPlayMemory)
                    }
                } else {
                    item(key = "title") {
                        BasicText(
                            stringResource(R.string.search_title),
                            style = LumeTheme.typography.largeTitle.copy(color = colors.label),
                            modifier = Modifier
                                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 6.dp)
                                .semantics { heading() },
                        )
                    }
                    suggestions(ui, callbacks, open, onPlayMemory)
                }
                ui.progress?.takeIf { !it.complete && it.total > 0 }?.let { p ->
                    item(key = "progress") { IndexNote(p.done, p.total, p.running) }
                }
            }
        },
        chrome = {
            Box(Modifier.fillMaxSize()) {
                if (ui.searching) {
                    val travel = with(density) { headerHeight.toPx() }
                    val segments = listOf(stringResource(R.string.search_photos), stringResource(R.string.search_collections))
                    val segmentTop = status + LargeTitleTopBarDefaults.TitleRowHeight + SegmentTop
                    if (segment == 0) {
                        LargeTitleTopBar(
                            title = stringResource(R.string.search_title),
                            scroll = scroll,
                            modifier = Modifier.height(status + LargeTitleTopBarDefaults.TitleRowHeight),
                        ) {
                            ResultsMenu(ui, open)
                            GlassCapsuleButton(
                                stringResource(R.string.search_select),
                                onClick = { open(CollectionsRoutes.selecting(DetailKeys.search(ui.text))) },
                                enabled = (ui.results?.photoCount ?: 0) > 0,
                            )
                        }
                    } else {
                        // Coleções keeps its centered title and the control pinned, the lists blurring under them.
                        ScrollEdgeEffect(Modifier.fillMaxWidth().height(status + headerHeight - SegmentBottom), overhang = 12.dp)
                        BasicText(
                            stringResource(R.string.search_title),
                            style = LumeTheme.typography.largeTitle.copy(color = colors.label, textAlign = TextAlign.Center),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = status)
                                .height(LargeTitleTopBarDefaults.TitleRowHeight)
                                .wrapContentHeight()
                                .semantics { heading() },
                        )
                    }
                    GlassSegmentedCapsule(
                        segments = segments,
                        selectedIndex = segment,
                        onSelect = { segment = it },
                        height = SegmentHeight,
                        fillWidth = true,
                        modifier = Modifier
                            .padding(start = 16.dp, end = 16.dp, top = segmentTop)
                            .fillMaxWidth()
                            .graphicsLayer {
                                val moved = if (segment == 0) scroll.scrolledPx().coerceIn(0f, travel) else 0f
                                translationY = -moved
                                alpha = (1f - moved / (travel * 0.5f)).coerceIn(0f, 1f)
                            },
                    )
                } else {
                    ScrollEdgeEffect(Modifier.fillMaxWidth().height(status), overhang = 12.dp)
                }
                ScrollEdgeEffect(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottom + FieldHeight + 16.dp),
                    edge = ScrollEdge.Bottom,
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .windowInsetsPadding(bottomInsets)
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                ) {
                    AnimatedVisibility(
                        visible = panel.visible(ui.searching, ui.suggestions.isNotEmpty()),
                        enter = fadeIn() + scaleIn(initialScale = 0.92f, transformOrigin = TransformOrigin(0f, 1f)),
                        exit = fadeOut() + scaleOut(targetScale = 0.92f, transformOrigin = TransformOrigin(0f, 1f)),
                    ) {
                        SuggestionPanel(ui.text, ui.suggestions) { action ->
                            when (action) {
                                is SuggestionAction.OpenPerson -> open(CollectionsRoutes.detail(CollectionRef.PersonRef(action.personId).key))
                                is SuggestionAction.Run -> {
                                    callbacks.setText(action.text)
                                    callbacks.commit()
                                    panel.onSubmit()
                                    focusManager.clearFocus()
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // With the keyboard down the field gives room to the tab it came from, folded into a circle.
                        AnimatedVisibility(
                            visible = !panel.focused,
                            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
                            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
                        ) {
                            Row {
                                GlassCircleButton(
                                    LumeIcons.Library,
                                    stringResource(R.string.search_back),
                                    onClick = {
                                        focusManager.clearFocus()
                                        onClose()
                                    },
                                    size = FieldHeight,
                                    iconSize = 24.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                        }
                        SearchField(
                            text = ui.text,
                            onText = callbacks::setText,
                            onClear = {
                                callbacks.setText("")
                                runCatching { focus.requestFocus() }
                            },
                            onSearch = {
                                callbacks.commit()
                                panel.onSubmit()
                                focusManager.clearFocus()
                            },
                            focus = focus,
                            onFocus = panel::onFocusChanged,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        GlassCircleButton(
                            LumeIcons.Close,
                            stringResource(R.string.search_close),
                            onClick = {
                                focusManager.clearFocus()
                                onClose()
                            },
                            size = FieldHeight,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ResultsMenu(ui: SearchUi, open: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val r = ui.results
    val items = buildList {
        add(
            LumeMenuItem(stringResource(R.string.search_see_all), LumeIcons.Grid2x2, enabled = (r?.photoCount ?: 0) > 0) {
                open(CollectionsRoutes.detail(DetailKeys.search(ui.text)))
            },
        )
        if ((r?.textCount ?: 0) > 0) {
            add(
                LumeMenuItem(stringResource(R.string.search_text_in_photos), LumeIcons.Search) {
                    open(CollectionsRoutes.detail(DetailKeys.search(ui.text, ocrOnly = true)))
                },
            )
        }
    }
    LumeMenuBox(expanded = expanded, onDismissRequest = { expanded = false }, sections = listOf(LumeMenuSection(items))) {
        GlassCircleButton(LumeIcons.Ellipsis, stringResource(R.string.search_more), onClick = { expanded = true })
    }
}

@Composable
private fun completionText(s: SearchSuggestion): String {
    val type = s.type
    return if (s.kind == SearchSuggestion.Kind.TYPE && type != null) {
        (s.completion.trimEnd() + " " + typeName(type)).trim() + " "
    } else {
        s.completion
    }
}

@Composable
private fun SearchField(
    text: String,
    onText: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    focus: FocusRequester,
    onFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Row(
        modifier
            .height(FieldHeight)
            .lumeGlass({ Capsule() }, GlassStyle.Bar, surfaceTint = GlassDefaults.barTint())
            .padding(start = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LumeIcon(LumeIcons.Search, null, tint = colors.secondaryLabel, size = 20.dp)
        Spacer(Modifier.width(8.dp))
        var lastFocus by remember { mutableStateOf<Boolean?>(null) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            val placeholder = stringResource(R.string.search_placeholder)
            if (text.isEmpty()) {
                BasicText(placeholder, style = type.body.copy(color = colors.secondaryLabel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = text,
                onValueChange = onText,
                singleLine = true,
                textStyle = type.body.copy(color = colors.label),
                cursorBrush = SolidColor(colors.tint),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, capitalization = KeyboardCapitalization.None),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onFocusChanged {
                        // The first callback only reports the starting state; forwarding it would read as the
                        // keyboard leaving and hide the panel before anything was typed.
                        if (lastFocus != null && lastFocus != it.isFocused) onFocus(it.isFocused)
                        lastFocus = it.isFocused
                    }
                    .semantics { contentDescription = placeholder },
            )
        }
        if (text.isNotEmpty()) {
            val clear = stringResource(R.string.search_clear)
            Box(
                Modifier
                    .size(20.dp)
                    .clip(Capsule())
                    .background(colors.tertiaryLabel)
                    .pressable(onClear)
                    .semantics { contentDescription = clear },
                contentAlignment = Alignment.Center,
            ) { LumeIcon(LumeIcons.Close, null, tint = colors.background, size = 11.dp) }
        }
    }
}

@Composable
private fun SuggestionPanel(text: String, suggestions: List<SearchSuggestion>, onPick: (SuggestionAction) -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val typed = SearchText.tokens(text).lastOrNull().orEmpty()
    val numbers = rememberLibraryFormats()
    Column(
        Modifier
            .widthIn(min = 200.dp, max = 300.dp)
            .lumeGlass({ RoundedRectangle(22.dp) }, GlassStyle.Panel)
            .padding(vertical = 6.dp),
    ) {
        suggestions.forEach { s ->
            val title = suggestionTitle(s)
            val completion = completionText(s)
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .pressable({ onPick(suggestionAction(s, completion)) })
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (s.person != null) {
                    Box(Modifier.size(24.dp).clip(CircleShape)) { PersonFace(s.person!!) }
                } else {
                    LumeIcon(suggestionIcon(s), null, tint = colors.label, size = 18.dp)
                }
                Spacer(Modifier.width(10.dp))
                BasicText(
                    highlighted(title, typed, colors.label, colors.secondaryLabel),
                    style = type.body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                BasicText(numbers.number(s.count), style = type.body.copy(color = colors.secondaryLabel))
            }
        }
    }
}

private fun highlighted(title: String, typed: String, strong: androidx.compose.ui.graphics.Color, weak: androidx.compose.ui.graphics.Color) =
    buildAnnotatedString {
        val folded = SearchText.fold(title)
        // Folding keeps lengths for Latin text, so the prefix length maps back onto the original title.
        val at = if (typed.isEmpty() || folded.length != title.lowercase().length) -1 else folded.indexOf(typed)
        if (at < 0 || (at > 0 && folded[at - 1] != ' ')) {
            withStyle(SpanStyle(color = strong)) { append(title) }
        } else {
            withStyle(SpanStyle(color = weak)) { append(title.substring(0, at)) }
            withStyle(SpanStyle(color = strong, fontWeight = FontWeight.SemiBold)) { append(title.substring(at, at + typed.length)) }
            withStyle(SpanStyle(color = weak)) { append(title.substring(at + typed.length)) }
        }
    }

@Composable
private fun suggestionTitle(s: SearchSuggestion): String = when (s.kind) {
    SearchSuggestion.Kind.TYPE -> s.type?.let { typeName(it) } ?: s.title
    SearchSuggestion.Kind.DATE -> s.completion.trim().substringAfterLast(' ').ifEmpty { s.title }
    else -> s.title
}

private fun suggestionIcon(s: SearchSuggestion): ImageVector = when (s.kind) {
    SearchSuggestion.Kind.PERSON -> LumeIcons.Person
    SearchSuggestion.Kind.PLACE -> LumeIcons.Location
    SearchSuggestion.Kind.DATE -> LumeIcons.Clock
    SearchSuggestion.Kind.TYPE -> s.type?.let(::typeIcon) ?: LumeIcons.Photo
    SearchSuggestion.Kind.ALBUM -> LumeIcons.Collections
    SearchSuggestion.Kind.LABEL -> LumeIcons.Photo
    SearchSuggestion.Kind.TEXT -> LumeIcons.Search
}

private fun LazyListScope.suggestions(
    ui: SearchUi,
    callbacks: SearchCallbacks,
    open: (String) -> Unit,
    onPlayMemory: (Long) -> Unit,
) {
    if (ui.recent.isNotEmpty()) {
        item(key = "recent-header") {
            SectionHeader(
                stringResource(R.string.search_recent),
                actionLabel = stringResource(R.string.search_recent_clear),
                onAction = callbacks::clearRecent,
            )
        }
        items(ui.recent, key = { "recent:$it" }) { text ->
            RecentRow(text) { callbacks.setText("$text ") }
        }
        item(key = "recent-gap") { Spacer(Modifier.height(SectionGap)) }
    }
    if (ui.memories.isNotEmpty()) {
        item(key = "memories") {
            Column {
                SectionHeader(stringResource(R.string.search_memories))
                MemoryRow(ui.memories, onPlayMemory)
                Spacer(Modifier.height(SectionGap))
            }
        }
    }
    if (ui.places.isNotEmpty()) {
        item(key = "places") {
            Column {
                SectionHeader(stringResource(R.string.search_places), onClick = { open(CollectionsRoutes.PLACES) })
                PlaceRow(ui.places, open)
                Spacer(Modifier.height(SectionGap))
            }
        }
    }
    if (ui.types.isNotEmpty()) {
        item(key = "types") {
            Column {
                SectionHeader(stringResource(R.string.search_media_types))
                TypePills(ui.types.map { smartTypeEntry(it.smart) }) { open(it) }
                Spacer(Modifier.height(SectionGap))
            }
        }
    }
    if (ui.recent.isEmpty() && ui.memories.isEmpty() && ui.places.isEmpty() && ui.types.isEmpty()) {
        item(key = "help") { CenteredNote(null, stringResource(R.string.search_empty_library)) }
    }
}

private fun LazyListScope.photoResults(
    ui: SearchUi,
    photos: LazyPagingItems<MediaItem>,
    textIds: Set<Long>,
    onOpen: (ResultList, MediaItem, Int) -> Unit,
) {
    val r = ui.results ?: return
    if (r.photoCount == 0) {
        noResults(ui)
        return
    }
    val open: (MediaItem, Int) -> Unit = { item, index -> onOpen(ResultList.PHOTOS, item, index) }
    if (r.photoCount > TOP_RESULTS) {
        item(key = "top-header") {
            BasicText(
                stringResource(R.string.search_top_results),
                style = LumeTheme.typography.headline.copy(color = LumeTheme.colors.label),
                modifier = Modifier.padding(start = SideMargin, end = SideMargin, top = 4.dp, bottom = 10.dp).semantics { heading() },
            )
        }
        grid("top", photos, TOP_RESULTS, textIds, open)
        item(key = "top-gap") { Spacer(Modifier.height(SectionGap)) }
    }
    item(key = "all-header") {
        val formats = rememberLibraryFormats()
        BasicText(
            pluralStringResource(R.plurals.search_results_count, r.photoCount, formats.number(r.photoCount)),
            style = LumeTheme.typography.headline.copy(color = LumeTheme.colors.label),
            modifier = Modifier.padding(start = SideMargin, end = SideMargin, top = 4.dp, bottom = 10.dp).semantics { heading() },
        )
    }
    grid("all", photos, maxOf(photos.itemCount, minOf(r.photoCount, TOP_RESULTS)), textIds, open)
}

private class ListEntry(
    val key: String,
    val title: String,
    val subtitle: String?,
    val cover: MediaItem?,
    val icon: ImageVector,
    val person: Person? = null,
    val onClick: () -> Unit,
)

private fun LazyListScope.collectionResults(
    ui: SearchUi,
    textPhotos: LazyPagingItems<MediaItem>,
    expanded: List<String>,
    onExpand: (String) -> Unit,
    open: (String) -> Unit,
    onPlayMemory: (Long) -> Unit,
) {
    val r = ui.results ?: return
    val terms = SearchText.tokens(ui.text)
    val memories = ui.memories.filter { m ->
        val folded = SearchText.fold(m.title + " " + m.subtitle.orEmpty())
        terms.isNotEmpty() && terms.all { it in folded }
    }
    var any = false
    fun section(id: String, title: @Composable () -> String, entries: @Composable () -> List<ListEntry>, size: Int) {
        if (size == 0) return
        any = true
        item(key = "$id-header") {
            ListHeader(title(), more = if (size > LIST_PREVIEW && id !in expanded) size else null) { onExpand(id) }
        }
        item(key = "$id-rows") {
            Column {
                val all = entries()
                val shown = if (id in expanded) all else all.take(LIST_PREVIEW)
                shown.forEachIndexed { i, e -> ListRow(e, separator = i < shown.lastIndex) }
                Spacer(Modifier.height(SectionGap + 8.dp))
            }
        }
    }
    section("people", { stringResource(R.string.search_people) }, {
        val formats = rememberLibraryFormats()
        r.people.map { person ->
            ListEntry(
                "person:${person.id}", person.name ?: stringResource(R.string.search_me), formats.number(person.photoCount), null,
                LumeIcons.Person, person,
            ) { open(CollectionsRoutes.detail(CollectionRef.PersonRef(person.id).key)) }
        }
    }, r.people.size)
    section("memories", { stringResource(R.string.search_memories) }, {
        memories.map { m -> ListEntry("memory:${m.id}", m.title, m.subtitle, m.cover, LumeIcons.Play) { onPlayMemory(m.id) } }
    }, memories.size)
    section("places", { stringResource(R.string.search_places) }, {
        val formats = rememberLibraryFormats()
        r.places.map { p ->
            ListEntry(p.key, p.city, listOfNotNull(p.region.takeIf { it != p.city }, formats.number(p.count)).joinToString(" · "), p.cover, LumeIcons.Location) {
                open(CollectionsRoutes.detail(p.key))
            }
        }
    }, r.places.size)
    section("albums", { stringResource(R.string.search_albums) }, {
        val formats = rememberLibraryFormats()
        r.albums.map { a ->
            val date = a.cover?.let { formats.day(it.dateTaken) }
            ListEntry(a.key, a.title, listOfNotNull(date, formats.number(a.count)).joinToString(" · "), a.cover, LumeIcons.Collections) {
                open(CollectionsRoutes.forKey(a.key))
            }
        }
    }, r.albums.size)
    section("types", { stringResource(R.string.search_media_types) }, {
        val formats = rememberLibraryFormats()
        r.types.map { t ->
            val e = searchTypeEntry(t)
            ListEntry(e.route, e.title, formats.number(t.count), null, e.icon) { open(e.route) }
        }
    }, r.types.size)
    section("text", { stringResource(R.string.search_text_found) }, {
        val formats = rememberLibraryFormats()
        val cover = if (textPhotos.itemCount > 0) textPhotos.peek(0) else null
        listOf(
            ListEntry("text", stringResource(R.string.search_quoted, ui.text.trim()), formats.number(r.textCount), cover, LumeIcons.TextScan) {
                open(CollectionsRoutes.detail(DetailKeys.search(ui.text, ocrOnly = true)))
            },
        )
    }, if (r.textCount > 0) 1 else 0)
    if (!any) noResults(ui)
}

@Composable
private fun ListHeader(title: String, more: Int?, onMore: () -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Column(Modifier.padding(horizontal = SideMargin)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                title,
                style = type.title2.copy(color = colors.label, fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (more != null) {
                val formats = rememberLibraryFormats()
                BasicText(
                    stringResource(R.string.search_show_all, formats.number(more)),
                    style = type.subheadline.copy(color = colors.tint, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .clip(Capsule())
                        .background(colors.tertiaryFill)
                        .pressable(onMore)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
    }
}

@Composable
private fun ListRow(e: ListEntry, separator: Boolean) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Column(Modifier.fillMaxWidth().pressable(e.onClick).padding(horizontal = SideMargin)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            if (e.person != null) {
                Box(Modifier.size(ListThumb).clip(CircleShape)) { PersonFace(e.person) }
            } else {
                Box(Modifier.size(ListThumb).clip(RoundedRectangle(16.dp))) { CoverOrIcon(e.cover, e.icon) }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                BasicText(
                    e.title,
                    style = type.subheadline.copy(color = colors.label, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (e.subtitle != null) {
                    BasicText(e.subtitle, style = type.subheadline.copy(color = colors.secondaryLabel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (separator) Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
    }
}

private fun LazyListScope.noResults(ui: SearchUi) {
    item(key = "none") {
        CenteredNote(stringResource(R.string.search_no_results), stringResource(R.string.search_no_results_body, ui.text.trim()))
    }
}

private fun LazyListScope.grid(
    key: String,
    items: LazyPagingItems<MediaItem>,
    count: Int,
    textIds: Set<Long> = emptySet(),
    onOpen: (MediaItem, Int) -> Unit,
) {
    val rows = (count + GRID_COLUMNS - 1) / GRID_COLUMNS
    items(rows, key = { "$key-row-$it" }) { row ->
        Row(
            Modifier.fillMaxWidth().padding(bottom = CellGap),
            horizontalArrangement = Arrangement.spacedBy(CellGap),
        ) {
            for (col in 0 until GRID_COLUMNS) {
                val index = row * GRID_COLUMNS + col
                Box(Modifier.weight(1f).aspectRatio(1f)) {
                    val item = if (index < count && index < items.itemCount) items[index] else null
                    if (item != null) ResultCell(item, item.id in textIds) { onOpen(item, index) }
                }
            }
        }
    }
}

@Composable
private fun ResultCell(item: MediaItem, textMatch: Boolean, onClick: () -> Unit) {
    val formats = rememberLibraryFormats()
    val label = stringResource(if (item.isVideo) R.string.search_video else R.string.search_photo) + ", " + formats.day(item.dateTaken)
    MediaCell(
        contentDescription = label,
        duration = if (item.isVideo) formats.duration(item.durationMs) else null,
        isFavorite = item.isFavorite,
        isLive = item.motionPhoto != null || item.livePhotoVideo != null,
        onClick = onClick,
    ) { LocalMediaImage.current(item, ContentScale.Crop, Modifier.fillMaxSize()) }
    if (textMatch && !item.isVideo) {
        Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.BottomEnd) {
            LumeIcon(LumeIcons.TextScan, stringResource(R.string.search_text_found), tint = GlassDefaults.MediaContent, size = 18.dp)
        }
    }
}

@Composable
private fun RecentRow(text: String, onClick: () -> Unit) {
    val colors = LumeTheme.colors
    Column(Modifier.fillMaxWidth().pressable(onClick)) {
        Row(
            Modifier.fillMaxWidth().height(44.dp).padding(horizontal = SideMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LumeIcon(LumeIcons.Clock, null, tint = colors.secondaryLabel, size = 18.dp)
            Spacer(Modifier.width(12.dp))
            BasicText(text, style = LumeTheme.typography.body.copy(color = colors.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.padding(start = SideMargin + 30.dp).fillMaxWidth().height(0.5.dp).background(colors.separator))
    }
}

@Composable
private fun MemoryRow(memories: List<SearchMemory>, onPlayMemory: (Long) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = SideMargin),
        horizontalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        items(memories, key = { it.id }) { m ->
            MemoryCard(
                title = m.title,
                subtitle = m.subtitle,
                onClick = { onPlayMemory(m.id) },
                onPlay = { onPlayMemory(m.id) },
                modifier = Modifier.size(168.dp),
            ) { m.cover?.let { LocalMediaImage.current(it, ContentScale.Crop, Modifier.fillMaxSize()) } }
        }
    }
}

@Composable
private fun PlaceRow(places: List<PlaceGroup>, open: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = SideMargin),
        horizontalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        items(places, key = { it.key }) { p ->
            CollectionCard(title = p.city, onClick = { open(CollectionsRoutes.detail(p.key)) }) {
                CoverOrIcon(p.cover, LumeIcons.Location)
            }
        }
    }
}

@Composable
private fun CoverOrIcon(cover: MediaItem?, icon: ImageVector) {
    if (cover != null) {
        LocalMediaImage.current(cover, ContentScale.Crop, Modifier.fillMaxSize())
    } else {
        val colors = LumeTheme.colors
        Box(Modifier.fillMaxSize().background(colors.secondaryFill), contentAlignment = Alignment.Center) {
            LumeIcon(icon, null, tint = colors.secondaryLabel, size = 30.dp)
        }
    }
}

private data class TypeEntry(val title: String, val icon: ImageVector, val route: String)

@Composable
private fun smartTypeEntry(smart: SmartCollection): TypeEntry {
    val type = when (smart) {
        SmartCollection.VIDEOS -> SearchType.VIDEOS
        SmartCollection.SELFIES -> SearchType.SELFIES
        SmartCollection.LIVE_PHOTOS -> SearchType.LIVE
        SmartCollection.PANORAMAS -> SearchType.PANORAMAS
        SmartCollection.SCREENSHOTS -> SearchType.SCREENSHOTS
        SmartCollection.SCREEN_RECORDINGS -> SearchType.SCREEN_RECORDINGS
        SmartCollection.ANIMATED -> SearchType.ANIMATED
        else -> SearchType.FAVORITES
    }
    return TypeEntry(typeName(type), typeIcon(type), CollectionsRoutes.detail(CollectionRef.Smart(smart).key))
}

@Composable
private fun searchTypeEntry(hit: TypeHit): TypeEntry {
    val name = typeName(hit.type)
    return TypeEntry(name, typeIcon(hit.type), CollectionsRoutes.detail(DetailKeys.search(name)))
}

@Composable
private fun TypePills(entries: List<TypeEntry>, open: (String) -> Unit) {
    val rows = if (entries.size > 2) 2 else 1
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        contentPadding = PaddingValues(horizontal = SideMargin),
        horizontalArrangement = Arrangement.spacedBy(CardGap),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(38.dp * rows + 8.dp * (rows - 1)),
    ) {
        items(entries, key = { it.route }) { e ->
            UtilityPill(title = e.title, icon = e.icon, onClick = { open(e.route) }, modifier = Modifier.width(220.dp))
        }
    }
}

@Composable
private fun IndexNote(done: Int, total: Int, running: Boolean) {
    val formats = rememberLibraryFormats()
    val text = if (running) {
        stringResource(R.string.search_indexing, formats.number(done), formats.number(total))
    } else {
        stringResource(R.string.search_indexing_waiting, formats.number(done), formats.number(total))
    }
    BasicText(
        text,
        style = LumeTheme.typography.footnote.copy(color = LumeTheme.colors.secondaryLabel, textAlign = TextAlign.Center),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 16.dp),
    )
}

@Composable
private fun CenteredNote(title: String?, body: String) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Column(
        Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 120.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            LumeIcon(LumeIcons.Search, null, tint = colors.secondaryLabel, size = 44.dp)
            Spacer(Modifier.height(14.dp))
            BasicText(title, style = type.title2.copy(color = colors.label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
            Spacer(Modifier.height(6.dp))
        }
        BasicText(body, style = type.subheadline.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center))
    }
}

@Composable
internal fun typeName(type: SearchType): String = stringResource(
    when (type) {
        SearchType.PHOTOS -> R.string.search_type_photos
        SearchType.VIDEOS -> R.string.search_type_videos
        SearchType.SELFIES -> R.string.search_type_selfies
        SearchType.LIVE -> R.string.search_type_live
        SearchType.PANORAMAS -> R.string.search_type_panoramas
        SearchType.PORTRAITS -> R.string.search_type_portraits
        SearchType.SCREENSHOTS -> R.string.search_type_screenshots
        SearchType.SCREEN_RECORDINGS -> R.string.search_type_screen_recordings
        SearchType.ANIMATED -> R.string.search_type_animated
        SearchType.FAVORITES -> R.string.search_type_favorites
    },
)

internal fun typeIcon(type: SearchType): ImageVector = when (type) {
    SearchType.PHOTOS -> LumeIcons.Photo
    SearchType.VIDEOS -> LumeIcons.Video
    SearchType.SELFIES -> LumeIcons.Selfie
    SearchType.LIVE -> LumeIcons.Live
    SearchType.PANORAMAS -> LumeIcons.Panorama
    SearchType.PORTRAITS -> LumeIcons.Person
    SearchType.SCREENSHOTS -> LumeIcons.Screenshot
    SearchType.SCREEN_RECORDINGS -> LumeIcons.ScreenRecording
    SearchType.ANIMATED -> LumeIcons.Animated
    SearchType.FAVORITES -> LumeIcons.Heart
}
