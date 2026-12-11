package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassAction
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassIcon
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassViewerToolbar
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ViewerTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    menuOpen: Boolean,
    onMenu: () -> Unit,
    onMenuDismiss: () -> Unit,
    menu: List<LumeMenuSection>,
    modifier: Modifier = Modifier,
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        GlassCircleButton(
            icon = LumeIcons.ChevronLeft,
            contentDescription = stringResource(R.string.viewer_back),
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        Column(
            Modifier
                .align(Alignment.Center)
                .widthIn(max = 230.dp)
                .heightIn(min = 44.dp)
                .lumeGlass(shape = { Capsule() }, style = GlassStyle.Control)
                .padding(horizontal = 18.dp, vertical = 5.dp)
                .semantics(mergeDescendants = true) { heading() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(
                title,
                style = type.subheadline.copy(color = colors.label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                BasicText(
                    subtitle,
                    style = type.caption1.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (menu.isNotEmpty()) LumeMenuBox(
            expanded = menuOpen,
            onDismissRequest = onMenuDismiss,
            sections = menu,
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            GlassCircleButton(icon = LumeIcons.Ellipsis, contentDescription = stringResource(R.string.viewer_more), onClick = onMenu)
        }
    }
}

@Composable
internal fun LiveBadge(playing: Boolean, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.viewer_live)
    val hint = stringResource(R.string.viewer_live_hint)
    Row(
        modifier
            .lumeGlass(shape = { Capsule() }, style = GlassStyle.Control, surfaceTint = GlassDefaults.MediaTint)
            .padding(start = 7.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label. $hint" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIcon(LumeIcons.Live, size = 15.dp, tint = if (playing) LumeTheme.colors.yellow else Color.White)
        BasicText(
            label,
            style = LumeTheme.typography.caption2.copy(color = Color.White, fontWeight = FontWeight.SemiBold, letterSpacing = LumeTheme.typography.caption2.letterSpacing),
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
internal fun ViewerBottomBar(
    isFavorite: Boolean,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    onInfo: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LumeTheme.colors
    GlassViewerToolbar(
        leading = GlassAction(LumeIcons.Share, stringResource(R.string.viewer_share), onShare),
        actions = listOf(
            GlassAction(
                if (isFavorite) LumeIcons.HeartFill else LumeIcons.Heart,
                stringResource(if (isFavorite) R.string.viewer_unfavorite else R.string.viewer_favorite),
                onFavorite,
            ),
            GlassAction(LumeIcons.Info, stringResource(R.string.viewer_info), onInfo),
            if (onEdit != null) {
                GlassAction(LumeIcons.Adjust, stringResource(R.string.viewer_edit), onEdit)
            } else {
                GlassAction(LumeIcons.Adjust, stringResource(R.string.viewer_edit), {}, tint = colors.tertiaryLabel, enabled = false)
            },
        ),
        trailing = GlassAction(LumeIcons.Trash, stringResource(R.string.viewer_delete), onDelete),
        modifier = modifier,
    )
}
