package app.balise.core.repo

import app.balise.core.model.DayDetail
import app.balise.core.model.DaySummary
import app.balise.core.model.Jump
import app.balise.core.model.LatLon
import app.balise.core.model.LiveState
import app.balise.core.model.PisteWay
import app.balise.core.model.Sample
import app.balise.core.model.Segment
import app.balise.core.model.Settings
import app.balise.core.model.SnowReport
import app.balise.core.model.Sport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Days on this phone (Room). Raw tracks never leave the device. */
interface DayRepository {
    fun observeDays(): Flow<List<DaySummary>>
    fun observeDay(dayId: Long): Flow<DayDetail?>
    suspend fun startDay(sport: Sport, startMs: Long): Long
    suspend fun endDay(dayId: Long, endMs: Long)
    suspend fun addSamples(dayId: Long, samples: List<Sample>)
    suspend fun addSegment(dayId: Long, segment: Segment)
    suspend fun addJump(dayId: Long, jump: Jump)
    suspend fun setPowder(dayId: Long, powder: Boolean)
    suspend fun setResort(dayId: Long, resortName: String)
    suspend fun gpx(dayId: Long): String
}

/** Open-Meteo snowfall, forecast and weather. */
interface SnowRepository {
    suspend fun report(at: LatLon): SnowReport
}

/** OSM pistes from Overpass, cached per resort area so matching works offline. */
interface PisteRepository {
    suspend fun pistesNear(at: LatLon, radiusKm: Double = 8.0): List<PisteWay>
    /** Resort name from OSM (landuse=winter_sports), if any. */
    suspend fun resortNear(at: LatLon): String?
    fun cachedAreas(): Flow<List<String>>
}

/** DEM altitude for phones without a barometer (Open-Meteo elevation API). */
interface ElevationRepository {
    suspend fun elevations(points: List<LatLon>): List<Double>
}

interface SettingsRepository {
    val settings: StateFlow<Settings>
    suspend fun update(change: (Settings) -> Settings)
}

/** The recording service's public face. */
interface Recorder {
    val state: StateFlow<LiveState>
    fun start(sport: Sport)
    fun stop()
}
