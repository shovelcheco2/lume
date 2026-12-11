package io.github.shovelcheco2.lume.feature.memories.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.ContextMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertField
import io.github.shovelcheco2.lume.core.designsystem.components.LumeConfirmPopover
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.MemoryCard
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.memories.R

/** Edge of a card in the Coleções row, measured on the iPhone prints (240 pt square, 12 apart, 24 from the edge). */
val MemoryRowCardSize = 240.dp
private val RowGap = 12.dp
private val RowMargin = 24.dp

@Composable
fun MemoriesRow(
    ui: MemoriesUi,
    actions: MemoryActions,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    if (ui.memories.isEmpty()) {
        MemoriesEmptyCard(ui.generating, modifier.padding(horizontal = RowMargin))
        return
    }
    val menu = rememberMemoryMenuState()
    val list = rememberLazyListState()
    val leading by remember { derivedStateOf { list.firstVisibleItemIndex } }
    LazyRow(
        state = list,
        contentPadding = PaddingValues(horizontal = RowMargin),
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = modifier,
    ) {
        itemsIndexed(ui.memories, key = { _, m -> m.id }) { index, memory ->
            MemoryTile(
                memory = memory,
                actions = actions,
                menu = menu,
                drift = animate && index == leading,
                modifier = Modifier.size(MemoryRowCardSize),
            )
        }
    }
    MemoryDialogs(menu, actions)
}

@Composable
fun MemoryTile(
    memory: MemoryCardUi,
    actions: MemoryActions,
    menu: MemoryMenuState,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    drift: Boolean = false,
) {
    val play = { actions.play(memory.id) }
    ContextMenuBox(
        sections = memoryMenu(memory, actions, menu),
        onClick = play,
        modifier = modifier,
    ) {
        MemoryCard(
            title = memory.title,
            subtitle = memory.subtitle,
            onPlay = play,
            large = large,
            modifier = Modifier.fillMaxWidth(),
        ) { MemoryCover(memory, drift) }
    }
}

@Composable
fun MemoryCover(memory: MemoryCardUi, drift: Boolean, modifier: Modifier = Modifier) {
    val cover = memory.cover
    if (cover == null) {
        Box(modifier.fillMaxSize().background(LumeTheme.colors.secondaryFill), contentAlignment = Alignment.Center) {
            LumeIcon(LumeIcons.Photo, null, tint = LumeTheme.colors.secondaryLabel, size = 30.dp)
        }
        return
    }
    val image = LocalMediaImage.current
    if (!drift) {
        image(cover, ContentScale.Crop, modifier.fillMaxSize())
        return
    }
    val transition = rememberInfiniteTransition(label = "coverDrift")
    // A slow linear back-and-forth, not a spring: the drift has no target to settle on.
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(DRIFT_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "t",
    )
    image(
        cover,
        ContentScale.Crop,
        modifier.fillMaxSize().graphicsLayer {
            val s = 1.04f + 0.08f * t
            scaleX = s
            scaleY = s
            translationX = (t - 0.5f) * size.width * 0.04f
        },
    )
}

private const val DRIFT_MS = 14_000

@Composable
fun MemoriesEmptyCard(generating: Boolean, modifier: Modifier = Modifier, height: Dp = MemoryRowCardSize) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Column(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedRectangle(26.dp))
            .background(colors.tertiaryFill)
            .padding(horizontal = 24.dp)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LumeIcon(LumeIcons.PlayFill, null, tint = colors.secondaryLabel, size = 28.dp)
        Spacer(Modifier.height(8.dp))
        BasicText(
            stringResource(if (generating) R.string.memories_ui_generating else R.string.memories_ui_empty_title),
            style = type.headline.copy(color = colors.label, textAlign = TextAlign.Center),
        )
        Spacer(Modifier.height(2.dp))
        BasicText(
            stringResource(if (generating) R.string.memories_ui_generating_body else R.string.memories_ui_empty_body),
            style = type.footnote.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Stable
class MemoryMenuState {
    var renaming by mutableStateOf<MemoryCardUi?>(null)
    var confirmNever by mutableStateOf<MemoryCardUi?>(null)
    var confirmDelete by mutableStateOf<MemoryCardUi?>(null)
}

@Composable
fun rememberMemoryMenuState(): MemoryMenuState = remember { MemoryMenuState() }

@Composable
fun memoryMenu(memory: MemoryCardUi, actions: MemoryActions, menu: MemoryMenuState): List<LumeMenuSection> {
    val current by rememberUpdatedState(memory)
    return listOf(
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.memories_ui_share), trailingIcon = LumeIcons.Share) {
                    actions.share(current.id)
                },
                LumeMenuItem(
                    stringResource(if (memory.favorite) R.string.memories_ui_unfavorite else R.string.memories_ui_favorite),
                    trailingIcon = if (memory.favorite) LumeIcons.HeartFill else LumeIcons.Heart,
                ) { actions.setFavorite(current.id, !current.favorite) },
                LumeMenuItem(stringResource(R.string.memories_ui_edit_title), trailingIcon = LumeIcons.Pencil) {
                    menu.renaming = current
                },
            ),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.memories_ui_show_less), trailingIcon = LumeIcons.Minus) {
                    actions.showLess(current.id)
                },
                LumeMenuItem(stringResource(R.string.memories_ui_never_show), trailingIcon = LumeIcons.EyeSlash) {
                    menu.confirmNever = current
                },
            ),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.memories_ui_delete), trailingIcon = LumeIcons.Trash, destructive = true) {
                    menu.confirmDelete = current
                },
            ),
        ),
    )
}

@Composable
fun MemoryDialogs(menu: MemoryMenuState, actions: MemoryActions) {
    RenameMemoryAlert(
        memory = menu.renaming,
        onRename = { id, title -> actions.rename(id, title) },
        onDismiss = { menu.renaming = null },
    )
    val never = menu.confirmNever
    LumeConfirmPopover(
        visible = never != null,
        message = stringResource(R.string.memories_ui_never_show_message),
        actionLabel = stringResource(R.string.memories_ui_never_show_action),
        onConfirm = {
            never?.let { actions.neverShow(it.id) }
            menu.confirmNever = null
        },
        onDismissRequest = { menu.confirmNever = null },
    )
    val delete = menu.confirmDelete
    LumeConfirmPopover(
        visible = delete != null,
        message = stringResource(R.string.memories_ui_delete_message),
        actionLabel = stringResource(R.string.memories_ui_delete),
        onConfirm = {
            delete?.let { actions.delete(it.id) }
            menu.confirmDelete = null
        },
        onDismissRequest = { menu.confirmDelete = null },
    )
}

@Composable
fun RenameMemoryAlert(memory: MemoryCardUi?, onRename: (Long, String) -> Unit, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf(memory) }
    var text by remember { mutableStateOf(memory?.title.orEmpty()) }
    if (memory != null && memory != shown) {
        shown = memory
        text = memory.title
    }
    val current = shown ?: return
    LumeAlert(
        visible = memory != null,
        title = stringResource(R.string.memories_ui_edit_title),
        field = LumeAlertField(text, { text = it }, current.title),
        actions = listOf(
            LumeAlertAction(stringResource(R.string.memories_ui_cancel)) { onDismiss() },
            LumeAlertAction(stringResource(R.string.memories_ui_save), primary = true, enabled = text.isNotBlank()) {
                onRename(current.id, text.trim())
                onDismiss()
            },
        ),
        onDismissRequest = onDismiss,
    )
}
