package io.github.shovelcheco2.lume.core.designsystem.chrome

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop

enum class ScrollEdge { Top, Bottom }

@Composable
fun ScrollEdgeEffect(
    modifier: Modifier = Modifier,
    edge: ScrollEdge = ScrollEdge.Top,
    alpha: () -> Float = { 1f },
    overhang: Dp = 28.dp,
    tint: Color = LumeTheme.colors.background,
    backdrop: Backdrop = LocalLumeBackdrop.current,
) {
    val hasBackdrop = backdrop !== emptyBackdrop()
    // Blur and wash are one layer masked by a gradient: the eye reads the crossfade from sharp to blurred as a
    // progressive blur, at the cost of a single blur pass.
    val washTop = if (hasBackdrop) 0.5f else 0.94f
    val washMid = if (hasBackdrop) 0.32f else 0.8f
    Box(
        modifier
            .layout { measurable, constraints ->
                val extra = overhang.roundToPx()
                val h = constraints.maxHeight + extra
                val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, h))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(0, if (edge == ScrollEdge.Top) 0 else -extra)
                }
            }
            .graphicsLayer {
                this.alpha = alpha().coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                val stops = arrayOf(0f to Color.Black, 0.7f to Color.Black.copy(alpha = 0.9f), 1f to Color.Transparent)
                val mask = if (edge == ScrollEdge.Top) {
                    Brush.verticalGradient(*stops)
                } else {
                    Brush.verticalGradient(*stops, startY = size.height, endY = 0f)
                }
                drawRect(mask, blendMode = BlendMode.DstIn)
            }
            .then(
                if (hasBackdrop) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = { blur(24.dp.toPx()) },
                        highlight = null,
                        shadow = null,
                    )
                } else {
                    Modifier
                },
            )
            .drawBehind {
                val stops = arrayOf(0f to tint.copy(alpha = washTop), 0.6f to tint.copy(alpha = washMid), 1f to tint.copy(alpha = 0.2f))
                drawRect(
                    if (edge == ScrollEdge.Top) {
                        Brush.verticalGradient(*stops)
                    } else {
                        Brush.verticalGradient(*stops, startY = size.height, endY = 0f)
                    },
                )
            },
    )
}
