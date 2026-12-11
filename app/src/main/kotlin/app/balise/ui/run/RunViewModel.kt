package app.balise.ui.run

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.balise.core.model.DayDetail
import app.balise.core.model.Jump
import app.balise.core.model.LatLon
import app.balise.core.model.RunSegment
import app.balise.core.repo.DayRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class RunUi(
    val run: RunSegment? = null,
    /** 0-based among the day's runs. */
    val index: Int = 0,
    val runCount: Int = 0,
    val jumps: List<Jump> = emptyList(),
    /** Line drawn on the map. */
    val track: List<LatLon> = emptyList(),
    /** (distanceKm, speedKmh) along the run; empty until the repository exposes track points. */
    val speedProfile: List<Pair<Double, Double>> = emptyList(),
    val loading: Boolean = true,
)

class RunViewModel(repo: DayRepository, dayId: Long, runIndex: Int) : ViewModel() {
    val state: StateFlow<RunUi> = repo.observeDay(dayId).map { runUi(it, runIndex) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RunUi())
}

internal fun runUi(detail: DayDetail?, runIndex: Int): RunUi {
    val runs = detail?.segments?.filterIsInstance<RunSegment>().orEmpty()
    val run = runs.getOrNull(runIndex) ?: return RunUi(loading = false)
    val jumps = detail!!.jumps.filter { it.timeMs in run.startMs..run.endMs }
    // shortcut: DayDetail has no per-segment track points, so the line is the matched OSM piste (else the jump spots);
    // switch to the recorded samples once DayRepository exposes them per segment.
    val track = run.piste.way?.points ?: jumps.map { it.position }
    return RunUi(run, runIndex, runs.size, jumps, track, loading = false)
}
