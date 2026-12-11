package io.github.shovelcheco2.lume.core.media.edit.render

import io.github.shovelcheco2.lume.core.media.edit.Adjustment
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.FilterId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditGlslTest {
    private val recipe = EditRecipe.of(mapOf(Adjustment.EXPOSURE to 0.4f, Adjustment.WARMTH to 0.2f), filter = FilterId.VIVID)
    private val table = EditUniforms.from(recipe, AutoTone.Default, 1920f, 1080f).table()
        .associate { it.name to it.values.size }

    @Test
    fun agslAndGlslUniformsMatchTheTable() {
        assertEquals(table, EditGlsl.floatUniforms(EDIT_SHADER_SOURCE))
        val glsl = EditGlsl.floatUniforms(EditGlsl.FRAGMENT)
        val extra = setOf(EditGlsl.SOURCE_SIZE) + EditGlsl.INVERSE_ROWS
        assertEquals(table, glsl.filterKeys { it !in extra })
        assertEquals(3, glsl[EditGlsl.INVERSE_ROWS[0]])
    }

    @Test
    fun translationLeavesNoAgslBehind() {
        val glsl = EditGlsl.FRAGMENT
        for (token in listOf("float2", "float3", "float4", "half", "uniform shader", ".eval(", "half4 main")) {
            assertFalse(token, glsl.contains(token))
        }
        assertTrue(glsl.startsWith("#version 300 es"))
        assertTrue(glsl.contains("vec4 editMain(vec2 p)"))
        val numbers = Regex("""\d+\.\d+""")
        val agslBody = EDIT_SHADER_SOURCE.substringAfter("const float3 W")
        val glslBody = glsl.substringAfter("const vec3 W").substringBefore("void main()")
        assertEquals(numbers.findAll(agslBody).map { it.value }.toList(), numbers.findAll(glslBody).map { it.value }.toList())
    }

    @Test
    fun inverseUndoesTheCropGeometry() {
        val crop = io.github.shovelcheco2.lume.core.media.edit.CropState(
            left = 0.1f, top = 0.2f, right = 0.8f, bottom = 0.9f, straighten = 7f, vertical = 0.3f, quarterTurns = 1,
        )
        val plan = VideoGeometry.plan(1920, 1080, crop)
        val rows = VideoGeometry.inverseRows(plan.transform.values())
        for ((x, y) in listOf(100f to 200f, 960f to 540f, 1500f to 900f)) {
            val (ox, oy) = plan.transform.map(x, y)
            val h = floatArrayOf(ox, oy, 1f)
            val s = rows.map { r -> r[0] * h[0] + r[1] * h[1] + r[2] * h[2] }
            assertEquals(x, s[0] / s[2], 0.05f)
            assertEquals(y, s[1] / s[2], 0.05f)
        }
    }

    @Test
    fun videoFramesHaveEvenSides() {
        val plan = VideoGeometry.plan(1920, 1080, io.github.shovelcheco2.lume.core.media.edit.CropState(right = 0.7003f, bottom = 0.5007f))
        assertEquals(0, plan.width % 2)
        assertEquals(0, plan.height % 2)
        assertEquals(1344, plan.width)
        assertEquals(540, plan.height)
    }
}
