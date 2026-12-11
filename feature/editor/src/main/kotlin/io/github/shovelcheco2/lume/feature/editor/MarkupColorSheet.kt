package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSlider
import io.github.shovelcheco2.lume.core.designsystem.components.SheetDetent
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import kotlin.math.roundToInt

internal object MarkupColorGrid {
    const val COLUMNS = 12
    const val ROWS = 10
    private val hues = floatArrayOf(200f, 215f, 250f, 280f, 320f, 0f, 12f, 28f, 42f, 55f, 68f, 95f)

    fun color(row: Int, col: Int): Int {
        if (row == 0) {
            val v = 1f - col / (COLUMNS - 1f)
            return android.graphics.Color.HSVToColor(floatArrayOf(0f, 0f, v))
        }
        val t = (row - 1) / (ROWS - 2f)
        val (s, v) = if (t < 0.5f) 1f to 0.32f + t / 0.5f * 0.68f else 1f - (t - 0.5f) / 0.5f * 0.72f to 1f
        return android.graphics.Color.HSVToColor(floatArrayOf(hues[col], s, v))
    }
}

@Composable
internal fun MarkupColorSheet(visible: Boolean, ink: MarkupInk, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val colors = LumeTheme.colors
    val currentPick by rememberUpdatedState(onPick)
    LumeSheet(visible = visible, onDismissRequest = onDismiss, detents = listOf(SheetDetent.Medium)) {
        Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
            BasicText(
                stringResource(R.string.markup_colors),
                style = LumeTheme.typography.headline.copy(color = colors.label),
                modifier = Modifier.align(Alignment.Center).semantics { heading() },
            )
            GlassCircleButton(
                LumeIcons.Close,
                stringResource(R.string.markup_close),
                onClick = onDismiss,
                size = 32.dp,
                iconSize = 14.dp,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
        Spacer(Modifier.height(14.dp))
        fun pick(rgb: Int) {
            ink.rgb = rgb or 0xFF000000.toInt()
            currentPick(ink.color)
        }
        val cornerShape = RoundedCornerShape(10.dp)
        val gridLabel = stringResource(R.string.markup_color_grid)
        Canvas(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .aspectRatio(MarkupColorGrid.COLUMNS / MarkupColorGrid.ROWS.toFloat())
                .clip(cornerShape)
                .semantics { contentDescription = gridLabel }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        var p = awaitFirstDown().position
                        while (true) {
                            val col = (p.x / size.width * MarkupColorGrid.COLUMNS).toInt().coerceIn(0, MarkupColorGrid.COLUMNS - 1)
                            val row = (p.y / size.height * MarkupColorGrid.ROWS).toInt().coerceIn(0, MarkupColorGrid.ROWS - 1)
                            pick(MarkupColorGrid.color(row, col))
                            val change = awaitPointerEvent().changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            change.consume()
                            p = change.position
                        }
                    }
                },
        ) {
            val cw = size.width / MarkupColorGrid.COLUMNS
            val ch = size.height / MarkupColorGrid.ROWS
            var chosen: Offset? = null
            for (r in 0 until MarkupColorGrid.ROWS) for (c in 0 until MarkupColorGrid.COLUMNS) {
                val argb = MarkupColorGrid.color(r, c)
                drawRect(Color(argb), Offset(c * cw, r * ch), Size(cw + 0.5f, ch + 0.5f))
                if (argb == ink.rgb) chosen = Offset(c * cw, r * ch)
            }
            chosen?.let {
                val line = 3.dp.toPx()
                drawRect(Color.White, it + Offset(line / 2, line / 2), Size(cw - line, ch - line), style = Stroke(line))
            }
        }
        Spacer(Modifier.height(18.dp))
        BasicText(
            stringResource(R.string.markup_opacity),
            style = LumeTheme.typography.footnote.copy(color = colors.secondaryLabel, fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val opacityLabel = stringResource(R.string.markup_opacity)
            LumeSlider(
                value = ink.opacity,
                onValueChange = { ink.opacity = it.coerceIn(0.05f, 1f) },
                onValueChangeFinished = { currentPick(ink.color) },
                modifier = Modifier.weight(1f).semantics { contentDescription = opacityLabel },
            )
            BasicText(
                "${(ink.opacity * 100).roundToInt()}%",
                style = LumeTheme.typography.subheadline.copy(color = colors.label),
                modifier = Modifier.padding(start = 10.dp).width(44.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(52.dp).background(Color(ink.color), RoundedCornerShape(12.dp)).border(0.5.dp, colors.separator, RoundedCornerShape(12.dp)))
            val quick = listOf(Color.Black, Color.White, colors.tint, colors.green, colors.yellow, colors.red)
            val names = listOf(
                R.string.markup_color_black, R.string.markup_color_white, R.string.markup_color_blue,
                R.string.markup_color_green, R.string.markup_color_yellow, R.string.markup_color_red,
            )
            quick.forEachIndexed { index, c ->
                val argb = c.toArgb()
                val name = stringResource(names[index])
                Box(
                    Modifier
                        .size(30.dp)
                        .background(c, CircleShape)
                        .border(if (argb == ink.rgb) 2.dp else 0.5.dp, if (argb == ink.rgb) colors.label else colors.separator, CircleShape)
                        .clickable(interactionSource = null, indication = null, role = Role.RadioButton) { pick(argb) }
                        .semantics {
                            contentDescription = name
                            selected = argb == ink.rgb
                        },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
