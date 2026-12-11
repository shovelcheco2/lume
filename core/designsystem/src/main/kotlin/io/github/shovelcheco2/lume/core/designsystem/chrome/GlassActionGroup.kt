package io.github.shovelcheco2.lume.core.designsystem.chrome

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.shovelcheco2.lume.core.designsystem.components.PopoverAnchor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import io.github.shovelcheco2.lume.core.designsystem.glass.internal.InteractiveHighlight
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass

@Immutable
data class GlassAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
    val tint: Color = Color.Unspecified,
    val enabled: Boolean = true,
)

// iOS 26 viewer toolbar (IMG_0192): 47 pt circles and capsule, glyphs about 24 pt tall.
private val GroupHeight = 48.dp
private val GroupSlotWidth = 48.dp
private val GroupIconSize = 27.dp

@Composable
fun GlassActionGroup(
    actions: List<GlassAction>,
    modifier: Modifier = Modifier,
    overMedia: Boolean = false,
    backdrop: Backdrop = LocalLumeBackdrop.current,
) {
    val scope = rememberCoroutineScope()
    val highlight = remember(scope) { InteractiveHighlight(scope) }
    Row(
        modifier
            .lumeGlass(
                shape = { Capsule() },
                style = GlassStyle.Control,
                backdrop = backdrop,
                surfaceTint = glassSurfaceTint(overMedia),
                layerBlock = {
                    val scale = lerp(1f, 1f + 4.dp.toPx() / size.height, highlight.pressProgress)
                    scaleX = scale
                    scaleY = scale
                },
            )
            .then(highlight.modifier)
            .then(highlight.gestureModifier)
            .height(GroupHeight)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalGlassContentColor provides glassContentColor(overMedia)) {
            actions.forEach { action ->
                val bounds = remember { BoundsHolder() }
                Box(
                    Modifier
                        .onGloballyPositioned { bounds.rect = it.boundsInWindow() }
                        .width(GroupSlotWidth)
                        .height(GroupHeight)
                        .clickable(
                            enabled = action.enabled,
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                PopoverAnchor.bounds = bounds.rect
                                action.onClick()
                            },
                        )
                        .semantics { contentDescription = action.contentDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    GlassIcon(action.icon, size = GroupIconSize, tint = action.tint)
                }
            }
        }
    }
}

@Composable
fun GlassActionButton(
    action: GlassAction,
    modifier: Modifier = Modifier,
    overMedia: Boolean = false,
    backdrop: Backdrop = LocalLumeBackdrop.current,
) {
    GlassCircleButton(
        icon = action.icon,
        contentDescription = action.contentDescription,
        onClick = action.onClick,
        modifier = modifier,
        size = GroupHeight,
        iconSize = GroupIconSize,
        iconTint = action.tint,
        overMedia = overMedia,
        enabled = action.enabled,
        backdrop = backdrop,
    )
}

@Composable
fun GlassViewerToolbar(
    leading: GlassAction,
    actions: List<GlassAction>,
    trailing: GlassAction?,
    modifier: Modifier = Modifier,
    overMedia: Boolean = false,
    windowInsets: WindowInsets = WindowInsets.navigationBars,
    backdrop: Backdrop = LocalLumeBackdrop.current,
) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(windowInsets)
            .padding(horizontal = 28.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassActionButton(leading, overMedia = overMedia, backdrop = backdrop)
        GlassActionGroup(actions, overMedia = overMedia, backdrop = backdrop)
        if (trailing != null) GlassActionButton(trailing, overMedia = overMedia, backdrop = backdrop) else Spacer(Modifier.size(GroupHeight))
    }
}
