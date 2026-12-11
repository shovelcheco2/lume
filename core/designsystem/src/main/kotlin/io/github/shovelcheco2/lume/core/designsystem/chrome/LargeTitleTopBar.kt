package io.github.shovelcheco2.lume.core.designsystem.chrome

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults

@Stable
fun interface LargeTitleScroll {
    fun scrolledPx(): Float
}

@Composable
fun rememberLargeTitleScroll(state: ScrollState): LargeTitleScroll =
    remember(state) { LargeTitleScroll { state.value.toFloat() } }

@Composable
fun rememberLargeTitleScroll(state: LazyListState): LargeTitleScroll = remember(state) {
    LargeTitleScroll {
        if (state.firstVisibleItemIndex > 0) Float.MAX_VALUE else state.firstVisibleItemScrollOffset.toFloat()
    }
}

@Composable
fun rememberLargeTitleScroll(state: LazyGridState): LargeTitleScroll = remember(state) {
    LargeTitleScroll {
        if (state.firstVisibleItemIndex > 0) Float.MAX_VALUE else state.firstVisibleItemScrollOffset.toFloat()
    }
}

object LargeTitleTopBarDefaults {
    val TitleRowHeight = 52.dp

    val SubtitleHeight = 20.dp

    fun contentTop(hasSubtitle: Boolean) = TitleRowHeight + if (hasSubtitle) SubtitleHeight else 0.dp
}

@Composable
fun LargeTitleTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    scroll: LargeTitleScroll? = null,
    overMedia: Boolean = false,
    windowInsets: WindowInsets = WindowInsets.statusBarsIgnoringVisibility,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val density = LocalDensity.current
    val travelPx = with(density) { LargeTitleTopBarDefaults.contentTop(subtitle != null).toPx() }
    val scrolled = { scroll?.scrolledPx()?.coerceAtLeast(0f) ?: 0f }
    val largeAlpha = { (1f - scrolled() / (travelPx * 0.6f)).coerceIn(0f, 1f) }
    val compactAlpha = { ((scrolled() - travelPx * 0.55f) / (travelPx * 0.35f)).coerceIn(0f, 1f) }

    val titleColor = if (overMedia) Color.White else colors.label
    val subtitleColor = if (overMedia) Color.White.copy(alpha = 0.85f) else colors.secondaryLabel
    val background = colors.background

    Box(modifier.fillMaxWidth()) {
        if (overMedia) {
            // Over photos iOS keeps the edge effect on at all times: a dark wash plus blur that ends just under the
            // subtitle, so the white title stays readable on any photo.
            ScrollEdgeEffect(
                Modifier.matchParentSize(),
                overhang = 14.dp,
                tint = Color.Black,
            )
        } else {
            ScrollEdgeEffect(
                Modifier.matchParentSize(),
                alpha = { scrolled() / (travelPx * 0.4f) },
                tint = background,
            )
        }
        Column(Modifier.windowInsetsPadding(windowInsets)) {
            Box(Modifier.fillMaxWidth().height(LargeTitleTopBarDefaults.TitleRowHeight)) {
                BasicText(
                    title,
                    style = type.headline.copy(color = titleColor, textAlign = TextAlign.Center),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 112.dp)
                        .graphicsLayer { alpha = compactAlpha() },
                )
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp).align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        title,
                        style = type.largeTitle.copy(color = titleColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                            .graphicsLayer {
                                translationY = -scrolled().coerceAtMost(travelPx)
                                alpha = largeAlpha()
                            },
                    )
                    Spacer(Modifier.padding(start = 8.dp))
                    CompositionLocalProvider(
                        LocalGlassContentColor provides if (overMedia) GlassDefaults.MediaContent else colors.label,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions,
                        )
                    }
                }
            }
            if (subtitle != null) {
                BasicText(
                    subtitle,
                    style = type.subheadline.copy(color = subtitleColor, fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(start = 20.dp, end = 16.dp)
                        .height(LargeTitleTopBarDefaults.SubtitleHeight)
                        .graphicsLayer {
                            translationY = -scrolled().coerceAtMost(travelPx)
                            alpha = largeAlpha()
                        },
                )
            }
        }
    }
}
