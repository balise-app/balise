package app.balise.core.social

import app.balise.core.repo.BoardMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialLogicTest {

    @Test fun chunksAlwaysIncludeMeAndStayUnder30() {
        assertEquals(listOf(listOf("me")), boardChunks("me", emptyList()))
        val chunks = boardChunks("me", (1..65).map { "f$it" } + "me")
        assertEquals(listOf(30, 30, 6), chunks.map { it.size })
        assertEquals("me", chunks[0][0])
        assertEquals(66, chunks.flatten().toSet().size)
    }

    @Test fun throttleAllowsOncePerIntervalUnlessKeyChanges() {
        var t = 0L
        val th = Throttle(20_000) { t }
        assertTrue(th.tryAcquire("a"))
        t = 19_999; assertFalse(th.tryAcquire("a"))
        assertTrue(th.tryAcquire("b"))
        t = 39_999; assertTrue(th.tryAcquire("b"))
        assertFalse(th.tryAcquire("b"))
        th.reset(); assertTrue(th.tryAcquire("b"))
    }

    @Test fun rowsSortByMetricAndMarkMe() {
        val docs = listOf(DayDoc("a", "Ann", 5000.0, 80.0, 1.0), DayDoc("b", "Bob", 7000.0, 60.0, 2.0))
        val rows = boardRows(docs, BoardMetric.Speed, myUid = "b")
        assertEquals(listOf("a", "b"), rows.map { it.uid })
        assertEquals(80.0, rows[0].value, 0.0)
        assertTrue(rows[1].isMe)
        assertEquals(listOf("b", "a"), boardRows(docs, BoardMetric.Vertical, null).map { it.uid })
        assertEquals("bestAir", BoardMetric.Air.field())
    }

    @Test fun dayDocMapping() {
        val doc = DayDoc.from(mapOf("uid" to "u", "name" to "U", "vertical" to 100L, "topSpeed" to 50.5, "bestAir" to 0.4))
        assertEquals(DayDoc("u", "U", 100.0, 50.5, 0.4), doc)
        assertNull(DayDoc.from(mapOf("uid" to "u", "vertical" to "x")))
    }

    @Test fun dayValidationMatchesRules() {
        assertTrue(dayProblems(30_000.0, 130.0, 5.0, "res-1", setOf("TooFast")).isEmpty())
        assertEquals(listOf("vertical", "topSpeed", "bestAir"), dayProblems(30_001.0, 131.0, 5.1, null, emptySet()))
        assertEquals(listOf("resortId", "flags"), dayProblems(0.0, 0.0, 0.0, "", setOf("Bogus")))
    }

    @Test fun profileNameFallsBack() {
        assertEquals("ana", profileName("  ", "ana@x.org"))
        assertEquals("Rider", profileName(null, null))
        assertEquals(40, profileName("x".repeat(99), null).length)
    }

    @Test fun ids() {
        assertEquals("u_20000", dayDocId("u", 20000))
        assertEquals("a_b", requestDocId("a", "b"))
        assertEquals(colourFor("x"), colourFor("x"))
    }
}
