/*
 * Adapted from AndroidLiquidGlass by Kyant (https://github.com/Kyant0/AndroidLiquidGlass),
 * licensed under the Apache License, Version 2.0. See NOTICE at the repository root.
 * Changes: springs come from LumeMotion, press/move/release can be driven by other gesture code,
 * and the shader falls back to a flat glow when RuntimeShader is unavailable.
 */
package io.github.shovelcheco2.lume.core.designsystem.glass.internal

import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.fastCoerceIn
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val GLOW_SHADER = """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}"""

internal class InteractiveHighlight(
    private val animationScope: CoroutineScope,
    private val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
) {
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero
    val pressProgress: Float get() = pressProgressAnimation.value
    val offset: Offset get() = positionAnimation.value - startPosition

    private val shader: RuntimeShader? = runCatching { RuntimeShader(GLOW_SHADER) }.getOrNull()

    val modifier: Modifier = Modifier.drawWithContent {
        val progress = pressProgressAnimation.value
        if (progress > 0f) {
            val s = shader
            if (s != null) {
                drawRect(Color.White.copy(0.08f * progress), blendMode = BlendMode.Plus)
                val p = position(size, positionAnimation.value)
                s.setFloatUniform("size", size.width, size.height)
                s.setColorUniform("color", Color.White.copy(0.15f * progress).toArgb())
                s.setFloatUniform("radius", size.minDimension * 1.5f)
                s.setFloatUniform("position", p.x.fastCoerceIn(0f, size.width), p.y.fastCoerceIn(0f, size.height))
                drawRect(ShaderBrush(s), blendMode = BlendMode.Plus)
            } else {
                drawRect(Color.White.copy(0.25f * progress), blendMode = BlendMode.Plus)
            }
        }
        drawContent()
    }

    val gestureModifier: Modifier = Modifier.pointerInput(this) {
        inspectDragGestures(
            onDragStart = { down -> press(down.position) },
            onDragEnd = { release() },
            onDragCancel = { release() },
        ) { change, _ -> move(change.position) }
    }

    fun press(at: Offset) {
        startPosition = at
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, LumeMotion.snappy()) }
            launch { positionAnimation.snapTo(at) }
        }
    }

    fun move(to: Offset) {
        animationScope.launch { positionAnimation.snapTo(to) }
    }

    fun release() {
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(0f, LumeMotion.smooth()) }
            launch { positionAnimation.animateTo(startPosition, LumeMotion.bouncy()) }
        }
    }
}
