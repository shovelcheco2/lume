package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSlider
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import kotlin.math.roundToInt

@Composable
internal fun MarkupPalette(
    state: MarkupUiState,
    onToolAgain: () -> Unit,
    onColor: () -> Unit,
    plus: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedRectangle(PaletteCorner)
    Row(
        modifier
            .fillMaxWidth()
            .height(PaletteHeight)
            .lumeGlass(shape = { shape }, style = GlassStyle.Bar, surfaceTint = GlassDefaults.barTint())
            .clip(shape)
            .padding(start = 34.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
            MarkupBrush.entries.forEach { brush ->
                ToolSlot(
                    brush = brush,
                    ink = state.inks.getValue(brush),
                    active = state.brush == brush,
                    onClick = {
                        if (state.brush == brush) {
                            onToolAgain()
                        } else {
                            state.brush = brush
                        }
                    },
                )
            }
        }
        Spacer(Modifier.width(26.dp))
        ColorWell(Color(state.ink.rgb), onColor)
        Spacer(Modifier.width(14.dp))
        plus()
    }
}

@Composable
private fun ToolSlot(brush: MarkupBrush, ink: MarkupInk, active: Boolean, onClick: () -> Unit) {
    val colors = LumeTheme.colors
    val lift by animateDpAsState(if (active) 0.dp else ToolDrop, LumeMotion.snappy(), label = "toolLift")
    val label = stringResource(
        when (brush) {
            MarkupBrush.PEN -> R.string.markup_pen
            MarkupBrush.MONOLINE -> R.string.markup_monoline
            MarkupBrush.HIGHLIGHTER -> R.string.markup_highlighter
            MarkupBrush.ERASER -> R.string.markup_eraser
            MarkupBrush.PENCIL -> R.string.markup_pencil
        },
    )
    val measurer = rememberTextMeasurer()
    val caption = LumeTheme.typography.caption2.copy(color = colors.secondaryLabel, fontWeight = FontWeight.Medium)
    val body = if (colors.isDark) colors.tertiaryBackground else colors.gray5
    val shade = colors.background.copy(alpha = 0.45f)
    val eraserCap = lerp(colors.pink, Color.White, 0.55f)
    Box(
        Modifier
            .width(ToolWidth)
            .height(PaletteHeight)
            .semantics {
                contentDescription = label
                selected = active
            }
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Canvas(Modifier.width(ToolWidth).height(ToolHeight).offset(y = ToolTop + lift)) {
            drawInstrument(brush, Color(ink.rgb), body, shade, eraserCap)
            if (brush == MarkupBrush.HIGHLIGHTER && ink.opacity < 1f) {
                val text = measurer.measure((ink.opacity * 100).roundToInt().toString(), caption)
                drawText(text, topLeft = Offset((size.width - text.size.width) / 2f, 46.dp.toPx()))
            }
        }
    }
}

private fun DrawScope.drawInstrument(brush: MarkupBrush, ink: Color, body: Color, shade: Color, eraserCap: Color) {
    val w = size.width
    val h = size.height
    val bodyBrush = Brush.horizontalGradient(0f to body, 0.55f to lerp(body, Color.White, 0.08f), 1f to lerp(body, Color.Black, 0.3f))
    fun bodyFrom(y: Float) = drawRect(bodyBrush, Offset(0f, y), Size(w, h - y))
    fun cone(top: Float, bottom: Float, tipHalf: Float, color: Brush, baseHalf: Float = w / 2f) {
        drawPath(
            Path().apply {
                moveTo(w / 2f - tipHalf, top)
                lineTo(w / 2f + tipHalf, top)
                lineTo(w / 2f + baseHalf, bottom)
                lineTo(w / 2f - baseHalf, bottom)
                close()
            },
            color,
        )
    }
    val u = 1.dp.toPx()
    when (brush) {
        MarkupBrush.PEN -> {
            cone(0f, 30 * u, 0.6f * u, bodyBrush)
            cone(0f, 7 * u, 0.6f * u, SolidColor(ink), 0.6f * u + (w / 2f - 0.6f * u) * 7f / 30f)
            bodyFrom(30 * u)
            drawRect(ink, Offset(0f, 40 * u), Size(w, 2.5f * u))
        }
        MarkupBrush.MONOLINE -> {
            drawRect(ink, Offset(w / 2f - 0.9f * u, 0f), Size(1.8f * u, 9 * u))
            cone(9 * u, 22 * u, 2.5f * u, bodyBrush)
            drawRect(bodyBrush, Offset(w * 0.2f, 22 * u), Size(w * 0.6f, 10 * u))
            bodyFrom(32 * u)
            drawRect(ink, Offset(0f, 48 * u), Size(w, 3f * u))
        }
        MarkupBrush.HIGHLIGHTER -> {
            drawPath(
                Path().apply {
                    moveTo(w * 0.22f, 9 * u)
                    lineTo(w * 0.78f, 2 * u)
                    lineTo(w * 0.78f, 14 * u)
                    lineTo(w * 0.22f, 14 * u)
                    close()
                },
                ink,
            )
            bodyFrom(14 * u)
            drawRect(ink, Offset(0f, 34 * u), Size(w, 8 * u))
        }
        MarkupBrush.ERASER -> {
            drawRoundRect(eraserCap, Offset(0f, 2 * u), Size(w, 26 * u), CornerRadius(5 * u))
            drawRect(eraserCap, Offset(0f, 16 * u), Size(w, 12 * u))
            bodyFrom(28 * u)
        }
        MarkupBrush.PENCIL -> {
            cone(0f, 34 * u, 0.6f * u, bodyBrush)
            val stripes = Path().apply {
                moveTo(w / 2f, 0f); lineTo(w, 34 * u); lineTo(0f, 34 * u); close()
            }
            clipPath(stripes) {
                var y = 6 * u
                while (y < 40 * u) {
                    drawLine(shade, Offset(0f, y + 6 * u), Offset(w, y), strokeWidth = 1.6f * u)
                    y += 4.5f * u
                }
            }
            cone(0f, 8 * u, 0.6f * u, SolidColor(ink), 0.6f * u + (w / 2f - 0.6f * u) * 8f / 34f)
            bodyFrom(34 * u)
        }
    }
}

@Composable
private fun ColorWell(color: Color, onClick: () -> Unit) {
    val description = stringResource(R.string.markup_colors)
    val c = LumeTheme.colors
    val hues = listOf(c.red, c.orange, c.yellow, c.green, c.teal, c.tint, c.indigo, c.purple, c.pink, c.red)
    Canvas(
        Modifier
            .size(30.dp)
            .semantics { contentDescription = description }
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick),
    ) {
        val ring = 3.dp.toPx()
        drawCircle(Brush.sweepGradient(hues), radius = size.minDimension / 2f - ring / 2f, style = Stroke(ring))
        drawCircle(color, radius = size.minDimension / 2f - ring - 1.5.dp.toPx())
    }
}

@Composable
internal fun MarkupInkOptions(brush: MarkupBrush, ink: MarkupInk, modifier: Modifier = Modifier) {
    val colors = LumeTheme.colors
    val shape = RoundedRectangle(22.dp)
    Column(
        modifier
            .width(260.dp)
            .lumeGlass(shape = { shape }, style = GlassStyle.Panel)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            brush.widths.indices.forEach { i ->
                val chosen = i == ink.widthIndex
                val dot = 5.dp + 3.5.dp * i
                val widthLabel = stringResource(R.string.markup_stroke_width, i + 1)
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .then(if (chosen) Modifier.background(colors.tertiaryFill) else Modifier)
                        .border(if (chosen) 1.5.dp else 0.dp, if (chosen) colors.tint else Color.Transparent, CircleShape)
                        .clickable(role = Role.RadioButton) { ink.widthIndex = i }
                        .semantics {
                            contentDescription = widthLabel
                            selected = chosen
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(dot).background(colors.label, CircleShape))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val opacityLabel = stringResource(R.string.markup_opacity)
            LumeSlider(
                value = ink.opacity,
                onValueChange = { ink.opacity = it.coerceIn(0.05f, 1f) },
                modifier = Modifier.weight(1f).semantics { contentDescription = opacityLabel },
                valueRange = 0f..1f,
            )
            BasicText(
                "${(ink.opacity * 100).roundToInt()}%",
                style = LumeTheme.typography.subheadline.copy(color = colors.label),
                modifier = Modifier.padding(start = 10.dp).width(44.dp),
            )
        }
    }
}

@Composable
internal fun MarkupPlusButton(onClick: () -> Unit) {
    GlassCircleButton(LumeIcons.Plus, stringResource(R.string.markup_add), onClick = onClick, size = 30.dp, iconSize = 15.dp)
}

internal val PaletteHeight = 98.dp
private val PaletteCorner = 34.dp
private val ToolWidth = 24.dp
private val ToolHeight = 80.dp
private val ToolTop = 14.dp
private val ToolDrop = 12.dp
