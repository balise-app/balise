package app.balise

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import app.balise.core.data.BaliseDb
import app.balise.core.data.RoomDayRepository
import app.balise.core.data.SharedPrefsSettingsRepository
import app.balise.core.model.LatLon
import app.balise.core.model.Phase
import app.balise.core.net.OpenMeteoElevationRepository
import app.balise.core.net.OpenMeteoSnowRepository
import app.balise.core.net.OverpassPisteRepository
import app.balise.core.net.baliseHttpClient
import app.balise.core.repo.Recorder
import app.balise.core.social.FirebaseAuthRepository
import app.balise.core.social.FirestoreFriendsRepository
import app.balise.core.social.FirestoreLeaderboardRepository
import app.balise.core.social.FirestoreLiveLocationRepository
import app.balise.core.social.ShareImage
import app.balise.recording.RecordingEngine
import app.balise.recording.ServiceRecorder
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File

/** Manual DI: every repository and service, built lazily on first use. */
class AppGraph(val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val http by lazy { baliseHttpClient() }

    private val db by lazy { BaliseDb.build(context) }
    val days by lazy { RoomDayRepository(db) }
    val settings by lazy { SharedPrefsSettingsRepository(context) }
    val snow by lazy { OpenMeteoSnowRepository(http) }
    val elevation by lazy { OpenMeteoElevationRepository(http) }
    // filesDir, not cacheDir: Android may clear cacheDir, which would break offline piste matching.
    val pistes by lazy { OverpassPisteRepository(File(context.filesDir, "pistes"), http) }

    val recordingEngine by lazy { RecordingEngine(days, pistes, elevation) }
    val recorder: Recorder by lazy { ServiceRecorder(context) { recordingEngine } }

    // The web client id is generated from google-services.json; without it Google sign-in stays off.
    private val webClientId: String by lazy {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (id == 0) "" else context.getString(id)
    }
    val auth by lazy { FirebaseAuthRepository(context, webClientId) }
    val friends by lazy { FirestoreFriendsRepository() }
    val boards by lazy { FirestoreLeaderboardRepository(friends) }
    val live by lazy { FirestoreLiveLocationRepository(friends) }
    val share by lazy { ShareImage("${context.packageName}.share") }

    /** Today's live-location opt-in. Cleared at Stop, which also deletes the shared position. */
    val sharingToday = MutableStateFlow(false)

    val hasBarometer: Boolean by lazy {
        (context.getSystemService(Context.SENSOR_SERVICE) as SensorManager).getDefaultSensor(Sensor.TYPE_PRESSURE) != null
    }

    @SuppressLint("MissingPermission") // SecurityException is caught: no permission means no position.
    suspend fun lastPosition(): LatLon? = try {
        LocationServices.getFusedLocationProviderClient(context).lastLocation.await()?.let { LatLon(it.latitude, it.longitude) }
    } catch (_: SecurityException) { null }

    /**
     * Settings → Delete all my data: live position, Firebase account and its documents, then every local table.
     * Returns the account error, if any; local data is wiped either way.
     */
    suspend fun deleteAll(): Throwable? {
        recorder.stop()
        sharingToday.value = false
        val signedIn = runCatching { auth.account.first() }.getOrNull() != null
        val accountError = if (signedIn) {
            runCatching { live.stopSharing() }
            auth.deleteAccount().exceptionOrNull()
        } else null
        withContext(Dispatchers.IO) { db.clearAllTables() }
        return accountError
    }

    init {
        scope.launch {
            recorder.state.collect { s ->
                if (s.phase == Phase.Stopped && sharingToday.value) {
                    sharingToday.value = false
                    runCatching { live.stopSharing() }
                }
            }
        }
    }
}
