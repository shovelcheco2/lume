package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.edit.AspectRatio
import io.github.shovelcheco2.lume.core.media.edit.CropState
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.FilterId
import kotlin.math.roundToInt

private val TitleHeight = 22.dp
private val FilterThumbWidth = 48.dp
private val FilterThumbHeight = 52.dp

@Composable
private fun PanelTitle(text: String) {
    val type = LumeTheme.typography
    BasicText(
        text,
        style = type.body.copy(
            color = LumeTheme.colors.secondaryLabel,
            letterSpacing = type.caption2.letterSpacing,
            textAlign = TextAlign.Center,
        ),
        maxLines = 1,
        modifier = Modifier.fillMaxWidth().height(TitleHeight),
    )
}

@Composable
internal fun DialPanel(
    dials: List<Dial>,
    selected: Int,
    onSelect: (Int) -> Unit,
    session: EditSession,
    dragging: Boolean,
    onDragging: (Boolean) -> Unit,
) {
    val recipe = session.recipe
    val dial = dials[selected.coerceIn(dials.indices)]
    val value = dial.read(recipe)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        PanelTitle(if (dial.filledWhenIdle) "" else stringResource(dial.label))
        Spacer(Modifier.height(28.dp))
        SnapCarousel(
            count = dials.size,
            selected = selected,
            onSelect = onSelect,
            spacing = DialSpacing,
            itemSize = DialSize,
        ) { index, centered ->
            val d = dials[index]
            DialCircle(d, d.read(recipe), showValue = centered && dragging)
        }
        Spacer(Modifier.height(10.dp))
        DialRuler(
            value = value,
            min = dial.min,
            max = dial.max,
            unitsPerTick = dial.unitsPerTick,
            majorEvery = dial.majorEvery,
            onDragStart = { onDragging(true) },
            onChange = { session.preview(dial.write(session.recipe, it)) },
            onDragEnd = {
                onDragging(false)
                session.commit()
            },
            label = stringResource(dial.label),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun FilterPanel(session: EditSession, photo: EditorPhoto, dragging: Boolean, onDragging: (Boolean) -> Unit) {
    val recipe = session.recipe
    val filters = FilterId.entries
    val selected = filters.indexOf(recipe.filter)
    val colors = LumeTheme.colors
    val intensity = recipe.filterIntensity * 100f
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        PanelTitle(stringResource(recipe.filter.label))
        Spacer(Modifier.height(26.dp))
        SnapCarousel(
            count = filters.size,
            selected = selected,
            onSelect = { session.apply(recipe.copy(filter = filters[it], filterIntensity = 1f)) },
            spacing = FilterThumbWidth,
            itemSize = FilterThumbHeight + 4.dp,
        ) { index, centered ->
            val id = filters[index]
            val filterName = stringResource(id.label)
            Box(
                Modifier
                    .size(width = FilterThumbWidth, height = FilterThumbHeight + 4.dp)
                    .semantics { contentDescription = filterName },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(width = FilterThumbWidth, height = FilterThumbHeight)) {
                    photo(EditRecipe.of(filter = id), true, Modifier.fillMaxSize())
                }
                if (centered) {
                    Box(
                        Modifier
                            .size(width = FilterThumbWidth + 6.dp, height = FilterThumbHeight + 4.dp)
                            .border(3.dp, colors.label, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (dragging) {
                            BasicText(
                                intensity.roundToInt().toString(),
                                style = LumeTheme.typography.body.copy(color = colors.label, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        DialRuler(
            value = intensity,
            min = 0f,
            max = 100f,
            unitsPerTick = 5f,
            majorEvery = 50f,
            onDragStart = { onDragging(true) },
            onChange = { session.preview(session.recipe.copy(filterIntensity = it / 100f)) },
            onDragEnd = {
                onDragging(false)
                session.commit()
            },
            enabled = recipe.hasFilter,
            label = stringResource(R.string.editor_filter_intensity),
            modifier = Modifier.alpha(if (recipe.hasFilter) 1f else 0f),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun AspectPanel(session: EditSession, photoAspect: Float) {
    val recipe = session.recipe
    val crop = recipe.crop
    val colors = LumeTheme.colors
    val fixed = crop.aspect != AspectRatio.FREEFORM && crop.aspect != AspectRatio.SQUARE
    val a = CropMath.canvasAspect(photoAspect, crop)
    val screenAspect = LocalConfiguration.current.let { it.screenWidthDp.toFloat() / it.screenHeightDp.coerceAtLeast(1) }
    fun choose(next: CropState) {
        val ratio = CropMath.ratio(next, a, screenAspect)
        val rect = if (ratio == null) null else CropMath.withRatio(CropMath.rectOf(crop, a), ratio, a)
        session.apply(recipe.copy(crop = if (rect == null) next else with(CropMath) { next.withRect(rect, a) }))
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.alpha(if (fixed) 1f else 0.4f)) {
            OrientationSwatch(false, !crop.aspectLandscape, stringResource(R.string.aspect_portrait), fixed) {
                choose(crop.copy(aspectLandscape = false))
            }
            OrientationSwatch(true, crop.aspectLandscape, stringResource(R.string.aspect_landscape), fixed) {
                choose(crop.copy(aspectLandscape = true))
            }
        }
        Spacer(Modifier.height(44.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(AspectRatio.entries) { _, ratio ->
                val chosen = ratio == crop.aspect
                BasicText(
                    ratio.label(),
                    style = LumeTheme.typography.body.copy(color = if (chosen) colors.label else colors.secondaryLabel),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (chosen) colors.tertiaryFill else colors.background.copy(alpha = 0f))
                        .clickable(role = Role.Button) {
                            choose(crop.copy(aspect = ratio, aspectLandscape = CropMath.startsLandscape(ratio, crop, a)))
                        }
                        .semantics { selected = chosen }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun OrientationSwatch(landscape: Boolean, chosen: Boolean, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LumeTheme.colors
    val shape = RoundedCornerShape(5.dp)
    Box(
        Modifier
            .size(width = 44.dp, height = 44.dp)
            .clickable(enabled = enabled, interactionSource = null, indication = null, role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = description
                selected = chosen
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = if (landscape) 30.dp else 20.dp, height = if (landscape) 20.dp else 30.dp)
                .background(if (chosen && enabled) colors.gray3 else colors.gray5, shape)
                .border(1.5.dp, colors.gray2, shape),
        )
    }
}

@Composable
private fun AspectRatio.label(): String = when (this) {
    AspectRatio.ORIGINAL -> stringResource(R.string.aspect_original)
    AspectRatio.FREEFORM -> stringResource(R.string.aspect_freeform)
    AspectRatio.SQUARE -> stringResource(R.string.aspect_square)
    AspectRatio.WALLPAPER -> stringResource(R.string.aspect_wallpaper)
    else -> key
}

private val FilterId.label: Int
    get() = when (this) {
        FilterId.ORIGINAL -> R.string.filter_original
        FilterId.VIVID -> R.string.filter_vivid
        FilterId.VIVID_WARM -> R.string.filter_vivid_warm
        FilterId.VIVID_COOL -> R.string.filter_vivid_cool
        FilterId.DRAMATIC -> R.string.filter_dramatic
        FilterId.DRAMATIC_WARM -> R.string.filter_dramatic_warm
        FilterId.DRAMATIC_COOL -> R.string.filter_dramatic_cool
        FilterId.MONO -> R.string.filter_mono
        FilterId.SILVERTONE -> R.string.filter_silvertone
        FilterId.NOIR -> R.string.filter_noir
    }
