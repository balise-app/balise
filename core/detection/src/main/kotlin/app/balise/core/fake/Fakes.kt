package app.balise.core.fake

import app.balise.core.model.DayDetail
import app.balise.core.model.DaySummary
import app.balise.core.model.Difficulty
import app.balise.core.model.Jump
import app.balise.core.model.LatLon
import app.balise.core.model.LiftSegment
import app.balise.core.model.LiveState
import app.balise.core.model.Phase
import app.balise.core.model.PisteMatch
import app.balise.core.model.RunSegment
import app.balise.core.model.SnowDay
import app.balise.core.model.SnowReport
import app.balise.core.model.Sport

/** The mockup day (design/build.py), for previews, tests and the demo mode. Times are local minutes since midnight. */
object Fakes {
    private const val DAY = 20_433L // 11 Dec 2025 as epoch day; only the weekday label matters in previews
    private fun t(h: Int, m: Int) = DAY * 86_400_000L + (h * 60 + m) * 60_000L
    private val here = LatLon(45.9, 6.9)
    private fun piste(n: String, d: Difficulty) = PisteMatch(null, d, n, 0.9)

    val today = DaySummary(1, DAY, "[RESORT]", Sport.Ski, runs = 6, verticalM = 3840.0, distanceDownhillM = 18_200.0,
        topSpeedKmh = 71.0, jumps = 9, airtimeTotalS = 4.1, bestAirS = 0.94, onHillMs = (3 * 60 + 4) * 60_000L, powder = false)

    private fun run(h: Int, m: Int, min: Int, top: Double, alt: Double, vert: Double, p: PisteMatch) =
        RunSegment(t(h, m), t(h, m + min), alt, alt - vert, vert * 4.1, top, top * 0.5, p)

    private fun lift(h: Int, m: Int, min: Int, name: String) = LiftSegment(t(h, m), t(h, m + min), 1700.0, 2400.0, name)

    val segments = listOf(
        run(9, 12, 4, 48.0, 2300.0, 520.0, piste("Piste 3", Difficulty.Green)), lift(9, 17, 7, "Lift 2"),
        run(9, 31, 5, 64.0, 2400.0, 710.0, piste("Piste 12", Difficulty.Red)), lift(9, 37, 9, "Lift 4"),
        run(10, 2, 4, 71.0, 2400.0, 710.0, piste("Piste 12", Difficulty.Red)), lift(10, 7, 9, "Lift 4"),
        run(10, 40, 6, 52.0, 2380.0, 640.0, PisteMatch(null, Difficulty.OffPiste, "Off-piste, east bowl", 0.7)), lift(10, 47, 11, "Lift 6"),
        run(11, 25, 5, 62.0, 2390.0, 690.0, piste("Piste 21", Difficulty.Black)), lift(11, 31, 11, "Lift 6"),
        run(12, 10, 6, 58.0, 2370.0, 570.0, piste("Piste 8", Difficulty.Blue)),
    )

    /** Each jump lands inside the run of its own colour: red on Piste 12, off-piste in the east bowl, blue on Piste 8. */
    private val jumpSpec = listOf(
        Triple(0.94, Difficulty.OffPiste, t(10, 41)), Triple(0.62, Difficulty.Red, t(9, 33)), Triple(0.55, Difficulty.OffPiste, t(10, 42)),
        Triple(0.48, Difficulty.Red, t(10, 3)), Triple(0.41, Difficulty.OffPiste, t(10, 43)), Triple(0.33, Difficulty.Blue, t(12, 11)),
        Triple(0.29, Difficulty.OffPiste, t(10, 44)), Triple(0.26, Difficulty.Blue, t(12, 12)), Triple(0.22, Difficulty.Blue, t(12, 13)),
    )
    val jumps = jumpSpec.map { (s, d, at) -> Jump(at, s, 9.81 * s * s / 8, here, d, baroConfirmed = true) }

    val altitude: List<Pair<Long, Double>> = (0..44).map { i -> t(9, 0) + i * 5 * 60_000L to if (i % 6 < 3) 1700.0 + i % 6 * 230 else 2400.0 - (i % 6 - 3) * 230 }

    val dayDetail = DayDetail(today, segments, jumps, altitude)

    val live = LiveState(
        phase = Phase.Run, sport = Sport.Ski, startedAtMs = t(9, 0), speedKmh = 52.0,
        recentSpeedsKmh = List(30) { 44.0 + (it * 7 % 11) }, altitudeM = 2340.0, runNumber = 7,
        piste = piste("Piste 12", Difficulty.Red), today = today, altitude = altitude, lastJump = jumps.last(),
    )

    val snow = SnowReport(2100.0, new24hCm = 22.0, previous24hCm = 12.0, baseCm = 140.0, tempC = -6.0, windKmh = 15.0,
        forecast = listOf(4.0, 0.0, 0.0, 12.0, 18.0, 2.0, 0.0).mapIndexed { i, cm -> SnowDay(DAY + i, cm) })
}
