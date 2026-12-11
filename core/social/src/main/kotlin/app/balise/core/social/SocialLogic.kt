package app.balise.core.social

import app.balise.core.detection.CheatFlag
import app.balise.core.repo.BoardMetric
import app.balise.core.repo.BoardRow

/**
 * Limits shared with firestore.rules. Change both together: the rules reject anything outside them,
 * so the client checks first and never sends a write that would fail.
 */
object SocialLimits {
    /** Highest vertical any rider can ski in one day; real records are ~20 000 m (heli days). */
    const val MAX_VERTICAL_M = 30_000.0
    /** AGENTS.md anti-cheat: above ~130 km/h is a car, not a skier. */
    const val MAX_SPEED_KMH = 130.0
    /** Pro big-air jumps stay under ~4 s; 5 s leaves headroom. */
    const val MAX_AIR_S = 5.0
    const val MAX_NAME = 40
    const val MAX_RESORT_ID = 100
    const val MAX_WHERE = 80
    /** Live sharing is for a group on the hill, not a broadcast. */
    const val MAX_ALLOWED = 50
    /** Firestore `in` accepts at most 30 values. */
    const val IN_CHUNK = 30
    const val RESORT_BOARD_LIMIT = 20L
    const val LIVE_TTL_MS = 24L * 60 * 60 * 1000
    /** At most one live write per 20 s: friends see you move, the free quota survives a ski day. */
    const val LIVE_INTERVAL_MS = 20_000L
    val FLAGS: Set<String> = CheatFlag.entries.map { it.name }.toSet()
}

/** Firestore field that holds each metric on a `days` doc. */
fun BoardMetric.field(): String = when (this) {
    BoardMetric.Vertical -> "vertical"
    BoardMetric.Speed -> "topSpeed"
    BoardMetric.Air -> "bestAir"
}

fun dayDocId(uid: String, epochDay: Long) = "${uid}_$epochDay"

fun requestDocId(fromUid: String, toUid: String) = "${fromUid}_$toUid"

/** Friends board queries: me plus every friend, in `in` chunks. Never empty, because I am always there. */
fun boardChunks(myUid: String, friendUids: Collection<String>): List<List<String>> =
    (listOf(myUid) + friendUids).distinct().chunked(SocialLimits.IN_CHUNK)

/** One `days` doc as read back from Firestore, without Firebase types. */
data class DayDoc(val uid: String, val name: String, val vertical: Double, val topSpeed: Double, val bestAir: Double) {
    fun value(metric: BoardMetric) = when (metric) {
        BoardMetric.Vertical -> vertical
        BoardMetric.Speed -> topSpeed
        BoardMetric.Air -> bestAir
    }

    companion object {
        /** Null when the map is not a valid `days` doc (e.g. written by an older client). */
        fun from(data: Map<String, Any?>): DayDoc? {
            val uid = data["uid"] as? String ?: return null
            return DayDoc(
                uid = uid,
                name = data["name"] as? String ?: "",
                vertical = (data["vertical"] as? Number)?.toDouble() ?: return null,
                topSpeed = (data["topSpeed"] as? Number)?.toDouble() ?: return null,
                bestAir = (data["bestAir"] as? Number)?.toDouble() ?: return null,
            )
        }
    }
}

fun boardRows(docs: List<DayDoc>, metric: BoardMetric, myUid: String?): List<BoardRow> =
    docs.distinctBy { it.uid }
        .sortedByDescending { it.value(metric) }
        .map { BoardRow(it.uid, it.name, it.value(metric), it.uid == myUid) }

/** Problems that make firestore.rules reject a `days` write; empty means it will pass. */
fun dayProblems(vertical: Double, topSpeed: Double, bestAir: Double, resortId: String?, flags: Set<String>): List<String> =
    buildList {
        if (vertical !in 0.0..SocialLimits.MAX_VERTICAL_M) add("vertical")
        if (topSpeed !in 0.0..SocialLimits.MAX_SPEED_KMH) add("topSpeed")
        if (bestAir !in 0.0..SocialLimits.MAX_AIR_S) add("bestAir")
        if (resortId != null && resortId.length !in 1..SocialLimits.MAX_RESORT_ID) add("resortId")
        if (!SocialLimits.FLAGS.containsAll(flags)) add("flags")
    }

/** Friend colour, stable per uid. No piste colours (green/blue/red/black): those mean difficulty. */
val FRIEND_COLOURS = longArrayOf(0xFF7C4DFF, 0xFF00897B, 0xFFD81B60, 0xFF8D6E63, 0xFF00ACC1, 0xFF9E9D24, 0xFFAB47BC, 0xFF546E7A)

fun colourFor(uid: String): Long = FRIEND_COLOURS[Math.floorMod(uid.hashCode(), FRIEND_COLOURS.size)]

/** Lets a call through at most once per [intervalMs], or at once when [key] changes. */
class Throttle(private val intervalMs: Long, private val now: () -> Long = System::currentTimeMillis) {
    private var lastMs: Long? = null
    private var lastKey: Any? = null

    @Synchronized
    fun tryAcquire(key: Any? = null): Boolean {
        val t = now()
        val last = lastMs
        if (last != null && key == lastKey && t - last < intervalMs) return false
        lastMs = t
        lastKey = key
        return true
    }

    @Synchronized
    fun reset() {
        lastMs = null
        lastKey = null
    }
}
