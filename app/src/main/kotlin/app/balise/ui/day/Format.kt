package app.balise.ui.day

import app.balise.core.model.Difficulty
import app.balise.core.model.PisteMatch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Shared text formatting for the Live, Day, Run and Air screens. English copy, no "·". */
internal object Fmt {
    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val dayCap = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    /** 3840 -> "3 840" with a no-break space, as in the mockups. */
    fun int(v: Double): String = "%,d".format(Locale.US, v.roundToLong()).replace(',', ' ')

    fun oneDecimal(v: Double): String = "%.1f".format(Locale.US, v)
    fun twoDecimals(v: Double): String = "%.2f".format(Locale.US, v)

    /** "−710 m" with a true minus sign. */
    fun drop(m: Double): String = "−${int(abs(m))} m"

    fun time(ms: Long, zone: ZoneId): String = hm.format(Instant.ofEpochMilli(ms).atZone(zone))
    fun dayCaption(epochDay: Long): String = dayCap.format(LocalDate.ofEpochDay(epochDay))
    fun dayMonth(epochDay: Long): String = dayMonth.format(LocalDate.ofEpochDay(epochDay))
    fun dayMonthYear(epochDay: Long): String = dayMonthYear.format(LocalDate.ofEpochDay(epochDay))

    /** Whole minutes, rounded, at least 1. */
    fun minutes(ms: Long): Long = ((ms + 30_000) / 60_000).coerceAtLeast(1)

    /** 3:04 for hours:minutes. */
    fun hoursMinutes(ms: Long): String { val m = ms / 60_000; return "%d:%02d".format(m / 60, m % 60) }

    /** 5:12 for minutes:seconds. */
    fun minutesSeconds(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

    /** h:mm:ss for the REC chip. */
    fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) }

    fun difficultyName(d: Difficulty): String = when (d) {
        Difficulty.Green -> "Green"; Difficulty.Blue -> "Blue"; Difficulty.Red -> "Red"; Difficulty.Black -> "Black"; Difficulty.OffPiste -> "Off-piste"
    }
}

/** Number for the piste disc: the OSM ref, else the digits of the label ("Piste 12" -> "12"). */
internal fun PisteMatch.number(): String? = way?.ref ?: Regex("\\d+").find(label)?.value
