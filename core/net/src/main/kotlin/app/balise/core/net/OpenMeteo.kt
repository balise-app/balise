package app.balise.core.net

import app.balise.core.model.LatLon
import app.balise.core.model.SnowDay
import app.balise.core.model.SnowReport
import app.balise.core.repo.ElevationRepository
import app.balise.core.repo.SnowRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime

/** Open-Meteo forecast API (no key). Times come back in the resort's local time (timezone=auto). */
class OpenMeteoSnowRepository(
    private val client: OkHttpClient = baliseHttpClient(),
    private val baseUrl: String = "https://api.open-meteo.com/",
) : SnowRepository {

    override suspend fun report(at: LatLon): SnowReport = withContext(Dispatchers.IO) {
        val url = "${baseUrl}v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", at.lat.toString())
            .addQueryParameter("longitude", at.lon.toString())
            .addQueryParameter("hourly", "snowfall")
            .addQueryParameter("daily", "snowfall_sum")
            .addQueryParameter("current", "temperature_2m,wind_speed_10m,snow_depth")
            .addQueryParameter("past_days", "2")
            .addQueryParameter("forecast_days", "7")
            .addQueryParameter("timezone", "auto")
            .build()
        json.decodeFromString<Forecast>(client.fetch(Request.Builder().url(url).build())).toReport()
    }

    @Serializable
    internal data class Forecast(val elevation: Double, val current: Current, val hourly: Hourly, val daily: Daily)

    @Serializable
    internal data class Current(
        val time: String,
        @SerialName("temperature_2m") val temperature: Double,
        @SerialName("wind_speed_10m") val windKmh: Double,
        @SerialName("snow_depth") val snowDepthM: Double? = null,
    )

    @Serializable
    internal data class Hourly(val time: List<String>, val snowfall: List<Double?>)

    @Serializable
    internal data class Daily(val time: List<String>, @SerialName("snowfall_sum") val snowfallSum: List<Double?>)
}

/** Hourly snowfall is the sum over the preceding hour, so the hour stamped T covers (T-1h, T]. */
internal fun OpenMeteoSnowRepository.Forecast.toReport(): SnowReport {
    val now = LocalDateTime.parse(current.time)
    fun sum(from: LocalDateTime, to: LocalDateTime) = hourly.time.indices.sumOf { i ->
        val t = LocalDateTime.parse(hourly.time[i])
        if (t > from && t <= to) hourly.snowfall[i] ?: 0.0 else 0.0
    }
    val today = now.toLocalDate()
    return SnowReport(
        elevationM = elevation,
        new24hCm = sum(now.minusHours(24), now),
        previous24hCm = sum(now.minusHours(48), now.minusHours(24)),
        baseCm = current.snowDepthM?.let { it * 100 },
        tempC = current.temperature,
        windKmh = current.windKmh,
        forecast = daily.time.indices
            .map { LocalDate.parse(daily.time[it]) to (daily.snowfallSum[it] ?: 0.0) }
            .filter { it.first >= today }
            .map { SnowDay(it.first.toEpochDay(), it.second) },
    )
}

/** Open-Meteo elevation API (90 m DEM), up to [BATCH] points per call. */
class OpenMeteoElevationRepository(
    private val client: OkHttpClient = baliseHttpClient(),
    private val baseUrl: String = "https://api.open-meteo.com/",
) : ElevationRepository {

    override suspend fun elevations(points: List<LatLon>): List<Double> = withContext(Dispatchers.IO) {
        points.chunked(BATCH).flatMap { batch ->
            val url = "${baseUrl}v1/elevation".toHttpUrl().newBuilder()
                .addQueryParameter("latitude", batch.joinToString(",") { it.lat.toString() })
                .addQueryParameter("longitude", batch.joinToString(",") { it.lon.toString() })
                .build()
            val result = json.decodeFromString<Response>(client.fetch(Request.Builder().url(url).build())).elevation
            if (result.size != batch.size) throw IOException("Elevation API returned ${result.size} of ${batch.size} points")
            result
        }
    }

    @Serializable
    internal data class Response(val elevation: List<Double>)

    companion object {
        /** The API documents a limit of 100 coordinates per request. */
        const val BATCH = 100
    }
}
