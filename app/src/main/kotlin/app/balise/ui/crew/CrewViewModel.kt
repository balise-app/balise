package app.balise.ui.crew

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.balise.core.model.LatLon
import app.balise.core.model.Units
import app.balise.core.repo.AuthRepository
import app.balise.core.repo.BoardMetric
import app.balise.core.repo.BoardRow
import app.balise.core.repo.BoardScope
import app.balise.core.repo.Friend
import app.balise.core.repo.FriendPosition
import app.balise.core.repo.FriendsRepository
import app.balise.core.repo.LeaderboardRepository
import app.balise.core.repo.LiveLocationRepository
import app.balise.core.repo.PisteRepository
import app.balise.core.repo.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class CrewUiState(
    val signedIn: Boolean = false,
    val sharing: Boolean = false,
    val friends: List<Friend> = emptyList(),
    /** Friends' live spots; empty while sharing is off. */
    val positions: List<FriendPosition> = emptyList(),
    val me: LatLon? = null,
    val resort: String? = null,
    val scope: BoardScope = BoardScope.Friends,
    val metric: BoardMetric = BoardMetric.Vertical,
    val rows: List<BoardRow> = emptyList(),
    val units: Units = Units.Metric,
    val nowMs: Long = 0,
)

private data class Local(val scope: BoardScope = BoardScope.Friends, val metric: BoardMetric = BoardMetric.Vertical, val me: LatLon? = null, val resort: String? = null)

/**
 * [sharing] is today's live-location opt-in. The recording service reads it to push positions and sets it false at Stop.
 * The resort name doubles as the board's resort id.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CrewViewModel(
    auth: AuthRepository,
    friends: FriendsRepository,
    private val boards: LeaderboardRepository,
    private val live: LiveLocationRepository,
    settings: SettingsRepository,
    pistes: PisteRepository,
    positionProvider: suspend () -> LatLon?,
    private val sharing: MutableStateFlow<Boolean> = MutableStateFlow(false),
    private val today: () -> Long = { LocalDate.now().toEpochDay() },
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val local = MutableStateFlow(Local())

    init {
        viewModelScope.launch {
            val me = runCatching { positionProvider() }.getOrNull() ?: return@launch
            local.update { it.copy(me = me) }
            val resort = runCatching { pistes.resortNear(me) }.getOrNull()
            local.update { it.copy(resort = resort) }
        }
    }

    private val rows = local.flatMapLatest { l ->
        if (l.scope == BoardScope.Resort && l.resort == null) flowOf(emptyList())
        else boards.board(l.scope, l.metric, l.resort, today()).catch { emit(emptyList()) }
    }

    private val positions = sharing.flatMapLatest { on -> if (on) live.friendsPositions().catch { emit(emptyList()) } else flowOf(emptyList()) }

    private val social = combine(auth.account.catch { emit(null) }, friends.friends().catch { emit(emptyList()) }, settings.settings) { a, f, s -> Triple(a, f, s) }

    val state: StateFlow<CrewUiState> = combine(social, positions, rows, local, sharing) { (account, fr, s), pos, r, l, on ->
        CrewUiState(account != null, on, fr, pos, l.me, l.resort, l.scope, l.metric, r, s.units, clock())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CrewUiState())

    fun setSharing(on: Boolean) {
        sharing.value = on
        if (!on) viewModelScope.launch { runCatching { live.stopSharing() } }
    }

    fun setScope(scope: BoardScope) = local.update { it.copy(scope = scope) }
    fun setMetric(metric: BoardMetric) = local.update { it.copy(metric = metric) }
}
