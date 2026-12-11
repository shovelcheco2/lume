package io.github.shovelcheco2.lume.core.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable

/** The white frame of map thumbnails, white in both themes as on iOS. */
val LumeMarkerBorder = Color.White

@Composable
fun MapPinFrame(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedRectangle(12.dp)
    Box(
        modifier
            .fillMaxSize()
            .shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.35f))
            .background(LumeMarkerBorder, shape)
            .padding(3.dp)
            .clip(RoundedRectangle(9.dp))
            .background(LumeTheme.colors.secondaryFill)
            .then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier),
        content = content,
    )
}

/** Credit required by OpenStreetMap and OpenFreeMap; opens the OpenStreetMap copyright page. */
@Composable
fun MapAttribution(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    val colors = LumeTheme.colors
    BasicText(
        stringResource(R.string.map_attribution),
        style = LumeTheme.typography.caption2.copy(color = colors.secondaryLabel),
        modifier = modifier
            .background(colors.background.copy(alpha = 0.7f), Capsule())
            .pressable(onClick = { uri.openUri("https://www.openstreetmap.org/copyright") })
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
