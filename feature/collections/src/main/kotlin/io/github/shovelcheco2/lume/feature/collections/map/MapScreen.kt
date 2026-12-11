package io.github.shovelcheco2.lume.feature.collections.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.map.LumeMarkerBorder
import io.github.shovelcheco2.lume.core.map.MapAttribution
import io.github.shovelcheco2.lume.core.map.MapLibreMap
import io.github.shovelcheco2.lume.core.map.MapPinFrame
import io.github.shovelcheco2.lume.core.map.MapStyles
import io.github.shovelcheco2.lume.feature.collections.CollectionsRoutes
import io.github.shovelcheco2.lume.feature.collections.LocalFormats
import io.github.shovelcheco2.lume.feature.collections.PushedTopBar
import io.github.shovelcheco2.lume.feature.collections.R
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import kotlin.math.log2
import kotlin.math.roundToInt
import org.maplibre.android.maps.MapLibreMap as MapController

private val MarkerSize = 62.dp
private val MarkerGap = 6.dp
private const val FIT_MAX_ZOOM = 13.0
private const val RECENTER_MS = 600

@Stable
private class MapCameraState {
    var latitude by mutableDoubleStateOf(0.0)
    var longitude by mutableDoubleStateOf(0.0)
    var zoom by mutableDoubleStateOf(0.0)
    var widthPx by mutableIntStateOf(0)
    var heightPx by mutableIntStateOf(0)

    fun update(position: CameraPosition) {
        position.target?.let {
            latitude = it.latitude
            longitude = it.longitude
        }
        zoom = position.zoom
    }

    fun viewport(density: Float) = MapViewport(latitude, longitude, zoom, widthPx, heightPx, density)
}

@Composable
internal fun CollectionsMapRoute(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val markers by viewModel.markers.collectAsStateWithLifecycle()
    val bounds by viewModel.bounds.collectAsStateWithLifecycle()
    val colors = LumeTheme.colors
    val density = LocalDensity.current
    val camera = remember { MapCameraState() }
    var controller by remember { mutableStateOf<MapController?>(null) }
    val markerPx = with(density) { (MarkerSize + MarkerGap).toPx().toDouble() }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fitPadding = with(density) { (MarkerSize + 24.dp).roundToPx() }
    val empty = bounds?.empty == true

    val idle: (MapController) -> Unit = { map ->
        camera.update(map.cameraPosition)
        viewModel.onCameraIdle(camera.viewport(density.density), markerPx)
    }

    GlassBackdropHost(
        content = { m ->
            BoxWithConstraints(m.fillMaxSize().background(colors.background)) {
                camera.widthPx = constraints.maxWidth
                camera.heightPx = constraints.maxHeight
                val b = bounds
                // The map is created once the points are known, so its first frame already shows them: where the
                // map was left, else every photo.
                if (b != null) {
                    val initial = remember {
                        val saved = viewModel.savedCamera
                        val start = saved?.let { CameraPosition.Builder().target(LatLng(it.latitude, it.longitude)).zoom(it.zoom).build() }
                            ?: if (b.empty) null else fitCamera(b, camera, fitPadding, density.density)
                        start?.also(camera::update)
                    }
                    MapLibreMap(
                        styleUrl = if (colors.isDark) MapStyles.DARK else MapStyles.LIGHT,
                        initialCamera = initial,
                        modifier = Modifier.fillMaxSize(),
                        onReady = {
                            controller = it
                            idle(it)
                        },
                        onCameraMove = { camera.update(it.cameraPosition) },
                        onCameraIdle = idle,
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    markers.forEach { marker ->
                        key(marker.cluster.coverId) {
                            MapThumbnail(marker, camera, density.density) {
                                onNavigate(CollectionsRoutes.detail(viewModel.keyFor(marker.cluster)))
                            }
                        }
                    }
                }
                if (empty) {
                    BasicText(
                        stringResource(R.string.map_empty),
                        style = LumeTheme.typography.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 40.dp)
                            .background(colors.secondaryBackground.copy(alpha = 0.9f), RoundedRectangle(14.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        },
        chrome = {
            Box(Modifier.fillMaxSize()) {
                PushedTopBar(stringResource(R.string.map_title), scrolledPx = { Float.MAX_VALUE }, onBack = onBack) {
                    GlassCapsuleButton(stringResource(R.string.smart_map), onClick = { onNavigate(CollectionsRoutes.PLACES) })
                }
                GlassCircleButton(
                    LumeIcons.Location,
                    stringResource(R.string.map_recenter),
                    onClick = {
                        val map = controller
                        val target = bounds
                        if (map != null && target != null && !target.empty) {
                            val fit = fitCamera(target, camera, fitPadding, density.density)
                            map.animateCamera(CameraUpdateFactory.newCameraPosition(fit), RECENTER_MS)
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = nav + 28.dp),
                )
                MapAttribution(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = nav + 6.dp))
            }
        },
    )
}

private fun fitCamera(b: GeoBounds, camera: MapCameraState, paddingPx: Int, density: Float): CameraPosition {
    val x0 = Mercator.x(b.minLon)
    val x1 = Mercator.x(b.maxLon)
    val y0 = Mercator.y(b.maxLat)
    val y1 = Mercator.y(b.minLat)
    val center = LatLng(Mercator.lat((y0 + y1) / 2), Mercator.lon((x0 + x1) / 2))
    val spanX = (x1 - x0).coerceAtLeast(1e-9)
    val spanY = (y1 - y0).coerceAtLeast(1e-9)
    val fitX = (camera.widthPx - 2.0 * paddingPx).coerceAtLeast(1.0) / (spanX * Mercator.worldPx(0.0, density))
    val fitY = (camera.heightPx - 2.0 * paddingPx).coerceAtLeast(1.0) / (spanY * Mercator.worldPx(0.0, density))
    val zoom = log2(minOf(fitX, fitY)).coerceIn(0.0, FIT_MAX_ZOOM)
    return CameraPosition.Builder().target(center).zoom(zoom).build()
}

@Composable
private fun MapThumbnail(marker: MapMarker, camera: MapCameraState, density: Float, onClick: () -> Unit) {
    val colors = LumeTheme.colors
    val cluster = marker.cluster
    val x = Mercator.x(cluster.longitude)
    val y = Mercator.y(cluster.latitude)
    val description = pluralStringResource(R.plurals.detail_items, cluster.count, LocalFormats.number(cluster.count))
    val halfPx = with(LocalDensity.current) { (MarkerSize / 2).roundToPx() }
    Box(
        Modifier
            .offset {
                val v = camera.viewport(density)
                IntOffset(v.screenX(x).roundToInt() - halfPx, v.screenY(y).roundToInt() - halfPx)
            }
            .size(MarkerSize)
            .semantics {
                role = Role.Button
                contentDescription = listOfNotNull(cluster.city, description).joinToString(", ")
            },
    ) {
        MapPinFrame(Modifier.fillMaxSize(), onClick = onClick) {
            marker.cover?.let { LocalMediaImage.current(it, ContentScale.Crop, Modifier.fillMaxSize()) }
        }
        if (cluster.count > 1) {
            BasicText(
                LocalFormats.number(cluster.count),
                style = LumeTheme.typography.caption1.copy(
                    color = LumeMarkerBorder,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = (-8).dp)
                    .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                    .border(1.5.dp, LumeMarkerBorder, Capsule())
                    .background(colors.tint, Capsule())
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
    }
}
