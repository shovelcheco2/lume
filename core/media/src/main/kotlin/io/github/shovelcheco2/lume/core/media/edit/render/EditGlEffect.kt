package io.github.shovelcheco2.lume.core.media.edit.render

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import io.github.shovelcheco2.lume.core.media.edit.CropState
import io.github.shovelcheco2.lume.core.media.edit.EditGeometry
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe

/**
 * A recipe's geometry and color as one Media3 video effect: each output pixel is looked up through the inverse of
 * [EditGeometry.plan] (the same transform the photo export draws with) and colored by [EditGlsl]'s program. [auto]
 * is the Auto measured on one frame of the whole clip, as the editor preview uses it.
 */
@OptIn(UnstableApi::class)
internal class EditGlEffect(private val recipe: EditRecipe, private val auto: AutoTone) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = EditGlProgram(useHdr, recipe, auto)

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        recipe.crop.isIdentity && EditUniforms.from(recipe, auto, inputWidth.toFloat(), inputHeight.toFloat()).isIdentity
}

@OptIn(UnstableApi::class)
private class EditGlProgram(useHdr: Boolean, private val recipe: EditRecipe, private val auto: AutoTone) :
    BaseGlShaderProgram(useHdr, 1) {

    private val program = GlProgram(EditGlsl.VERTEX, EditGlsl.FRAGMENT).apply {
        setBufferAttribute(EditGlsl.POSITION, GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
    }
    private var sourceSize = floatArrayOf(1f, 1f)
    private var inverse = VideoGeometry.identityRows
    private var table: List<EditUniforms.Uniform> = emptyList()

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        val out = VideoGeometry.plan(inputWidth, inputHeight, recipe.crop)
        sourceSize = floatArrayOf(inputWidth.toFloat(), inputHeight.toFloat())
        inverse = VideoGeometry.inverseRows(out.transform.values())
        table = EditUniforms.from(recipe, auto, out.width.toFloat(), out.height.toFloat()).table()
        return Size(out.width, out.height)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        program.use()
        program.setSamplerTexIdUniform(EditGlsl.SAMPLER, inputTexId, 0)
        program.setFloatsUniformIfPresent(EditGlsl.SOURCE_SIZE, sourceSize)
        EditGlsl.INVERSE_ROWS.forEachIndexed { i, name -> program.setFloatsUniformIfPresent(name, inverse[i]) }
        for (u in table) program.setFloatsUniformIfPresent(u.name, u.values)
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    override fun release() {
        super.release()
        program.delete()
    }
}

internal object VideoGeometry {
    val identityRows = listOf(floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, 0f, 1f))

    fun plan(width: Int, height: Int, crop: CropState) =
        EditGeometry.plan(width, height, crop).let { p ->
            p.copy(width = (p.width and 1.inv()).coerceAtLeast(2), height = (p.height and 1.inv()).coerceAtLeast(2))
        }

    fun inverseRows(m: FloatArray): List<FloatArray> {
        val a = DoubleArray(9) { m[it].toDouble() }
        val c00 = a[4] * a[8] - a[5] * a[7]
        val c01 = a[5] * a[6] - a[3] * a[8]
        val c02 = a[3] * a[7] - a[4] * a[6]
        val det = a[0] * c00 + a[1] * c01 + a[2] * c02
        require(det != 0.0) { "singular geometry" }
        val inv = doubleArrayOf(
            c00, a[2] * a[7] - a[1] * a[8], a[1] * a[5] - a[2] * a[4],
            c01, a[0] * a[8] - a[2] * a[6], a[2] * a[3] - a[0] * a[5],
            c02, a[1] * a[6] - a[0] * a[7], a[0] * a[4] - a[1] * a[3],
        )
        return List(3) { r -> FloatArray(3) { c -> (inv[r * 3 + c] / det).toFloat() } }
    }
}
