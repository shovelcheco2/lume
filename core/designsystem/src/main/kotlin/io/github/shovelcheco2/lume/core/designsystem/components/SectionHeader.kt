package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.R
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    collapsed: Boolean? = null,
    onCollapsedChange: (Boolean) -> Unit = {},
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = LumeTheme.colors
    Row(
        modifier.fillMaxWidth().height(44.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier
                    .pressable(onClick)
                    .semantics(mergeDescendants = true) { heading() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    title,
                    style = LumeTheme.typography.title2.copy(color = colors.label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onClick != null) {
                    Spacer(Modifier.width(3.dp))
                    LumeIcon(LumeIcons.ChevronRightHeavy, null, tint = colors.secondaryLabel, size = 17.dp)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (actionLabel != null) {
                Box(
                    Modifier
                        .height(24.dp)
                        .clip(Capsule())
                        .background(colors.tertiaryFill)
                        .pressable(onAction)
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        actionLabel,
                        style = LumeTheme.typography.footnote.copy(
                            color = colors.tint,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        ),
                    )
                }
            }
            if (collapsed != null) CollapseButton(collapsed, onCollapsedChange)
        }
    }
}

@Composable
private fun CollapseButton(collapsed: Boolean, onCollapsedChange: (Boolean) -> Unit) {
    val colors = LumeTheme.colors
    val rotation by animateFloatAsState(if (collapsed) -90f else 0f, LumeMotion.snappy(), label = "chevron")
    val label = stringResource(if (collapsed) R.string.ds_expand_section else R.string.ds_collapse_section)
    Box(
        Modifier
            .size(24.dp)
            .clip(Capsule())
            .background(colors.tertiaryFill)
            .pressable({ onCollapsedChange(!collapsed) }, label = label)
            .semantics { stateDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        LumeIcon(
            LumeIcons.ChevronDown,
            contentDescription = label,
            tint = colors.tint,
            // Glyph measured 10.5 × 6 pt on iOS 26 (IMG_0187); the icon box is larger than its stroke.
            size = 15.dp,
            modifier = Modifier.rotate(rotation),
        )
    }
}
