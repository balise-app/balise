package app.balise.core.net

import app.balise.core.model.Difficulty
import app.balise.core.model.LatLon
import app.balise.core.model.PisteWay
import app.balise.core.repo.PisteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import kotlin.math.roundToLong

/**
 * OSM downhill pistes from Overpass, cached as JSON files per 0.1° tile so matching works offline.
 * Cache first; refresh after [maxAgeMs]; when the refresh fails, serve the stale copy.
 */
class OverpassPisteRepository(
    private val cacheDir: File,
    private val client: OkHttpClient = baliseHttpClient(),
    private val baseUrl: String = "https://overpass-api.de/api/interpreter",
    private val now: () -> Long = System::currentTimeMillis,
    private val maxAgeMs: Long = 7L * 24 * 3600 * 1000,
) : PisteRepository {
    private val changes = MutableStateFlow(0)

    override suspend fun pistesNear(at: LatLon, radiusKm: Double): List<PisteWay> {
        val tile = Tile(at, 10)
        // Query around the tile centre with the tile's half-diagonal (< 8 km) added, so one fetch serves every point in it.
        val radiusM = (radiusKm * 1000 + 8000).roundToLong()
        val file = File(cacheDir, "pistes_${tile.key}_$radiusM.json")
        return cached(file, ListSerializer(CachedPiste.serializer())) {
            val q = """[out:json][timeout:60];way["piste:type"="downhill"](around:$radiusM,${tile.lat},${tile.lon});out tags geom;"""
            overpass(q).elements.filter { it.type == "way" && it.geometry.size >= 2 }.map { it.toPiste() }
        }.map { it.toWay() }
    }

    override suspend fun resortNear(at: LatLon): String? {
        val tile = Tile(at, 100)
        val q = """[out:json][timeout:25];is_in(${tile.lat},${tile.lon})->.a;(""" +
            """way(pivot.a)["landuse"="winter_sports"];rel(pivot.a)["landuse"="winter_sports"];""" +
            """way["landuse"="winter_sports"](around:2000,${tile.lat},${tile.lon});""" +
            """rel["landuse"="winter_sports"](around:2000,${tile.lat},${tile.lon}););out tags bb;"""
        return cached(File(cacheDir, "resort_${tile.key}.json"), String.serializer().nullable) {
            // Resorts nest (Les Arcs inside Paradiski): the smallest named outline is the most specific.
            overpass(q).elements.filter { it.tags["name"] != null }.minByOrNull { it.bounds?.size ?: Double.MAX_VALUE }?.tags?.get("name")
        }
    }

    /** Cached piste tiles, labelled with the resort names cached inside them, else the tile centre. */
    override fun cachedAreas(): Flow<List<String>> = changes.map {
        val files = cacheDir.listFiles().orEmpty()
        val resorts = files.filter { it.name.startsWith("resort_") }.mapNotNull { f ->
            val name = readEntry(f, String.serializer().nullable)?.data ?: return@mapNotNull null
            val (la, lo) = f.name.removePrefix("resort_").removeSuffix(".json").split("_").map { it.toLong() }
            "${Math.round(la / 10.0)}_${Math.round(lo / 10.0)}" to name
        }
        files.filter { it.name.startsWith("pistes_") }
            .map { it.name.removePrefix("pistes_").substringBeforeLast("_") }
            .distinct().sorted()
            .map { key ->
                resorts.filter { it.first == key }.map { it.second }.distinct().joinToString(" · ").ifEmpty {
                    key.split("_").joinToString(", ") { (it.toLong() / 10.0).toString() }
                }
            }
    }.flowOn(Dispatchers.IO)

    private suspend fun <T> cached(file: File, ser: KSerializer<T>, fetch: () -> T): T = withContext(Dispatchers.IO) {
        val entry = readEntry(file, ser)
        if (entry != null && now() - entry.fetchedAtMs < maxAgeMs) return@withContext entry.data
        val fresh = try {
            fetch()
        } catch (e: Exception) {
            // Offline, server busy, or a captive-portal page instead of JSON: keep the stale copy.
            if (e !is IOException && e !is SerializationException) throw e
            return@withContext entry?.data ?: throw e
        }
        cacheDir.mkdirs()
        val tmp = File(cacheDir, file.name + ".tmp")
        tmp.writeText(json.encodeToString(Entry.serializer(ser), Entry(now(), fresh)))
        if (!tmp.renameTo(file)) throw IOException("Cannot write ${file.name}")
        changes.value++
        fresh
    }

    private fun <T> readEntry(file: File, ser: KSerializer<T>): Entry<T>? =
        if (!file.exists()) null else runCatching { json.decodeFromString(Entry.serializer(ser), file.readText()) }.getOrNull()

    /** Overpass reports timeouts as HTTP 200 with a "remark"; treat that as a failure so it never overwrites the cache. */
    private fun overpass(query: String): OverpassResponse = json.decodeFromString<OverpassResponse>(
        client.fetch(Request.Builder().url(baseUrl).post(FormBody.Builder().add("data", query).build()).build()),
    ).also { r -> r.remark?.let { throw IOException("Overpass: $it") } }

    /** Rounded coordinates: [per] 10 = 0.1° tiles (~11 km), 100 = 0.01° (~1 km). */
    private class Tile(at: LatLon, per: Int) {
        val la = Math.round(at.lat * per)
        val lo = Math.round(at.lon * per)
        val lat = la.toDouble() / per
        val lon = lo.toDouble() / per
        val key = "${la}_$lo"
    }

    @Serializable
    internal class Entry<T>(val fetchedAtMs: Long, val data: T)

    @Serializable
    internal data class CachedPiste(
        val osmId: Long,
        val name: String?,
        val ref: String?,
        val difficulty: Difficulty,
        val lats: List<Double>,
        val lons: List<Double>,
    ) {
        fun toWay() = PisteWay(osmId, name, ref, difficulty, lats.indices.map { LatLon(lats[it], lons[it]) })
    }

    @Serializable
    internal data class OverpassResponse(val elements: List<Element> = emptyList(), val remark: String? = null)

    @Serializable
    internal data class Element(
        val type: String,
        val id: Long,
        val tags: Map<String, String> = emptyMap(),
        val geometry: List<Point> = emptyList(),
        val bounds: Bounds? = null,
    ) {
        fun toPiste() = CachedPiste(
            osmId = id,
            name = tags["piste:name"] ?: tags["name"],
            ref = tags["piste:ref"] ?: tags["ref"],
            difficulty = difficultyOf(tags),
            lats = geometry.map { it.lat },
            lons = geometry.map { it.lon },
        )
    }

    @Serializable
    internal data class Point(val lat: Double, val lon: Double)

    @Serializable
    internal data class Bounds(val minlat: Double, val minlon: Double, val maxlat: Double, val maxlon: Double) {
        val size get() = (maxlat - minlat) * (maxlon - minlon)
    }
}

/**
 * A colour tag (common in Europe) states the piste colour directly, so it wins.
 * Otherwise piste:difficulty per the OSM wiki; a downhill way with no usable tag is drawn Blue, the most common grade.
 */
internal fun difficultyOf(tags: Map<String, String>): Difficulty {
    when ((tags["piste:colour"] ?: tags["colour"])?.lowercase()) {
        "green" -> return Difficulty.Green
        "blue" -> return Difficulty.Blue
        "red" -> return Difficulty.Red
        "black" -> return Difficulty.Black
    }
    return when (tags["piste:difficulty"]) {
        "novice", "easy" -> Difficulty.Green
        "intermediate" -> Difficulty.Blue
        "advanced" -> Difficulty.Red
        "expert", "freeride", "extreme" -> Difficulty.Black
        else -> Difficulty.Blue
    }
}
