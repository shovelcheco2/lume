package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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

@Immutable
class LumeAlertAction(
    val label: String,
    val primary: Boolean = false,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Immutable
class LumeAlertField(
    val value: String,
    val onValueChange: (String) -> Unit,
    val placeholder: String = "",
)

private val AlertWidth = 300.dp
private val AlertCorner = 34.dp

@Composable
fun LumeAlert(
    visible: Boolean,
    title: String,
    actions: List<LumeAlertAction>,
    onDismissRequest: () -> Unit,
    message: String? = null,
    field: LumeAlertField? = null,
    progress: Float? = null,
) {
    var show by remember { mutableStateOf(false) }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            show = true
            appear.animateTo(1f, LumeMotion.snappy())
        } else {
            appear.animateTo(0f, LumeMotion.snappy())
            show = false
        }
    }
    if (!show) return
    FullScreenPopup(onDismissRequest) {
        Box(
            Modifier
                .fillMaxSize()
                // iOS alerts do not close on a tap outside; only their buttons (or Back) dismiss them.
                .blockDismissTaps()
                .graphicsLayer { alpha = appear.value }
                .background(Color.Black.copy(alpha = 0.2f))
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            LumeAlertPanel(
                title = title,
                actions = actions,
                message = message,
                field = field,
                progress = progress,
                modifier = Modifier
                    .graphicsLayer {
                        val s = 1.08f - 0.08f * appear.value
                        scaleX = s
                        scaleY = s
                    },
                autoFocus = true,
            )
        }
    }
}

/**
 * The alert's panel drawn in place, for [LumeAlert] and for screenshots (popups cannot be captured). [progress]
 * (0..1) adds a progress bar under the message, as in an export that can be cancelled.
 */
@Composable
fun LumeAlertPanel(
    title: String,
    actions: List<LumeAlertAction>,
    modifier: Modifier = Modifier,
    message: String? = null,
    field: LumeAlertField? = null,
    autoFocus: Boolean = false,
    progress: Float? = null,
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val frost = when {
        LocalLumeBackdrop.current === emptyBackdrop() -> 0.96f
        colors.isDark -> 0.6f
        else -> 0.55f
    }
    val shape = RoundedRectangle(AlertCorner)
    Column(
        modifier
            .width(AlertWidth)
            .lumeGlass({ shape }, GlassStyle.Panel)
            .background(colors.secondaryGroupedBackground.copy(alpha = frost), shape)
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            title,
            style = type.headline.copy(color = colors.label, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth().semantics { heading() },
        )
        if (message != null) {
            Spacer(Modifier.height(4.dp))
            BasicText(
                message,
                style = type.subheadline.copy(color = colors.label, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (field != null) {
            Spacer(Modifier.height(14.dp))
            AlertTextField(field, autoFocus, onDone = actions.firstOrNull { it.primary && it.enabled }?.onClick)
        }
        if (progress != null) {
            Spacer(Modifier.height(16.dp))
            AlertProgressBar(progress)
        }
        Spacer(Modifier.height(18.dp))
        if (actions.size <= 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                actions.forEach { AlertButton(it, Modifier.weight(1f)) }
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { AlertButton(it, Modifier.fillMaxWidth()) }
            }
        }
    }
}

@Composable
private fun AlertProgressBar(progress: Float) {
    val colors = LumeTheme.colors
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), LumeMotion.smooth(), label = "progress")
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(Capsule())
            .background(colors.tertiaryFill)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f) },
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown).clip(Capsule()).background(colors.tint))
    }
}

@Composable
private fun AlertTextField(field: LumeAlertField, autoFocus: Boolean, onDone: (() -> Unit)?) {
    val colors = LumeTheme.colors
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedRectangle(12.dp))
            .background(colors.tertiaryFill)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (field.value.isEmpty()) {
            BasicText(
                field.placeholder,
                style = LumeTheme.typography.body.copy(color = colors.tertiaryLabel),
                maxLines = 1,
            )
        }
        BasicTextField(
            value = field.value,
            onValueChange = field.onValueChange,
            singleLine = true,
            textStyle = LumeTheme.typography.body.copy(color = colors.label),
            cursorBrush = SolidColor(colors.tint),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
}

@Composable
private fun AlertButton(action: LumeAlertAction, modifier: Modifier) {
    val colors = LumeTheme.colors
    val fill = when {
        action.primary -> colors.tint
        else -> colors.tertiaryFill
    }
    val text = when {
        action.primary -> Color.White
        action.destructive -> colors.red
        else -> colors.label
    }
    Box(
        modifier
            .height(48.dp)
            .graphicsLayer { alpha = if (action.enabled) 1f else 0.4f }
            .clip(Capsule())
            .background(fill)
            .pressable(if (action.enabled) action.onClick else null),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            action.label,
            style = LumeTheme.typography.body.copy(color = text, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
            maxLines = 1,
            // Without softWrap = false a label too long for the capsule wraps, and maxLines cuts it to its first
            // words sitting at the start of a full-width line.
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
    }
}
