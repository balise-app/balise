package app.balise.core.detection

/**
 * Every sensor threshold lives here. Each value carries a comment saying where it comes from
 * (AGENTS.md convention). "Tuned on synthetic tests" means: chosen so the synthetic tracks in this
 * module's tests split correctly; verify on device before trusting it.
 */
data class DetectionConfig(
    /** AGENTS.md: free fall of at least 0.2 s counts as a jump. */
    val minAirtimeS: Double = 0.2,
    /** AGENTS.md: reject speeds above about 130 km/h for resort boards. */
    val maxSpeedKmh: Double = 130.0,

    // --- Run / lift split ---

    /** Window for the vertical-speed regression. 30 s of 1 Hz fixes brings GPS altitude noise (σ ≈ 5–10 m,
     *  GPS accuracy literature: vertical error is ~1.5× horizontal) down to ~0.1–0.2 m/s of slope error. */
    val verticalWindowS: Double = 30.0,
    /** Window for horizontal speed. 10 s smooths GPS position jitter (~5 m) to < 1 m/s. Tuned on synthetic tests. */
    val horizontalWindowS: Double = 10.0,
    /** A climb is at least 0.4 m/s up. Surface lifts (~3 m/s on a ~20° slope) climb ~1 m/s, chairlifts more;
     *  0.4 stays well above the regression noise floor above. */
    val climbMinVerticalMps: Double = 0.4,
    /** A descent is at least 0.4 m/s down. Ski runs drop 1–5 m/s; same noise floor as the climb threshold. */
    val descentMinVerticalMps: Double = 0.4,
    /** Lifts move slowly: detachable chairlifts ~5 m/s, gondolas up to ~6 m/s, surface lifts ~3 m/s. 7 m/s leaves margin. */
    val liftMaxSpeedMps: Double = 7.0,
    /** Below 1.5 m/s horizontal the rider is standing (walking pace ~1.4 m/s; GPS jitter at rest stays below). */
    val movingMinSpeedMps: Double = 1.5,
    /** A candidate phase survives 10 s of contrary labels (GPS dropouts, a short bump). Tuned on synthetic tests. */
    val candidateGraceS: Double = 10.0,
    /** A lift is confirmed after 60 s of steady climb; short rises inside a run last well under that. Tuned on synthetic tests. */
    val liftConfirmS: Double = 60.0,
    /** ...and at least 20 m of gain in that time, so a small rise inside a run never splits it. Tuned on synthetic tests. */
    val liftConfirmGainM: Double = 20.0,
    /** A run is confirmed after 20 s of descent: skiers reach descent speed within seconds. Tuned on synthetic tests. */
    val runConfirmS: Double = 20.0,
    /** ...and at least 10 m of drop in that time (above GPS altitude noise after smoothing). Tuned on synthetic tests. */
    val runConfirmDropM: Double = 10.0,
    /** An open segment closes after 5 min with no activity (lunch, long stop). Lift queues are shorter or end in a lift. */
    val segmentTimeoutS: Double = 300.0,
    /** The Live phase shows Idle after 30 s standing still. UI choice, not a detection threshold. */
    val idlePhaseS: Double = 30.0,
    /** Centered smoothing half-window for barometric altitude: baro noise ~0.1–0.5 m needs little smoothing. */
    val baroSmoothS: Double = 3.0,
    /** Centered smoothing half-window for GPS altitude: 21 fixes cut σ ≈ 10 m noise to ~2 m. */
    val gpsSmoothS: Double = 10.0,
    /** Shortest run kept: 30 m vertical. Below that it is a traverse or GPS noise. Tuned on synthetic tests. */
    val minRunVerticalM: Double = 30.0,
    /** Shortest run kept: 30 s. Tuned on synthetic tests. */
    val minRunDurationS: Double = 30.0,
    /** Shortest lift kept: 30 m vertical (the smallest beginner surface lifts). */
    val minLiftVerticalM: Double = 30.0,
    /** Shortest lift kept: 60 s (the smallest beginner surface lifts take ~1 min). */
    val minLiftDurationS: Double = 60.0,

    // --- Jumps ---

    /** Free fall reads |a| below 0.35 g. A phone on the body never reads exactly 0 g in the air (rotation, body motion). Tuned on synthetic tests. */
    val freeFallMaxG: Double = 0.35,
    /** Falls longer than 3 s are a dropped or thrown phone: 3 s of air is a ~11 m drop height, beyond recreational jumps. */
    val maxAirtimeS: Double = 3.0,
    /** Readings above the free-fall threshold for up to 30 ms do not end a fall (sensor glitches, a ski tip touching). Tuned on synthetic tests. */
    val fallGlitchS: Double = 0.03,
    /** Baro samples within 2 s around a jump are used to confirm it (takeoff baseline and landing). */
    val baroWindowS: Double = 2.0,
    /** Baro confirmation tolerance: phone barometer noise is ~0.1–0.5 m, so ±0.6 m plus half the height. Lenient on purpose. */
    val baroToleranceM: Double = 0.6,

    // --- Piste matching ---

    /** Points farther than 40 m from every piste line are off-piste. OSM pistes are centre lines of slopes
     *  often 30–60 m wide, and GPS horizontal accuracy is ~5–10 m. */
    val pisteMaxDistanceM: Double = 40.0,
    /** At most 50 track points vote, to bound the cost on long runs. */
    val pisteMatchSamples: Int = 50,

    // --- Anti-cheat ---

    /** Speed must exceed the limit on 3 consecutive fixes to count, so one GPS spike does not flag a rider. */
    val tooFastMinSamples: Int = 3,
    /** Implied speed above 300 km/h between fixes is a teleport: above the speed-skiing world record (~255 km/h). */
    val teleportMaxSpeedKmh: Double = 300.0,
    /** A jump of more than 2 km... (AGENTS.md: reject position teleports) */
    val teleportMaxJumpM: Double = 2000.0,
    /** ...in less than 10 s is a teleport (that would be 720 km/h). */
    val teleportMaxJumpS: Double = 10.0,
    /** Vertical speed above 50 m/s is faster than a falling skydiver's terminal velocity (~55 m/s) allows on snow. */
    val maxVerticalRateMps: Double = 50.0,
    /** Vertical rate is measured over at least 5 s, so single GPS altitude glitches do not count. */
    val verticalRateSpanS: Double = 5.0,
    /** 30 km of vertical in a day is about twice a very long lift-served day (~15 km). */
    val maxDayVerticalM: Double = 30_000.0,
    /** More than half the runs off-piste means the track does not belong to this resort's pistes (AGENTS.md). */
    val offResortMaxFraction: Double = 0.5,

    // --- Powder sensor (experimental) ---

    /** Powder needs a run of at least 60 s, so short smooth bits do not count. Tuned on synthetic tests. */
    val powderMinRunS: Double = 60.0,
    /** ...and at least 100 m vertical. Tuned on synthetic tests. */
    val powderMinVerticalM: Double = 100.0,
    /** Without history, high-frequency vibration (RMS of sample-to-sample |a| change) under 0.08 g counts as smooth.
     *  Tuned on synthetic tests, verify on device. */
    val powderMaxVibrationG: Double = 0.08,
    /** With history, a run is powder when its vibration is under half the median of earlier runs. Tuned on synthetic tests. */
    val powderRelativeMax: Double = 0.5,
    /** History is used once 3 earlier runs exist. */
    val powderMinHistory: Int = 3,
)
