package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.R
import io.github.shovelcheco2.lume.core.designsystem.components.internal.liquidThumb
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import kotlinx.coroutines.launch
import kotlin.math.abs

private val TrackWidth = 64.dp
private val TrackHeight = 28.dp
private val ThumbWidth = 40.dp
private val ThumbHeight = 24.dp
private val ThumbPadding = 2.dp
private const val PRESSED_THUMB_SCALE = 1.45f

@Composable
fun LumeToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LumeTheme.colors
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fraction = remember { Animatable(if (checked) 1f else 0f) }
    val press = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)
    LaunchedEffect(checked) {
        if (!dragging) fraction.animateTo(if (checked) 1f else 0f, LumeMotion.bouncy())
    }
    val trackBackdrop = rememberLayerBackdrop()
    val offColor = colors.fill
    val onColor = colors.green
    val stateLabel = stringResource(if (checked) R.string.ds_on else R.string.ds_off)

    Box(
        modifier
            .size(TrackWidth, TrackHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                stateDescription = stateLabel
                if (!enabled) disabled()
                onClick { if (enabled) onCheckedChange(!checked); enabled }
            }
            .then(
                if (!enabled) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        val travel = (TrackWidth - ThumbWidth - ThumbPadding * 2).toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            dragging = true
                            scope.launch { press.animateTo(1f, LumeMotion.snappy()) }
                            var moved = 0f
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val dx = change.positionChange().x * if (isRtl) -1f else 1f
                                moved += abs(dx)
                                if (dx != 0f) {
                                    change.consume()
                                    val next = (fraction.value + dx / travel).coerceIn(0f, 1f)
                                    scope.launch { fraction.snapTo(next) }
                                }
                            }
                            val target = if (moved > viewConfiguration.touchSlop) fraction.value >= 0.5f else !currentChecked
                            dragging = false
                            scope.launch { fraction.animateTo(if (target) 1f else 0f, LumeMotion.bouncy()) }
                            scope.launch { press.animateTo(0f, LumeMotion.smooth()) }
                            if (target != currentChecked) currentOnChange(target)
                        }
                    }
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(TrackWidth, TrackHeight)
                .layerBackdrop(trackBackdrop)
                .clip(Capsule())
                .drawBehind { drawRect(lerp(offColor, onColor, fraction.value.coerceIn(0f, 1f))) },
        )
        Box(
            Modifier
                .graphicsLayer {
                    val travel = (TrackWidth - ThumbWidth - ThumbPadding * 2).toPx()
                    val x = ThumbPadding.toPx() + travel * fraction.value
                    translationX = if (isRtl) -x else x
                }
                .liquidThumb(
                    screenBackdrop = LocalLumeBackdrop.current,
                    trackBackdrop = trackBackdrop,
                    pressProgress = { press.value.coerceIn(0f, 1f) },
                    scale = { 1f + (PRESSED_THUMB_SCALE - 1f) * press.value },
                )
                .size(ThumbWidth, ThumbHeight),
        )
    }
}
