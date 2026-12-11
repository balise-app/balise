package app.balise.core.data

import app.balise.core.model.DayDetail
import app.balise.core.model.DaySummary
import app.balise.core.model.Difficulty
import app.balise.core.model.Jump
import app.balise.core.model.LatLon
import app.balise.core.model.LiftSegment
import app.balise.core.model.PisteMatch
import app.balise.core.model.PisteWay
import app.balise.core.model.RunSegment
import app.balise.core.model.Sample
import app.balise.core.model.Segment
import app.balise.core.model.Sport
import app.balise.core.repo.DayRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/** Altitude charts never need more points than this. */
internal const val MAX_ALTITUDE_POINTS = 300

class RoomDayRepository(
    db: BaliseDb,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : DayRepository {
    private val dao = db.dayDao()

    override fun observeDays(): Flow<List<DaySummary>> = dao.observeSummaries().map { rows -> rows.map { it.toSummary() } }

    override fun observeDay(dayId: Long): Flow<DayDetail?> = combine(
        dao.observeSummary(dayId),
        dao.observeSegments(dayId),
        dao.observeJumps(dayId),
        dao.observeAltitude(dayId),
    ) { row, segments, jumps, alt ->
        row?.let {
            DayDetail(
                summary = it.toSummary(),
                segments = segments.map { s -> s.toSegment() },
                jumps = jumps.map { j -> j.toJump() },
                altitude = thin(alt.map { p -> p.timeMs to p.altM }, MAX_ALTITUDE_POINTS),
            )
        }
    }

    override suspend fun startDay(sport: Sport, startMs: Long): Long = dao.insertDay(
        DayEntity(
            dateEpochDay = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate().toEpochDay(),
            startMs = startMs,
            sport = sport,
        ),
    )

    override suspend fun endDay(dayId: Long, endMs: Long) = dao.setEnd(dayId, endMs)

    override suspend fun addSamples(dayId: Long, samples: List<Sample>) = dao.insertSamples(
        samples.map { SampleEntity(0, dayId, it.timeMs, it.lat, it.lon, it.gpsAltM, it.baroAltM, it.speedMps, it.accuracyM, it.isMock) },
    )

    override suspend fun addSegment(dayId: Long, segment: Segment) {
        dao.insertSegment(segment.toEntity(dayId))
    }

    override suspend fun addJump(dayId: Long, jump: Jump) {
        dao.insertJump(
            JumpEntity(0, dayId, jump.timeMs, jump.airtimeS, jump.heightM, jump.position.lat, jump.position.lon, jump.difficulty, jump.baroConfirmed),
        )
    }

    override suspend fun setPowder(dayId: Long, powder: Boolean) = dao.setPowder(dayId, powder)

    override suspend fun setResort(dayId: Long, resortName: String) = dao.setResort(dayId, resortName)

    override suspend fun gpx(dayId: Long): String {
        val day = requireNotNull(dao.summary(dayId)) { "No day $dayId" }.day
        val segments = dao.segments(dayId)
        val samples = dao.samples(dayId)
        return withContext(Dispatchers.Default) { Gpx.write(day, segments, samples) }
    }
}

/** Keeps every n-th point so the result has at most [max] points; the last point is always kept. */
internal fun <T> thin(points: List<T>, max: Int): List<T> {
    if (points.size <= max) return points
    val step = (points.size + max - 2) / (max - 1)
    val kept = points.filterIndexed { i, _ -> i % step == 0 }
    return if (points.lastIndex % step == 0) kept else kept + points.last()
}

internal fun DaySummaryRow.toSummary() = DaySummary(
    dayId = day.id,
    dateEpochDay = day.dateEpochDay,
    resortName = day.resortName,
    sport = day.sport,
    runs = runs,
    verticalM = verticalM,
    distanceDownhillM = distanceDownhillM,
    topSpeedKmh = topSpeedKmh,
    jumps = jumps,
    airtimeTotalS = airtimeTotalS,
    bestAirS = bestAirS,
    onHillMs = if (firstSegmentMs != null && lastSegmentMs != null) lastSegmentMs - firstSegmentMs else 0L,
    powder = day.powder || powderRuns > 0,
)

internal fun Segment.toEntity(dayId: Long): SegmentEntity = when (this) {
    is RunSegment -> SegmentEntity(
        dayId = dayId, type = SegmentEntity.TYPE_RUN,
        startMs = startMs, endMs = endMs, startAltM = startAltM, endAltM = endAltM,
        distanceM = distanceM, topSpeedKmh = topSpeedKmh, avgSpeedKmh = avgSpeedKmh,
        pisteLabel = piste.label, difficulty = piste.difficulty, osmId = piste.way?.osmId,
        pisteName = piste.way?.name, pisteRef = piste.way?.ref, confidence = piste.confidence,
        powderTag = powderTag,
    )
    is LiftSegment -> SegmentEntity(
        dayId = dayId, type = SegmentEntity.TYPE_LIFT,
        startMs = startMs, endMs = endMs, startAltM = startAltM, endAltM = endAltM, liftName = name,
    )
}

internal fun SegmentEntity.toSegment(): Segment = if (type == SegmentEntity.TYPE_LIFT) {
    LiftSegment(startMs, endMs, startAltM, endAltM, liftName)
} else {
    val diff = difficulty ?: Difficulty.OffPiste
    // shortcut: piste geometry is not stored per run; reload it from the piste cache by osmId if a screen needs it.
    val way = osmId?.let { PisteWay(it, pisteName, pisteRef, diff, emptyList()) }
    RunSegment(
        startMs, endMs, startAltM, endAltM, distanceM, topSpeedKmh, avgSpeedKmh,
        PisteMatch(way, diff, pisteLabel ?: "Off-piste", confidence), powderTag,
    )
}

internal fun JumpEntity.toJump() = Jump(timeMs, airtimeS, heightM, LatLon(lat, lon), difficulty, baroConfirmed)
