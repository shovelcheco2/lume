/*
 * Adapted from AndroidLiquidGlass by Kyant (https://github.com/Kyant0/AndroidLiquidGlass),
 * licensed under the Apache License, Version 2.0. See NOTICE at the repository root.
 * Changes: springs come from LumeMotion and the gesture handling lives in the caller, which drives
 * press/release/updateValue so taps and drags can share one pointer handler.
 */
package io.github.shovelcheco2.lume.core.designsystem.glass.internal

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.util.VelocityTracker
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

internal class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    initialValue: Float,
    private val valueRange: ClosedFloatingPointRange<Float>,
    private val initialScale: Float,
    private val pressedScale: Float,
) {
    private val valueAnimation = Animatable(initialValue, 0.001f)
    private val velocityAnimation = Animatable(0f, 0.05f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()

    val value: Float get() = valueAnimation.value
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    fun press() {
        velocityTracker.resetTracking()
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, LumeMotion.snappy()) }
            launch { scaleXAnimation.animateTo(pressedScale, LumeMotion.bouncy()) }
            launch { scaleYAnimation.animateTo(pressedScale, LumeMotion.bouncy()) }
        }
    }

    fun release() {
        animationScope.launch {
            withFrameNanos { }
            if (value != targetValue) {
                val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - valueAnimation.targetValue) < threshold }
                    .first()
            }
            launch { pressProgressAnimation.animateTo(0f, LumeMotion.smooth()) }
            launch { scaleXAnimation.animateTo(initialScale, LumeMotion.bouncy()) }
            launch { scaleYAnimation.animateTo(initialScale, LumeMotion.bouncy()) }
        }
    }

    fun updateValue(value: Float) {
        val target = value.coerceIn(valueRange)
        animationScope.launch {
            valueAnimation.animateTo(target, LumeMotion.snappy()) { updateVelocity() }
        }
    }

    fun animateToValue(value: Float, withPress: Boolean = true) {
        animationScope.launch {
            mutatorMutex.mutate {
                if (withPress) press()
                launch { valueAnimation.animateTo(value.coerceIn(valueRange), LumeMotion.snappy()) }
                if (velocity != 0f) launch { velocityAnimation.animateTo(0f, LumeMotion.bouncy()) }
                if (withPress) release()
            }
        }
    }

    fun snapTo(value: Float) {
        animationScope.launch { valueAnimation.snapTo(value.coerceIn(valueRange)) }
    }

    private fun updateVelocity() {
        velocityTracker.addPosition(SystemClock.uptimeMillis(), Offset(value, 0f))
        val target = velocityTracker.calculateVelocity().x / (valueRange.endInclusive - valueRange.start)
        animationScope.launch { velocityAnimation.animateTo(target, LumeMotion.bouncy()) }
    }
}
