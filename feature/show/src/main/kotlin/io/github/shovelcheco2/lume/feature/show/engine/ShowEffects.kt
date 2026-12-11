package io.github.shovelcheco2.lume.feature.show.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@Composable
fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
fun ShowLifecycle(controller: ShowController, isPlaying: Boolean) {
    KeepScreenOn(isPlaying)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val playing by rememberUpdatedState(isPlaying)
    DisposableEffect(controller, lifecycle) {
        var resume = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    resume = playing
                    controller.pause()
                }
                Lifecycle.Event.ON_START -> if (resume) {
                    resume = false
                    controller.play()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}
