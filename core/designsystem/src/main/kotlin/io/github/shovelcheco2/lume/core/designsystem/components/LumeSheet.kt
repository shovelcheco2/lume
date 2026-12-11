package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.shapes.Capsule
import com.kyant.shapes.UnevenRoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.R
import io.github.shovelcheco2.lume.core.designsystem.components.internal.FullScreenPopup
import io.github.shovelcheco2.lume.core.designsystem.components.internal.blockDismissTaps
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class SheetDetent { Medium, Large }

private val SheetCorner = 38.dp
private val FloatingInset = 8.dp

/** Top edge of the sheet in popup pixels. Drags write it directly; settling springs run as a cancellable job. */
private class SheetPosition(private val scope: CoroutineScope) {
    var y by mutableFloatStateOf(Float.MAX_VALUE)
    private var job: Job? = null

    fun stop() {
        job?.cancel()
        job = null
    }

    fun animateTo(target: Float, spec: AnimationSpec<Float>, velocity: Float = 0f): Job {
        stop()
        return scope.launch { animate(y, target, velocity, spec) { v, _ -> y = v } }.also { job = it }
    }
}

@Composable
fun LumeSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    detents: List<SheetDetent> = listOf(SheetDetent.Medium, SheetDetent.Large),
    initialDetent: SheetDetent = detents.first(),
    content: @Composable ColumnScope.() -> Unit,
) {
    var showPopup by remember { mutableStateOf(false) }
    var heightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val view = LocalView.current
    // Compose insets can read 0 here when an ancestor already consumed them; the window's own insets cannot.
    val topInset = WindowInsets.statusBars.getTop(density).takeIf { it > 0 }
        ?: ViewCompat.getRootWindowInsets(view)?.getInsets(WindowInsetsCompat.Type.statusBars())?.top
        ?: 0
    val largeGap = with(density) { 10.dp.toPx() }
    val scope = rememberCoroutineScope()
    val pos = remember(scope) { SheetPosition(scope) }
    val currentDetents by rememberUpdatedState(detents)
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)

    fun detentY(d: SheetDetent): Float = when (d) {
        SheetDetent.Medium -> heightPx * 0.5f
        SheetDetent.Large -> topInset + largeGap
    }
    fun topY(): Float = detentY(currentDetents.maxBy { it.ordinal })
    fun mediumY() = detentY(SheetDetent.Medium)
    fun largeY() = detentY(SheetDetent.Large)

    fun dragBy(delta: Float) {
        pos.stop()
        val next = pos.y + delta
        pos.y = if (next < topY()) pos.y + delta * 0.25f else next
    }

    fun settle(velocity: Float) {
        val candidates = currentDetents.map { detentY(it) } + heightPx
        val projected = pos.y + velocity * 0.15f
        val target = candidates.minBy { abs(it - projected) }
        if (target == heightPx) currentOnDismiss() else pos.animateTo(target, LumeMotion.smooth(), velocity)
    }

    fun atDetent(): Boolean = currentDetents.any { abs(detentY(it) - pos.y) < 1f }

    val nestedScroll = remember(pos) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (source != NestedScrollSource.UserInput || dy >= 0f) return Offset.Zero
                val room = topY() - pos.y
                if (room >= 0f) return Offset.Zero
                val used = max(dy, room)
                pos.stop()
                pos.y += used
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (source != NestedScrollSource.UserInput || dy <= 0f) return Offset.Zero
                dragBy(dy)
                return Offset(0f, dy)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (atDetent()) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }

    LaunchedEffect(visible, heightPx) {
        if (heightPx == 0f) {
            if (visible) showPopup = true
            return@LaunchedEffect
        }
        if (visible) {
            showPopup = true
            if (pos.y == Float.MAX_VALUE) pos.y = heightPx
            pos.animateTo(detentY(initialDetent), LumeMotion.smooth()).join()
        } else if (showPopup) {
            pos.animateTo(heightPx, LumeMotion.snappy()).join()
            pos.y = Float.MAX_VALUE
            showPopup = false
        }
    }
    if (!showPopup) return

    val dragState = rememberDraggableState { delta -> dragBy(delta) }
    FullScreenPopup(onDismissRequest) {
        Layout(
            content = {
                SheetScrim(
                    appear = { appearFraction(pos.y, heightPx, mediumY()) },
                    large = { largeFraction(pos.y, mediumY(), largeY()) },
                )
                SheetSurface(
                    dockFraction = { largeFraction(pos.y, mediumY(), largeY()) },
                    modifier = modifier
                        .blockDismissTaps()
                        .nestedScroll(nestedScroll)
                        .draggable(dragState, Orientation.Vertical, onDragStopped = { velocity -> settle(velocity) }),
                    content = content,
                )
            },
        ) { measurables, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            if (heightPx != h.toFloat()) heightPx = h.toFloat()
            val y = pos.y.coerceIn(0f, h.toFloat())
            val f = largeFraction(pos.y, h * 0.5f, largeY())
            val inset = (FloatingInset.toPx() * (1f - f)).roundToInt()
            val scrim = measurables[0].measure(Constraints.fixed(w, h))
            val sheetH = (h - y.roundToInt() - inset).coerceAtLeast(0)
            val sheet = measurables[1].measure(Constraints.fixed(w - 2 * inset, sheetH))
            layout(w, h) {
                scrim.place(0, 0)
                sheet.place(inset, y.roundToInt())
            }
        }
    }
}

@Composable
internal fun SheetScrim(appear: () -> Float, large: () -> Float, modifier: Modifier = Modifier) {
    val backdrop = LocalLumeBackdrop.current
    Box(
        modifier
            .fillMaxSize()
            .drawWithContent {
                drawContent()
                drawRect(Color.Black, alpha = (large() * 0.3f + appear() * 0.1f).coerceIn(0f, 1f))
            }
            .then(
                if (backdrop !== emptyBackdrop()) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = {
                            val r = 4.dp.toPx() * appear() + 12.dp.toPx() * large()
                            if (r > 0.5f) blur(r)
                        },
                        highlight = null,
                        shadow = null,
                    )
                } else {
                    Modifier
                },
            ),
    )
}

private fun largeFraction(y: Float, medium: Float, large: Float): Float =
    if (medium <= large) 1f else ((medium - y) / (medium - large)).coerceIn(0f, 1f)

private fun appearFraction(y: Float, height: Float, medium: Float): Float =
    if (height <= medium) 1f else ((height - y) / (height - medium)).coerceIn(0f, 1f)

@Composable
internal fun SheetSurface(
    dockFraction: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LumeTheme.colors
    val f = dockFraction()
    val bottom = lerp(SheetCorner.value, 0f, f).dp
    val shape = UnevenRoundedRectangle(SheetCorner, SheetCorner, bottom, bottom)
    val handleLabel = stringResource(R.string.ds_sheet_handle)
    Column(
        modifier
            .fillMaxSize()
            .clip(shape)
            .background(if (colors.isDark) colors.secondaryGroupedBackground else colors.groupedBackground, shape),
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(36.dp, 5.dp)
                    .clip(Capsule())
                    .background(colors.tertiaryLabel)
                    .semantics { contentDescription = handleLabel },
            )
        }
        CompositionLocalProvider(
            LocalInsetGroupColor provides if (colors.isDark) colors.tertiaryGroupedBackground else colors.secondaryGroupedBackground,
        ) {
            Column(Modifier.fillMaxWidth().weight(1f).navigationBarsPadding(), content = content)
        }
    }
}

@Composable
fun LumeSheetStill(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    SheetSurface(dockFraction = { 1f }, modifier = modifier, content = content)
}
