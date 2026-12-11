package io.github.shovelcheco2.lume.feature.show.ui

import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.feature.show.engine.MovieSettings

/** Applies a memory look to everything drawn inside, video frames included (they come from a TextureView). */
@Composable
fun Modifier.movieLook(look: MemoryLook?): Modifier {
    if (look == null || look.isIdentity) return this
    val effect = remember(look) {
        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(look.matrix)).asComposeRenderEffect()
    }
    return graphicsLayer { renderEffect = effect }
}

@Composable
fun MovieTitleCard(movie: MovieSettings, progress: () -> Float, modifier: Modifier = Modifier) {
    val type = LumeTheme.typography
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { alpha = titleAlpha(progress()) }
            .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val shadow = Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 12f)
            movie.subtitle?.let {
                BasicText(
                    it.uppercase(),
                    style = type.footnote.copy(color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center, shadow = shadow),
                )
            }
            BasicText(
                movie.title,
                style = type.largeTitle.copy(color = Color.White, textAlign = TextAlign.Center, shadow = shadow),
            )
        }
    }
}

internal fun titleAlpha(p: Float): Float = when {
    p < 0.12f -> p / 0.12f
    p > 0.85f -> ((1f - p) / 0.15f).coerceAtLeast(0f)
    else -> 1f
}
