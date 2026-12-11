package io.github.shovelcheco2.lume.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.media.model.MediaItem

private val CardMargin = 20.dp
private val CardCorner = 18.dp
private val TileCorner = 14.dp
private val TileGap = 6.dp
private val onPhotoShadow = Shadow(Color.Black.copy(alpha = 0.4f), blurRadius = 8f)

@Composable
internal fun YearsList(
    years: List<YearCard>,
    state: LazyListState,
    screen: LibraryScreenState,
    contentPadding: PaddingValues,
    onYear: (YearCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formats = rememberLibraryFormats()
    LaunchedEffect(years.isNotEmpty()) {
        if (years.isNotEmpty() && !screen.yearsPositioned) {
            state.scrollToItem(years.lastIndex)
            screen.yearsPositioned = true
        }
    }
    LazyColumn(
        state = state,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(28.dp),
        modifier = modifier.fillMaxSize().testTag("library_years"),
    ) {
        items(years, key = { it.group.key }, contentType = { "year" }) { year ->
            // iOS names the month of the highlight only on the newest year, where the library is still growing.
            val newest = year === years.last()
            val month = year.cover?.localDay?.let { it / 100 % 100 }?.takeIf { newest && it in 1..12 }
            PeriodCard(
                label = year.group.year.toString(),
                sublabel = month?.let { formats.monthName(it) },
                item = year.cover,
                corner = CardCorner,
                labelLarge = true,
                onClick = { onYear(year) },
                modifier = Modifier
                    .padding(horizontal = CardMargin)
                    .fillMaxWidth()
                    .aspectRatio(1.34f),
            )
        }
    }
}

@Composable
internal fun MonthsList(
    months: List<MonthCard>,
    state: LazyListState,
    screen: LibraryScreenState,
    contentPadding: PaddingValues,
    onDay: (day: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formats = rememberLibraryFormats()
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    LaunchedEffect(months.isNotEmpty()) {
        if (months.isNotEmpty() && !screen.monthsPositioned) {
            state.scrollToItem(months.lastIndex)
            screen.monthsPositioned = true
        }
    }
    LazyColumn(
        state = state,
        contentPadding = contentPadding,
        modifier = modifier.fillMaxSize().testTag("library_months"),
    ) {
        items(months, key = { it.group.key }, contentType = { "month" }) { month ->
            Column(Modifier.padding(horizontal = CardMargin).padding(bottom = 8.dp)) {
                BasicText(
                    formats.monthTitle(month.group),
                    style = type.title2.copy(color = colors.label, fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .padding(top = 24.dp, bottom = 10.dp)
                        .semantics { heading() }
                        .pressable({ onDay(month.group.key * 100) }, role = Role.Button),
                )
                val hero = month.items.firstOrNull()
                PeriodCard(
                    label = hero?.let { (it.localDay % 100).toString() },
                    item = hero,
                    corner = CardCorner,
                    labelLarge = false,
                    onClick = { onDay(hero?.localDay ?: (month.group.key * 100)) },
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.5f),
                )
                val tiles = month.items.drop(1).sortedBy { it.dateTaken }
                if (tiles.isNotEmpty()) {
                    Spacer(Modifier.height(TileGap))
                    Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                        for (i in 0 until 3) {
                            val tile = tiles.getOrNull(i)
                            if (tile == null) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                PeriodCard(
                                    label = (tile.localDay % 100).toString(),
                                    item = tile,
                                    corner = TileCorner,
                                    labelLarge = false,
                                    onClick = { onDay(tile.localDay) },
                                    modifier = Modifier.weight(1f).aspectRatio(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodCard(
    label: String?,
    item: MediaItem?,
    corner: Dp,
    labelLarge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
) {
    val shape = RoundedRectangle(corner)
    val type = LumeTheme.typography
    Box(
        modifier
            .pressable(onClick, label = listOfNotNull(label, sublabel).joinToString(", ").ifEmpty { null })
            .clip(shape)
            .background(LumeTheme.colors.secondaryFill),
    ) {
        if (item != null) MediaImage(item, Modifier.fillMaxSize())
        if (label != null) {
            TopScrim()
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = if (labelLarge) 20.dp else 10.dp, top = if (labelLarge) 18.dp else 8.dp),
            ) {
                BasicText(
                    label,
                    style = (if (labelLarge) type.title2 else type.headline).copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        shadow = onPhotoShadow,
                    ),
                )
                if (sublabel != null) {
                    BasicText(
                        sublabel,
                        style = type.subheadline.copy(
                            color = Color.White.copy(alpha = 0.85f),
                            fontWeight = FontWeight.SemiBold,
                            shadow = onPhotoShadow,
                        ),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.TopScrim() {
    Box(
        Modifier
            .matchParentSize()
            .background(Brush.verticalGradient(0f to LumeTheme.colors.mediaScrim.copy(alpha = 0.3f), 0.35f to Color.Transparent)),
    )
}
