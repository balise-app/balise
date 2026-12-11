package app.balise.recording

import app.balise.core.detection.FreeFall
import app.balise.core.model.AccelSample
import app.balise.core.model.DayDetail
import app.balise.core.model.DaySummary
import app.balise.core.model.Difficulty
import app.balise.core.model.Jump
import app.balise.core.model.LatLon
import app.balise.core.model.Phase
import app.balise.core.model.PisteMatch
import app.balise.core.model.PisteWay
import app.balise.core.model.RunSegment
import app.balise.core.model.Sample
import app.balise.core.model.Segment
import app.balise.core.model.Sport
import app.balise.core.repo.DayRepository
import app.balise.core.repo.ElevationRepository
import app.balise.core.repo.PisteRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingEngineTest {

    private val piste = PisteWay(1, "Piste 12", "12", Difficulty.Red, listOf(LatLon(45.0, 6.0)))
    private val days = FakeDays()
    private val pistes = object : PisteRepository {
        override suspend fun pistesNear(at: LatLon, radiusKm: Double) = listOf(piste)
        override suspend fun resortNear(at: LatLon) = "Test Resort"
        override fun cachedAreas(): Flow<List<String>> = emptyFlow()
    }
    private val elevation = object : ElevationRepository {
        override suspend fun elevations(points: List<LatLon>) = points.map { 2000.0 }
    }
    private val detection = ScriptedDetection()
    private val engine = RecordingEngine(days, pistes, elevation, newDetection = { detection }, clock = { 1_000L })
    private val fixes = Channel<Sample>(Channel.UNLIMITED)
    private val accel = Channel<AccelSample>(Channel.UNLIMITED)

    private fun sample(t: Long, mock: Boolean = false) =
        Sample(t * 1000, 45.0, 6.0, gpsAltM = 1800.0, baroAltM = null, speedMps = 10f, accuracyM = 5f, isMock = mock)

    private fun TestScope.startRecording(hasBarometer: Boolean = true) = launch {
        engine.record(Sport.Ski, hasBarometer, fixes.receiveAsFlow(), accel.receiveAsFlow())
    }.also { runCurrent() }

    @Test
    fun closedRunIsSavedWithItsPiste() = runTest {
        val job = startRecording()
        assertEquals(listOf(Sport.Ski), days.started)
        detection.phase = Phase.Run
        fixes.send(sample(0))
        runCurrent() // pistes load in the background
        detection.closeAt[20_000L] = RunSegment(0, 20_000, 1800.0, 1700.0, 500.0, 50.0, 30.0, piste = OFF)
        for (t in 1L..20L) fixes.send(sample(t))
        runCurrent()

        val run = days.segments.single() as RunSegment
        assertEquals("Piste 12", run.piste.label)
        detection.phase = Phase.Lift
        fixes.send(sample(21))
        runCurrent()
        assertEquals(1, engine.state.value.runNumber)
        assertEquals(null, engine.state.value.piste)
        assertEquals(listOf("Test Resort"), days.resorts)
        engine.stop()
        job.join()
    }

    @Test
    fun stopEndsDayAndSavesEverything() = runTest {
        val job = startRecording()
        for (t in 0L..3L) fixes.send(sample(t))
        runCurrent()
        engine.stop()
        job.join()

        assertEquals(listOf(1_000L), days.ended)
        assertEquals(4, days.samples.size)
        assertTrue(detection.finished)
        assertEquals(Phase.Stopped, engine.state.value.phase)
        assertFalse(engine.isRecording)
    }

    @Test
    fun cancelledRecordingStillEndsTheDay() = runTest {
        val job = startRecording()
        for (t in 0L..2L) fixes.send(sample(t))
        runCurrent()
        job.cancel()
        job.join()
        assertEquals(listOf(1_000L), days.ended)
        assertEquals(3, days.samples.size)
    }

    @Test
    fun mockFixFlagsTheDay() = runTest {
        val job = startRecording()
        fixes.send(sample(0))
        runCurrent()
        assertFalse(engine.mockDetected.value)
        fixes.send(sample(1, mock = true))
        runCurrent()
        assertTrue(engine.mockDetected.value)
        engine.stop()
        job.join()
    }

    @Test
    fun speedHistoryKeepsLast30Seconds() = runTest {
        val job = startRecording()
        for (t in 0L until 45L) fixes.send(sample(t))
        runCurrent()
        assertEquals(30, engine.state.value.recentSpeedsKmh.size)
        assertEquals(36.0, engine.state.value.speedKmh, 0.01)
        engine.stop()
        job.join()
    }

    @Test
    fun noBarometerSnapsAltitudeToDem() = runTest {
        val job = startRecording(hasBarometer = false)
        fixes.send(sample(0))
        runCurrent() // DEM batch for this cell arrives
        fixes.send(sample(1))
        runCurrent()
        assertEquals(2000.0, engine.state.value.altitudeM!!, 0.0)
        assertFalse(engine.state.value.hasBarometer)
        engine.stop()
        job.join()
    }

    @Test
    fun freeFallBecomesJumpAfterSettling() = runTest {
        val job = startRecording()
        fixes.send(sample(0))
        runCurrent()
        detection.fall = FreeFall(startMs = 500, airtimeS = 0.5)
        accel.send(AccelSample(500, 0.05f))
        for (t in 1L..6L) fixes.send(sample(t))
        runCurrent()
        val jump = days.jumps.single()
        assertEquals(Difficulty.Red, jump.difficulty)
        assertEquals(engine.state.value.lastJump, jump)
        engine.stop()
        job.join()
    }

    private companion object {
        val OFF = PisteMatch(null, Difficulty.OffPiste, "Off-piste", 0.0)
    }
}

/** Detection driven by the test: phase is set directly, segments close at chosen sample times. */
private class ScriptedDetection : Detection {
    override var phase = Phase.Idle
    val closeAt = mutableMapOf<Long, Segment>()
    var fall: FreeFall? = null
    var finished = false

    override fun onSample(sample: Sample) = listOfNotNull(closeAt.remove(sample.timeMs))
    override fun finish(): List<Segment> = emptyList<Segment>().also { finished = true }
    override fun onAccel(sample: AccelSample) = fall.also { fall = null }
    override fun endRun(run: Segment) = false
    override fun matcher(pistes: List<PisteWay>) = object : Matcher {
        override fun match(track: List<LatLon>) = PisteMatch(pistes.first(), pistes.first().difficulty, pistes.first().name!!, 0.9)
        override fun difficultyAt(point: LatLon) = pistes.first().difficulty
    }
    override fun jumpHeight(airtimeS: Double) = 9.81 * airtimeS * airtimeS / 8
    override fun baroConfirms(fall: FreeFall, baro: List<Pair<Long, Double>>) = false
}

private class FakeDays : DayRepository {
    val started = mutableListOf<Sport>()
    val ended = mutableListOf<Long>()
    val samples = mutableListOf<Sample>()
    val segments = mutableListOf<Segment>()
    val jumps = mutableListOf<Jump>()
    val resorts = mutableListOf<String>()

    override fun observeDays(): Flow<List<DaySummary>> = emptyFlow()
    override fun observeDay(dayId: Long): Flow<DayDetail?> = flowOf(null)
    override suspend fun startDay(sport: Sport, startMs: Long) = 7L.also { started += sport }
    override suspend fun endDay(dayId: Long, endMs: Long) { ended += endMs }
    override suspend fun addSamples(dayId: Long, samples: List<Sample>) { this.samples += samples }
    override suspend fun addSegment(dayId: Long, segment: Segment) { segments += segment }
    override suspend fun addJump(dayId: Long, jump: Jump) { jumps += jump }
    override suspend fun setPowder(dayId: Long, powder: Boolean) = Unit
    override suspend fun setResort(dayId: Long, resortName: String) { resorts += resortName }
    override suspend fun gpx(dayId: Long) = ""
}
