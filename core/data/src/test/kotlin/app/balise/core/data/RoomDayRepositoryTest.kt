package app.balise.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.balise.core.model.Difficulty
import app.balise.core.model.Jump
import app.balise.core.model.LatLon
import app.balise.core.model.LiftSegment
import app.balise.core.model.PisteMatch
import app.balise.core.model.PisteWay
import app.balise.core.model.RunSegment
import app.balise.core.model.Sample
import app.balise.core.model.Sport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.time.ZoneOffset
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
class RoomDayRepositoryTest {
    private lateinit var db: BaliseDb
    private lateinit var repo: RoomDayRepository

    private val t0 = 1_765_443_600_000L // 2025-12-11T09:00:00Z
    private val piste = PisteWay(42L, "Combe", "12", Difficulty.Red, emptyList())

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), BaliseDb::class.java)
            .allowMainThreadQueries().build()
        repo = RoomDayRepository(db, ZoneOffset.UTC)
    }

    @After fun tearDown() = db.close()

    private suspend fun seedDay(): Long {
        val id = repo.startDay(Sport.Board, t0)
        repo.addSegment(id, LiftSegment(t0, t0 + 300_000, 1500.0, 1900.0, "Télésiège <Grand> & Co"))
        repo.addSegment(id, RunSegment(t0 + 300_000, t0 + 500_000, 1900.0, 1500.0, 2000.0, 62.5, 30.0, PisteMatch(piste, Difficulty.Red, "Piste 12", 0.9)))
        repo.addSegment(id, RunSegment(t0 + 600_000, t0 + 700_000, 1800.0, 1600.0, 900.0, 48.0, 25.0, PisteMatch(null, Difficulty.OffPiste, "Off-piste", 0.0), powderTag = true))
        repo.addJump(id, Jump(t0 + 400_000, 0.6, 0.44, LatLon(45.0, 6.0), Difficulty.Red, true))
        repo.addJump(id, Jump(t0 + 650_000, 0.3, 0.11, LatLon(45.0, 6.0), Difficulty.OffPiste, false))
        // One sample per second, baro on even seconds only.
        repo.addSamples(id, (0..700).map { s ->
            Sample(t0 + s * 1000L, 45.0 + s * 1e-5, 6.0, 1500.0 + s * 0.1, if (s % 2 == 0) 1501.0 + s * 0.1 else null, 5f, 4f, false)
        })
        return id
    }

    @Test fun summaryAggregates() = runTest {
        val id = seedDay()
        val s = repo.observeDays().first().single()
        assertEquals(id, s.dayId)
        assertEquals(Sport.Board, s.sport)
        assertEquals(t0 / 86_400_000L, s.dateEpochDay)
        assertEquals(2, s.runs)
        assertEquals(600.0, s.verticalM, 1e-9)
        assertEquals(2900.0, s.distanceDownhillM, 1e-9)
        assertEquals(62.5, s.topSpeedKmh, 1e-9)
        assertEquals(2, s.jumps)
        assertEquals(0.9, s.airtimeTotalS, 1e-9)
        assertEquals(0.6, s.bestAirS, 1e-9)
        assertEquals(700_000L, s.onHillMs)
        assertTrue("a powder-tagged run makes a powder day", s.powder)
    }

    @Test fun emptyDayHasZeroes() = runTest {
        repo.startDay(Sport.Ski, t0)
        val s = repo.observeDays().first().single()
        assertEquals(0, s.runs)
        assertEquals(0L, s.onHillMs)
        assertEquals(false, s.powder)
    }

    @Test fun observeDayMapsSegmentsAndThinsAltitude() = runTest {
        val id = seedDay()
        repo.setResort(id, "Les Arcs")
        val d = repo.observeDay(id).first()!!
        assertEquals("Les Arcs", d.summary.resortName)
        assertEquals(3, d.segments.size)
        assertEquals("Télésiège <Grand> & Co", (d.segments[0] as LiftSegment).name)
        val run = d.segments[1] as RunSegment
        assertEquals("Piste 12", run.piste.label)
        assertEquals(42L, run.piste.way?.osmId)
        assertEquals(Difficulty.Red, run.piste.difficulty)
        assertNull((d.segments[2] as RunSegment).piste.way)
        assertEquals(2, d.jumps.size)
        assertTrue(d.altitude.size <= MAX_ALTITUDE_POINTS)
        assertEquals(t0 + 700_000, d.altitude.last().first)
        assertEquals(1501.0, d.altitude.first().second, 1e-9) // baro wins over GPS
        assertNull(repo.observeDay(999).first())
    }

    @Test fun oneCollectorSeesSegmentJumpAndPowderChanges() = runTest {
        val id = repo.startDay(Sport.Ski, t0)
        // Real time: Room notifies from its own threads, which virtual time does not wait for.
        val last = withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                repo.observeDays().map { it.single() }.onEach {
                    if (it.runs == 0) {
                        repo.addSegment(id, RunSegment(t0, t0 + 1000, 1800.0, 1700.0, 300.0, 40.0, 20.0, PisteMatch(null, Difficulty.OffPiste, "Off-piste", 0.0)))
                        repo.addJump(id, Jump(t0 + 500, 0.4, 0.2, LatLon(45.0, 6.0), Difficulty.OffPiste, false))
                        repo.setPowder(id, true)
                    }
                }.first { it.runs == 1 && it.jumps == 1 && it.powder }
            }
        }
        assertEquals(100.0, last.verticalM, 1e-9)
    }

    @Test fun thinKeepsLastAndBound() {
        for (n in listOf(0, 1, 299, 300, 301, 599, 600, 601, 25_201)) {
            val out = thin((0 until n).toList(), 300)
            assertTrue("n=$n size=${out.size}", out.size <= 300)
            if (n > 0) assertEquals(n - 1, out.last())
        }
    }

    @Test fun gpxIsValidAndComplete() = runTest {
        val id = seedDay()
        val xml = repo.gpx(id)
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray()))
        val root = doc.documentElement
        assertEquals("gpx", root.localName)
        assertEquals(Gpx.NS, root.namespaceURI)
        assertEquals("1.1", root.getAttribute("version"))
        assertEquals(1, root.getElementsByTagNameNS(Gpx.NS, "trk").length)
        val segs = root.getElementsByTagNameNS(Gpx.NS, "trkseg")
        assertEquals(3, segs.length)
        val names = root.getElementsByTagNameNS(Gpx.BALISE_NS, "name")
        assertEquals(listOf("Télésiège <Grand> & Co", "Piste 12", "Off-piste"), (0 until names.length).map { names.item(it).textContent })
        val firstSeg = segs.item(0) as Element
        val pts = firstSeg.getElementsByTagNameNS(Gpx.NS, "trkpt")
        assertEquals(301, pts.length) // 0..300 s inclusive
        val p0 = pts.item(0) as Element
        assertEquals(45.0, p0.getAttribute("lat").toDouble(), 1e-9)
        assertEquals("1501.0", p0.getElementsByTagNameNS(Gpx.NS, "ele").item(0).textContent)
        assertEquals("2025-12-11T09:00:00Z", p0.getElementsByTagNameNS(Gpx.NS, "time").item(0).textContent)
        val p1 = pts.item(1) as Element // odd second: no baro, GPS altitude
        assertEquals(1500.1, p1.getElementsByTagNameNS(Gpx.NS, "ele").item(0).textContent.toDouble(), 1e-9)
    }
}
