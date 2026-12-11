package app.balise.core.detection

import app.balise.core.model.AccelSample
import app.balise.core.model.Difficulty
import app.balise.core.model.LatLon
import app.balise.core.model.LiftSegment
import app.balise.core.model.Phase
import app.balise.core.model.PisteMatch
import app.balise.core.model.PisteWay
import app.balise.core.model.RunSegment
import app.balise.core.model.Sample
import app.balise.core.model.Segment
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Public detection API. Signatures are fixed: the recording service codes against them.
 * Bodies are filled by the detection work; each class keeps its own state and is fed in time order.
 */

private fun ms(seconds: Double): Long = (seconds * 1000).toLong()

/** Splits the day into runs and lifts. A slow, steady climb is a lift. */
class SegmentDetector(private val config: DetectionConfig = DetectionConfig()) {
    private class Pt(val t: Long, val lat: Double, val lon: Double, val alt: Double, val speed: Double?)
    private enum class Label { Climb, Descend, Move, Still }

    private val pts = ArrayList<Pt>()
    private var state = Phase.Idle
    private var segStartT = 0L
    private var lastActiveT = 0L
    private var prevEndT = Long.MIN_VALUE
    private var candKind: Phase? = null
    private var candStartT = 0L
    private var candLastT = 0L
    private var usingBaro = false
    private var nowT = 0L

    val phase: Phase
        get() = if (state != Phase.Idle && nowT - lastActiveT > ms(config.idlePhaseS)) Phase.Idle else state

    /** Returns segments that just closed (usually zero or one). */
    fun onSample(sample: Sample): List<Segment> {
        if (pts.isNotEmpty() && sample.timeMs <= pts.last().t) return emptyList()
        // Once a barometer shows up, stay on it: baro and GPS altitudes can differ by tens of metres.
        if (sample.baroAltM != null) usingBaro = true
        val alt = (if (usingBaro) sample.baroAltM else sample.gpsAltM) ?: pts.lastOrNull()?.alt ?: return emptyList()
        val t = sample.timeMs
        nowT = t
        pts += Pt(t, sample.lat, sample.lon, alt, sample.speedMps?.toDouble())

        val label = label(t)
        if (state == Phase.Run && (label == Label.Descend || label == Label.Move)) lastActiveT = t
        if (state == Phase.Lift && label == Label.Climb) lastActiveT = t

        val wanted = when {
            label == Label.Climb && state != Phase.Lift -> Phase.Lift
            label == Label.Descend && state != Phase.Run -> Phase.Run
            else -> null
        }
        if (wanted != null) {
            if (candKind != wanted) { candKind = wanted; candStartT = t }
            candLastT = t
        } else if (candKind != null && t - candLastT > ms(config.candidateGraceS)) {
            candKind = null
        }

        val out = ArrayList<Segment>(1)
        val kind = candKind
        if (kind != null && confirmed(kind, t)) {
            if (state != Phase.Idle) close(t)?.let(out::add)
            open(kind, t)
        } else if (state != Phase.Idle && t - lastActiveT > ms(config.segmentTimeoutS)) {
            close(t)?.let(out::add)
            state = Phase.Idle
        }
        trim(t)
        return out
    }

    /** Closes the open segment at Stop. */
    fun finish(): List<Segment> {
        val out = if (state != Phase.Idle) listOfNotNull(close(nowT)) else emptyList()
        state = Phase.Idle
        candKind = null
        prevEndT = Long.MIN_VALUE
        pts.clear()
        return out
    }

    private fun confirmed(kind: Phase, t: Long): Boolean {
        val span = candLastT - candStartT
        val dAlt = smoothAlt(t) - smoothAlt(candStartT)
        return if (kind == Phase.Lift) span >= ms(config.liftConfirmS) && dAlt >= config.liftConfirmGainM
        else span >= ms(config.runConfirmS) && -dAlt >= config.runConfirmDropM
    }

    /** Ends the open segment at the altitude extreme near its last active moment (top of a lift, bottom of a run). */
    private fun close(t: Long): Segment? {
        val w = ms(config.verticalWindowS)
        val endT = extremeT(max(lastActiveT - w, segStartT), min(lastActiveT + w, t), highest = state == Phase.Lift)
        prevEndT = endT
        return build(state, segStartT, endT)
    }

    /** The trailing windows lag the real change, so look around the candidate start for the true top or bottom. */
    private fun open(kind: Phase, t: Long) {
        val w = ms(config.verticalWindowS)
        segStartT = extremeT(max(candStartT - w, prevEndT), min(candStartT + w, t), highest = kind == Phase.Run)
        state = kind
        lastActiveT = t
        candKind = null
    }

    private fun build(kind: Phase, startT: Long, endT: Long): Segment? {
        val sub = range(startT, endT)
        if (sub.size < 2) return null
        var dist = 0.0
        val speeds = DoubleArray(sub.size)
        for (i in sub.indices) {
            val p = sub[i]
            val step = if (i > 0) haversineM(sub[i - 1].lat, sub[i - 1].lon, p.lat, p.lon) else 0.0
            dist += step
            speeds[i] = p.speed ?: if (i > 0) step / ((p.t - sub[i - 1].t) / 1000.0) else 0.0
        }
        // Median of three kills single-fix speed spikes.
        val top = speeds.indices.maxOf { i -> listOf(speeds[max(i - 1, 0)], speeds[i], speeds[min(i + 1, speeds.lastIndex)]).sorted()[1] }
        val durS = (endT - startT) / 1000.0
        val startAlt = smoothAlt(startT)
        val endAlt = smoothAlt(endT)
        return when (kind) {
            Phase.Run -> if (startAlt - endAlt >= config.minRunVerticalM && durS >= config.minRunDurationS) RunSegment(
                startMs = startT, endMs = endT, startAltM = startAlt, endAltM = endAlt,
                distanceM = dist, topSpeedKmh = top * 3.6, avgSpeedKmh = dist / durS * 3.6,
                piste = PisteMatch(null, Difficulty.OffPiste, "Run", 0.0),
            ) else null
            Phase.Lift -> if (endAlt - startAlt >= config.minLiftVerticalM && durS >= config.minLiftDurationS)
                LiftSegment(startT, endT, startAlt, endAlt, name = null) else null
            else -> null
        }
    }

    private fun label(t: Long): Label {
        val w = ms(config.verticalWindowS)
        val sub = range(t - w, t)
        if (sub.size < 3 || sub.last().t - sub.first().t < w / 2) return Label.Still
        // Least-squares slope of altitude over time: robust to per-fix GPS altitude noise.
        val mt = sub.sumOf { it.t / 1000.0 } / sub.size
        val ma = sub.sumOf { it.alt } / sub.size
        var num = 0.0
        var den = 0.0
        for (p in sub) { val dt = p.t / 1000.0 - mt; num += dt * (p.alt - ma); den += dt * dt }
        val vz = if (den > 0) num / den else 0.0
        val h = horizontalSpeed(t)
        return when {
            vz >= config.climbMinVerticalMps && h <= config.liftMaxSpeedMps -> Label.Climb
            vz <= -config.descentMinVerticalMps -> Label.Descend
            h >= config.movingMinSpeedMps -> Label.Move
            else -> Label.Still
        }
    }

    private fun horizontalSpeed(t: Long): Double {
        val sub = range(t - ms(config.horizontalWindowS), t)
        val reported = sub.mapNotNull { it.speed }
        if (reported.isNotEmpty()) return reported.average()
        if (sub.size < 2) return 0.0
        val a = sub.first()
        val b = sub.last()
        return haversineM(a.lat, a.lon, b.lat, b.lon) / ((b.t - a.t) / 1000.0)
    }

    private fun smoothAlt(t: Long): Double {
        val h = ms(if (usingBaro) config.baroSmoothS else config.gpsSmoothS)
        val sub = range(t - h, t + h)
        return if (sub.isEmpty()) pts.minBy { abs(it.t - t) }.alt else sub.sumOf { it.alt } / sub.size
    }

    private fun extremeT(from: Long, to: Long, highest: Boolean): Long {
        val sub = range(from, to)
        if (sub.isEmpty()) return to
        val sign = if (highest) 1.0 else -1.0
        return sub.maxBy { sign * smoothAlt(it.t) }.t
    }

    private fun firstAtOrAfter(t: Long): Int {
        var lo = 0
        var hi = pts.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (pts[mid].t < t) lo = mid + 1 else hi = mid }
        return lo
    }

    private fun range(from: Long, to: Long): List<Pt> {
        val a = firstAtOrAfter(from)
        val b = firstAtOrAfter(to + 1)
        return if (a >= b) emptyList() else pts.subList(a, b)
    }

    private fun trim(t: Long) {
        val w = ms(config.verticalWindowS)
        val keep = when {
            state != Phase.Idle -> segStartT - w
            candKind != null -> candStartT - 2 * w
            else -> t - 3 * w
        }
        val idx = firstAtOrAfter(keep)
        if (idx > 0) pts.subList(0, idx).clear()
    }
}

data class FreeFall(val startMs: Long, val airtimeS: Double)

/** Accelerometer free fall (near 0 g) for at least [DetectionConfig.minAirtimeS]. */
class JumpDetector(private val config: DetectionConfig = DetectionConfig()) {
    private var fallStart: Long? = null
    private var aboveSince: Long? = null

    fun onAccel(sample: AccelSample): FreeFall? {
        val start = fallStart
        if (sample.magnitudeG < config.freeFallMaxG) {
            if (start == null) fallStart = sample.timeMs
            aboveSince = null
            return null
        }
        if (start == null) return null
        val landing = aboveSince ?: sample.timeMs.also { aboveSince = it }
        if (sample.timeMs - landing < ms(config.fallGlitchS)) return null
        fallStart = null
        aboveSince = null
        val airtime = (landing - start) / 1000.0
        return if (airtime >= config.minAirtimeS && airtime <= config.maxAirtimeS) FreeFall(start, airtime) else null
    }
}

object Jumps {
    /** h = g·t²/8: half the airtime going up, half coming down. */
    fun heightFromAirtime(airtimeS: Double): Double = G * airtimeS * airtimeS / 8

    /** True when the barometric altitude around the jump rose and fell by about the estimated height. */
    fun baroConfirms(fall: FreeFall, baro: List<Pair<Long, Double>>, config: DetectionConfig = DetectionConfig()): Boolean {
        val start = fall.startMs
        val end = start + ms(fall.airtimeS)
        val w = ms(config.baroWindowS)
        // Phone pressure sensors filter internally, so the peak can trail the landing by a few hundred ms.
        val lag = w / 4
        val before = baro.filter { it.first in (start - w) until start }.map { it.second }
        val during = baro.filter { it.first in start..(end + lag) }.map { it.second }
        val after = baro.filter { it.first in (end + lag + 1)..(end + w) }.map { it.second }
        if (before.isEmpty() || during.isEmpty() || after.isEmpty()) return false
        val h = heightFromAirtime(fall.airtimeS)
        val tol = config.baroToleranceM + h / 2
        val peak = during.max()
        val rise = peak - before.average()
        val drop = peak - after.average()
        return rise > 0 && abs(rise - h) <= tol && drop >= rise - tol
    }
}

/** Matches a finished run to the nearest OSM piste, using distance and heading. */
class PisteMatcher(private val pistes: List<PisteWay>, private val config: DetectionConfig = DetectionConfig()) {
    fun match(track: List<LatLon>): PisteMatch {
        if (track.isEmpty()) return offPiste(0.0)
        val step = max(1, track.size / config.pisteMatchSamples)
        val votes = IntArray(pistes.size + 1) // last slot: off-piste
        var total = 0
        for (i in track.indices step step) {
            val p = track[i]
            val proj = LocalProjection(p.lat, p.lon)
            val a = track[max(i - 1, 0)]
            val b = track[min(i + 1, track.lastIndex)]
            val best = nearest(p, proj.x(b.lon) - proj.x(a.lon), proj.y(b.lat) - proj.y(a.lat))
            votes[best ?: pistes.size]++
            total++
        }
        val winner = votes.indices.maxBy { votes[it] }
        val confidence = votes[winner].toDouble() / total
        if (winner == pistes.size) return offPiste(confidence)
        val way = pistes[winner]
        return PisteMatch(way, way.difficulty, label(way), confidence)
    }

    fun difficultyAt(point: LatLon): Difficulty = nearest(point, 0.0, 0.0)?.let { pistes[it].difficulty } ?: Difficulty.OffPiste

    /** Index of the best piste near [p], or null when none is within range. Heading (hx, hy) may be zero. */
    private fun nearest(p: LatLon, hx: Double, hy: Double): Int? {
        val proj = LocalProjection(p.lat, p.lon)
        val hLen = hypot(hx, hy)
        var best: Int? = null
        var bestCost = Double.MAX_VALUE
        pistes.forEachIndexed { idx, way ->
            for (j in 0 until way.points.size - 1) {
                val ax = proj.x(way.points[j].lon); val ay = proj.y(way.points[j].lat)
                val bx = proj.x(way.points[j + 1].lon); val by = proj.y(way.points[j + 1].lat)
                val sx = bx - ax; val sy = by - ay
                val sLen2 = sx * sx + sy * sy
                val u = if (sLen2 > 0) ((-ax * sx - ay * sy) / sLen2).coerceIn(0.0, 1.0) else 0.0
                val d = hypot(ax + u * sx, ay + u * sy)
                if (d > config.pisteMaxDistanceM) continue
                // OSM ways may be drawn either way along the slope, so only the axis counts: |cos|.
                val agreement = if (hLen > 0 && sLen2 > 0) abs(hx * sx + hy * sy) / (hLen * sqrt(sLen2)) else 1.0
                val cost = d * (2 - agreement)
                if (cost < bestCost) { bestCost = cost; best = idx }
            }
        }
        return best
    }

    private fun label(way: PisteWay): String = when {
        !way.ref.isNullOrBlank() -> "Piste ${way.ref}"
        !way.name.isNullOrBlank() -> way.name
        else -> "Piste"
    }

    private fun offPiste(confidence: Double) = PisteMatch(null, Difficulty.OffPiste, "Off-piste", confidence)
}

enum class CheatFlag { MockLocation, TooFast, Teleport, ImpossibleVertical, OffResort }

/** Client-side checks for per-resort boards (no server check: the Spark plan has no functions). */
object AntiCheat {
    fun check(samples: List<Sample>, runs: List<Segment>, matches: List<PisteMatch>, config: DetectionConfig = DetectionConfig()): Set<CheatFlag> {
        val flags = mutableSetOf<CheatFlag>()
        if (samples.any { it.isMock }) flags += CheatFlag.MockLocation

        var fastReported = 0
        var fastDerived = 0
        for (i in samples.indices) {
            val s = samples[i]
            fastReported = if ((s.speedMps ?: 0f) * 3.6 > config.maxSpeedKmh) fastReported + 1 else 0
            if (i == 0) continue
            val prev = samples[i - 1]
            val dtS = (s.timeMs - prev.timeMs) / 1000.0
            if (dtS <= 0) continue
            val d = haversineM(prev.lat, prev.lon, s.lat, s.lon)
            fastDerived = if (dtS >= 1 && d / dtS * 3.6 > config.maxSpeedKmh) fastDerived + 1 else 0
            if (max(fastReported, fastDerived) >= config.tooFastMinSamples) flags += CheatFlag.TooFast
            // Subtract both fixes' accuracy so a bad fix is not a teleport.
            val sure = d - prev.accuracyM - s.accuracyM
            if ((d > config.teleportMaxJumpM && dtS < config.teleportMaxJumpS) || sure / dtS * 3.6 > config.teleportMaxSpeedKmh) {
                flags += CheatFlag.Teleport
            }
        }
        if (fastReported >= config.tooFastMinSamples) flags += CheatFlag.TooFast

        var j = 0
        for (i in samples.indices) {
            val span = ms(config.verticalRateSpanS)
            if (j < i) j = i
            while (j < samples.size && samples[j].timeMs - samples[i].timeMs < span) j++
            if (j >= samples.size) break
            val a = samples[i]
            val b = samples[j]
            // Compare like with like: baro and GPS altitudes have different offsets.
            val dz = when {
                a.baroAltM != null && b.baroAltM != null -> b.baroAltM - a.baroAltM
                a.gpsAltM != null && b.gpsAltM != null -> b.gpsAltM - a.gpsAltM
                else -> continue
            }
            if (abs(dz) / ((b.timeMs - a.timeMs) / 1000.0) > config.maxVerticalRateMps) flags += CheatFlag.ImpossibleVertical
        }
        if (runs.filterIsInstance<RunSegment>().sumOf { max(it.verticalM, 0.0) } > config.maxDayVerticalM) {
            flags += CheatFlag.ImpossibleVertical
        }

        if (matches.isNotEmpty() && matches.count { it.way == null }.toDouble() / matches.size > config.offResortMaxFraction) {
            flags += CheatFlag.OffResort
        }
        return flags
    }
}

/** Experimental: a soft, smooth run (low vibration, slower for the slope) may be powder. */
class PowderSensor(private val config: DetectionConfig = DetectionConfig()) {
    private var last: Float? = null
    private var sumSq = 0.0
    private var n = 0
    /** Vibration of earlier non-powder runs: the rider's own groomed baseline. */
    private val history = ArrayList<Double>()

    fun onAccel(sample: AccelSample) {
        // Sample-to-sample change is a cheap high-pass: it ignores turns and slope, keeps chatter.
        last?.let { val d = (sample.magnitudeG - it).toDouble(); sumSq += d * d; n++ }
        last = sample.magnitudeG
    }

    /** Call at the end of a run; true means "ask the rider". */
    fun endRun(run: Segment): Boolean {
        val rms = if (n > 0) sqrt(sumSq / n) else null
        last = null
        sumSq = 0.0
        n = 0
        if (rms == null || run !is RunSegment) return false
        if ((run.endMs - run.startMs) / 1000.0 < config.powderMinRunS || run.verticalM < config.powderMinVerticalM) return false
        val smooth = if (history.size >= config.powderMinHistory) rms < config.powderRelativeMax * history.sorted()[history.size / 2]
        else rms < config.powderMaxVibrationG
        if (!smooth) history += rms
        return smooth
    }
}
