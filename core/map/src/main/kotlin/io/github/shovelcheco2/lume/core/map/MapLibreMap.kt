package io.github.shovelcheco2.lume.core.map

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.maps.MapLibreMap as MapController

object MapStyles {
    const val LIGHT = "https://tiles.openfreemap.org/styles/liberty"
    const val DARK = "https://tiles.openfreemap.org/styles/dark"
}

@Composable
fun MapLibreMap(
    styleUrl: String,
    modifier: Modifier = Modifier,
    initialCamera: CameraPosition? = null,
    interactive: Boolean = true,
    onReady: (MapController) -> Unit = {},
    onCameraMove: (MapController) -> Unit = {},
    onCameraIdle: (MapController) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ready by rememberUpdatedState(onReady)
    val move by rememberUpdatedState(onCameraMove)
    val idle by rememberUpdatedState(onCameraIdle)
    val holder = remember { MapHolder() }
    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        // A TextureView keeps the map inside Compose's drawing, so the glass chrome can blur it and screen
        // transitions slide it like any other content.
        val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
        initialCamera?.let(options::camera)
        MapView(context, options).apply {
            onCreate(null)
            getMapAsync { map ->
                holder.map = map
                map.uiSettings.apply {
                    isRotateGesturesEnabled = false
                    isTiltGesturesEnabled = false
                    isCompassEnabled = false
                    isLogoEnabled = false
                    isAttributionEnabled = false
                    if (!interactive) setAllGesturesEnabled(false)
                }
                map.addOnCameraMoveListener { move(map) }
                map.addOnCameraIdleListener { idle(map) }
                holder.applyStyle { ready(map) }
            }
        }
    }
    holder.wantedStyle = styleUrl
    holder.applyStyle()

    DisposableEffect(lifecycle, mapView) {
        val tracker = LifecycleTracker(mapView)
        val observer = LifecycleEventObserver { _, event -> tracker.on(event) }
        val memory = object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = mapView.onLowMemory()

            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) mapView.onLowMemory()
            }
        }
        val app: Context = context.applicationContext
        lifecycle.addObserver(observer)
        app.registerComponentCallbacks(memory)
        onDispose {
            app.unregisterComponentCallbacks(memory)
            lifecycle.removeObserver(observer)
            tracker.destroy()
            holder.map = null
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private class MapHolder {
    var map: MapController? = null
    var wantedStyle: String? = null
    private var loadedStyle: String? = null
    private var firstLoad: (() -> Unit)? = null

    fun applyStyle(onFirstLoad: (() -> Unit)? = null) {
        if (onFirstLoad != null) firstLoad = onFirstLoad
        val map = map ?: return
        val url = wantedStyle ?: return
        if (url == loadedStyle) return
        loadedStyle = url
        map.setStyle(Style.Builder().fromUri(url)) {
            firstLoad?.invoke()
            firstLoad = null
        }
    }
}

/** Forwards lifecycle events once each and in order, so a disposal mid-way still tears the view down cleanly. */
private class LifecycleTracker(private val view: MapView) {
    private var started = false
    private var resumed = false
    private var destroyed = false

    fun on(event: Lifecycle.Event) {
        if (destroyed) return
        when (event) {
            Lifecycle.Event.ON_START -> if (!started) { view.onStart(); started = true }
            Lifecycle.Event.ON_RESUME -> if (started && !resumed) { view.onResume(); resumed = true }
            Lifecycle.Event.ON_PAUSE -> if (resumed) { view.onPause(); resumed = false }
            Lifecycle.Event.ON_STOP -> { on(Lifecycle.Event.ON_PAUSE); if (started) { view.onStop(); started = false } }
            Lifecycle.Event.ON_DESTROY -> destroy()
            else -> Unit
        }
    }

    fun destroy() {
        if (destroyed) return
        on(Lifecycle.Event.ON_STOP)
        view.onDestroy()
        destroyed = true
    }
}
