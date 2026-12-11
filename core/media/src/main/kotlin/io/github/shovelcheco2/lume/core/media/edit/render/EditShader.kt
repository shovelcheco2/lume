package io.github.shovelcheco2.lume.core.media.edit.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe

/**
 * One compiled copy of the edit program. Not thread-safe: give each preview surface or render its own. Changing the
 * recipe only rewrites uniforms, so it is cheap enough to do on every frame of a dial drag.
 */
class EditShader {
    val shader = RuntimeShader(EDIT_SHADER_SOURCE)

    private var boundImage: EditImage? = null
    private var lastKey: Any? = null
    private var lastEffect: RenderEffect? = null

    init {
        shader.setInputShader("detailBase", Neutral)
        shader.setInputShader("toneBase", Neutral)
    }

    fun bind(u: EditUniforms, image: EditImage?) {
        if (image !== boundImage) {
            boundImage = image
            shader.setInputShader("detailBase", image?.let { linear(it.detail) } ?: Neutral)
            shader.setInputShader("toneBase", image?.let { linear(it.tone) } ?: Neutral)
        }
        val w = u.width.coerceAtLeast(1f)
        val h = u.height.coerceAtLeast(1f)
        val table = u.table(
            detailScale = (image?.detail?.width ?: 1) / w to (image?.detail?.height ?: 1) / h,
            toneScale = (image?.tone?.width ?: 1) / w to (image?.tone?.height ?: 1) / h,
            hasBase = image != null,
        )
        for (uniform in table) shader.setFloatUniform(uniform.name, uniform.values)
    }

    fun renderEffect(recipe: EditRecipe, image: EditImage?, width: Float, height: Float, auto: AutoTone? = null): RenderEffect? {
        val key = listOf(recipe, image, width, height, auto)
        if (key == lastKey) return lastEffect
        val u = EditUniforms.from(recipe, auto ?: image?.auto ?: AutoTone.Default, width, height)
        lastKey = key
        lastEffect = if (u.isIdentity) {
            null
        } else {
            bind(u, image)
            RenderEffect.createRuntimeShaderEffect(shader, "content")
        }
        return lastEffect
    }

    private companion object {
        val Neutral: Shader = BitmapShader(
            Bitmap.createBitmap(intArrayOf(0xFF7F7F7F.toInt()), 1, 1, Bitmap.Config.ARGB_8888),
            Shader.TileMode.CLAMP,
            Shader.TileMode.CLAMP,
        )

        fun linear(b: Bitmap) = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
    }
}
