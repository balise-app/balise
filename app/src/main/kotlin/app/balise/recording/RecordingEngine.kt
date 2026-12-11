package app.balise.recording

import app.balise.core.detection.haversineM
import app.balise.core.detection.FreeFall
import app.balise.core.model.AccelSample
import app.balise.core.model.Difficulty
import app.balise.core.model.Jump
import app.balise.core.model.LatLon
import app.balise.core.model.LiveState
import app.balise.core.model.Phase
import app.balise.core.model.PisteMatch
import app.balise.core.model.RunSegment
import app.balise.core.model.Sample
import app.balise.core.model.Segment
import app.balise.core.model.Sport
import app.balise.core.repo.DayRepository
import app.balise.core.repo.ElevationRepository
import app.balise.core.repo.PisteRepository
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Far enough in the past that "now - NEVER" exceeds every interval without overflowing. */
private const val NEVER = Long.MIN_VALUE / 2

private val OFF_PISTE = PisteMatch(way = null, difficulty = Difficulty.OffPiste, label = "Off-piste", confidence = 0.0)

/**
 * Turns the sensor streams of one day into runs, lifts and jumps, saves them, and publishes [state].
 * One instance per process; [record] is called once per day by the service, which owns its lifetime.
 * No Android types: the service adapts sensors to [Sample] / [AccelSample] flows.
 */
class RecordingEngine(
    private val days: DayRepository,
    private val pistes: PisteRepository,
    private val elevation: ElevationRepository,
    private val newDetection: () -> Detection = { RealDetection() },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(LiveState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    /** True once any fix of the current day came from a mock provider. LiveState has no field for it yet. */
    private val _mockDetected = MutableStateFlow(false)
    val mockDetected: StateFlow<Boolean> = _mockDetected.asStateFlow()

    @Volatile private var stopSignal: Channel<Unit>? = null
    val isRecording: Boolean get() = stopSignal != null

    /** Ends the running [record] after the events already queued. No-op when not recording. */
    fun stop() {
        stopSignal?.trySend(Unit)
    }

    /**
     * Records one day until [stop] or until the caller is cancelled. Either way the open segment is closed,
     * pending samples are saved and the day is ended before this returns.
     */
    suspend fun record(
        sport: Sport,
        hasBarometer: Boolean,
        samples: Flow<Sample>,
        accel: Flow<AccelSample>,
    ) {
        val stop = Channel<Unit>(Channel.CONFLATED)
        synchronized(this) {
            check(stopSignal == null) { "Already recording" }
            stopSignal = stop
        }
        try {
            coroutineScope {
                val day = Day(this, sport, hasBarometer)
                day.begin()
                try {
                    merge(samples.map(Event::Fix), accel.map(Event::Accel), stop.receiveAsFlow().map { Event.Stop })
                        .takeWhile { it != Event.Stop }
                        .collect { event ->
                            when (event) {
                                is Event.Fix -> day.onSample(event.sample)
                                is Event.Accel -> day.onAccel(event.sample)
                                Event.Stop -> Unit
                            }
                        }
                } finally {
                    withContext(NonCancellable) { day.end() }
                }
                coroutineContext.cancelChildren()
            }
        } finally {
            stopSignal = null
        }
    }

    private sealed interface Event {
        data class Fix(val sample: Sample) : Event
        data class Accel(val sample: AccelSample) : Event
        data object Stop : Event
    }

    /** State of one day. Only the event collector touches it, except the fields marked @Volatile / concurrent. */
    private inner class Day(
        private val scope: CoroutineScope,
        private val sport: Sport,
        private val hasBarometer: Boolean,
    ) {
        private val detection = newDetection()
        private var dayId = 0L

        private val batch = ArrayList<Sample>()
        /** Fixes since the last closed segment: the track of the open run or lift. */
        private val openTrack = ArrayList<Sample>()
        /** Last minute of fixes, for jump position and barometer checks. */
        private val recent = ArrayDeque<Sample>()
        private val pendingFalls = ArrayList<FreeFall>()
        private val speeds = ArrayDeque<Double>()
        private var lastSpeedMs = NEVER
        private var lastMatchMs = NEVER
        private var livePiste: PisteMatch? = null
        private var closedRuns = 0

        @Volatile private var matcher: Matcher? = null
        @Volatile private var pisteCenter: LatLon? = null
        @Volatile private var pisteLoading = false
        private var nextPisteTryMs = Long.MIN_VALUE

        private val dem = ConcurrentHashMap<Pair<Long, Long>, Double>()
        private val demWanted = LinkedHashSet<Pair<Long, Long>>()
        @Volatile private var demLoading = false
        private var lastDemFetchMs = NEVER

        suspend fun begin() {
            val startMs = clock()
            _mockDetected.value = false
            _state.value = LiveState(phase = Phase.Idle, sport = sport, startedAtMs = startMs, hasBarometer = hasBarometer)
            dayId = days.startDay(sport, startMs)
            scope.launch {
                days.observeDay(dayId).collect { detail ->
                    if (detail != null) _state.update { it.copy(today = detail.summary, altitude = detail.altitude) }
                }
            }
        }

        suspend fun onSample(raw: Sample) {
            if (raw.isMock) _mockDetected.value = true
            val s = if (hasBarometer) raw else snapToDem(raw)

            batch += s
            if (s.timeMs - batch.first().timeMs >= RecordingConfig.SAMPLE_BATCH_MS) flush()
            openTrack += s
            recent += s
            while (s.timeMs - recent.first().timeMs > RecordingConfig.RECENT_WINDOW_MS) recent.removeFirst()

            loadPistesIfNeeded(s)
            for (segment in detection.onSample(s)) save(segment)
            settleJumps(s.timeMs)

            // Some fixes carry no speed (and emulator fixes never do): derive it from the last two positions.
            val prev = recent.getOrNull(recent.size - 2)
            val speedKmh = s.speedMps?.let { it * 3.6 }
                ?: if (prev != null && s.timeMs > prev.timeMs) haversineM(prev.lat, prev.lon, s.lat, s.lon) / ((s.timeMs - prev.timeMs) / 1000.0) * 3.6 else 0.0
            if (s.timeMs - lastSpeedMs >= RecordingConfig.SPEED_BUCKET_MS) {
                lastSpeedMs = s.timeMs
                speeds += speedKmh
                if (speeds.size > RecordingConfig.SPEED_HISTORY) speeds.removeFirst()
            }

            val phase = detection.phase
            if (phase == Phase.Run && s.timeMs - lastMatchMs >= RecordingConfig.LIVE_MATCH_MS) {
                lastMatchMs = s.timeMs
                livePiste = matchTrack(openTrack)
            }
            _state.update {
                it.copy(
                    phase = phase,
                    speedKmh = speedKmh,
                    recentSpeedsKmh = speeds.toList(),
                    altitudeM = s.baroAltM ?: s.gpsAltM,
                    runNumber = closedRuns + if (phase == Phase.Run) 1 else 0,
                    piste = if (phase == Phase.Run) livePiste else null,
                    liftRemainingM = null, // shortcut: no lift data (top station altitude) yet, add when OSM aerialways are cached
                )
            }
        }

        fun onAccel(sample: AccelSample) {
            detection.onAccel(sample)?.let { pendingFalls += it }
        }

        suspend fun end() {
            for (segment in detection.finish()) save(segment)
            settleJumps(Long.MAX_VALUE)
            flush()
            days.endDay(dayId, clock())
            _state.update { it.copy(phase = Phase.Stopped, speedKmh = 0.0, piste = null) }
        }

        private suspend fun flush() {
            if (batch.isEmpty()) return
            days.addSamples(dayId, batch.toList())
            batch.clear()
        }

        private suspend fun save(segment: Segment) {
            val saved = if (segment is RunSegment) {
                closedRuns++
                // Resets the powder sensor per run. Its "ask the rider" verdict is dropped: powderTag is the rider's own
                // tag, and the model has no field for a sensor suggestion yet.
                detection.endRun(segment)
                val track = openTrack.filter { it.timeMs in segment.startMs..segment.endMs }
                segment.copy(piste = matchTrack(track))
            } else {
                segment
            }
            days.addSegment(dayId, saved)
            openTrack.removeAll { it.timeMs <= segment.endMs }
            livePiste = null
            lastMatchMs = NEVER
        }

        private fun matchTrack(track: List<Sample>): PisteMatch =
            matcher?.match(track.map { LatLon(it.lat, it.lon) }) ?: OFF_PISTE

        /** Judges free falls once the barometer has had time to see the landing. */
        private suspend fun settleJumps(nowMs: Long) {
            val ready = pendingFalls.filter { nowMs - it.startMs >= RecordingConfig.JUMP_SETTLE_MS }
            if (ready.isEmpty()) return
            pendingFalls.removeAll(ready)
            val baro = recent.mapNotNull { s -> s.baroAltM?.let { s.timeMs to it } }
            for (fall in ready) {
                val at = recent.lastOrNull { it.timeMs <= fall.startMs } ?: recent.firstOrNull() ?: continue
                val position = LatLon(at.lat, at.lon)
                val jump = Jump(
                    timeMs = fall.startMs,
                    airtimeS = fall.airtimeS,
                    heightM = detection.jumpHeight(fall.airtimeS),
                    position = position,
                    difficulty = matcher?.difficultyAt(position) ?: Difficulty.OffPiste,
                    baroConfirmed = hasBarometer && detection.baroConfirms(fall, baro),
                )
                days.addJump(dayId, jump)
                _state.update { it.copy(lastJump = jump) }
            }
        }

        /** Fetches pistes around the first fix, then again after moving [RecordingConfig.PISTE_REFRESH_M]. */
        private fun loadPistesIfNeeded(s: Sample) {
            val here = LatLon(s.lat, s.lon)
            val center = pisteCenter
            if (pisteLoading || s.timeMs < nextPisteTryMs) return
            if (center != null && distanceM(center, here) <= RecordingConfig.PISTE_REFRESH_M) return
            pisteLoading = true
            nextPisteTryMs = s.timeMs + RecordingConfig.NETWORK_RETRY_MS
            scope.launch {
                try {
                    matcher = detection.matcher(pistes.pistesNear(here))
                    if (center == null) pistes.resortNear(here)?.let { days.setResort(dayId, it) }
                    pisteCenter = here
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Offline or Overpass down: keep the old pistes (or none: off-piste) and retry later.
                } finally {
                    pisteLoading = false
                }
            }
        }

        /**
         * No barometer: replace GPS altitude with the DEM height of the cell (AGENTS.md). Cells are fetched in
         * batches in the background; until a cell arrives its fixes keep the GPS altitude.
         */
        private fun snapToDem(s: Sample): Sample {
            val key = (s.lat / RecordingConfig.DEM_CELL_DEG).roundToLong() to (s.lon / RecordingConfig.DEM_CELL_DEG).roundToLong()
            dem[key]?.let { return s.copy(gpsAltM = it) }
            if (demWanted.size < RecordingConfig.DEM_BATCH_MAX) demWanted += key
            if (!demLoading && demWanted.isNotEmpty() && s.timeMs - lastDemFetchMs >= RecordingConfig.DEM_BATCH_MS) {
                val keys = demWanted.toList()
                demWanted.clear()
                demLoading = true
                lastDemFetchMs = s.timeMs
                scope.launch {
                    try {
                        val points = keys.map { LatLon(it.first * RecordingConfig.DEM_CELL_DEG, it.second * RecordingConfig.DEM_CELL_DEG) }
                        elevation.elevations(points).forEachIndexed { i, h -> dem[keys[i]] = h }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Offline: these cells are asked for again the next time a fix lands in them.
                    } finally {
                        demLoading = false
                    }
                }
            }
            return s
        }
    }
}

/** Great-circle distance (haversine), metres. */
internal fun distanceM(a: LatLon, b: LatLon): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lon - a.lon)
    val h = sin(dLat / 2).let { it * it } +
        cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).let { it * it }
    return 2 * r * asin(sqrt(h))
}
