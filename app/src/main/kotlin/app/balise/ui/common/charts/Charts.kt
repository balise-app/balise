package app.balise.ui.common.charts

import app.balise.ui.day.LocalUnits
import app.balise.ui.day.Fmt
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.balise.core.ui.Balise

/**
 * Builds a polyline through [n] points into [line] and the closed area under it into [area].
 * x and y are pixel coordinates supplied per index.
 */
private inline fun buildPaths(n: Int, bottom: Float, line: Path, area: Path, x: (Int) -> Float, y: (Int) -> Float) {
    for (i in 0 until n) if (i == 0) line.moveTo(x(i), y(i)) else line.lineTo(x(i), y(i))
    if (n == 0) return
    area.addPath(line)
    area.lineTo(x(n - 1), bottom); area.lineTo(x(0), bottom); area.close()
}

/** Speed over the last 30 s: one value per second. Draws left to right once. */
@Composable
fun Sparkline(values: List<Double>, modifier: Modifier = Modifier, color: Color = Color.White.copy(alpha = 0.85f), maxValue: Double = 75.0) {
    val progress by rememberEntrance(800)
    Spacer(
        modifier.semantics { contentDescription = "Speed over the last 30 seconds" }.drawWithCache {
            val w = 3.dp.toPx()
            val line = Path()
            val top = maxOf(maxValue, values.maxOrNull() ?: 0.0)
            val span = (values.size - 1).coerceAtLeast(1)
            buildPaths(values.size, size.height, line, Path(), { it * size.width / span }, { (size.height - w - (values[it] / top) * (size.height - 2 * w)).toFloat() })
            val stroke = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
            // Standing still: a faint centred baseline, not a heavy bar on the floor of the chart.
            val flat = values.distinct().size <= 1
            onDrawBehind {
                clipRect(right = size.width * progress) {
                    if (flat) drawLine(color.copy(alpha = color.alpha * 0.45f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(), StrokeCap.Round)
                    else drawPath(line, color, style = stroke)
                }
            }
        },
    )
}

/**
 * Altitude today: up = lift, down = run. With [live], a pulsing "You" dot marks the last point.
 * [points] are (timeMs, altitudeM) in time order.
 */
@Composable
fun AltitudeChart(points: List<Pair<Long, Double>>, live: Boolean, modifier: Modifier = Modifier, color: Color = Balise.Blue, dotColor: Color = Balise.Red) {
    val progress by rememberEntrance(1600)
    val pulse = rememberPulse()
    Spacer(
        modifier.semantics { contentDescription = "Altitude today: up on lifts, down on runs" }.drawWithCache {
            val line = Path(); val area = Path()
            val pad = 6.dp.toPx()
            val t0 = points.firstOrNull()?.first ?: 0L
            val tSpan = ((points.lastOrNull()?.first ?: 0L) - t0).coerceAtLeast(1L).toFloat()
            val lo = points.minOfOrNull { it.second } ?: 0.0
            val aSpan = ((points.maxOfOrNull { it.second } ?: 0.0) - lo).coerceAtLeast(1.0)
            // leave room on the right for the "You" label while live
            val usable = if (live) size.width * 0.86f else size.width
            val x = { i: Int -> (points[i].first - t0) / tSpan * usable }
            val y = { i: Int -> (size.height - pad - (points[i].second - lo) / aSpan * (size.height - 2 * pad)).toFloat() }
            buildPaths(points.size, size.height, line, area, x, y)
            val end = if (points.isEmpty()) Offset.Zero else Offset(x(points.lastIndex), y(points.lastIndex))
            val grid = Color(0xFFE1E8EF)
            val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
            val stroke = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round)
            val r = 6.dp.toPx()
            onDrawBehind {
                drawLine(grid, Offset(0f, pad), Offset(size.width, pad), 1.dp.toPx(), pathEffect = dash)
                drawLine(grid, Offset(0f, size.height - pad), Offset(size.width, size.height - pad), 1.dp.toPx(), pathEffect = dash)
                clipRect(right = size.width * progress) {
                    drawPath(area, color.copy(alpha = 0.1f))
                    drawPath(line, color, style = stroke)
                }
                if (live && points.isNotEmpty()) {
                    val p = pulse.value
                    if (p > 0f) drawCircle(dotColor.copy(alpha = 0.7f * (1 - p)), r * (1 + 1.8f * p), end)
                    drawCircle(Color.White, r + 2.dp.toPx(), end)
                    drawCircle(dotColor, r, end)
                }
            }
        },
    )
}

/**
 * Speed along a run: [points] are (distanceKm, speedKmh). The top speed gets a dot.
 */
@Composable
fun SpeedChart(points: List<Pair<Double, Double>>, modifier: Modifier = Modifier, color: Color = Balise.Red) {
    val progress by rememberEntrance(1400, delayMs = 300)
    val u = LocalUnits.current
    Spacer(
        modifier.semantics { contentDescription = "Speed along the run, top ${Fmt.speed(points.maxOfOrNull { it.second } ?: 0.0, u)} ${Fmt.speedUnit(u)}" }.drawWithCache {
            val line = Path(); val area = Path()
            val pad = 8.dp.toPx()
            val dMax = (points.lastOrNull()?.first ?: 0.0).coerceAtLeast(0.001)
            val vMax = (points.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
            val x = { i: Int -> (points[i].first / dMax * size.width).toFloat() }
            val y = { i: Int -> (size.height - (points[i].second / vMax) * (size.height - pad)).toFloat() }
            buildPaths(points.size, size.height, line, area, x, y)
            val topI = points.indices.maxByOrNull { points[it].second }
            val top = if (topI == null) Offset.Zero else Offset(x(topI), y(topI))
            val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                clipRect(right = size.width * progress) {
                    drawPath(area, color.copy(alpha = 0.12f))
                    drawPath(line, color, style = stroke)
                }
                if (topI != null && progress >= 1f) {
                    drawCircle(Color.White, 7.dp.toPx(), top)
                    drawCircle(color, 5.dp.toPx(), top)
                }
            }
        },
    )
}
