package app.balise.ui.snow

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.balise.core.model.LatLon
import app.balise.core.model.SnowReport
import app.balise.core.repo.DayRepository
import app.balise.core.repo.PisteRepository
import app.balise.core.repo.SnowRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A run the powder sensor thinks was powder. [run] reads like "off-piste run at 10:40". */
data class PowderCandidate(val dayId: Long, val run: String)

data class SnowUiState(
    val loading: Boolean = true,
    val offline: Boolean = false,
    val resort: String? = null,
    val report: SnowReport? = null,
    /** Index into report.forecast. */
    val selectedDay: Int = 0,
    val powder: PowderCandidate? = null,
    /** null: not answered yet. */
    val powderAnswer: Boolean? = null,
)

/**
 * Snow report for the last known position.
 * [powderCandidates] comes from the experimental sensor; it should emit null when the sensor is off in Settings.
 */
class SnowViewModel(
    private val snow: SnowRepository,
    private val pistes: PisteRepository,
    private val days: DayRepository,
    private val positionProvider: suspend () -> LatLon?,
    powderCandidates: Flow<PowderCandidate?> = flowOf(null),
) : ViewModel() {
    private val _state = MutableStateFlow(SnowUiState())
    val state: StateFlow<SnowUiState> = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            powderCandidates.collect { c -> _state.update { if (it.powder == c) it else it.copy(powder = c, powderAnswer = null) } }
        }
    }

    fun refresh() {
        _state.update { it.copy(loading = true, offline = false) }
        viewModelScope.launch {
            try {
                // shortcut: no fix yet means no report; the screen shows the offline card with Retry.
                val at = positionProvider() ?: error("no position")
                val report = snow.report(at)
                val resort = runCatching { pistes.resortNear(at) }.getOrNull()
                _state.update { it.copy(loading = false, report = report, resort = resort, selectedDay = defaultDay(report)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(loading = false, offline = true) }
            }
        }
    }

    fun selectDay(index: Int) = _state.update { it.copy(selectedDay = index) }

    fun answerPowder(yes: Boolean) {
        val c = _state.value.powder ?: return
        _state.update { it.copy(powderAnswer = yes) }
        if (yes) viewModelScope.launch { days.setPowder(c.dayId, true) }
    }

    fun undoPowder() {
        val s = _state.value
        val c = s.powder ?: return
        _state.update { it.copy(powderAnswer = null) }
        if (s.powderAnswer == true) viewModelScope.launch { days.setPowder(c.dayId, false) }
    }

    private fun defaultDay(r: SnowReport) = r.forecast.indices.maxByOrNull { r.forecast[it].snowCm } ?: 0
}
