package app.balise.core.detection

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal const val EARTH_RADIUS_M = 6_371_000.0
internal const val G = 9.81

internal fun haversineM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).let { it * it } +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).let { it * it }
    return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

/** Equirectangular projection around a reference latitude: metres east (x) and north (y). Fine at resort scale. */
internal class LocalProjection(private val lat0: Double, private val lon0: Double) {
    private val kx = Math.toRadians(1.0) * EARTH_RADIUS_M * cos(Math.toRadians(lat0))
    private val ky = Math.toRadians(1.0) * EARTH_RADIUS_M
    fun x(lon: Double) = (lon - lon0) * kx
    fun y(lat: Double) = (lat - lat0) * ky
}
