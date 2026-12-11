package io.github.shovelcheco2.lume.core.media.edit.render

/**
 * The edit program as GLSL ES 3.0 for the video pipeline, translated from [EDIT_SHADER_SOURCE] when first used, so
 * photos and videos share one copy of the color math and its constants.
 *
 * `content.eval(p)` becomes a lookup through the inverse of the crop geometry ([INVERSE_ROWS]) into the decoded
 * frame, so the program crops, turns and straightens while it colors; `p` keeps the AGSL meaning (output pixels,
 * origin top left). The local-mean maps are not bound for video: their lookups return the neutral grey and the
 * `spatial.w` flag stays 0, which turns Definition off and makes Brilliance global, as in the preview.
 */
internal object EditGlsl {
    const val SAMPLER = "uTexSampler"
    const val SOURCE_SIZE = "uSourceSize"
    val INVERSE_ROWS = listOf("uInverse0", "uInverse1", "uInverse2")
    const val POSITION = "aFramePosition"

    val VERTEX = """
        #version 300 es
        in vec4 $POSITION;
        out vec2 vTexSamplingCoord;
        void main() {
            gl_Position = $POSITION;
            vTexSamplingCoord = $POSITION.xy * 0.5 + 0.5;
        }
    """.trimIndent()

    val FRAGMENT: String by lazy { translate(EDIT_SHADER_SOURCE) }

    private val HEADER = """
        #version 300 es
        precision highp float;
        uniform sampler2D $SAMPLER;
        uniform vec2 $SOURCE_SIZE;
        uniform vec3 ${INVERSE_ROWS[0]};
        uniform vec3 ${INVERSE_ROWS[1]};
        uniform vec3 ${INVERSE_ROWS[2]};
        in vec2 vTexSamplingCoord;
        out vec4 outColor;

        // GL textures start at the bottom row; the edit program counts from the top.
        vec4 eval_content(vec2 q) {
            vec3 h = vec3(q, 1.0);
            vec3 s = vec3(dot(${INVERSE_ROWS[0]}, h), dot(${INVERSE_ROWS[1]}, h), dot(${INVERSE_ROWS[2]}, h));
            vec2 src = s.xy / s.z;
            return texture($SAMPLER, vec2(src.x / $SOURCE_SIZE.x, 1.0 - src.y / $SOURCE_SIZE.y));
        }
        vec4 eval_detailBase(vec2 q) { return vec4(0.498); }
        vec4 eval_toneBase(vec2 q) { return vec4(0.498); }

        vec3 toLinearSrgb(vec3 c) {
            return mix(c / 12.92, pow((c + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), c));
        }
        vec3 fromLinearSrgb(vec3 c) {
            return mix(c * 12.92, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), c));
        }

    """.trimIndent()

    private val FOOTER = """

        void main() {
            outColor = editMain(vec2(vTexSamplingCoord.x, 1.0 - vTexSamplingCoord.y) * iSize);
        }
    """.trimIndent()

    fun translate(agsl: String): String {
        val body = agsl
            .replace(Regex("""uniform shader \w+;\s*\n"""), "")
            .replace(Regex("""(\w+)\.eval\("""), "eval_$1(")
            .replace(Regex("""half4 main\(float2 p\)"""), "vec4 editMain(vec2 p)")
            .replace(Regex("""\b(?:float|half)([234])\b"""), "vec$1")
            .replace(Regex("""\bhalf\b"""), "float")
        return HEADER + "\n" + body.trim() + "\n" + FOOTER + "\n"
    }

    fun floatUniforms(source: String): Map<String, Int> =
        Regex("""uniform\s+(float[234]?|vec[234])\s+(\w+)\s*;""").findAll(source).associate { m ->
            val type = m.groupValues[1]
            m.groupValues[2] to (type.lastOrNull()?.digitToIntOrNull() ?: 1)
        }
}
