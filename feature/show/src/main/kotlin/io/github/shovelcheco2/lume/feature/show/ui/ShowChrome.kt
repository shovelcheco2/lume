package io.github.shovelcheco2.lume.feature.show.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassAction
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassActionGroup
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.feature.show.R
import java.text.NumberFormat

@Composable
internal fun ShowChrome(
    visible: Boolean,
    title: String?,
    isPlaying: Boolean,
    position: Int,
    count: Int,
    actions: ShowActions,
    onInteract: () -> Unit,
    onOptions: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(LumeMotion.smooth()),
        exit = fadeOut(LumeMotion.smooth()),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize()) {
            // Keeps white controls legible over bright photos without a visible bar.
            Box(Modifier.fillMaxWidth().height(160.dp).background(TopScrim))
            Box(Modifier.fillMaxWidth().height(180.dp).align(Alignment.BottomCenter).background(BottomScrim))
            ShowTopBar(title, position, count, onClose = actions::close, Modifier.align(Alignment.TopCenter))
            ShowBottomBar(
                isPlaying = isPlaying,
                actions = actions,
                onInteract = onInteract,
                onOptions = onOptions,
                modifier = Modifier.align(Alignment.BottomCenter).animateEnterExit(
                    enter = scaleIn(LumeMotion.bouncy(), initialScale = 0.92f),
                    exit = scaleOut(LumeMotion.snappy(), targetScale = 0.96f),
                ),
            )
        }
    }
}

private val TopScrim = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent))
private val BottomScrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.38f)))

@Composable
private fun ShowTopBar(title: String?, position: Int, count: Int, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val type = LumeTheme.typography
    val number = NumberFormat.getIntegerInstance()
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        GlassCircleButton(
            icon = LumeIcons.ChevronLeft,
            contentDescription = stringResource(R.string.show_ui_close),
            onClick = onClose,
            overMedia = true,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        Column(
            Modifier
                .align(Alignment.Center)
                .widthIn(max = 230.dp)
                .heightIn(min = 44.dp)
                .lumeGlass(shape = { Capsule() }, style = GlassStyle.Control, surfaceTint = GlassDefaults.MediaTint)
                .padding(horizontal = 18.dp, vertical = 5.dp)
                .semantics(mergeDescendants = true) { heading() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(
                title ?: stringResource(R.string.show_ui_title),
                style = type.subheadline.copy(color = Color.White, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count > 0) {
                BasicText(
                    stringResource(R.string.show_ui_position, number.format(position + 1), number.format(count)),
                    style = type.caption1.copy(color = Color.White.copy(alpha = 0.72f), textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ShowBottomBar(
    isPlaying: Boolean,
    actions: ShowActions,
    onInteract: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val group = listOf(
        GlassAction(LumeIcons.BackwardFill, stringResource(R.string.show_ui_previous), {
            onInteract()
            actions.previous()
        }),
        GlassAction(
            if (isPlaying) LumeIcons.PauseFill else LumeIcons.PlayFill,
            stringResource(if (isPlaying) R.string.show_ui_pause else R.string.show_ui_play),
            {
                onInteract()
                actions.togglePlay()
            },
        ),
        GlassAction(LumeIcons.ForwardFill, stringResource(R.string.show_ui_next), {
            onInteract()
            actions.next()
        }),
    )
    Row(
        modifier
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .padding(bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassActionGroup(group, overMedia = true)
        GlassCapsuleButton(
            text = stringResource(R.string.show_ui_options),
            onClick = onOptions,
            overMedia = true,
            modifier = Modifier.height(52.dp),
        )
    }
}
