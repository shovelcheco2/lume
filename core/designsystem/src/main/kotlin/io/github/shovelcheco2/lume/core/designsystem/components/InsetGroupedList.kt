package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons

/** Surface of [InsetGroup]s; sheets switch it to the elevated color so groups stay visible on their background. */
val LocalInsetGroupColor = staticCompositionLocalOf<Color?> { null }

private val GroupCorner = 26.dp
private val GroupMargin = 16.dp
private val RowPadding = 16.dp
private val IconBox = 30.dp
private val IconGap = 14.dp

@Composable
fun InsetGroupedList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(LumeTheme.colors.groupedBackground).padding(vertical = 8.dp),
        content = content,
    )
}

@Composable
fun InsetGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    prominentHeader: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = LumeTheme.colors
    val layoutDirection = LocalLayoutDirection.current
    Column(modifier.fillMaxWidth().padding(horizontal = GroupMargin, vertical = 10.dp)) {
        if (header != null && prominentHeader) {
            BasicText(
                header,
                style = LumeTheme.typography.headline.copy(color = colors.secondaryLabel),
                modifier = Modifier.padding(start = RowPadding, end = RowPadding, bottom = 10.dp).semantics { heading() },
            )
        } else if (header != null) {
            BasicText(
                header.uppercase(),
                style = LumeTheme.typography.footnote.copy(color = colors.secondaryLabel),
                modifier = Modifier.padding(start = RowPadding, end = RowPadding, bottom = 7.dp).semantics { heading() },
            )
        }
        val separator = colors.separator
        val lines = remember { SeparatorLines() }
        Layout(
            content = content,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedRectangle(GroupCorner))
                .background(LocalInsetGroupColor.current ?: colors.secondaryGroupedBackground)
                .drawWithContent {
                    drawContent()
                    val stroke = 0.5.dp.toPx()
                    for (i in lines.ys.indices) {
                        val y = lines.ys[i] - stroke / 2
                        val inset = lines.insets[i]
                        val (start, end) = if (layoutDirection == LayoutDirection.Ltr) inset to size.width else 0f to size.width - inset
                        drawLine(separator, Offset(start, y), Offset(end, y), stroke)
                    }
                },
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
            val height = placeables.sumOf { it.height }
            val ys = ArrayList<Float>()
            val insets = ArrayList<Float>()
            var acc = 0
            placeables.forEachIndexed { i, p ->
                acc += p.height
                if (i < placeables.lastIndex) {
                    ys += acc.toFloat()
                    // A row's separator starts where the next row's text does.
                    val next = measurables[i + 1].parentData as? SeparatorInset
                    insets += (next?.inset ?: RowPadding).toPx()
                }
            }
            lines.ys = ys
            lines.insets = insets
            layout(constraints.maxWidth, height) {
                var y = 0
                placeables.forEach { p ->
                    p.place(0, y)
                    y += p.height
                }
            }
        }
        if (footer != null) {
            BasicText(
                footer,
                style = LumeTheme.typography.footnote.copy(color = colors.secondaryLabel),
                modifier = Modifier.padding(start = RowPadding, end = RowPadding, top = 7.dp),
            )
        }
    }
}

private class SeparatorLines {
    var ys: List<Float> = emptyList()
    var insets: List<Float> = emptyList()
}

private class SeparatorInset(val inset: Dp) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?) = this@SeparatorInset
}

@Composable
fun LumeListRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconBackground: Color? = null,
    subtitle: String? = null,
    value: String? = null,
    showChevron: Boolean = false,
    destructive: Boolean = false,
    tinted: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LumeTheme.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val textInset = if (icon != null) RowPadding + IconBox + IconGap else RowPadding
    Row(
        modifier
            .then(SeparatorInset(textInset))
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(if (pressed) colors.tertiaryFill else Color.Transparent)
            .then(
                if (onClick != null) {
                    Modifier.clickable(source, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                },
            )
            .padding(horizontal = RowPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            if (iconBackground != null) {
                Box(
                    Modifier.size(IconBox).clip(RoundedRectangle(8.dp)).background(iconBackground),
                    contentAlignment = Alignment.Center,
                ) { LumeIcon(icon, null, tint = Color.White, size = 19.dp) }
            } else {
                Box(Modifier.size(IconBox), contentAlignment = Alignment.Center) {
                    LumeIcon(icon, null, tint = if (destructive) colors.red else colors.tint, size = 22.dp)
                }
            }
            Spacer(Modifier.width(IconGap))
        }
        Column(Modifier.weight(1f)) {
            BasicText(
                title,
                style = LumeTheme.typography.body.copy(
                    color = when {
                        destructive -> colors.red
                        tinted -> colors.tint
                        else -> colors.label
                    },
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                BasicText(
                    subtitle,
                    style = LumeTheme.typography.subheadline.copy(color = colors.secondaryLabel),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            BasicText(value, style = LumeTheme.typography.body.copy(color = colors.secondaryLabel), maxLines = 1)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            LumeIcon(LumeIcons.ChevronRight, null, tint = colors.tertiaryLabel, size = 14.dp)
        }
    }
}

@Composable
fun LumeToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconBackground: Color? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    LumeListRow(
        title = title,
        modifier = modifier,
        icon = icon,
        iconBackground = iconBackground,
        subtitle = subtitle,
        trailing = { LumeToggle(checked, onCheckedChange, enabled = enabled) },
    )
}
