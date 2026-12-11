package app.balise.core.detection

import app.balise.core.model.LiftSegment
import app.balise.core.model.Phase
import app.balise.core.model.RunSegment
import app.balise.core.model.Sample
import app.balise.core.model.Segment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Builds a synthetic 1 Hz track leg by leg. Lifts go north, runs come back south. */
internal class Track(private val baro: Boolean, private val gpsNoiseM: Double = 0.0, seed: Long = 1) {
    val samples = ArrayList<Sample>()
    private val rnd = Random(seed)
    private var t = 0L
    private var lat = 45.3
    private val lon = 6.6
    private var alt = 1500.0

    fun leg(seconds: Int, vzMps: Double, hMps: Double, northbound: Boolean) = apply {
        repeat(seconds) {
            t += 1000
            alt += vzMps
            lat += (if (northbound) hMps else -hMps) / 111_195.0
            val reported = if (hMps == 0.0) rnd.nextDouble() * 0.4 else hMps
            samples += Sample(
                timeMs = t, lat = lat, lon = lon,
                gpsAltM = alt + rnd.nextGaussian() * gpsNoiseM,
                baroAltM = if (baro) alt + rnd.nextGaussian() * 0.2 else null,
                speedMps = reported.toFloat(), accuracyM = 5f, isMock = false,
            )
        }
    }

    fun lift(seconds: Int = 300, vz: Double = 1.5) = leg(seconds, vz, 4.0, northbound = true)
    fun run(seconds: Int = 225, vz: Double = -2.0) = leg(seconds, vz, 10.0, northbound = false)
    fun stand(seconds: Int) = leg(seconds, 0.0, 0.0, northbound = true)
}

internal fun detect(samples: List<Sample>, detector: SegmentDetector = SegmentDetector()): List<Segment> =
    samples.flatMap(detector::onSample) + detector.finish()

private fun kinds(segments: List<Segment>) = segments.map { if (it is LiftSegment) "L" else "R" }

class SegmentDetectorTest {
    private fun laps(track: Track) = track.apply {
        stand(60)
        repeat(3) { lift(); stand(30); run(); stand(60) }
    }

    private fun assertLaps(segments: List<Segment>, tolM: Double) {
        assertEquals(segments.toString(), listOf("L", "R", "L", "R", "L", "R"), kinds(segments))
        segments.filterIsInstance<LiftSegment>().forEach { assertEquals(450.0, it.verticalM, tolM) }
        segments.filterIsInstance<RunSegment>().forEach { assertEquals(450.0, it.verticalM, tolM) }
    }

    @Test fun threeLapsWithBarometer() {
        val segments = detect(laps(Track(baro = true, gpsNoiseM = 8.0)).samples)
        assertLaps(segments, tolM = 15.0)
        segments.filterIsInstance<RunSegment>().forEach {
            assertEquals(2250.0, it.distanceM, 250.0)
            assertEquals(36.0, it.topSpeedKmh, 1.0)
            assertTrue(it.avgSpeedKmh.toString(), it.avgSpeedKmh in 25.0..37.0)
            assertEquals("Run", it.piste.label)
        }
    }

    @Test fun noisyGpsWithoutBarometerStillSplits() {
        assertLaps(detect(laps(Track(baro = false, gpsNoiseM = 8.0, seed = 7)).samples), tolM = 30.0)
    }

    @Test fun smallRiseInsideRunDoesNotSplit() {
        val track = Track(baro = true).apply {
            stand(60); lift(); stand(20)
            run(100); leg(30, 0.5, 5.0, northbound = false); run(125)
            stand(60)
        }
        val segments = detect(track.samples)
        assertEquals(segments.toString(), listOf("L", "R"), kinds(segments))
    }

    @Test fun liftQueueStopCreatesNoSegments() {
        val detector = SegmentDetector()
        val track = Track(baro = false, gpsNoiseM = 5.0, seed = 3).apply { stand(60); lift(); stand(10); run() }
        val first = track.samples.flatMap(detector::onSample)
        val queueStart = track.samples.size
        track.stand(300) // queue at the bottom
        val duringQueue = track.samples.drop(queueStart).flatMap(detector::onSample)
        assertEquals(Phase.Idle, detector.phase)
        val tail = track.samples.size
        track.lift(); track.stand(20); track.run()
        val segments = first + duringQueue + track.samples.drop(tail).flatMap(detector::onSample) + detector.finish()
        assertEquals(segments.toString(), listOf("L", "R", "L", "R"), kinds(segments))
    }
}
