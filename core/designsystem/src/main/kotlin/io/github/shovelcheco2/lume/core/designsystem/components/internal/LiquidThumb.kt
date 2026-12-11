/*
 * Adapted from LiquidToggle in Kyant0/AndroidLiquidGlass (catalog), Apache License 2.0.
 * Changes: extracted the thumb drawing into a modifier driven by an external press progress.
 */
package io.github.shovelcheco2.lume.core.designsystem.components.internal

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule

@Composable
internal fun Modifier.liquidThumb(
    screenBackdrop: Backdrop,
    trackBackdrop: LayerBackdrop,
    pressProgress: () -> Float,
    scale: () -> Float,
): Modifier = drawBackdrop(
    backdrop = rememberCombinedBackdrop(
        screenBackdrop,
        rememberBackdrop(trackBackdrop) { drawBackdrop ->
            val p = pressProgress()
            scale(lerp(2f / 3f, 0.75f, p), lerp(0f, 0.75f, p)) { drawBackdrop() }
        },
    ),
    shape = { Capsule() },
    effects = {
        val p = pressProgress()
        blur(8.dp.toPx() * (1f - p))
        lens(5.dp.toPx() * p, 10.dp.toPx() * p, chromaticAberration = true)
    },
    highlight = {
        val p = pressProgress()
        Highlight.Ambient.copy(
            width = Highlight.Ambient.width / 1.5f,
            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
            alpha = p,
        )
    },
    shadow = { Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.12f)) },
    innerShadow = {
        val p = pressProgress()
        InnerShadow(radius = 4.dp * p, alpha = p)
    },
    layerBlock = {
        val s = scale()
        scaleX = s
        scaleY = s
    },
    onDrawSurface = { drawRect(Color.White.copy(alpha = 1f - pressProgress())) },
)
