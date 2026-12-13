package io.github.shovelcheco2.lume.core.designsystem.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme

val LocalLumeBackdrop = staticCompositionLocalOf<Backdrop> { emptyBackdrop() }

enum class GlassStyle(
    val blurDp: Float,
    val lensHeightDp: Float,
    val lensAmountDp: Float,
    val shadowRadiusDp: Float,
) {
    Bar(blurDp = 20f, lensHeightDp = 24f, lensAmountDp = 24f, shadowRadiusDp = 24f),

    Control(blurDp = 12f, lensHeightDp = 12f, lensAmountDp = 20f, shadowRadiusDp = 16f),

    Panel(blurDp = 26f, lensHeightDp = 16f, lensAmountDp = 16f, shadowRadiusDp = 32f),
}

/**
 * Wraps screen content so that glass chrome drawn above it can sample it.
 * Put scrolling content inside [content]; draw chrome as a sibling after this call.
 */
@Composable
fun GlassBackdropHost(
    backdrop: LayerBackdrop = rememberLayerBackdrop(),
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
    chrome: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLumeBackdrop provides backdrop) {
        content(modifier.layerBackdrop(backdrop))
        chrome()
    }
}

object GlassDefaults {
    val MediaTint = Color(0x3D4A4A4C)

    /**
     * How much of the backdrop's color survives the frost. iOS glass reads milky in light, smoky in dark
     * and only faintly tinted by the photo underneath, so saturation stays below 1.
     */
    @Composable
    fun saturation(surfaceTint: Color): Float = when {
        surfaceTint == MediaTint -> 0.55f
        LumeTheme.colors.isDark -> 0.7f
        else -> 0.8f
    }

    @Composable
    fun selectionFill(): Color =
        if (LumeTheme.colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.07f)

    @Composable
    fun barTint(): Color =
        if (LumeTheme.colors.isDark) Color(0xB31C1C1E) else Color(0xD9FFFFFF)

    val MediaSelectionFill = Color.White.copy(alpha = 0.22f)

    val MediaContent = Color.White

    /** Dark smoky surface of the floating text menu, which is dark over a photo in light and dark themes alike. */
    val FloatingMenuTint = Color(0xE62C2C2E)
}

@Composable
fun Modifier.lumeGlass(
    shape: () -> Shape,
    style: GlassStyle = GlassStyle.Control,
    backdrop: Backdrop = LocalLumeBackdrop.current,
    surfaceTint: Color = LumeTheme.colors.glassTint,
    saturation: Float = GlassDefaults.saturation(surfaceTint),
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
): Modifier = this.drawBackdrop(
    backdrop = backdrop,
    shape = shape,
    effects = {
        colorControls(saturation = saturation)
        blur(style.blurDp.dp.toPx())
        lens(style.lensHeightDp.dp.toPx(), style.lensAmountDp.dp.toPx())
    },
    highlight = { Highlight.Default },
    shadow = { Shadow(radius = style.shadowRadiusDp.dp, alpha = 0.6f) },
    layerBlock = layerBlock,
    onDrawSurface = { drawRect(surfaceTint) },
)
