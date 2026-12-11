package app.balise.ui.run

import android.content.Context
import android.graphics.DashPathEffect
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.balise.core.model.Jump
import app.balise.core.model.LatLon
import app.balise.core.ui.Balise
import app.balise.core.ui.color
import app.balise.ui.day.Fmt
import java.io.File
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay

/** OpenSnowMap piste overlay: transparent PNG tiles drawn over the OSM base map. */
private val OpenSnowMap = XYTileSource("OpenSnowMap", 1, 18, 256, ".png", arrayOf("https://tiles.opensnowmap.org/pistes/"))

/** Handle for the recenter button. */
class RunMapState { internal var recenter: () -> Unit = {}; fun recenter() = recenter.invoke() }

/**
 * osmdroid map with the OSM Mapnik base, the OpenSnowMap piste overlay, the run line in its piste colour
 * (dashed ink when off-piste), Start and End labels and a chip per jump.
 */
@Composable
fun RunMap(track: List<LatLon>, jumps: List<Jump>, difficulty: app.balise.core.model.Difficulty, state: RunMapState, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) { Box(modifier.fillMaxSize().background(Color(0xFFDDE7EE))); return }
    val context = LocalContext.current
    val map = remember { createMap(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, map) {
        val observer = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) map.onResume() else if (e == Lifecycle.Event.ON_PAUSE) map.onPause()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); map.onDetach() }
    }
    AndroidView({ map }, modifier.fillMaxSize(), update = { m ->
        m.overlays.removeAll { it is Polyline || it is Marker }
        val points = track.map { GeoPoint(it.lat, it.lon) }
        val density = m.resources.displayMetrics.density
        if (points.size >= 2) {
            m.overlays.add(line(m, points, android.graphics.Color.WHITE, 12 * density, null))
            val off = difficulty == app.balise.core.model.Difficulty.OffPiste
            m.overlays.add(line(m, points, if (off) Balise.Ink.toArgb() else difficulty.color().toArgb(), 6 * density, if (off) DashPathEffect(floatArrayOf(14 * density, 8 * density), 0f) else null))
            m.overlays.add(label(m, points.first(), "Start", Color.White, Balise.Ink))
            m.overlays.add(label(m, points.last(), "End", Balise.Ink, Color.White))
        }
        jumps.forEach { j -> m.overlays.add(label(m, GeoPoint(j.position.lat, j.position.lon), "${Fmt.twoDecimals(j.airtimeS)} s", Color.White, Balise.Ink)) }
        val frame = { frame(m, points.ifEmpty { jumps.map { GeoPoint(it.position.lat, it.position.lon) } }) }
        state.recenter = frame
        if (m.isLayoutOccurred) frame() else m.addOnFirstLayoutListener { _, _, _, _, _ -> state.recenter() }
        m.invalidate()
    })
}

private fun createMap(context: Context): MapView {
    Configuration.getInstance().apply {
        userAgentValue = context.packageName // OSM tile policy: identify the app
        osmdroidBasePath = File(context.cacheDir, "osmdroid")
        osmdroidTileCache = File(osmdroidBasePath, "tiles")
    }
    return MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        overlays.add(TilesOverlay(MapTileProviderBasic(context, OpenSnowMap), context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
        })
        controller.setZoom(15.0)
    }
}

private fun line(map: MapView, points: List<GeoPoint>, color: Int, width: Float, dash: DashPathEffect?) = Polyline(map).apply {
    setPoints(points)
    outlinePaint.color = color
    outlinePaint.strokeWidth = width
    outlinePaint.strokeCap = Paint.Cap.ROUND
    outlinePaint.pathEffect = dash
    setOnClickListener { _, _, _ -> true }
}

private fun label(map: MapView, at: GeoPoint, text: String, bg: Color, fg: Color) = Marker(map).apply {
    position = at
    textLabelBackgroundColor = bg.toArgb()
    textLabelForegroundColor = fg.toArgb()
    textLabelFontSize = (12 * map.resources.displayMetrics.scaledDensity).toInt()
    setTextIcon(text)
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
    setOnMarkerClickListener { _, _ -> true }
}

private fun frame(map: MapView, points: List<GeoPoint>) {
    when {
        points.size >= 2 -> map.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(points).increaseByScale(1.4f), false)
        points.size == 1 -> { map.controller.setZoom(16.0); map.controller.setCenter(points.first()) }
    }
}
