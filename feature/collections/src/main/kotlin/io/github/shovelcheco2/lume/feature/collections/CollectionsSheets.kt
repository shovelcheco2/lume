package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.InsetGroup
import io.github.shovelcheco2.lume.core.designsystem.components.LumeListRow
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.components.SheetDetent
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection

private val RowHeight = 52.dp

@Composable
internal fun SheetTitle(title: String, onDone: () -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(44.dp)) {
        BasicText(
            title,
            style = type.headline.copy(color = colors.label, textAlign = TextAlign.Center),
            modifier = Modifier.align(Alignment.Center).semantics { heading() },
        )
        BasicText(
            stringResource(R.string.collections_done),
            style = type.body.copy(color = colors.tint, fontWeight = FontWeight.SemiBold),
            modifier = Modifier.align(Alignment.CenterEnd).pressable(onDone),
        )
    }
}

@Composable
internal fun ReorderSheet(
    visible: Boolean,
    sections: List<CollectionSection>,
    onDone: (List<CollectionSection>) -> Unit,
    onDismiss: () -> Unit,
) {
    LumeSheet(visible = visible, onDismissRequest = onDismiss, detents = listOf(SheetDetent.Large)) {
        ReorderContent(sections, onDone)
    }
}

@Composable
internal fun ReorderPanel(sections: List<CollectionSection>, onDone: (List<CollectionSection>) -> Unit, modifier: Modifier = Modifier) {
    val colors = LumeTheme.colors
    Column(modifier.fillMaxWidth().background(if (colors.isDark) colors.secondaryGroupedBackground else colors.groupedBackground)) {
        ReorderContent(sections, onDone)
    }
}

@Composable
private fun ColumnScope.ReorderContent(sections: List<CollectionSection>, onDone: (List<CollectionSection>) -> Unit) {
    val colors = LumeTheme.colors
    var order by remember(sections) { mutableStateOf(sections) }
    var dragging by remember { mutableStateOf<CollectionSection?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { RowHeight.toPx() }
    val lifted = if (colors.isDark) colors.tertiaryGroupedBackground else colors.secondaryGroupedBackground

    SheetTitle(stringResource(R.string.collections_reorder)) { onDone(order) }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        InsetGroup {
            order.forEach { section ->
                key(section) {
                    val active = dragging == section
                    LumeListRow(
                        title = sectionTitle(section),
                        modifier = Modifier
                            .zIndex(if (active) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (active) offset else 0f
                                shadowElevation = if (active) 8.dp.toPx() else 0f
                            }
                            .then(if (active) Modifier.background(lifted) else Modifier),
                        trailing = {
                            LumeIcon(
                                LumeIcons.Grabber,
                                contentDescription = stringResource(R.string.collections_reorder),
                                tint = colors.tertiaryLabel,
                                size = 22.dp,
                                modifier = Modifier.pointerInput(section) {
                                    detectDragGestures(
                                        onDragStart = {
                                            dragging = section
                                            offset = 0f
                                        },
                                        onDragEnd = {
                                            dragging = null
                                            offset = 0f
                                        },
                                        onDragCancel = {
                                            dragging = null
                                            offset = 0f
                                        },
                                    ) { change, amount ->
                                        change.consume()
                                        offset += amount.y
                                        val i = order.indexOf(section)
                                        if (offset > rowPx / 2 && i < order.lastIndex) {
                                            order = order.toMutableList().apply { add(i + 1, removeAt(i)) }
                                            offset -= rowPx
                                        } else if (offset < -rowPx / 2 && i > 0) {
                                            order = order.toMutableList().apply { add(i - 1, removeAt(i)) }
                                            offset += rowPx
                                        }
                                    }
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun PinEditorSheet(
    visible: Boolean,
    candidates: List<CollectionTile>,
    onToggle: (CollectionTile) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LumeTheme.colors
    LumeSheet(visible = visible, onDismissRequest = onDismiss) {
        SheetTitle(stringResource(R.string.section_pinned), onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            InsetGroup {
                candidates.forEach { tile ->
                    LumeListRow(
                        title = tileTitle(tile),
                        icon = tileIcon(tile),
                        onClick = { onToggle(tile) },
                        trailing = if (tile.pinned) {
                            { LumeIcon(LumeIcons.Checkmark, null, tint = colors.tint, size = 18.dp) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}
