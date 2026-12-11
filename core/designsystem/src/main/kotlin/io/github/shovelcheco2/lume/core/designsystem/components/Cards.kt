package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.R
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import androidx.compose.ui.graphics.shadow.Shadow as DropShadow

typealias ImageSlot = @Composable BoxScope.() -> Unit

private val onPhotoShadow = Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 8f)

@Composable
fun MemoryCard(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = null,
    large: Boolean = false,
    image: ImageSlot,
) {
    val shape = RoundedRectangle(26.dp)
    val type = LumeTheme.typography
    val titleStyle = if (large) type.title1 else type.title3.copy(fontWeight = FontWeight.Bold)
    val backdrop = rememberLayerBackdrop()
    Box(
        modifier
            .aspectRatio(1f)
            .pressable(onClick)
            .dropShadow(shape, DropShadow(radius = 24.dp, color = Color.Black.copy(alpha = 0.12f), offset = DpOffset(0.dp, 8.dp)))
            .clip(shape)
            .semantics(mergeDescendants = true) {},
    ) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            image()
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.45f)),
                ),
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 19.dp, end = 60.dp, bottom = 17.dp)) {
            BasicText(
                title,
                style = titleStyle.copy(color = Color.White, shadow = onPhotoShadow),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                BasicText(
                    subtitle.uppercase(),
                    style = LumeTheme.typography.caption1.copy(
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold,
                        shadow = onPhotoShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onPlay != null) {
            val playLabel = stringResource(R.string.ds_play)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(13.dp)
                    .size(36.dp)
                    .lumeGlass({ Capsule() }, GlassStyle.Control, backdrop = backdrop)
                    .pressable(onPlay, label = playLabel),
                contentAlignment = Alignment.Center,
            ) {
                LumeIcon(LumeIcons.PlayFill, playLabel, tint = Color.White, size = 16.dp, modifier = Modifier.offset(x = 1.dp))
            }
        }
    }
}

@Composable
fun CollectionCard(
    title: String,
    modifier: Modifier = Modifier,
    size: Dp = 114.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onPhoto: Boolean = true,
    image: ImageSlot,
) {
    val shape = RoundedRectangle(18.dp)
    Box(
        modifier
            .size(size)
            .pressable(onClick, onLongClick)
            .dropShadow(shape, DropShadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.10f), offset = DpOffset(0.dp, 4.dp)))
            .clip(shape)
            .semantics(mergeDescendants = true) {},
    ) {
        image()
        if (onPhoto) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f)),
                ),
            )
        }
        BasicText(
            title,
            style = LumeTheme.typography.footnote.copy(
                color = if (onPhoto) Color.White else LumeTheme.colors.label,
                fontWeight = FontWeight.SemiBold,
                lineHeight = LumeTheme.typography.footnote.fontSize * 1.15f,
                shadow = if (onPhoto) onPhotoShadow else null,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 9.dp),
        )
    }
}

@Composable
fun UtilityPill(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = LumeTheme.colors
    val lockedLabel = stringResource(R.string.ds_locked)
    Row(
        modifier
            .height(38.dp)
            .pressable(onClick)
            .clip(RoundedRectangle(10.dp))
            .background(colors.tertiaryFill)
            .semantics(mergeDescendants = true) { if (locked) contentDescription = "$title, $lockedLabel" }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LumeIcon(icon, null, tint = colors.secondaryLabel, size = 18.dp)
        BasicText(
            title,
            style = LumeTheme.typography.body.copy(color = colors.label),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (locked) LumeIcon(LumeIcons.LockFill, null, tint = colors.tertiaryLabel, size = 12.dp)
    }
}

@Composable
fun PersonCircle(
    name: String?,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    isFavorite: Boolean = false,
    caption: String? = null,
    onClick: (() -> Unit)? = null,
    image: ImageSlot,
) {
    val colors = LumeTheme.colors
    val favoriteLabel = stringResource(R.string.ds_favorite)
    Column(
        modifier
            .width(size)
            .pressable(onClick)
            .semantics(mergeDescendants = true) { if (isFavorite) contentDescription = "${name.orEmpty()}, $favoriteLabel" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(size)) {
            Box(Modifier.fillMaxSize().clip(CircleShape)) { image() }
            if (isFavorite) {
                val badge = (size.value * 0.22f).dp
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = -(size * 0.04f), y = -(size * 0.04f))
                        .size(badge)
                        .dropShadow(CircleShape, DropShadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.15f)))
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    LumeIcon(LumeIcons.HeartFill, null, tint = colors.tint, size = badge * 0.58f)
                }
            }
        }
        if (name != null) {
            Spacer(Modifier.height(6.dp))
            BasicText(
                name,
                style = LumeTheme.typography.footnote.copy(color = colors.label, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (caption != null) {
            BasicText(
                caption,
                style = LumeTheme.typography.caption1.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().padding(top = if (name != null) 0.dp else 6.dp),
            )
        }
    }
}
