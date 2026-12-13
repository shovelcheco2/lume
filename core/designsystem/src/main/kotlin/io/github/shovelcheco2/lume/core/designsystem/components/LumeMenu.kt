package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.internal.FullScreenPopup
import io.github.shovelcheco2.lume.core.designsystem.components.internal.blockDismissTaps
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import kotlin.math.roundToInt

@Immutable
class LumeMenuItem(
    val label: String,
    val icon: ImageVector? = null,
    val checked: Boolean = false,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val trailingIcon: ImageVector? = null,
    val dismissOnClick: Boolean = true,
    val submenu: List<LumeMenuSection>? = null,
    val onClick: () -> Unit = {},
)

@Immutable
class LumeMenuSection(val items: List<LumeMenuItem>, val title: String? = null)

@Immutable
class LumeMenuQuickAction(
    val icon: ImageVector,
    val label: String,
    val selected: Boolean = false,
    val showLabel: Boolean = false,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

private val MenuWidth = 250.dp
private val MenuCorner = 24.dp
private val MenuMaxWidth = 300.dp
private val WindowMargin = 8.dp

@Composable
fun LumeMenuBox(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    sections: List<LumeMenuSection>,
    modifier: Modifier = Modifier,
    quickActions: List<LumeMenuQuickAction> = emptyList(),
    header: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    growUp: Boolean = false,
    anchor: @Composable () -> Unit,
) {
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val progress = remember { Animatable(0f) }
    var showPopup by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            showPopup = true
            progress.animateTo(1f, LumeMotion.bouncy())
        } else {
            progress.animateTo(0f, LumeMotion.snappy())
            showPopup = false
        }
    }
    Box(modifier.onGloballyPositioned { anchorBounds = it.boundsInWindow() }) {
        anchor()
    }
    if (showPopup) {
        FullScreenPopup(onDismissRequest) {
            AnchoredMenuLayout(anchorBounds, { progress.value }, growUp) {
                LumeMenuPanel(sections, onDismissRequest, quickActions = quickActions, header = header)
            }
        }
    }
}

@Composable
internal fun AnchoredMenuLayout(anchor: Rect, progress: () -> Float, growUp: Boolean = false, panel: @Composable () -> Unit) {
    var origin by remember { mutableStateOf(TransformOrigin.Center) }
    Layout(
        content = {
            Box(
                Modifier
                    .graphicsLayer {
                        val p = progress()
                        transformOrigin = origin
                        val s = 0.25f + 0.75f * p
                        scaleX = s
                        scaleY = s
                        alpha = (p * 1.6f).coerceIn(0f, 1f)
                    }
                    .blockDismissTaps(),
            ) { panel() }
        },
    ) { measurables, constraints ->
        val margin = WindowMargin.roundToPx()
        val maxH = (constraints.maxHeight - 2 * margin).coerceAtLeast(0)
        val placeable = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth - 2 * margin, maxHeight = maxH))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val alignEnd = anchor.center.x > constraints.maxWidth / 2f
            val x = (if (alignEnd) anchor.right - placeable.width else anchor.left).roundToInt()
                .coerceIn(margin, (constraints.maxWidth - placeable.width - margin).coerceAtLeast(margin))
            val fitsBelow = anchor.top + placeable.height <= constraints.maxHeight - margin
            val fitsAbove = anchor.bottom - placeable.height >= margin
            // A menu opened over a selection grows up from its capsule so the selected text stays visible.
            val below = if (growUp) !fitsAbove && fitsBelow else fitsBelow
            val y = (if (below) anchor.top else anchor.bottom - placeable.height).roundToInt()
                .coerceIn(margin, (constraints.maxHeight - placeable.height - margin).coerceAtLeast(margin))
            origin = TransformOrigin(
                ((anchor.center.x - x) / placeable.width).coerceIn(0f, 1f),
                ((anchor.center.y - y) / placeable.height).coerceIn(0f, 1f),
            )
            placeable.place(x, y)
        }
    }
}

@Composable
fun LumeMenuPanel(
    sections: List<LumeMenuSection>,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    quickActions: List<LumeMenuQuickAction> = emptyList(),
    minWidth: Dp = MenuWidth,
    initialSubmenu: String? = null,
    header: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
) {
    var openLabel by remember { mutableStateOf(initialSubmenu) }
    // Kept while the submenu folds away, so it can animate out with its content.
    var shownLabel by remember { mutableStateOf(initialSubmenu) }
    val progress = remember { Animatable(if (initialSubmenu != null) 1f else 0f) }
    LaunchedEffect(openLabel) {
        val label = openLabel
        if (label != null) {
            shownLabel = label
            progress.animateTo(1f, LumeMotion.bouncy())
        } else {
            progress.animateTo(0f, LumeMotion.snappy())
            shownLabel = null
        }
    }
    val rows = remember { mutableStateMapOf<String, LayoutCoordinates>() }
    var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val submenuItem = shownLabel?.let { label -> sections.firstNotNullOfOrNull { s -> s.items.firstOrNull { it.label == label } } }
    val submenu = submenuItem?.submenu

    Layout(
        content = {
            Box(Modifier.graphicsLayer { alpha = 1f - 0.6f * progress.value.coerceIn(0f, 1f) }) {
                MenuSurface(minWidth) {
                    if (header != null) {
                        header(onDismissRequest)
                        if (sections.isNotEmpty() || quickActions.isNotEmpty()) MenuSeparator()
                    }
                    if (quickActions.isNotEmpty()) {
                        val labeled = quickActions.any { it.showLabel }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = if (labeled) 6.dp else 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Top,
                        ) {
                            quickActions.forEach { action ->
                                if (labeled) {
                                    LabeledQuickActionButton(action, onDismissRequest, Modifier.weight(1f))
                                } else {
                                    QuickActionButton(action, onDismissRequest)
                                }
                            }
                        }
                        if (labeled && sections.isNotEmpty()) MenuSeparator() else Spacer(Modifier.height(6.dp))
                    }
                    MenuSections(
                        sections = sections,
                        onDismissRequest = onDismissRequest,
                        onOpenSubmenu = { openLabel = it.label },
                        onRowPlaced = { label, coordinates -> rows[label] = coordinates },
                    )
                }
                if (openLabel != null) {
                    // Taps on the dimmed menu fold the submenu back, as on iOS.
                    Box(
                        Modifier
                            .matchParentSize()
                            .clickable(remember { MutableInteractionSource() }, indication = null) { openLabel = null },
                    )
                }
            }
            if (submenuItem != null && submenu != null) {
                Box(
                    propagateMinConstraints = true,
                    modifier = Modifier.graphicsLayer {
                        val p = progress.value
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        scaleX = 0.92f + 0.08f * p
                        scaleY = 0.8f + 0.2f * p
                        alpha = (p * 1.6f).coerceIn(0f, 1f)
                    },
                ) {
                    MenuSurface(minWidth) {
                        SubmenuHeader(submenuItem.label) { openLabel = null }
                        MenuSeparator()
                        MenuSections(submenu, onDismissRequest, onOpenSubmenu = {}, onRowPlaced = { _, _ -> })
                    }
                }
            }
        },
        modifier = modifier.onGloballyPositioned { root = it },
    ) { measurables, constraints ->
        val base = measurables[0].measure(constraints)
        val sub = measurables.getOrNull(1)
        if (sub == null) {
            layout(base.width, base.height) { base.place(0, 0) }
        } else {
            // Local coordinates, so the opening scale of the whole menu does not skew the offset.
            val r = root
            val row = rows[submenuItem?.label]
            val rowTop = if (r != null && row != null && r.isAttached && row.isAttached) r.localPositionOf(row, Offset.Zero).y else 0f
            val top = (rowTop - 8.dp.toPx()).roundToInt().coerceAtLeast(0)
            val placeable = sub.measure(
                Constraints(
                    minWidth = base.width,
                    maxWidth = base.width,
                    maxHeight = (constraints.maxHeight - top).coerceAtLeast(0),
                ),
            )
            val height = maxOf(base.height, top + placeable.height).coerceAtMost(constraints.maxHeight)
            layout(base.width, height) {
                base.place(0, 0)
                placeable.place(0, top)
            }
        }
    }
}

@Composable
private fun MenuSurface(minWidth: Dp, content: @Composable ColumnScope.() -> Unit) {
    val colors = LumeTheme.colors
    // Without a captured backdrop the glass has nothing to blur, so the frost has to carry legibility alone.
    val frost = when {
        LocalLumeBackdrop.current === emptyBackdrop() -> 0.92f
        colors.isDark -> 0.55f
        else -> 0.5f
    }
    Column(
        Modifier
            .widthIn(min = minWidth, max = MenuMaxWidth)
            .width(IntrinsicSize.Max)
            .lumeGlass({ RoundedRectangle(MenuCorner) }, GlassStyle.Panel)
            .background(colors.secondaryGroupedBackground.copy(alpha = frost), RoundedRectangle(MenuCorner))
            .heightIn(min = 44.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        content = content,
    )
}

@Composable
private fun MenuSections(
    sections: List<LumeMenuSection>,
    onDismissRequest: () -> Unit,
    onOpenSubmenu: (LumeMenuItem) -> Unit,
    onRowPlaced: (label: String, coordinates: LayoutCoordinates) -> Unit,
) {
    val colors = LumeTheme.colors
    val showChecks = sections.any { s -> s.items.any { it.checked } }
    sections.forEachIndexed { index, section ->
        if (index > 0) MenuSeparator()
        if (section.title != null) {
            BasicText(
                section.title,
                style = LumeTheme.typography.footnote.copy(color = colors.secondaryLabel),
                modifier = Modifier
                    .padding(start = if (showChecks) 40.dp else 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp)
                    .semantics { heading() },
            )
        }
        section.items.forEach { item ->
            MenuRow(
                item = item,
                showChecks = showChecks,
                onDismissRequest = onDismissRequest,
                onOpenSubmenu = onOpenSubmenu,
                modifier = if (item.submenu != null) {
                    Modifier.onGloballyPositioned { onRowPlaced(item.label, it) }
                } else {
                    Modifier
                },
            )
        }
    }
}

@Composable
private fun SubmenuHeader(title: String, onCollapse: () -> Unit) {
    val colors = LumeTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(role = Role.Button, onClick = onCollapse)
            .semantics { heading() }
            .padding(start = 16.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            title,
            style = LumeTheme.typography.body.copy(color = colors.label, fontWeight = FontWeight.SemiBold),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        LumeIcon(LumeIcons.ChevronDown, null, tint = colors.label, size = 14.dp)
    }
}

@Composable
private fun MenuSeparator() {
    Box(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(LumeTheme.colors.separator),
    )
}

@Composable
private fun MenuRow(
    item: LumeMenuItem,
    showChecks: Boolean,
    onDismissRequest: () -> Unit,
    onOpenSubmenu: (LumeMenuItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LumeTheme.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val content = when {
        !item.enabled -> colors.tertiaryLabel
        item.destructive -> colors.red
        else -> colors.label
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 6.dp)
            .clip(RoundedRectangle(14.dp))
            .background(if (pressed) colors.tertiaryFill else Color.Transparent)
            .clickable(source, indication = null, enabled = item.enabled, role = Role.Button) {
                if (item.submenu != null) {
                    onOpenSubmenu(item)
                } else {
                    item.onClick()
                    if (item.dismissOnClick) onDismissRequest()
                }
            }
            .semantics { if (showChecks) selected = item.checked }
            .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showChecks) {
            Box(Modifier.width(24.dp)) {
                if (item.checked) LumeIcon(LumeIcons.Checkmark, null, tint = content, size = 14.dp)
            }
        }
        if (item.icon != null) {
            LumeIcon(item.icon, null, tint = content, size = 20.dp)
            Spacer(Modifier.width(12.dp))
        }
        BasicText(
            item.label,
            style = LumeTheme.typography.body.copy(color = content),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (item.trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            LumeIcon(item.trailingIcon, null, tint = content, size = 18.dp)
        }
        if (item.submenu != null) {
            Spacer(Modifier.width(8.dp))
            LumeIcon(LumeIcons.ChevronRight, null, tint = content, size = 14.dp)
        }
    }
}

@Composable
private fun QuickActionButton(action: LumeMenuQuickAction, onDismissRequest: () -> Unit, width: Dp = 52.dp) {
    val colors = LumeTheme.colors
    Box(
        Modifier
            .size(width = width, height = 38.dp)
            .clip(RoundedRectangle(12.dp))
            .background(if (action.selected) colors.tertiaryFill else Color.Transparent)
            .clickable(role = Role.Button) {
                action.onClick()
                onDismissRequest()
            }
            .semantics {
                contentDescription = action.label
                selected = action.selected
            },
        contentAlignment = Alignment.Center,
    ) {
        LumeIcon(action.icon, null, tint = colors.label, size = 20.dp)
    }
}

@Composable
private fun LabeledQuickActionButton(action: LumeMenuQuickAction, onDismissRequest: () -> Unit, modifier: Modifier) {
    val colors = LumeTheme.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val content = if (action.destructive) colors.red else colors.label
    Column(
        modifier
            .clip(RoundedRectangle(14.dp))
            .background(if (pressed) colors.tertiaryFill else Color.Transparent)
            .clickable(source, indication = null, role = Role.Button) {
                action.onClick()
                onDismissRequest()
            }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LumeIcon(action.icon, null, tint = content, size = 22.dp)
        Spacer(Modifier.height(6.dp))
        BasicText(
            action.label,
            style = LumeTheme.typography.footnote.copy(color = content, textAlign = TextAlign.Center),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LumeMenuHeader(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    subtitleIcon: ImageVector? = null,
    action: LumeMenuQuickAction? = null,
    onDismissRequest: () -> Unit = {},
    thumbnail: (@Composable () -> Unit)? = null,
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnail != null) {
            Box(Modifier.size(44.dp).clip(RoundedRectangle(8.dp)).background(colors.secondaryFill)) { thumbnail() }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            BasicText(
                title,
                style = type.headline.copy(color = colors.label),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (subtitleIcon != null) {
                        LumeIcon(subtitleIcon, null, tint = colors.secondaryLabel, size = 13.dp)
                        Spacer(Modifier.width(4.dp))
                    }
                    BasicText(
                        subtitle,
                        style = type.footnote.copy(color = colors.secondaryLabel),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (action != null) {
            Spacer(Modifier.width(4.dp))
            QuickActionButton(action, onDismissRequest, width = 44.dp)
        }
    }
}
