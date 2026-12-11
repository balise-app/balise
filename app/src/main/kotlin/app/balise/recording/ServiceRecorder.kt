package app.balise.recording

import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import app.balise.core.model.LiveState
import app.balise.core.model.Sport
import app.balise.core.repo.Recorder
import kotlinx.coroutines.flow.StateFlow

/**
 * [Recorder] backed by [RecordingService]. Build one per process in the app graph; the service reaches the
 * same engine through [RecordingService.engineProvider].
 */
class ServiceRecorder(context: Context, engineProvider: () -> RecordingEngine) : Recorder {
    private val context = context.applicationContext
    private val engine by lazy(engineProvider)

    init {
        RecordingService.engineProvider = { engine }
    }

    override val state: StateFlow<LiveState> get() = engine.state

    /** Screens must get location permission first (see [rememberRecordingPermissions]); without it this does nothing. */
    override fun start(sport: Sport) {
        if (!RecordingPermissions.hasLocation(context)) {
            Log.w("ServiceRecorder", "Start ignored: no precise location permission")
            return
        }
        ContextCompat.startForegroundService(context, RecordingService.startIntent(context, sport))
    }

    override fun stop() = engine.stop()
}
