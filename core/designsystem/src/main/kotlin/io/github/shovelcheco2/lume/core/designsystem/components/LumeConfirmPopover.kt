package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.internal.FullScreenPopup
import io.github.shovelcheco2.lume.core.designsystem.components.internal.blockDismissTaps
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass

/**
 * Window bounds of the glass control the user touched last. Confirmation popovers grow out of it, as iOS anchors
 * them to the button (or the ••• of the menu) that asked for the action, without every caller passing bounds around.
 */
object PopoverAnchor {
    var bounds by mutableStateOf(Rect.Zero)
}

private val PopoverWidth = 300.dp
private val PopoverCorner = 34.dp

@Composable
fun LumeConfirmPopover(
    visible: Boolean,
    message: String,
    actionLabel: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    destructive: Boolean = true,
    anchor: Rect = PopoverAnchor.bounds,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
) {
    var show by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            show = true
            progress.animateTo(1f, LumeMotion.bouncy())
        } else {
            progress.animateTo(0f, LumeMotion.snappy())
            show = false
        }
    }
    if (!show) return
    FullScreenPopup(onDismissRequest) {
        val panel = @Composable {
            LumeConfirmPanel(message, actionLabel, onConfirm, destructive = destructive, secondaryLabel = secondaryLabel, onSecondary = onSecondary)
        }
        if (anchor == Rect.Zero) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .graphicsLayer {
                            val s = 0.6f + 0.4f * progress.value
                            scaleX = s
                            scaleY = s
                            alpha = (progress.value * 1.6f).coerceIn(0f, 1f)
                        }
                        .blockDismissTaps(),
                ) { panel() }
            }
        } else {
            AnchoredMenuLayout(anchor, { progress.value }, panel = panel)
        }
    }
}

@Composable
fun LumeConfirmPanel(
    message: String,
    actionLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = true,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val frost = when {
        LocalLumeBackdrop.current === emptyBackdrop() -> 0.96f
        colors.isDark -> 0.6f
        else -> 0.55f
    }
    val shape = RoundedRectangle(PopoverCorner)
    Column(
        modifier
            .width(PopoverWidth)
            .lumeGlass({ shape }, GlassStyle.Panel)
            .background(colors.secondaryGroupedBackground.copy(alpha = frost), shape)
            .padding(start = 26.dp, end = 14.dp, top = 22.dp, bottom = 14.dp),
    ) {
        BasicText(
            message,
            style = type.body.copy(color = colors.label),
            modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
        )
        Spacer(Modifier.height(18.dp))
        if (secondaryLabel != null) {
            ConfirmButton(secondaryLabel, colors.label, onSecondary)
            Spacer(Modifier.height(10.dp))
        }
        ConfirmButton(actionLabel, if (destructive) colors.red else colors.tint, onConfirm)
    }
}

@Composable
private fun ConfirmButton(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(Capsule())
            .background(LumeTheme.colors.tertiaryFill)
            .pressable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = LumeTheme.typography.body.copy(color = color, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
    }
}
