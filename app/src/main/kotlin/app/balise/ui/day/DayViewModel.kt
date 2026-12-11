package app.balise.ui.day

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.balise.core.model.DayDetail
import app.balise.core.model.DaySummary
import app.balise.core.repo.DayRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [days] newest first; [detail] is the selected day (the latest unless the user picked another). */
data class DayUi(val days: List<DaySummary> = emptyList(), val detail: DayDetail? = null, val loading: Boolean = true)

class DayViewModel(private val repo: DayRepository) : ViewModel() {
    private val picked = MutableStateFlow<Long?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<DayUi> = combine(repo.observeDays(), picked) { days, id ->
        val sorted = days.sortedByDescending { it.dateEpochDay }
        sorted to (sorted.firstOrNull { it.dayId == id } ?: sorted.firstOrNull())?.dayId
    }.flatMapLatest { (days, id) ->
        if (id == null) flowOf(DayUi(days, null, loading = false)) else repo.observeDay(id).map { DayUi(days, it, loading = false) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayUi())

    fun selectDay(dayId: Long) { picked.value = dayId }

    fun togglePowder() {
        val s = state.value.detail?.summary ?: return
        viewModelScope.launch { repo.setPowder(s.dayId, !s.powder) }
    }
}
