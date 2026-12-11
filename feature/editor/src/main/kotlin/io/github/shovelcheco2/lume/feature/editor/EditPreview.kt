package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.render.EditImage
import io.github.shovelcheco2.lume.core.media.edit.render.EditShader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun rememberEditImage(model: Any, modified: Long): EditImage? {
    val context = LocalContext.current
    var image by remember(model, modified) { mutableStateOf<EditImage?>(null) }
    LaunchedEffect(model, modified) {
        val request = ImageRequest.Builder(context)
            .data(model)
            .size(512)
            .allowHardware(false)
            .memoryCacheKeyExtra("modified", modified.toString())
            .build()
        val bitmap = (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap() ?: return@LaunchedEffect
        image = withContext(Dispatchers.Default) { EditImage.from(bitmap) }
    }
    return image
}

/**
 * Draws this layer through the edit shader. A dial drag only swaps uniforms on the same compiled program, so the photo
 * is never decoded again while the ruler moves.
 */
@Composable
internal fun Modifier.editPreview(recipe: EditRecipe?, image: EditImage?): Modifier {
    val shader = remember { lazy(LazyThreadSafetyMode.NONE) { EditShader() } }
    if (recipe == null) return this
    return graphicsLayer {
        renderEffect = shader.value.renderEffect(recipe, image, size.width, size.height)?.asComposeRenderEffect()
    }
}
