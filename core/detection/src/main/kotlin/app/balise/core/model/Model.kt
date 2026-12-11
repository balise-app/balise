package app.balise.core.model

/** One sport per day; board adds stance and switch riding. */
enum class Sport { Ski, Board }
enum class Stance { Regular, Goofy }
enum class Units { Metric, Imperial }

/** Piste colours are data. Off-piste has no colour: draw it as a dashed outline. */
enum class Difficulty { Green, Blue, Red, Black, OffPiste }

data class LatLon(val lat: Double, val lon: Double)

/** One fused location fix, with the barometric altitude at the same moment when the phone has a barometer. */
data class Sample(
    val timeMs: Long,
    val lat: Double,
    val lon: Double,
    val gpsAltM: Double?,
    val baroAltM: Double?,
    val speedMps: Float?,
    val accuracyM: Float,
    val isMock: Boolean,
)

/** Accelerometer magnitude, |a| / 9.81. Free fall reads near 0 g. */
data class AccelSample(val timeMs: Long, val magnitudeG: Float)

sealed interface Segment {
    val startMs: Long
    val endMs: Long
    val startAltM: Double
    val endAltM: Double
}

data class RunSegment(
    override val startMs: Long,
    override val endMs: Long,
    override val startAltM: Double,
    override val endAltM: Double,
    val distanceM: Double,
    val topSpeedKmh: Double,
    val avgSpeedKmh: Double,
    val piste: PisteMatch,
    val powderTag: Boolean = false,
) : Segment {
    val verticalM: Double get() = startAltM - endAltM
}

data class LiftSegment(
    override val startMs: Long,
    override val endMs: Long,
    override val startAltM: Double,
    override val endAltM: Double,
    val name: String?,
) : Segment {
    val verticalM: Double get() = endAltM - startAltM
}

/** Height is g·t²/8 from airtime; [baroConfirmed] is true when the barometer saw a matching rise and drop. */
data class Jump(
    val timeMs: Long,
    val airtimeS: Double,
    val heightM: Double,
    val position: LatLon,
    val difficulty: Difficulty,
    val baroConfirmed: Boolean,
)

/** An OSM way with piste:type=downhill. */
data class PisteWay(
    val osmId: Long,
    val name: String?,
    val ref: String?,
    val difficulty: Difficulty,
    val points: List<LatLon>,
)

/** [way] is null for off-piste. [label] is what the UI shows: "Piste 12", "Off-piste". */
data class PisteMatch(val way: PisteWay?, val difficulty: Difficulty, val label: String, val confidence: Double)

data class DaySummary(
    val dayId: Long,
    val dateEpochDay: Long,
    val resortName: String?,
    val sport: Sport,
    val runs: Int,
    val verticalM: Double,
    val distanceDownhillM: Double,
    val topSpeedKmh: Double,
    val jumps: Int,
    val airtimeTotalS: Double,
    val bestAirS: Double,
    val onHillMs: Long,
    val powder: Boolean,
)

data class DayDetail(
    val summary: DaySummary,
    val segments: List<Segment>,
    val jumps: List<Jump>,
    /** (timeMs, altitudeM), thinned for charts. */
    val altitude: List<Pair<Long, Double>>,
)

data class SnowDay(val dateEpochDay: Long, val snowCm: Double)

data class SnowReport(
    val elevationM: Double,
    val new24hCm: Double,
    val previous24hCm: Double,
    val baseCm: Double?,
    val tempC: Double,
    val windKmh: Double,
    val forecast: List<SnowDay>,
) {
    val new48hCm: Double get() = new24hCm + previous24hCm
    /** Blue means 10 cm or more: the powder threshold shown on the Snow screen. */
    val isPowderDay: Boolean get() = new24hCm >= 10.0
}

enum class Phase { Idle, Run, Lift, Stopped }

/** What the Live screen shows while recording. */
data class LiveState(
    val phase: Phase = Phase.Idle,
    val sport: Sport = Sport.Ski,
    val startedAtMs: Long? = null,
    val speedKmh: Double = 0.0,
    /** Last 30 s of speed, one value per second. */
    val recentSpeedsKmh: List<Double> = emptyList(),
    val altitudeM: Double? = null,
    val runNumber: Int = 0,
    val piste: PisteMatch? = null,
    val liftName: String? = null,
    val liftRemainingM: Double? = null,
    val today: DaySummary? = null,
    val altitude: List<Pair<Long, Double>> = emptyList(),
    val lastJump: Jump? = null,
    val hasBarometer: Boolean = true,
)

data class Settings(
    val sport: Sport = Sport.Ski,
    val stance: Stance = Stance.Regular,
    val units: Units = Units.Metric,
    val autoSplit: Boolean = true,
    val minAirtimeS: Double = 0.2,
    val powderSensor: Boolean = true,
    val resortLeaderboards: Boolean = false,
    val onboarded: Boolean = false,
)
