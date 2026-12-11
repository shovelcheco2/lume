package io.github.shovelcheco2.lume.core.media.people

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

internal object FaceMath {
    fun encode(vector: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        buffer.asFloatBuffer().put(vector)
        return buffer.array()
    }

    fun decode(bytes: ByteArray): FloatArray {
        val out = FloatArray(bytes.size / 4)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out)
        return out
    }

    fun dot(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        for (i in a.indices) sum += a[i] * b[i]
        return sum
    }

    fun normalize(v: FloatArray): FloatArray {
        var sum = 0f
        for (x in v) sum += x * x
        if (sum > 0f) {
            val inv = 1f / sqrt(sum)
            for (i in v.indices) v[i] *= inv
        }
        return v
    }

    fun centroid(vectors: List<FloatArray>): FloatArray? {
        if (vectors.isEmpty()) return null
        val out = FloatArray(vectors[0].size)
        for (v in vectors) for (i in out.indices) out[i] += v[i]
        return normalize(out)
    }
}

/**
 * Similarity transform taking the five detected landmarks onto the standard 112×112 face crop the embedding model
 * was trained on (eyes, nose tip, mouth corners). Least squares over all points, so one badly placed landmark only
 * nudges the crop.
 */
internal object FaceAlign {
    const val SIZE = 112

    val TEMPLATE = floatArrayOf(
        38.2946f, 51.6963f,
        73.5318f, 51.5014f,
        56.0252f, 71.7366f,
        41.5493f, 92.3655f,
        70.7299f, 92.2041f,
    )

    /**
     * Returns `[a, b, tx, c, d, ty]` with `x' = a·x + b·y + tx` and `y' = c·x + d·y + ty`, mapping [points]
     * (x0, y0, x1, y1, ...) onto the matching points of [target]. Null when the points coincide.
     */
    fun similarity(points: FloatArray, target: FloatArray = TEMPLATE): FloatArray? {
        val n = points.size / 2
        if (n < 2 || target.size != points.size) return null
        var sx = 0f; var sy = 0f; var dx = 0f; var dy = 0f
        for (i in 0 until n) {
            sx += points[2 * i]; sy += points[2 * i + 1]
            dx += target[2 * i]; dy += target[2 * i + 1]
        }
        sx /= n; sy /= n; dx /= n; dy /= n
        var a = 0f; var b = 0f; var norm = 0f
        for (i in 0 until n) {
            val px = points[2 * i] - sx
            val py = points[2 * i + 1] - sy
            val qx = target[2 * i] - dx
            val qy = target[2 * i + 1] - dy
            a += px * qx + py * qy
            b += px * qy - py * qx
            norm += px * px + py * py
        }
        if (norm < 1e-6f) return null
        val c = a / norm
        val s = b / norm
        return floatArrayOf(c, -s, dx - (c * sx - s * sy), s, c, dy - (s * sx + c * sy))
    }
}
