package app.balise.ui.crew

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.balise.BuildConfig
import app.balise.core.model.LatLon
import app.balise.core.ui.Balise
import app.balise.core.ui.Manrope
import app.balise.ui.snow.rememberReducedMotion
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.TilesOverlay

/** One pin on the crew map. [id] is a uid, or [ME] for this phone. */
data class MapPin(val id: String, val label: String, val name: String, val colorArgb: Long, val position: LatLon, val info: String)

const val ME = "me"

/** osmdroid map with OSM tiles and the OpenSnowMap piste overlay; pins are Compose views on top. A sketch in previews. */
@Composable
fun FriendsMap(pins: List<MapPin>, selectedId: String?, onPin: (String) -> Unit, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) SketchMap(pins, selectedId, onPin, modifier) else OsmMap(pins, selectedId, onPin, modifier)
}

@Composable
private fun OsmMap(pins: List<MapPin>, selectedId: String?, onPin: (String) -> Unit, modifier: Modifier) {
    val moved = remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val centred = remember { booleanArrayOf(false) }
    Box(modifier) {
        val mapHolder = remember { arrayOfNulls<MapView>(1) }
        AndroidView(
            factory = { ctx ->
                Configuration.getInstance().userAgentValue = BuildConfig.APPLICATION_ID
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    val pistes = MapTileProviderBasic(ctx, XYTileSource("OpenSnowMap", 1, 18, 256, ".png", arrayOf("https://tiles.opensnowmap.org/pistes/")))
                    overlays.add(TilesOverlay(pistes, ctx).apply { loadingBackgroundColor = android.graphics.Color.TRANSPARENT; loadingLineColor = android.graphics.Color.TRANSPARENT })
                    controller.setZoom(14.5)
                    addMapListener(object : MapListener {
                        override fun onScroll(event: ScrollEvent?): Boolean { moved.intValue++; return false }
                        override fun onZoom(event: ZoomEvent?): Boolean { moved.intValue++; return false }
                    })
                    addOnFirstLayoutListener { _, _, _, _, _ -> moved.intValue++ }
                    mapHolder[0] = this
                }
            },
            update = { map ->
                val first = pins.firstOrNull { it.id == ME } ?: pins.firstOrNull()
                if (!centred[0] && first != null) {
                    centred[0] = true
                    map.controller.setCenter(GeoPoint(first.position.lat, first.position.lon))
                }
            },
            modifier = Modifier.matchParentSize(),
        )
        DisposableEffect(lifecycle) {
            val obs = LifecycleEventObserver { _, e ->
                when (e) {
                    Lifecycle.Event.ON_RESUME -> mapHolder[0]?.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapHolder[0]?.onPause()
                    else -> Unit
                }
            }
            lifecycle.addObserver(obs)
            onDispose { lifecycle.removeObserver(obs); mapHolder[0]?.onDetach() }
        }
        Pins(pins, selectedId, onPin, moved) { p, _, _ ->
            val map = mapHolder[0] ?: return@Pins null
            val pt = map.projection.toPixels(GeoPoint(p.lat, p.lon), null)
            IntOffset(pt.x, pt.y)
        }
        Text("© OpenStreetMap", Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp),
            fontFamily = Manrope, fontSize = 9.sp, color = Balise.Muted)
    }
}

/** Preview stand-in: piste sketch from the mockup, pins spread over their bounding box. */
@Composable
private fun SketchMap(pins: List<MapPin>, selectedId: String?, onPin: (String) -> Unit, modifier: Modifier) {
    Box(modifier.background(Color(0xFFDDE7EE)).drawBehind {
        val sx = size.width / 358f
        val sy = size.height / 170f
        fun stroke(c: Color, a: Float, w: Float = 5f, dash: Boolean = false, build: Path.() -> Unit) = drawPath(
            Path().apply(build), c.copy(alpha = a),
            style = Stroke(w * density, cap = StrokeCap.Round, pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(5 * density, 5 * density)) else null),
        )
        stroke(Balise.Green, .5f) { moveTo(30 * sx, 0f); cubicTo(50 * sx, 60 * sy, 20 * sx, 120 * sy, 60 * sx, 170 * sy) }
        stroke(Balise.Red, .5f) { moveTo(160 * sx, 0f); cubicTo(190 * sx, 40 * sy, 140 * sx, 90 * sy, 180 * sx, 130 * sy); cubicTo(220 * sx, 170 * sy, 170 * sx, 160 * sy, 190 * sx, 170 * sy) }
        stroke(Balise.Black, .35f) { moveTo(310 * sx, 0f); cubicTo(290 * sx, 60 * sy, 320 * sx, 120 * sy, 290 * sx, 170 * sy) }
        stroke(Balise.Lift, 1f, 2f, dash = true) { moveTo(245 * sx, 0f); lineTo(120 * sx, 170 * sy) }
    }) {
        val lats = pins.map { it.position.lat }
        val lons = pins.map { it.position.lon }
        Pins(pins, selectedId, onPin, null) { p, w, h ->
            fun f(v: Double, lo: Double?, hi: Double?) = if (lo == null || hi == null || hi - lo < 1e-9) 0.5 else (v - lo) / (hi - lo)
            IntOffset((w * (0.15 + 0.7 * f(p.lon, lons.minOrNull(), lons.maxOrNull()))).toInt(), (h * (0.8 - 0.6 * f(p.lat, lats.minOrNull(), lats.maxOrNull()))).toInt())
        }
    }
}

/** Pins centred on their projected point. Placement reads [moved], so map pans re-place pins without recomposing. */
@Composable
private fun BoxScope.Pins(pins: List<MapPin>, selectedId: String?, onPin: (String) -> Unit, moved: State<Int>?, project: (LatLon, Int, Int) -> IntOffset?) {
    val reduced = rememberReducedMotion()
    val pulse = if (reduced) null else rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "p")
    pins.forEachIndexed { i, pin ->
        val color = Color(pin.colorArgb)
        val shape = RoundedCornerShape(22.dp)
        Box(
            Modifier
                .layout { m, c ->
                    val pl = m.measure(c.copy(minWidth = 0, minHeight = 0))
                    layout(pl.width, pl.height) {
                        moved?.value
                        val at = project(pin.position, c.maxWidth, c.maxHeight) ?: return@layout
                        pl.place(at.x - pl.width / 2, at.y - pl.height / 2)
                    }
                }
                .widthIn(min = 44.dp).height(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (pulse != null) Box(
                Modifier.matchParentSize().graphicsLayer {
                    val p = (pulse.value + i * 0.25f) % 1f // the mockup staggers pins by 0.5 s of a 2 s pulse
                    scaleX = 1f + 1.8f * p; scaleY = scaleX; alpha = 0.7f * (1f - p)
                }.border(2.dp, color, shape),
            )
            Box(
                Modifier.matchParentSize().shadow(4.dp, shape).background(color, shape)
                    .border(3.dp, if (pin.id == selectedId) Balise.LiftBright else Color.White, shape)
                    .clickable(role = Role.Button) { onPin(pin.id) }
                    .semantics { contentDescription = pin.info },
            )
            Text(pin.label, Modifier.padding(horizontal = 10.dp), color = Color.White, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}
