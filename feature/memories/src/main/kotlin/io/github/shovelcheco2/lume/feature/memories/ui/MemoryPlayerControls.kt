package io.github.shovelcheco2.lume.feature.memories.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassAction
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassActionGroup
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassSegmentedCapsule
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.memories.MemoryDuration
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.memories.R
import io.github.shovelcheco2.lume.feature.show.ui.ShowChromeScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

enum class MemoryPlayerPanel { None, Mixes, Music, ManagePhotos, Cover }

@Composable
fun ShowChromeScope.MemoryPlayerControls(
    ui: MemoryPlayerUi,
    callbacks: MemoryPlayerCallbacks,
    panel: MemoryPlayerPanel,
    onPanel: (MemoryPlayerPanel) -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    muted: Boolean,
    onMutedChange: (Boolean) -> Unit,
) {
    val mixes = panel == MemoryPlayerPanel.Mixes
    LaunchedEffect(panel) { hold(panel != MemoryPlayerPanel.None) }
    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(menuOpen) { if (menuOpen) hold(true) else if (panel == MemoryPlayerPanel.None) hold(false) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(LumeMotion.smooth()),
        exit = fadeOut(LumeMotion.smooth()),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(150.dp).background(TopScrim))
            Box(Modifier.fillMaxWidth().height(if (mixes) 300.dp else 190.dp).align(Alignment.BottomCenter).background(BottomScrim))

            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(
                    icon = LumeIcons.ChevronLeft,
                    contentDescription = stringResource(R.string.memories_ui_close),
                    onClick = actions::close,
                    overMedia = true,
                )
                BasicText(
                    ui.title,
                    style = LumeTheme.typography.headline.copy(color = Color.White, textAlign = TextAlign.Center),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                )
                val sound = GlassAction(
                    if (muted) LumeIcons.SpeakerSlash else LumeIcons.Speaker,
                    stringResource(R.string.memories_ui_sound),
                    {
                        interact()
                        onMutedChange(!muted)
                    },
                )
                if (ui.adHoc) {
                    GlassActionGroup(listOf(sound), overMedia = true)
                } else {
                    LumeMenuBox(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        sections = playerMenu(ui, callbacks, onPanel, onRename, onShare),
                    ) {
                        GlassActionGroup(
                            listOf(sound, GlassAction(LumeIcons.Ellipsis, stringResource(R.string.memories_ui_more), { menuOpen = true })),
                            overMedia = true,
                        )
                    }
                }
            }

            if (!mixes) {
                GlassCircleButton(
                    icon = if (state.isPlaying) LumeIcons.PauseFill else LumeIcons.PlayFill,
                    contentDescription = stringResource(if (state.isPlaying) R.string.memories_ui_pause else R.string.memories_ui_play),
                    onClick = {
                        interact()
                        actions.togglePlay()
                    },
                    overMedia = true,
                    size = 64.dp,
                    iconSize = 28.dp,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedContent(
                    targetState = mixes,
                    transitionSpec = {
                        (fadeIn(LumeMotion.smooth()) + scaleIn(LumeMotion.bouncy(), initialScale = 0.94f)) togetherWith
                            fadeOut(LumeMotion.snappy())
                    },
                    label = "mixes",
                ) { open ->
                    if (open) {
                        MixesPanel(ui, callbacks, onMusic = { onPanel(MemoryPlayerPanel.Music) })
                    } else {
                        Spacer(Modifier.height(0.dp))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircleButton(
                        icon = if (mixes) LumeIcons.Close else LumeIcons.MusicNote,
                        contentDescription = stringResource(if (mixes) R.string.memories_ui_close_mixes else R.string.memories_ui_mixes),
                        onClick = { onPanel(if (mixes) MemoryPlayerPanel.None else MemoryPlayerPanel.Mixes) },
                        overMedia = true,
                    )
                    SceneStrip(
                        items = ui.items,
                        current = state.scene?.items?.firstOrNull()?.id,
                        onPick = { delta ->
                            interact()
                            repeat(abs(delta)) { if (delta > 0) actions.next() else actions.previous() }
                        },
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                    )
                    GlassCircleButton(
                        icon = LumeIcons.Grid2x2Fill,
                        contentDescription = stringResource(R.string.memories_ui_manage_photos),
                        onClick = { onPanel(MemoryPlayerPanel.ManagePhotos) },
                        overMedia = true,
                        enabled = !ui.adHoc,
                    )
                }
            }
        }
    }
}

private val TopScrim = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent))
private val BottomScrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)))

@Composable
private fun playerMenu(
    ui: MemoryPlayerUi,
    callbacks: MemoryPlayerCallbacks,
    onPanel: (MemoryPlayerPanel) -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
): List<LumeMenuSection> = listOf(
    LumeMenuSection(
        listOf(
            LumeMenuItem(stringResource(R.string.memories_ui_share), trailingIcon = LumeIcons.Share, onClick = onShare),
            LumeMenuItem(
                stringResource(if (ui.favorite) R.string.memories_ui_unfavorite else R.string.memories_ui_favorite),
                trailingIcon = if (ui.favorite) LumeIcons.HeartFill else LumeIcons.Heart,
            ) { callbacks.setFavorite(!ui.favorite) },
        ),
    ),
    LumeMenuSection(
        listOf(
            LumeMenuItem(stringResource(R.string.memories_ui_edit_title), trailingIcon = LumeIcons.Pencil, onClick = onRename),
            LumeMenuItem(stringResource(R.string.memories_ui_manage_photos), trailingIcon = LumeIcons.Grid2x2) {
                onPanel(MemoryPlayerPanel.ManagePhotos)
            },
            LumeMenuItem(stringResource(R.string.memories_ui_change_cover), trailingIcon = LumeIcons.Photo) {
                onPanel(MemoryPlayerPanel.Cover)
            },
        ),
    ),
    LumeMenuSection(
        listOf(
            LumeMenuItem(stringResource(R.string.memories_ui_save_video), trailingIcon = LumeIcons.Import) { callbacks.saveVideo() },
        ),
    ),
)

@Composable
private fun SceneStrip(items: List<MediaItem>, current: Long?, onPick: (delta: Int) -> Unit, modifier: Modifier = Modifier) {
    if (items.isEmpty()) {
        Spacer(modifier)
        return
    }
    val index = items.indexOfFirst { it.id == current }.coerceAtLeast(0)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = index)
    LaunchedEffect(index) { list.animateScrollToItem(index) }
    val image = LocalMediaImage.current
    BoxWithConstraints(modifier) {
        val side = (maxWidth - ThumbCurrent) / 2
        LazyRow(
            state = list,
            contentPadding = PaddingValues(start = side, end = side),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { i, item ->
                val isCurrent = i == index
                Box(
                    Modifier
                        .size(if (isCurrent) ThumbCurrent else ThumbWidth, if (isCurrent) 52.dp else 40.dp)
                        .clip(RoundedRectangle(6.dp))
                        .pressable({ onPick(i - index) }, pressedScale = 0.92f),
                ) { image(item, ContentScale.Crop, Modifier.fillMaxSize()) }
            }
        }
    }
}

private val ThumbWidth = 30.dp
private val ThumbCurrent = 40.dp

@Composable
private fun MixesPanel(ui: MemoryPlayerUi, callbacks: MemoryPlayerCallbacks, onMusic: () -> Unit) {
    val type = LumeTheme.typography
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LooksCarousel(ui.cover, ui.look, callbacks::setLook)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassSegmentedCapsule(
                segments = MemoryDuration.entries.map { stringResource(it.label) },
                selectedIndex = ui.duration.ordinal,
                onSelect = { callbacks.setDuration(MemoryDuration.entries[it]) },
                overMedia = true,
                height = 40.dp,
            )
        }
        Spacer(Modifier.height(10.dp))
        GlassCapsuleButton(
            text = musicLabel(ui.music),
            onClick = onMusic,
            overMedia = true,
        )
        Spacer(Modifier.height(2.dp))
        BasicText(
            stringResource(R.string.memories_ui_music),
            style = type.caption2.copy(color = Color.White.copy(alpha = 0.7f)),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
fun LooksCarousel(cover: MediaItem?, selected: MemoryLook, onSelect: (MemoryLook) -> Unit, modifier: Modifier = Modifier) {
    val looks = MemoryLook.entries
    val list = rememberLazyListState(initialFirstVisibleItemIndex = selected.ordinal)
    val select by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selected)
    LaunchedEffect(list) {
        snapshotFlow { if (list.isScrollInProgress) null else list.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index -> if (index != null && index != current.ordinal) select(looks[index]) }
    }
    LaunchedEffect(selected) {
        if (!list.isScrollInProgress && list.firstVisibleItemIndex != selected.ordinal) list.animateScrollToItem(selected.ordinal)
    }
    val image = LocalMediaImage.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val side = (maxWidth - LookWidth) / 2
        LazyRow(
            state = list,
            flingBehavior = rememberSnapFlingBehavior(list),
            contentPadding = PaddingValues(start = side, end = side),
            horizontalArrangement = Arrangement.spacedBy(LookGap),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(looks, key = { it.name }) { look ->
                val isSelected = look == selected
                val label = stringResource(look.label)
                Column(
                    Modifier
                        .width(LookWidth)
                        .semantics {
                            role = Role.Button
                            this.selected = isSelected
                            contentDescription = label
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(LookWidth, 84.dp)
                            .clip(RoundedRectangle(10.dp))
                            .then(if (isSelected) Modifier.border(2.dp, Color.White, RoundedRectangle(10.dp)) else Modifier)
                            .pressable({ select(look) }, pressedScale = 0.94f)
                            .lookFilter(look),
                    ) {
                        if (cover != null) {
                            image(cover, ContentScale.Crop, Modifier.fillMaxSize())
                        } else {
                            Box(Modifier.fillMaxSize().background(LumeTheme.colors.gray))
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    BasicText(
                        label,
                        style = LumeTheme.typography.caption2.copy(
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.65f),
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

private val LookWidth = 60.dp
private val LookGap = 10.dp

fun Modifier.lookFilter(look: MemoryLook): Modifier = if (look.isIdentity) {
    this
} else {
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix(look.matrix)) }
    drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            drawContent()
            canvas.restore()
        }
    }
}

@get:StringRes
val MemoryLook.label: Int
    get() = when (this) {
        MemoryLook.Natural -> R.string.memories_ui_look_natural
        MemoryLook.Warm -> R.string.memories_ui_look_warm
        MemoryLook.Cool -> R.string.memories_ui_look_cool
        MemoryLook.Vivid -> R.string.memories_ui_look_vivid
        MemoryLook.Dramatic -> R.string.memories_ui_look_dramatic
        MemoryLook.BlackAndWhite -> R.string.memories_ui_look_mono
    }

@get:StringRes
val MemoryDuration.label: Int
    get() = when (this) {
        MemoryDuration.Short -> R.string.memories_ui_duration_short
        MemoryDuration.Medium -> R.string.memories_ui_duration_medium
        MemoryDuration.Long -> R.string.memories_ui_duration_long
        MemoryDuration.Full -> R.string.memories_ui_duration_full
    }
