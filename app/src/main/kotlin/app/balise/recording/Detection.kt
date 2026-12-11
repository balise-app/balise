package app.balise.recording

import app.balise.core.detection.DetectionConfig
import app.balise.core.detection.FreeFall
import app.balise.core.detection.JumpDetector
import app.balise.core.detection.Jumps
import app.balise.core.detection.PisteMatcher
import app.balise.core.detection.PowderSensor
import app.balise.core.detection.SegmentDetector
import app.balise.core.model.AccelSample
import app.balise.core.model.Difficulty
import app.balise.core.model.LatLon
import app.balise.core.model.Phase
import app.balise.core.model.PisteMatch
import app.balise.core.model.PisteWay
import app.balise.core.model.Sample
import app.balise.core.model.Segment

/** The detectors one recording day needs. A seam so engine tests can script detection; [RealDetection] is the app's. */
interface Detection {
    val phase: Phase
    fun onSample(sample: Sample): List<Segment>
    fun finish(): List<Segment>
    /** Feeds both the jump detector and the powder sensor. */
    fun onAccel(sample: AccelSample): FreeFall?
    fun endRun(run: Segment): Boolean
    fun matcher(pistes: List<PisteWay>): Matcher
    fun jumpHeight(airtimeS: Double): Double
    fun baroConfirms(fall: FreeFall, baro: List<Pair<Long, Double>>): Boolean
}

interface Matcher {
    fun match(track: List<LatLon>): PisteMatch
    fun difficultyAt(point: LatLon): Difficulty
}

class RealDetection(private val config: DetectionConfig = DetectionConfig()) : Detection {
    private val segments = SegmentDetector(config)
    private val jumps = JumpDetector(config)
    private val powder = PowderSensor(config)

    override val phase: Phase get() = segments.phase
    override fun onSample(sample: Sample) = segments.onSample(sample)
    override fun finish() = segments.finish()
    override fun onAccel(sample: AccelSample): FreeFall? {
        powder.onAccel(sample)
        return jumps.onAccel(sample)
    }
    override fun endRun(run: Segment) = powder.endRun(run)
    override fun matcher(pistes: List<PisteWay>): Matcher {
        val m = PisteMatcher(pistes, config)
        return object : Matcher {
            override fun match(track: List<LatLon>) = m.match(track)
            override fun difficultyAt(point: LatLon) = m.difficultyAt(point)
        }
    }
    override fun jumpHeight(airtimeS: Double) = Jumps.heightFromAirtime(airtimeS)
    override fun baroConfirms(fall: FreeFall, baro: List<Pair<Long, Double>>) = Jumps.baroConfirms(fall, baro, config)
}
