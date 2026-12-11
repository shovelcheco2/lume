package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.R
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import androidx.compose.ui.graphics.shadow.Shadow as DropShadow

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaCell(
    contentDescription: String,
    modifier: Modifier = Modifier,
    duration: String? = null,
    isFavorite: Boolean = false,
    isLive: Boolean = false,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    badgeAlpha: ((top: Boolean) -> Float)? = null,
    image: ImageSlot,
) {
    val colors = LumeTheme.colors
    val dim by animateFloatAsState(if (selected) 0.2f else 0f, LumeMotion.snappy(), label = "dim")
    val selectedLabel = stringResource(if (selected) R.string.ds_selected else R.string.ds_not_selected)
    val favoriteLabel = stringResource(R.string.ds_favorite)
    val liveLabel = stringResource(R.string.ds_live)
    val description = buildList {
        add(contentDescription)
        if (duration != null) add(duration)
        if (isLive) add(liveLabel)
        if (isFavorite) add(favoriteLabel)
    }.joinToString(", ")
    Box(
        modifier
            .aspectRatio(1f)
            .clip(androidx.compose.ui.graphics.RectangleShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, role = if (selectionMode) Role.Checkbox else Role.Image)
            .semantics(mergeDescendants = true) {
                this.contentDescription = description
                if (selectionMode) {
                    this.selected = selected
                    stateDescription = selectedLabel
                }
            },
    ) {
        image()
        if (dim > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }.background(Color.Black))
        val badgeShadow = Shadow(Color.Black.copy(alpha = 0.45f), blurRadius = 6f)
        val topFade = if (badgeAlpha == null) Modifier else Modifier.graphicsLayer { alpha = badgeAlpha(true) }
        val bottomFade = if (badgeAlpha == null) Modifier else Modifier.graphicsLayer { alpha = badgeAlpha(false) }
        if (isLive) {
            LumeIcon(
                LumeIcons.Live,
                null,
                tint = Color.White,
                size = 16.dp,
                modifier = Modifier.align(Alignment.TopStart).then(topFade).padding(5.dp),
            )
        }
        if (isFavorite) {
            LumeIcon(
                LumeIcons.HeartFill,
                null,
                tint = Color.White,
                size = 13.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .then(bottomFade)
                    .padding(start = 5.dp, bottom = 5.dp)
                    .dropShadow(CircleShape, DropShadow(radius = 6.dp, color = Color.Black.copy(alpha = 0.25f))),
            )
        }
        if (duration != null && !selected) {
            BasicText(
                duration,
                style = LumeTheme.typography.caption1.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    shadow = badgeShadow,
                ),
                modifier = Modifier.align(Alignment.BottomEnd).then(bottomFade).padding(end = 6.dp, bottom = 4.dp),
            )
        }
        AnimatedVisibility(
            visible = selected,
            enter = scaleIn(LumeMotion.bouncy()) + fadeIn(LumeMotion.snappy()),
            exit = scaleOut(LumeMotion.snappy()) + fadeOut(LumeMotion.snappy()),
            modifier = Modifier.align(Alignment.BottomEnd).then(bottomFade).padding(5.dp),
        ) {
            SelectionBadge(colors.tint)
        }
    }
}

@Composable
fun SelectionBadge(tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(22.dp)
            .dropShadow(CircleShape, DropShadow(radius = 3.dp, color = Color.Black.copy(alpha = 0.2f)))
            .clip(CircleShape)
            .background(tint)
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        LumeIcon(LumeIcons.Checkmark, null, tint = Color.White, size = 12.dp)
    }
}
