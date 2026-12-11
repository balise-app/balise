package app.balise.recording

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.SensorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.balise.R
import app.balise.core.model.LiveState
import app.balise.core.model.Phase
import app.balise.core.model.Sport
import com.google.android.gms.location.LocationServices
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foreground service (type location) that keeps sensors running from Start to Stop and feeds [RecordingEngine].
 * Started only through [ServiceRecorder]; not exported.
 */
class RecordingService : LifecycleService() {

    private var job: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val engine = engineProvider?.invoke()
        if (intent?.action == ACTION_STOP) {
            if (job == null) stopSelf() else engine?.stop()
            return START_NOT_STICKY
        }

        // Every startForegroundService call must be answered with startForeground, even when we then bail out.
        val text = if (job != null && engine != null) statusText(engine.state.value) else "Paused"
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(text), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } catch (e: Exception) {
            // SecurityException without location permission; ForegroundServiceStartNotAllowedException from the background.
            Log.w(TAG, "Cannot start recording in the foreground", e)
            stopSelf()
            return START_NOT_STICKY
        }
        if (engine == null || job != null) {
            if (job == null) stopSelf()
            return START_NOT_STICKY
        }

        val sport = intent?.getStringExtra(EXTRA_SPORT)?.let { name -> Sport.entries.firstOrNull { it.name == name } } ?: Sport.Ski
        val sensors = getSystemService(SensorManager::class.java)
        val location = LocationServices.getFusedLocationProviderClient(this)
        job = lifecycleScope.launch {
            val notifier = launch {
                engine.state.map(::statusText).distinctUntilChanged().collect { text ->
                    getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))
                }
            }
            try {
                engine.record(sport, Sensors.hasBarometer(sensors), Sensors.samples(location, sensors), Sensors.accel(sensors))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Recording failed", e)
            } finally {
                notifier.cancel()
                job = null
                ServiceCompat.stopForeground(this@RecordingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        // Not sticky: a restart after process death would have no engine and would open a second day.
        return START_NOT_STICKY
    }

    private fun statusText(state: LiveState): String = when (state.phase) {
        Phase.Run -> "On ${state.piste?.label ?: "a run"}"
        Phase.Lift -> state.liftName?.let { "On $it" } ?: "On a lift"
        Phase.Idle -> "Paused"
        Phase.Stopped -> "Saving your day"
    }

    // shortcut: English strings in code because strings.xml belongs to another module; move them there at integration.
    private fun notification(text: String): android.app.Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Recording", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 0, Intent(this, RecordingService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_balise)
            .setContentTitle("Recording your day")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Stop", stop)
            .build()
    }

    companion object {
        private const val TAG = "RecordingService"
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_START = "app.balise.recording.START"
        private const val ACTION_STOP = "app.balise.recording.STOP"
        private const val EXTRA_SPORT = "sport"

        /** Set by [ServiceRecorder]: the process-wide engine the service feeds. */
        @Volatile internal var engineProvider: (() -> RecordingEngine)? = null

        internal fun startIntent(context: Context, sport: Sport) =
            Intent(context, RecordingService::class.java).setAction(ACTION_START).putExtra(EXTRA_SPORT, sport.name)
    }
}
