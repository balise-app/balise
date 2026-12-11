package app.balise.core.detection

import app.balise.core.model.AccelSample
import app.balise.core.model.Difficulty
import app.balise.core.model.LatLon
import app.balise.core.model.PisteMatch
import app.balise.core.model.PisteWay
import app.balise.core.model.RunSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.cos

class JumpTest {
    /** 100 Hz: 1 s standing, a fall of [fallS], a landing spike, 1 s standing. */
    private fun falls(fallS: Double, glitchAtMs: Long? = null): List<FreeFall> {
        val d = JumpDetector()
        val out = ArrayList<FreeFall>()
        var t = 0L
        fun feed(seconds: Double, g: Float) = repeat(Math.round(seconds * 100).toInt()) {
            val mag = if (t == glitchAtMs) 1.0f else g
            d.onAccel(AccelSample(t, mag))?.let(out::add)
            t += 10
        }
        feed(1.0, 1f); feed(fallS, 0.1f); feed(0.1, 2.5f); feed(1.0, 1f)
        return out
    }

    @Test fun findsHalfSecondFall() {
        val f = falls(0.5).single()
        assertEquals(1000L, f.startMs)
        assertEquals(0.5, f.airtimeS, 0.02)
    }

    @Test fun shortGlitchInsideFallDoesNotSplitIt() = assertEquals(0.5, falls(0.5, glitchAtMs = 1250).single().airtimeS, 0.02)
    @Test fun ignoresTooShortFall() = assertTrue(falls(0.1).isEmpty())
    @Test fun ignoresDroppedPhone() = assertTrue(falls(5.0).isEmpty())

    @Test fun heightFromAirtime() = assertEquals(0.471, Jumps.heightFromAirtime(0.62), 0.001)

    @Test fun baroConfirmsMatchingRiseAndDrop() {
        val fall = FreeFall(10_000, 0.64) // ~0.50 m
        val bump = (0..40).map { i -> val t = 8_000L + i * 100; t to if (t in 10_100..10_600) 2000.5 else 2000.0 }
        val flat = (0..40).map { i -> 8_000L + i * 100 to 2000.0 }
        assertTrue(Jumps.baroConfirms(fall, bump))
        assertFalse(Jumps.baroConfirms(fall, flat))
        assertFalse(Jumps.baroConfirms(fall, emptyList()))
    }
}

class PisteMatcherTest {
    private val lat0 = 45.3
    private val lon0 = 6.6
    private fun at(eastM: Double, northM: Double) =
        LatLon(lat0 + northM / 111_195.0, lon0 + eastM / (111_195.0 * cos(Math.toRadians(lat0))))

    private val a = PisteWay(1, "Combe", null, Difficulty.Blue, listOf(at(0.0, 0.0), at(0.0, 1000.0)))
    private val b = PisteWay(2, "Face", "12", Difficulty.Red, listOf(at(100.0, 0.0), at(100.0, 1000.0)))
    private val c = PisteWay(3, null, null, Difficulty.Green, listOf(at(-200.0, 500.0), at(300.0, 500.0)))
    private val matcher = PisteMatcher(listOf(a, b, c))

    @Test fun picksTheRightWayAmongThree() {
        val rnd = Random(5)
        val track = (0..200).map { at(85.0 + rnd.nextGaussian() * 5, 1000.0 - it * 5.0) }
        val m = matcher.match(track)
        assertEquals(b, m.way)
        assertEquals("Piste 12", m.label)
        assertEquals(Difficulty.Red, m.difficulty)
        assertTrue(m.confidence > 0.8)
    }

    @Test fun headingBreaksTieAtCrossing() {
        // Riding east along C where it crosses A: the heading favours C.
        val m = matcher.match((0..20).map { at(-40.0 + it * 4.0, 505.0) })
        assertEquals(c, m.way)
        assertEquals("Piste", m.label)
    }

    @Test fun farAwayIsOffPiste() {
        val m = matcher.match((0..50).map { at(1000.0, it * 10.0) })
        assertNull(m.way)
        assertEquals(Difficulty.OffPiste, m.difficulty)
        assertEquals("Off-piste", m.label)
    }

    @Test fun difficultyAtPoint() {
        assertEquals(Difficulty.Blue, matcher.difficultyAt(at(5.0, 200.0)))
        assertEquals(Difficulty.OffPiste, matcher.difficultyAt(at(50.0, 200.0)))
    }
}

class AntiCheatTest {
    private val onPiste = PisteMatch(PisteWay(1, "A", null, Difficulty.Blue, emptyList()), Difficulty.Blue, "A", 1.0)
    private fun clean() = Track(baro = true).apply { stand(30); lift(); run() }.samples

    @Test fun cleanDayHasNoFlags() = assertEquals(emptySet<CheatFlag>(), AntiCheat.check(clean(), emptyList(), listOf(onPiste)))

    @Test fun flagsMockLocation() {
        val s = clean().toMutableList().also { it[100] = it[100].copy(isMock = true) }
        assertEquals(setOf(CheatFlag.MockLocation), AntiCheat.check(s, emptyList(), listOf(onPiste)))
    }

    @Test fun flagsTeleport() {
        val s = clean().toMutableList().also { it[100] = it[100].copy(lat = it[100].lat + 0.05) }
        assertTrue(CheatFlag.Teleport in AntiCheat.check(s, emptyList(), listOf(onPiste)))
    }

    @Test fun flagsSustainedSpeedAbove130() {
        val s = Track(baro = true).apply { stand(30); leg(10, -5.0, 140 / 3.6, northbound = false); stand(10) }.samples
        assertTrue(CheatFlag.TooFast in AntiCheat.check(s, emptyList(), listOf(onPiste)))
        val spike = clean().toMutableList().also { it[100] = it[100].copy(speedMps = 50f) }
        assertFalse(CheatFlag.TooFast in AntiCheat.check(spike, emptyList(), listOf(onPiste)))
    }

    @Test fun flagsImpossibleVertical() {
        val drop = Track(baro = true).apply { stand(30); leg(10, -80.0, 10.0, northbound = false) }.samples
        assertTrue(CheatFlag.ImpossibleVertical in AntiCheat.check(drop, emptyList(), listOf(onPiste)))
        val huge = RunSegment(0, 1000, 50_000.0, 0.0, 1.0, 1.0, 1.0, onPiste)
        assertTrue(CheatFlag.ImpossibleVertical in AntiCheat.check(clean(), listOf(huge), listOf(onPiste)))
    }

    @Test fun flagsOffResort() {
        val off = PisteMatch(null, Difficulty.OffPiste, "Off-piste", 1.0)
        assertEquals(setOf(CheatFlag.OffResort), AntiCheat.check(clean(), emptyList(), listOf(off, off, onPiste)))
    }
}

class PowderSensorTest {
    private val run = RunSegment(0, 120_000, 2000.0, 1700.0, 2000.0, 50.0, 40.0, PisteMatch(null, Difficulty.OffPiste, "Run", 0.0))

    private fun feed(sensor: PowderSensor, sigmaG: Double, seed: Long) {
        val rnd = Random(seed)
        for (i in 0 until 120 * 50) sensor.onAccel(AccelSample(i * 20L, (1 + rnd.nextGaussian() * sigmaG).toFloat()))
    }

    @Test fun smoothRunIsPowder() = PowderSensor().let { feed(it, 0.02, 1); assertTrue(it.endRun(run)) }
    @Test fun bumpyRunIsNot() = PowderSensor().let { feed(it, 0.3, 2); assertFalse(it.endRun(run)) }
    @Test fun shortRunIsNot() = PowderSensor().let { feed(it, 0.02, 3); assertFalse(it.endRun(run.copy(endMs = 30_000))) }

    @Test fun comparesWithRidersOwnGroomedRuns() {
        val s = PowderSensor()
        repeat(3) { feed(s, 0.1, it.toLong()); assertFalse(s.endRun(run)) }
        feed(s, 0.04, 9) // above the absolute limit, but under half this rider's usual vibration
        assertTrue(s.endRun(run))
    }
}
