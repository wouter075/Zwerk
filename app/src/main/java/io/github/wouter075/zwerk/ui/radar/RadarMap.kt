package io.github.wouter075.zwerk.ui.radar

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.wouter075.zwerk.domain.GeoPoint
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.geometry.LatLngQuad
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.ImageSource
import org.maplibre.geojson.Point

private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/positron"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"
private const val RADAR_SOURCE = "zwerk-radar"
private const val RADAR_LAYER = "zwerk-radar-layer"
private const val ME_SOURCE = "zwerk-me"
private const val ME_LAYER = "zwerk-me-layer"

/**
 * Kaart (MapLibre + OpenFreeMap/OpenStreetMap) met het radarbeeld en de eigen locatie.
 */
@Composable
fun RadarMap(
    renderer: RadarOverlayRenderer?,
    levels: ByteArray?,
    marker: GeoPoint?,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mapView = remember { MapView(context) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    MapLifecycle(mapView)

    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.cameraPosition = CameraPosition.Builder().target(LatLng(52.2, 5.4)).zoom(6.2).build()
            m.setMinZoomPreference(5.0)
            m.setMaxZoomPreference(11.0)
            m.setLatLngBoundsForCameraTarget(
                LatLngBounds.Builder().include(LatLng(49.0, 1.0)).include(LatLng(55.5, 10.0)).build(),
            )
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            map = m
        }
    }

    LaunchedEffect(map, darkTheme) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setStyle(Style.Builder().fromUri(if (darkTheme) STYLE_DARK else STYLE_LIGHT)) {
            MapStyleTuning.useDutchNames(it)
            if (darkTheme) MapStyleTuning.tuneDark(it)
            style = it
        }
    }

    val bitmap: Bitmap? = remember(renderer) { renderer?.createBitmap() }

    LaunchedEffect(style, renderer, levels) {
        val s = style ?: return@LaunchedEffect
        if (renderer == null || bitmap == null) return@LaunchedEffect
        if (levels == null) {
            bitmap.eraseColor(0)
        } else {
            renderer.render(levels, bitmap)
        }
        val source = s.getSourceAs<ImageSource>(RADAR_SOURCE)
        if (source == null) {
            val quad = LatLngQuad(
                LatLng(renderer.north, renderer.west),
                LatLng(renderer.north, renderer.east),
                LatLng(renderer.south, renderer.east),
                LatLng(renderer.south, renderer.west),
            )
            s.addSource(ImageSource(RADAR_SOURCE, quad, bitmap))
            val layer = RasterLayer(RADAR_LAYER, RADAR_SOURCE).withProperties(
                PropertyFactory.rasterOpacity(0.9f),
                PropertyFactory.rasterFadeDuration(0f),
            )
            // Onder de plaatsnamen leggen, zodat die leesbaar blijven.
            val firstLabel = s.layers.firstOrNull { it is SymbolLayer }?.id
            if (firstLabel != null) s.addLayerBelow(layer, firstLabel) else s.addLayer(layer)
        } else {
            source.setImage(bitmap)
        }
    }

    LaunchedEffect(style, marker) {
        val s = style ?: return@LaunchedEffect
        val point = marker?.let { Point.fromLngLat(it.lon, it.lat) }
        val source = s.getSourceAs<GeoJsonSource>(ME_SOURCE)
        when {
            point == null -> {
                s.removeLayer(ME_LAYER)
                s.removeSource(ME_SOURCE)
            }
            source == null -> {
                s.addSource(GeoJsonSource(ME_SOURCE, point))
                s.addLayer(
                    CircleLayer(ME_LAYER, ME_SOURCE).withProperties(
                        PropertyFactory.circleRadius(7f),
                        PropertyFactory.circleColor("#1E5AA8"),
                        PropertyFactory.circleStrokeColor("#FFFFFF"),
                        PropertyFactory.circleStrokeWidth(2.5f),
                    ),
                )
            }
            else -> source.setGeoJson(point)
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/** Stuurt de lifecycle-events van het scherm door naar de MapView. */
@Composable
private fun MapLifecycle(mapView: MapView) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        var created = false
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> { mapView.onCreate(null); created = true }
                Lifecycle.Event.ON_START -> { mapView.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> { mapView.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> { mapView.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> { mapView.onStop(); started = false }
                Lifecycle.Event.ON_DESTROY -> { mapView.onDestroy(); created = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            if (created) mapView.onDestroy()
        }
    }
}
