package app.balise.core.detection

import app.balise.core.model.AccelSample
import app.balise.core.model.Difficulty
import app.balise.core.model.LatLon
import app.balise.core.model.Phase
import app.balise.core.model.PisteMatch
import app.balise.core.model.PisteWay
import app.balise.core.model.Sample
import app.balise.core.model.Segment

/**
 * Public detection API. Signatures are fixed: the recording service codes against them.
 * Bodies are filled by the detection work; each class keeps its own state and is fed in time order.
 */

/** Splits the day into runs and lifts. A slow, steady climb is a lift. */
class SegmentDetector(private val config: DetectionConfig = DetectionConfig()) {
    val phase: Phase get() = TODO()
    /** Returns segments that just closed (usually zero or one). */
    fun onSample(sample: Sample): List<Segment> = TODO()
    /** Closes the open segment at Stop. */
    fun finish(): List<Segment> = TODO()
}

data class FreeFall(val startMs: Long, val airtimeS: Double)

/** Accelerometer free fall (near 0 g) for at least [DetectionConfig.minAirtimeS]. */
class JumpDetector(private val config: DetectionConfig = DetectionConfig()) {
    fun onAccel(sample: AccelSample): FreeFall? = TODO()
}

object Jumps {
    /** h = g·t²/8: half the airtime going up, half coming down. */
    fun heightFromAirtime(airtimeS: Double): Double = TODO()
    /** True when the barometric altitude around the jump rose and fell by about the estimated height. */
    fun baroConfirms(fall: FreeFall, baro: List<Pair<Long, Double>>, config: DetectionConfig = DetectionConfig()): Boolean = TODO()
}

/** Matches a finished run to the nearest OSM piste, using distance and heading. */
class PisteMatcher(private val pistes: List<PisteWay>, private val config: DetectionConfig = DetectionConfig()) {
    fun match(track: List<LatLon>): PisteMatch = TODO()
    fun difficultyAt(point: LatLon): Difficulty = TODO()
}

enum class CheatFlag { MockLocation, TooFast, Teleport, ImpossibleVertical, OffResort }

/** Client-side checks for per-resort boards (no server check: the Spark plan has no functions). */
object AntiCheat {
    fun check(samples: List<Sample>, runs: List<Segment>, matches: List<PisteMatch>, config: DetectionConfig = DetectionConfig()): Set<CheatFlag> = TODO()
}

/** Experimental: a soft, smooth run (low vibration, slower for the slope) may be powder. */
class PowderSensor(private val config: DetectionConfig = DetectionConfig()) {
    fun onAccel(sample: AccelSample): Unit = TODO()
    /** Call at the end of a run; true means "ask the rider". */
    fun endRun(run: Segment): Boolean = TODO()
}
