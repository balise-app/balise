package app.balise.recording

/**
 * Recording-pipeline cadences and sensor settings. Detection thresholds live in DetectionConfig;
 * these only say how often the engine saves, matches and fetches. Each value says where it comes from.
 */
object RecordingConfig {
    /** Task brief: ask for a fused fix every second, the usual rate for sports trackers. */
    const val LOCATION_INTERVAL_MS = 1_000L

    /** Task brief: write samples to Room in batches of about 10 s, so a crash loses at most 10 s. */
    const val SAMPLE_BATCH_MS = 10_000L

    /** Task brief: match the partial run to a piste every ~15 s; matching is too slow to run on every fix. */
    const val LIVE_MATCH_MS = 15_000L

    /** Task brief: refetch pistes after moving more than 5 km; PisteRepository fetches an 8 km radius, so 5 km keeps a margin. */
    const val PISTE_REFRESH_M = 5_000.0

    /** First guess: wait 1 min before retrying a failed Overpass or elevation call, so offline days do not spin. */
    const val NETWORK_RETRY_MS = 60_000L

    /** Model.kt: LiveState keeps the last 30 s of speed, one value per second. */
    const val SPEED_HISTORY = 30

    /** Fixes arrive about once a second but jitter; accept a bucket a little early so 1 Hz does not alias to 0.5 Hz. */
    const val SPEED_BUCKET_MS = 900L

    /** Long enough to hold a jump plus the few seconds the barometer needs to see the landing. First guess. */
    const val RECENT_WINDOW_MS = 60_000L

    /** Settle time after a free fall before judging it, so the barometer has seen the landing. First guess. */
    const val JUMP_SETTLE_MS = 5_000L

    /**
     * DEM cache cell: coordinates rounded to 0.001° (~110 m north-south). Open-Meteo's elevation API uses
     * the Copernicus 90 m DEM, so a finer key would only add requests.
     */
    const val DEM_CELL_DEG = 0.001

    /** Open-Meteo's elevation endpoint takes up to 100 coordinates per call. */
    const val DEM_BATCH_MAX = 100

    /** Batch DEM lookups: send at most one request every 10 s while moving into new cells. First guess. */
    const val DEM_BATCH_MS = 10_000L

    /**
     * Barometric altitude smoothing (exponential moving average). At SENSOR_DELAY_NORMAL (~5 Hz) an alpha of
     * 0.2 is a time constant of ~1 s: it removes the ~0.5 m step noise of phone barometers (BMP388-class
     * datasheet: ±0.08 hPa relative accuracy) but keeps a jump-length rise. First guess, tune on the hill.
     */
    const val BARO_ALPHA = 0.2

    /**
     * Accelerometer FIFO batching. With the screen off the CPU sleeps between location fixes; a 1 s report
     * latency lets the sensor hub keep the samples instead of dropping them, without a wake lock.
     */
    const val ACCEL_MAX_LATENCY_US = 1_000_000

    /** 10 s of accelerometer events at SENSOR_DELAY_GAME (~50 Hz), so a slow Room write never drops a jump. */
    const val ACCEL_BUFFER = 500
}
