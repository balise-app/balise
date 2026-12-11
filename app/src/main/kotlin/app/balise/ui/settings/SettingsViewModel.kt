package app.balise.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.balise.core.model.Settings
import app.balise.core.model.Sport
import app.balise.core.model.Stance
import app.balise.core.model.Units
import app.balise.core.repo.Account
import app.balise.core.repo.AuthRepository
import app.balise.core.repo.FriendsRepository
import app.balise.core.repo.PisteRepository
import app.balise.core.repo.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class SettingsUiState(
    val settings: Settings = Settings(),
    val account: Account? = null,
    val friends: Int = 0,
    val requests: Int = 0,
    val offlineAreas: List<String> = emptyList(),
)

/** Smallest-jump stepper: 0.1 s steps, kept between 0.1 and 0.5 s. Works in tenths so 0.2 + 0.1 stays 0.3. */
fun stepAirtime(current: Double, steps: Int): Double = ((current * 10).roundToInt() + steps).coerceIn(1, 5) / 10.0

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val settings: SettingsRepository,
    private val auth: AuthRepository,
    friends: FriendsRepository,
    pistes: PisteRepository,
) : ViewModel() {
    private val account = auth.account.catch { emit(null) }
    private val social = account.flatMapLatest { a ->
        if (a == null) flowOf(0 to 0)
        else combine(friends.friends(), friends.requests()) { f, r -> f.size to r.size }.catch { emit(0 to 0) }
    }

    val state: StateFlow<SettingsUiState> = combine(settings.settings, account, social, pistes.cachedAreas().catch { emit(emptyList()) }) { s, a, (f, r), areas ->
        SettingsUiState(s, a, f, r, areas)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(settings.settings.value))

    private fun change(f: (Settings) -> Settings) { viewModelScope.launch { settings.update(f) } }

    fun setSport(sport: Sport) = change { it.copy(sport = sport) }
    fun setStance(stance: Stance) = change { it.copy(stance = stance) }
    fun setUnits(units: Units) = change { it.copy(units = units) }
    fun setAutoSplit(on: Boolean) = change { it.copy(autoSplit = on) }
    fun stepMinAirtime(steps: Int) = change { it.copy(minAirtimeS = stepAirtime(it.minAirtimeS, steps)) }
    fun setPowderSensor(on: Boolean) = change { it.copy(powderSensor = on) }
    fun setResortBoards(on: Boolean) = change { it.copy(resortLeaderboards = on) }
    fun signOut() { viewModelScope.launch { auth.signOut() } }
}
