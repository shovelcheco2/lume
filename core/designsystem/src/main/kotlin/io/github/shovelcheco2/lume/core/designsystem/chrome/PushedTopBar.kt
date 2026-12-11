package io.github.shovelcheco2.lume.core.designsystem.chrome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.R
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons

@Composable
fun PushedTopBar(
    title: String,
    scrolledPx: () -> Float,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backLabel: String = stringResource(R.string.ds_back),
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = LumeTheme.colors
    val travel = with(LocalDensity.current) { 44.dp.toPx() }
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val rowHeight = LargeTitleTopBarDefaults.TitleRowHeight
    // The bar is often a direct child of a nav entry, whose constraints are the whole screen with a min height to
    // match: without dropping that min height the bar, and the scroll-edge blur filling it, would cover the screen.
    Box(modifier.fillMaxWidth().wrapContentHeight(Alignment.Top).height(status + rowHeight)) {
        ScrollEdgeEffect(Modifier.fillMaxSize(), alpha = { scrolledPx() / (travel * 0.5f) })
        Row(
            Modifier
                .padding(top = status)
                .fillMaxWidth()
                .height(rowHeight)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCircleButton(LumeIcons.ChevronLeft, backLabel, onBack)
            BasicText(
                title,
                style = LumeTheme.typography.headline.copy(color = colors.label, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .graphicsLayer { alpha = ((scrolledPx() - travel * 0.6f) / (travel * 0.4f)).coerceIn(0f, 1f) },
            )
            // Same width on both sides keeps the compact title centered.
            Row(
                Modifier.widthIn(min = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}
