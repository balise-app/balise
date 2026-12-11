package app.balise.recording

import android.annotation.SuppressLint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import app.balise.core.model.AccelSample
import app.balise.core.model.Sample
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import kotlin.math.sqrt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/** Android sensors as cold flows. Collecting registers the listener; cancelling unregisters it. */
internal object Sensors {

    fun hasBarometer(sensors: SensorManager) = sensors.getDefaultSensor(Sensor.TYPE_PRESSURE) != null

    /** Fused fixes with the latest smoothed barometric altitude attached. */
    fun samples(client: FusedLocationProviderClient, sensors: SensorManager): Flow<Sample> = channelFlow {
        var baro: Double? = null
        launch { baroAltitude(sensors).collect { baro = it } }
        locations(client).collect { send(it.toSample(baro)) }
    }

    // The caller checks location permission before starting; a revoked grant throws SecurityException here,
    // which fails the flow and ends the day cleanly.
    @SuppressLint("MissingPermission")
    private fun locations(client: FusedLocationProviderClient): Flow<Location> = callbackFlow {
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { trySend(it) }
            }
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, RecordingConfig.LOCATION_INTERVAL_MS).build()
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { client.removeLocationUpdates(callback) }
    }

    /** Pressure altitude against the standard atmosphere, smoothed. Relative changes are what matter. */
    private fun baroAltitude(sensors: SensorManager): Flow<Double> {
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_PRESSURE) ?: return emptyFlow()
        return callbackFlow {
            var smoothed: Double? = null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val alt = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, event.values[0]).toDouble()
                    val next = smoothed?.let { it + RecordingConfig.BARO_ALPHA * (alt - it) } ?: alt
                    smoothed = next
                    trySend(next)
                }
                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            awaitClose { sensors.unregisterListener(listener) }
        }
    }

    /** Acceleration magnitude in g at ~50 Hz. Free fall reads near 0 g. */
    fun accel(sensors: SensorManager): Flow<AccelSample> {
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return emptyFlow()
        return callbackFlow {
            // Sensor timestamps count from boot; shift them onto the wall clock that Location.time uses.
            val bootToWallMs = System.currentTimeMillis() - SystemClock.elapsedRealtime()
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y, z) = event.values
                    trySend(
                        AccelSample(
                            timeMs = bootToWallMs + event.timestamp / 1_000_000,
                            magnitudeG = sqrt(x * x + y * y + z * z) / SensorManager.STANDARD_GRAVITY,
                        ),
                    )
                }
                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME, RecordingConfig.ACCEL_MAX_LATENCY_US)
            awaitClose { sensors.unregisterListener(listener) }
        }.buffer(RecordingConfig.ACCEL_BUFFER)
    }

    private fun Location.toSample(baroAltM: Double?) = Sample(
        timeMs = time,
        lat = latitude,
        lon = longitude,
        gpsAltM = if (hasAltitude()) altitude else null,
        baroAltM = baroAltM,
        speedMps = if (hasSpeed()) speed else null,
        accuracyM = accuracy,
        isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) isMock else @Suppress("DEPRECATION") isFromMockProvider,
    )
}
