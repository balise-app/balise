package app.balise.core.net

import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Polite, anonymous User-Agent: Overpass and Open-Meteo ask clients to identify themselves. No personal data. */
const val USER_AGENT = "Balise/0.1 (Android ski tracker)"

internal val json = Json { ignoreUnknownKeys = true }

/** Shared client; Overpass queries can take tens of seconds, hence the long read timeout. */
fun baliseHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .readTimeout(90, TimeUnit.SECONDS)
    .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build()) }
    .build()

/** Blocking call: run it on Dispatchers.IO. Non-2xx answers throw [IOException] so callers can fall back to cache. */
internal fun OkHttpClient.fetch(request: Request): String = newCall(request).execute().use { r ->
    if (!r.isSuccessful) throw IOException("HTTP ${r.code} from ${request.url.host}")
    r.body.string()
}
