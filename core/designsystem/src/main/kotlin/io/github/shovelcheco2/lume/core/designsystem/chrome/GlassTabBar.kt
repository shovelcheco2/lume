package io.github.shovelcheco2.lume.core.designsystem.chrome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop

@Immutable
data class GlassTabItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val testTag: String? = null,
)

private val TabBarHeight = 62.dp
private val TabItemWidth = 96.dp

@Composable
fun GlassTabBar(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    searchIcon: ImageVector,
    searchContentDescription: String,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets = WindowInsets.navigationBars,
    backdrop: Backdrop = LocalLumeBackdrop.current,
) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(windowInsets.union(WindowInsets(bottom = 12.dp)))
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassTabs(items, selectedIndex, onSelect, backdrop = backdrop)
        // Same frost as the tab capsule: on iOS the search circle reads as part of the bar, not a lighter button.
        PressableGlass(
            onClick = onSearch,
            contentDescription = searchContentDescription,
            overMedia = false,
            enabled = true,
            backdrop = backdrop,
            modifier = Modifier.size(TabBarHeight),
            style = GlassStyle.Bar,
            surfaceTint = GlassDefaults.barTint(),
        ) { GlassIcon(searchIcon, size = 24.dp) }
    }
}

@Composable
fun GlassTabs(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalLumeBackdrop.current,
) {
    val colors = LumeTheme.colors
    val labelStyle = LumeTheme.typography.caption2.copy(fontWeight = FontWeight.Medium)
    GlassSlidingCapsule(
        count = items.size,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        itemWidth = TabItemWidth,
        height = TabBarHeight,
        inset = 4.dp,
        pillFill = GlassDefaults.selectionFill(),
        surfaceTint = GlassDefaults.barTint(),
        backdrop = backdrop,
        style = GlassStyle.Bar,
        tintedOverlay = true,
        modifier = modifier,
        itemTags = items.map { it.testTag },
    ) { index, highlighted ->
        val tab = items[index]
        val color = if (highlighted) colors.tint else colors.label
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        ) {
            // iOS 26 draws both tabs with the filled glyph; only the color marks the selection (IMG_0187, IMG_0191).
            GlassIcon(tab.selectedIcon, size = 28.dp, tint = color)
            BasicText(
                tab.label,
                style = labelStyle.copy(color = color),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
