package app.balise.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.balise.core.model.LiveState
import app.balise.core.model.Settings
import app.balise.core.model.Sport
import app.balise.core.repo.Recorder
import app.balise.core.repo.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [sport] is the settings sport. shortcut: Recorder has no setSport, so a mid-day toggle applies from the next Start; add Recorder.setSport to change the open day. */
data class LiveUi(val live: LiveState, val sport: Sport)

class LiveViewModel(private val recorder: Recorder, private val settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<LiveUi> = combine(recorder.state, settings.settings, ::toUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toUi(recorder.state.value, settings.settings.value))

    fun start() = recorder.start(settings.settings.value.sport)
    fun stop() = recorder.stop()
    fun setSport(sport: Sport) { viewModelScope.launch { settings.update { it.copy(sport = sport) } } }

    private fun toUi(live: LiveState, s: Settings) = LiveUi(live, s.sport)
}
