package io.github.shovelcheco2.lume.core.designsystem.chrome

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop

@Composable
fun GlassSegmentedCapsule(
    segments: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    overMedia: Boolean = false,
    height: Dp = 44.dp,
    segmentTags: List<String>? = null,
    fillWidth: Boolean = false,
    backdrop: Backdrop = LocalLumeBackdrop.current,
) {
    if (fillWidth) {
        BoxWithConstraints(modifier) {
            val share = (maxWidth - Inset * 2) / segments.size.coerceAtLeast(1)
            SegmentedCapsule(segments, selectedIndex, onSelect, Modifier, overMedia, height, segmentTags, backdrop, share)
        }
    } else {
        SegmentedCapsule(segments, selectedIndex, onSelect, modifier, overMedia, height, segmentTags, backdrop, null)
    }
}

private val Inset = 3.dp

@Composable
private fun SegmentedCapsule(
    segments: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    overMedia: Boolean,
    height: Dp,
    segmentTags: List<String>?,
    backdrop: Backdrop,
    fixedItemWidth: Dp?,
) {
    val style = LumeTheme.typography.subheadline.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(segments, style, density) {
        segments.maxOfOrNull { measurer.measure(it, style).size.width } ?: 0
    }
    val itemWidth = fixedItemWidth ?: (with(density) { widest.toDp() } + 28.dp)
    val content = glassContentColor(overMedia)
    GlassSlidingCapsule(
        count = segments.size,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        itemWidth = itemWidth,
        height = height,
        inset = Inset,
        pillFill = if (overMedia) GlassDefaults.MediaSelectionFill else GlassDefaults.selectionFill(),
        surfaceTint = glassSurfaceTint(overMedia),
        backdrop = backdrop,
        style = GlassStyle.Control,
        tintedOverlay = false,
        modifier = modifier,
        itemTags = segmentTags,
    ) { index, _ ->
        BasicText(segments[index], style = style.copy(color = content), maxLines = 1)
    }
}
