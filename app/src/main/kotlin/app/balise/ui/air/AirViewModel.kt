package app.balise.ui.air

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.balise.core.model.DayDetail
import app.balise.core.model.Jump
import app.balise.core.model.RunSegment
import app.balise.core.repo.DayRepository
import app.balise.ui.day.Fmt
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

enum class AirPeriod(val label: String) { Today("Today"), Season("Season"), BestEver("Best ever") }

/** A jump with the day it happened and where ("east bowl", "Piste 12"). */
data class AirJump(val jump: Jump, val epochDay: Long, val place: String?)

data class AirUi(
    val period: AirPeriod = AirPeriod.Today,
    val heroCap: String = "BIGGEST JUMP TODAY",
    val best: AirJump? = null,
    /** Where the best jump was ("east bowl", "12 Dec"). The screen adds the height in the user's units. */
    val heroSub: String = "",
    val listCap: String = "",
    /** Top 9, biggest first. */
    val jumps: List<Jump> = emptyList(),
    /** Only on Today. */
    val seasonBest: AirJump? = null,
)

class AirViewModel(private val repo: DayRepository) : ViewModel() {
    private val period = MutableStateFlow(AirPeriod.Today)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val details = repo.observeDays().flatMapLatest { days ->
        // combine() of an empty list never emits, so no days needs its own branch
        if (days.isEmpty()) flowOf(emptyList()) else combine(days.map { repo.observeDay(it.dayId) }) { it.filterNotNull() }
    }

    val state: StateFlow<AirUi> = combine(details, period, ::airUi).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AirUi())

    fun selectPeriod(p: AirPeriod) { period.value = p }
}

private const val TOP = 9

/** Season start: 1 August before [day]. shortcut: northern-hemisphere season, add a per-resort season when southern resorts matter. */
internal fun seasonStart(day: Long): Long {
    val d = LocalDate.ofEpochDay(day)
    val aug = LocalDate.of(if (d.monthValue >= 8) d.year else d.year - 1, 8, 1)
    return aug.toEpochDay()
}

private fun DayDetail.airJumps(): List<AirJump> = jumps.map { j ->
    val run = segments.firstOrNull { it is RunSegment && j.timeMs in it.startMs..it.endMs } as RunSegment?
    AirJump(j, summary.dateEpochDay, run?.piste?.label?.removePrefix("Off-piste, "))
}

internal fun airUi(days: List<DayDetail>, period: AirPeriod): AirUi {
    val latest = days.maxByOrNull { it.summary.dateEpochDay }
    val all = days.flatMap { it.airJumps() }
    val season = latest?.let { l -> seasonStart(l.summary.dateEpochDay) }?.let { s -> all.filter { it.epochDay >= s } }.orEmpty()
    val pool = when (period) {
        AirPeriod.Today -> latest?.airJumps().orEmpty()
        AirPeriod.Season -> season
        AirPeriod.BestEver -> all
    }.sortedByDescending { it.jump.airtimeS }
    val best = pool.firstOrNull()
    val total = pool.size
    val airSum = pool.sumOf { it.jump.airtimeS }
    val listCap = if (period == AirPeriod.Today || total <= TOP) "$total ${if (total == 1) "JUMP" else "JUMPS"}, ${Fmt.oneDecimal(airSum)} S IN THE AIR" else "TOP $TOP OF $total JUMPS"
    val sub = best?.let {
        val where = when (period) {
            AirPeriod.Today -> it.place
            AirPeriod.Season -> Fmt.dayMonth(it.epochDay)
            AirPeriod.BestEver -> if (season.any { s -> s.jump == it.jump }) "${Fmt.dayMonth(it.epochDay)} this season" else Fmt.dayMonthYear(it.epochDay)
        }
        where.orEmpty()
    } ?: "No jumps yet. Free fall of 0.2 s or more counts."
    return AirUi(
        period = period,
        heroCap = when (period) { AirPeriod.Today -> "BIGGEST JUMP TODAY"; AirPeriod.Season -> "BIGGEST JUMP THIS SEASON"; AirPeriod.BestEver -> "BIGGEST JUMP EVER" },
        best = best, heroSub = sub, listCap = listCap,
        jumps = pool.take(TOP).map { it.jump },
        seasonBest = if (period == AirPeriod.Today) season.maxByOrNull { it.jump.airtimeS } else null,
    )
}
