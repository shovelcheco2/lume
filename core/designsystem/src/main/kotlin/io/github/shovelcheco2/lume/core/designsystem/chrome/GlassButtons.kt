package io.github.shovelcheco2.lume.core.designsystem.chrome

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.shovelcheco2.lume.core.designsystem.components.PopoverAnchor
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import io.github.shovelcheco2.lume.core.designsystem.glass.internal.InteractiveHighlight
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass

val LocalGlassContentColor = compositionLocalOf { Color.Unspecified }

@Composable
internal fun glassContentColor(overMedia: Boolean): Color =
    if (overMedia) GlassDefaults.MediaContent else LumeTheme.colors.label

@Composable
internal fun glassSurfaceTint(overMedia: Boolean): Color =
    if (overMedia) GlassDefaults.MediaTint else LumeTheme.colors.glassTint

@Composable
fun GlassIcon(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 20.dp, tint: Color = Color.Unspecified) {
    val color = if (tint.isSpecified) tint else LocalGlassContentColor.current.takeIf { it.isSpecified }
        ?: LumeTheme.colors.label
    Image(
        painter = rememberVectorPainter(icon),
        contentDescription = null,
        colorFilter = ColorFilter.tint(color),
        modifier = modifier.size(size),
    )
}

@Composable
internal fun PressableGlass(
    onClick: () -> Unit,
    contentDescription: String?,
    overMedia: Boolean,
    enabled: Boolean,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    style: GlassStyle = GlassStyle.Control,
    surfaceTint: Color = glassSurfaceTint(overMedia),
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val highlight = remember(scope) { InteractiveHighlight(scope) }
    val tint = surfaceTint
    val bounds = remember { BoundsHolder() }
    Box(
        modifier
            .onGloballyPositioned { bounds.rect = it.boundsInWindow() }
            .lumeGlass(
                shape = { Capsule() },
                style = style,
                backdrop = backdrop,
                surfaceTint = tint,
                layerBlock = {
                    val scale = lerp(1f, 1f + 6.dp.toPx() / size.height, highlight.pressProgress)
                    scaleX = scale
                    scaleY = scale
                },
            )
            .clickable(
                enabled = enabled,
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = {
                    PopoverAnchor.bounds = bounds.rect
                    onClick()
                },
            )
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
            .then(if (enabled) highlight.modifier.then(highlight.gestureModifier) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalGlassContentColor provides glassContentColor(overMedia)) {
            Box(Modifier.alpha(if (enabled) 1f else 0.35f), contentAlignment = Alignment.Center) { content() }
        }
    }
}

@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    overMedia: Boolean = false,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalLumeBackdrop.current,
    surfaceTint: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    PressableGlass(
        onClick = onClick,
        contentDescription = contentDescription,
        overMedia = overMedia,
        enabled = enabled,
        backdrop = backdrop,
        modifier = modifier.size(size),
        surfaceTint = if (surfaceTint.isSpecified) surfaceTint else glassSurfaceTint(overMedia),
    ) { content() }
}

@Composable
fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    iconTint: Color = Color.Unspecified,
    overMedia: Boolean = false,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalLumeBackdrop.current,
    surfaceTint: Color = Color.Unspecified,
) {
    GlassCircleButton(onClick, contentDescription, modifier, size, overMedia, enabled, backdrop, surfaceTint) {
        GlassIcon(icon, size = iconSize, tint = iconTint)
    }
}

@Composable
fun GlassCapsuleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tinted: Boolean = false,
    overMedia: Boolean = false,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalLumeBackdrop.current,
) {
    PressableGlass(
        onClick = onClick,
        contentDescription = null,
        overMedia = overMedia,
        enabled = enabled,
        backdrop = backdrop,
        modifier = modifier.height(44.dp).defaultMinSize(minWidth = 44.dp),
    ) {
        val color = if (tinted) LumeTheme.colors.tint else LocalGlassContentColor.current
        BasicText(
            text,
            style = LumeTheme.typography.body.copy(color = color, fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 18.dp),
        )
    }
}

/** Plain holder: bounds change on every layout pass and must not trigger recomposition. */
internal class BoundsHolder {
    var rect: Rect = Rect.Zero
}
