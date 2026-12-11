package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.ui.res.stringResource
import io.github.shovelcheco2.lume.core.designsystem.R
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.components.internal.FullScreenPopup
import io.github.shovelcheco2.lume.core.designsystem.components.internal.blockDismissTaps
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContextMenuBox(
    sections: List<LumeMenuSection>,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    previewAspectRatio: Float? = null,
    preview: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var anchor by remember { mutableStateOf(Rect.Zero) }
    var expanded by remember { mutableStateOf(false) }
    var showPopup by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        if (expanded) {
            showPopup = true
            progress.animateTo(1f, LumeMotion.bouncy())
        } else {
            progress.animateTo(0f, LumeMotion.snappy())
            showPopup = false
        }
    }
    Box(
        modifier
            .onGloballyPositioned { anchor = it.boundsInWindow() }
            .graphicsLayer { alpha = if (showPopup) 0f else 1f }
            .combinedClickable(
                onClick = onClick ?: {},
                onLongClickLabel = stringResource(R.string.ds_more_options),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    expanded = true
                },
            ),
    ) { content() }
    if (showPopup) {
        FullScreenPopup({ expanded = false }) {
            ContextMenuOverlay(
                anchor = anchor,
                progress = { progress.value },
                sections = sections,
                onDismissRequest = { expanded = false },
                previewAspectRatio = previewAspectRatio,
                preview = preview ?: content,
            )
        }
    }
}

@Composable
fun ContextMenuPopup(
    expanded: Boolean,
    anchor: Rect,
    sections: List<LumeMenuSection>,
    onDismissRequest: () -> Unit,
    onClosed: () -> Unit = {},
    previewAspectRatio: Float? = null,
    quickActions: List<LumeMenuQuickAction> = emptyList(),
    preview: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }
    var showPopup by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            showPopup = true
            progress.animateTo(1f, LumeMotion.bouncy())
        } else if (showPopup) {
            progress.animateTo(0f, LumeMotion.snappy())
            showPopup = false
            onClosed()
        }
    }
    if (showPopup) {
        FullScreenPopup(onDismissRequest) {
            ContextMenuOverlay(
                anchor = anchor,
                progress = { progress.value },
                sections = sections,
                onDismissRequest = onDismissRequest,
                previewAspectRatio = previewAspectRatio,
                quickActions = quickActions,
                preview = preview,
            )
        }
    }
}

@Composable
fun PeekPopup(
    expanded: Boolean,
    anchor: Rect,
    onDismissRequest: () -> Unit,
    onClosed: () -> Unit = {},
    previewAspectRatio: Float? = null,
    preview: @Composable () -> Unit,
) {
    ContextMenuPopup(
        expanded = expanded,
        anchor = anchor,
        sections = emptyList(),
        onDismissRequest = onDismissRequest,
        onClosed = onClosed,
        previewAspectRatio = previewAspectRatio,
        preview = preview,
    )
}

@Composable
fun PeekStill(anchor: Rect, previewAspectRatio: Float? = null, preview: @Composable () -> Unit) {
    ContextMenuOverlay(anchor, { 1f }, emptyList(), {}, previewAspectRatio, preview = preview)
}

private val EdgeMargin = 16.dp
private val TopMargin = 56.dp
private val Gap = 12.dp

@Composable
internal fun ContextMenuOverlay(
    anchor: Rect,
    progress: () -> Float,
    sections: List<LumeMenuSection>,
    onDismissRequest: () -> Unit,
    previewAspectRatio: Float?,
    quickActions: List<LumeMenuQuickAction> = emptyList(),
    preview: @Composable () -> Unit,
) {
    val backdrop = LocalLumeBackdrop.current
    val hasMenu = sections.isNotEmpty() || quickActions.isNotEmpty()
    var menuOrigin by remember { mutableStateOf(TransformOrigin(0f, 0f)) }
    Layout(
        content = {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = { blur(24.dp.toPx() * progress().coerceIn(0f, 1f)) },
                    )
                    .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
                    .background(Color.Black.copy(alpha = 0.2f)),
            )
            Box(
                Modifier
                    .clip(RoundedRectangle(14.dp))
                    .blockDismissTaps(),
                // The preview must fill the animated rect even if the content declares its own size.
                propagateMinConstraints = true,
            ) { preview() }
            if (hasMenu) Box(
                Modifier
                    .graphicsLayer {
                        val p = progress()
                        transformOrigin = menuOrigin
                        val s = 0.4f + 0.6f * p
                        scaleX = s
                        scaleY = s
                        alpha = (p * 1.6f).coerceIn(0f, 1f)
                    }
                    .blockDismissTaps(),
            ) { LumeMenuPanel(sections, onDismissRequest, quickActions = quickActions) }
        },
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val edge = EdgeMargin.roundToPx()
        val top = TopMargin.roundToPx()
        val gap = Gap.roundToPx()
        val scrim = measurables[0].measure(Constraints.fixed(w, h))
        val menu = measurables.getOrNull(2)?.measure(Constraints(maxWidth = w - 2 * edge, maxHeight = h / 2))
        val menuW = menu?.width ?: 0
        // Without a menu the preview may take the whole width, as the iOS peek of a photo does.
        val below = if (menu != null) gap + menu.height else top - edge

        val aspect = previewAspectRatio ?: (anchor.width / anchor.height.coerceAtLeast(1f))
        val growth = if (menu != null) 2.2f else Float.MAX_VALUE
        var targetW = min(w - 2f * edge, anchor.width * growth).coerceAtLeast(anchor.width)
        var targetH = targetW / aspect
        val room = h - top - edge - below
        if (targetH > room) {
            targetH = room.toFloat().coerceAtLeast(anchor.height)
            targetW = targetH * aspect
        }
        val cx = anchor.center.x.coerceIn(edge + targetW / 2, w - edge - targetW / 2)
        val ty = (anchor.center.y - targetH / 2).coerceIn(top.toFloat(), (h - edge - below - targetH).coerceAtLeast(top.toFloat()))
        val target = Rect(cx - targetW / 2, ty, cx + targetW / 2, ty + targetH)

        val p = progress()
        val rect = Rect(
            lerp(anchor.left, target.left, p),
            lerp(anchor.top, target.top, p),
            lerp(anchor.right, target.right, p),
            lerp(anchor.bottom, target.bottom, p),
        )
        val previewPlaceable = measurables[1].measure(
            Constraints.fixed(rect.width.roundToInt().coerceAtLeast(1), rect.height.roundToInt().coerceAtLeast(1)),
        )
        val alignEnd = anchor.center.x > w / 2f
        val menuX = (if (alignEnd) target.right - menuW else target.left).roundToInt()
            .coerceIn(edge, (w - edge - menuW).coerceAtLeast(edge))
        val menuY = (target.bottom + gap).roundToInt()
        menuOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0f)
        layout(w, h) {
            scrim.place(0, 0)
            previewPlaceable.place(rect.left.roundToInt(), rect.top.roundToInt())
            menu?.place(menuX, menuY)
        }
    }
}

@Composable
fun ContextMenuStill(
    anchor: Rect,
    sections: List<LumeMenuSection>,
    previewAspectRatio: Float? = null,
    quickActions: List<LumeMenuQuickAction> = emptyList(),
    preview: @Composable () -> Unit,
) {
    ContextMenuOverlay(anchor, { 1f }, sections, {}, previewAspectRatio, quickActions, preview)
}
