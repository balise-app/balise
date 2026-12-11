package app.balise.core.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import app.balise.core.model.Difficulty
import app.balise.core.model.Sport
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "days")
data class DayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val startMs: Long,
    val endMs: Long? = null,
    val sport: Sport,
    val resortName: String? = null,
    val powder: Boolean = false,
)

/** Runs and lifts share one table; [type] is [TYPE_RUN] or [TYPE_LIFT]. */
@Entity(
    tableName = "segments",
    foreignKeys = [ForeignKey(DayEntity::class, ["id"], ["dayId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dayId")],
)
data class SegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayId: Long,
    val type: String,
    val startMs: Long,
    val endMs: Long,
    val startAltM: Double,
    val endAltM: Double,
    val distanceM: Double = 0.0,
    val topSpeedKmh: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val pisteLabel: String? = null,
    val difficulty: Difficulty? = null,
    val osmId: Long? = null,
    val pisteName: String? = null,
    val pisteRef: String? = null,
    val confidence: Double = 0.0,
    val powderTag: Boolean = false,
    val liftName: String? = null,
) {
    companion object {
        const val TYPE_RUN = "run"
        const val TYPE_LIFT = "lift"
    }
}

@Entity(
    tableName = "jumps",
    foreignKeys = [ForeignKey(DayEntity::class, ["id"], ["dayId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dayId")],
)
data class JumpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayId: Long,
    val timeMs: Long,
    val airtimeS: Double,
    val heightM: Double,
    val lat: Double,
    val lon: Double,
    val difficulty: Difficulty,
    val baroConfirmed: Boolean,
)

@Entity(
    tableName = "samples",
    foreignKeys = [ForeignKey(DayEntity::class, ["id"], ["dayId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["dayId", "timeMs"])],
)
data class SampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayId: Long,
    val timeMs: Long,
    val lat: Double,
    val lon: Double,
    val gpsAltM: Double?,
    val baroAltM: Double?,
    val speedMps: Float?,
    val accuracyM: Float,
    val isMock: Boolean,
)

class Converters {
    @TypeConverter fun sportToString(v: Sport): String = v.name
    @TypeConverter fun stringToSport(v: String): Sport = Sport.valueOf(v)
    @TypeConverter fun difficultyToString(v: Difficulty?): String? = v?.name
    @TypeConverter fun stringToDifficulty(v: String?): Difficulty? = v?.let(Difficulty::valueOf)
}

/** A day with its aggregates, computed in SQL so the day list never loads tracks. */
data class DaySummaryRow(
    @Embedded val day: DayEntity,
    val runs: Int,
    val verticalM: Double,
    val distanceDownhillM: Double,
    val topSpeedKmh: Double,
    val jumps: Int,
    val airtimeTotalS: Double,
    val bestAirS: Double,
    val firstSegmentMs: Long?,
    val lastSegmentMs: Long?,
    val powderRuns: Int,
)

data class AltitudePoint(val timeMs: Long, @ColumnInfo(name = "altM") val altM: Double)

private const val SUMMARY_SELECT = """
    SELECT d.*,
      (SELECT COUNT(*) FROM segments s WHERE s.dayId = d.id AND s.type = 'run') AS runs,
      (SELECT COALESCE(SUM(s.startAltM - s.endAltM), 0) FROM segments s WHERE s.dayId = d.id AND s.type = 'run') AS verticalM,
      (SELECT COALESCE(SUM(s.distanceM), 0) FROM segments s WHERE s.dayId = d.id AND s.type = 'run') AS distanceDownhillM,
      (SELECT COALESCE(MAX(s.topSpeedKmh), 0) FROM segments s WHERE s.dayId = d.id AND s.type = 'run') AS topSpeedKmh,
      (SELECT COUNT(*) FROM jumps j WHERE j.dayId = d.id) AS jumps,
      (SELECT COALESCE(SUM(j.airtimeS), 0) FROM jumps j WHERE j.dayId = d.id) AS airtimeTotalS,
      (SELECT COALESCE(MAX(j.airtimeS), 0) FROM jumps j WHERE j.dayId = d.id) AS bestAirS,
      (SELECT MIN(s.startMs) FROM segments s WHERE s.dayId = d.id) AS firstSegmentMs,
      (SELECT MAX(s.endMs) FROM segments s WHERE s.dayId = d.id) AS lastSegmentMs,
      (SELECT COUNT(*) FROM segments s WHERE s.dayId = d.id AND s.powderTag) AS powderRuns
    FROM days d
"""

@Dao
interface DayDao {
    @Insert suspend fun insertDay(day: DayEntity): Long
    @Insert suspend fun insertSegment(segment: SegmentEntity): Long
    @Insert suspend fun insertJump(jump: JumpEntity): Long
    @Insert suspend fun insertSamples(samples: List<SampleEntity>)

    @Query("UPDATE days SET endMs = :endMs WHERE id = :dayId") suspend fun setEnd(dayId: Long, endMs: Long)
    @Query("UPDATE days SET powder = :powder WHERE id = :dayId") suspend fun setPowder(dayId: Long, powder: Boolean)
    @Query("UPDATE days SET resortName = :name WHERE id = :dayId") suspend fun setResort(dayId: Long, name: String)

    @Query("$SUMMARY_SELECT ORDER BY d.startMs DESC") fun observeSummaries(): Flow<List<DaySummaryRow>>
    @Query("$SUMMARY_SELECT WHERE d.id = :dayId") fun observeSummary(dayId: Long): Flow<DaySummaryRow?>
    @Query("$SUMMARY_SELECT WHERE d.id = :dayId") suspend fun summary(dayId: Long): DaySummaryRow?

    @Query("SELECT * FROM segments WHERE dayId = :dayId ORDER BY startMs") fun observeSegments(dayId: Long): Flow<List<SegmentEntity>>
    @Query("SELECT * FROM segments WHERE dayId = :dayId ORDER BY startMs") suspend fun segments(dayId: Long): List<SegmentEntity>
    @Query("SELECT * FROM jumps WHERE dayId = :dayId ORDER BY timeMs") fun observeJumps(dayId: Long): Flow<List<JumpEntity>>
    @Query("SELECT * FROM samples WHERE dayId = :dayId ORDER BY timeMs") suspend fun samples(dayId: Long): List<SampleEntity>

    @Query(
        "SELECT timeMs, COALESCE(baroAltM, gpsAltM) AS altM FROM samples " +
            "WHERE dayId = :dayId AND COALESCE(baroAltM, gpsAltM) IS NOT NULL ORDER BY timeMs",
    )
    fun observeAltitude(dayId: Long): Flow<List<AltitudePoint>>
}

@Database(entities = [DayEntity::class, SegmentEntity::class, JumpEntity::class, SampleEntity::class], version = 1)
@TypeConverters(Converters::class)
abstract class BaliseDb : RoomDatabase() {
    abstract fun dayDao(): DayDao

    companion object {
        fun build(context: Context): BaliseDb =
            Room.databaseBuilder(context.applicationContext, BaliseDb::class.java, "balise.db").build()
    }
}
