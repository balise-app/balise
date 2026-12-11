package app.balise.core.net

import app.balise.core.model.Difficulty
import app.balise.core.model.LatLon
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class NetTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer()
    private val client = baliseHttpClient()

    @Before fun start() = server.start()
    @After fun stop() = runCatching { server.shutdown() }.let { }

    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private fun ok(body: String) = MockResponse().setBody(body).setHeader("Content-Type", "application/json")

    @Test fun snowAggregatesWindows() = runTest {
        server.enqueue(ok(fixture("forecast.json")))
        val r = OpenMeteoSnowRepository(client, server.url("/").toString()).report(LatLon(45.92, 6.87))

        val req = server.takeRequest()
        val url = req.requestUrl!!
        assertEquals("/v1/forecast", url.encodedPath)
        assertEquals("snowfall", url.queryParameter("hourly"))
        assertEquals("snowfall_sum", url.queryParameter("daily"))
        assertEquals("temperature_2m,wind_speed_10m,snow_depth", url.queryParameter("current"))
        assertEquals("2", url.queryParameter("past_days"))
        assertEquals("7", url.queryParameter("forecast_days"))
        assertEquals("auto", url.queryParameter("timezone"))
        assertEquals(USER_AGENT, req.getHeader("User-Agent"))

        // (12-10T13:00, 12-11T13:00] = 3 + 4; (12-09T13:00, 12-10T13:00] = 1 + 2.
        assertEquals(7.0, r.new24hCm, 1e-9)
        assertEquals(3.0, r.previous24hCm, 1e-9)
        assertEquals(17.0, r.baseCm!!, 1e-9)
        assertEquals(1034.0, r.elevationM, 1e-9)
        assertEquals(-3.5, r.tempC, 1e-9)
        assertEquals(12.4, r.windKmh, 1e-9)
        assertEquals(7, r.forecast.size)
        assertEquals(LocalDate.of(2026, 12, 11).toEpochDay(), r.forecast.first().dateEpochDay)
        assertEquals(13.0, r.forecast.first().snowCm, 1e-9)
        assertEquals(0.0, r.forecast[3].snowCm, 1e-9) // null in the API reads as no snow
    }

    @Test fun elevationBatchesBy100() = runTest {
        val points = (0 until 250).map { LatLon(45.0 + it * 1e-3, 6.0) }
        val dispatcherBodies = listOf(100, 100, 50).mapIndexed { batch, n ->
            (0 until n).joinToString(",", "{\"elevation\":[", "]}") { (batch * 100 + it).toDouble().toString() }
        }
        dispatcherBodies.forEach { server.enqueue(ok(it)) }

        val out = OpenMeteoElevationRepository(client, server.url("/").toString()).elevations(points)

        assertEquals((0 until 250).map { it.toDouble() }, out)
        assertEquals(3, server.requestCount)
        val first = server.takeRequest().requestUrl!!
        assertEquals("/v1/elevation", first.encodedPath)
        assertEquals(100, first.queryParameter("latitude")!!.split(",").size)
        server.takeRequest()
        assertEquals(50, server.takeRequest().requestUrl!!.queryParameter("longitude")!!.split(",").size)
    }

    @Test fun elevationEmptyMakesNoCall() = runTest {
        assertEquals(emptyList<Double>(), OpenMeteoElevationRepository(client, server.url("/").toString()).elevations(emptyList()))
        assertEquals(0, server.requestCount)
    }

    @Test fun difficultyMapping() {
        assertEquals(Difficulty.Green, difficultyOf(mapOf("piste:difficulty" to "easy")))
        assertEquals(Difficulty.Red, difficultyOf(mapOf("piste:difficulty" to "advanced")))
        assertEquals(Difficulty.Black, difficultyOf(mapOf("piste:difficulty" to "extreme")))
        assertEquals(Difficulty.Black, difficultyOf(mapOf("piste:difficulty" to "easy", "colour" to "Black")))
        assertEquals(Difficulty.Blue, difficultyOf(emptyMap()))
    }

    @Test fun overpassMapsCachesAndFallsBackOffline() = runTest {
        var clock = 1_000_000L
        val repo = OverpassPisteRepository(tmp.root, client, server.url("/api/interpreter").toString(), now = { clock })
        val at = LatLon(45.5726, 6.8077)
        server.enqueue(ok(fixture("pistes.json")))

        val pistes = repo.pistesNear(at)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        val body = java.net.URLDecoder.decode(req.body.readUtf8(), "UTF-8")
        assertTrue(body, body.contains("""way["piste:type"="downhill"](around:16000,45.6,6.8)"""))
        assertTrue(body.contains("out tags geom"))

        assertEquals(listOf(101L, 102L, 103L), pistes.map { it.osmId }) // 104 has a single point
        val red = pistes[0]
        assertEquals("Aiguille Rouge", red.name)
        assertEquals("12", red.ref)
        assertEquals(Difficulty.Red, red.difficulty) // colour wins over intermediate
        assertEquals(LatLon(45.575, 6.805), red.points[1])
        assertEquals(Difficulty.Green, pistes[1].difficulty)
        assertEquals("Lac", pistes[1].name)
        assertEquals("3", pistes[1].ref)
        assertEquals(Difficulty.Black, pistes[2].difficulty)
        assertNull(pistes[2].name)

        // Cache hit: a nearby point in the same tile makes no request.
        assertEquals(pistes, repo.pistesNear(LatLon(45.58, 6.79)))
        assertEquals(1, server.requestCount)

        // Stale and offline: the old copy is served.
        clock += 8L * 24 * 3600 * 1000
        server.shutdown()
        assertEquals(pistes, repo.pistesNear(at))

        // Offline with nothing cached: the error reaches the caller.
        val err = runCatching { repo.pistesNear(LatLon(10.0, 10.0)) }.exceptionOrNull()
        assertTrue("$err", err is IOException)
    }

    @Test fun staleCacheRefreshesWhenOnline() = runTest {
        var clock = 0L
        val repo = OverpassPisteRepository(tmp.root, client, server.url("/").toString(), now = { clock })
        server.enqueue(ok(fixture("pistes.json")))
        server.enqueue(ok("""{"elements":[]}"""))
        assertEquals(3, repo.pistesNear(LatLon(45.57, 6.80)).size)
        clock = 7L * 24 * 3600 * 1000
        assertEquals(0, repo.pistesNear(LatLon(45.57, 6.80)).size)
        assertEquals(2, server.requestCount)
    }

    @Test fun serverErrorFallsBackToStale() = runTest {
        var clock = 0L
        val repo = OverpassPisteRepository(tmp.root, client, server.url("/").toString(), now = { clock })
        server.enqueue(ok(fixture("pistes.json")))
        server.enqueue(MockResponse().setResponseCode(504).setBody("busy"))
        server.enqueue(ok("""{"elements":[],"remark":"runtime error: Query timed out in \"query\" at line 1"}"""))
        server.enqueue(ok("<html>Wi-Fi login</html>"))
        repo.pistesNear(LatLon(45.57, 6.80))
        val cacheFile = tmp.root.listFiles()!!.single()
        val before = cacheFile.readText()
        clock = 30L * 24 * 3600 * 1000
        repeat(3) { assertEquals(3, repo.pistesNear(LatLon(45.57, 6.80)).size) } // 504, remark, HTML
        assertEquals(4, server.requestCount)
        assertEquals(before, cacheFile.readText())
    }

    @Test fun resortPicksSmallestNamedOutlineAndListsAreas() = runTest {
        val repo = OverpassPisteRepository(tmp.root, client, server.url("/").toString())
        assertEquals(emptyList<String>(), repo.cachedAreas().first())
        server.enqueue(ok(fixture("resort.json")))
        server.enqueue(ok(fixture("pistes.json")))
        server.enqueue(ok("""{"elements":[]}"""))
        server.enqueue(ok("""{"elements":[]}"""))

        assertEquals("Les Arcs / Peisey-Vallandry", repo.resortNear(LatLon(45.5726, 6.8077)))
        val q = java.net.URLDecoder.decode(server.takeRequest(5, TimeUnit.SECONDS)!!.body.readUtf8(), "UTF-8")
        assertTrue(q, q.contains("is_in(45.57,6.81)") && q.contains("out tags bb"))
        assertEquals("Les Arcs / Peisey-Vallandry", repo.resortNear(LatLon(45.5741, 6.8099))) // cached, same 0.01° cell

        repo.pistesNear(LatLon(45.5726, 6.8077))
        repo.pistesNear(LatLon(46.01, 7.02))
        assertNull(repo.resortNear(LatLon(46.01, 7.02))) // no winter_sports area: null, and cached
        assertEquals(4, server.requestCount)
        assertEquals(listOf("Les Arcs / Peisey-Vallandry", "46.0, 7.0"), repo.cachedAreas().first())
    }
}
