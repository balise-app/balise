package app.balise.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.balise.core.model.Settings
import app.balise.core.model.Sport
import app.balise.core.model.Stance
import app.balise.core.model.Units
import app.balise.core.repo.Account
import app.balise.core.repo.AuthRepository
import app.balise.core.repo.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val ONBOARDING_STEPS = 4

data class OnboardingUiState(
    /** 0 welcome, 1 sign in, 2 sport and units, 3 permissions. */
    val step: Int = 0,
    val settings: Settings = Settings(),
    val account: Account? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

/** Which of the three recording permissions are granted; the caller checks them (recording module helpers). */
data class PermissionStatus(val location: Boolean = false, val notifications: Boolean = false, val battery: Boolean = false)

private data class StepState(val step: Int = 0, val busy: Boolean = false, val error: String? = null)

class OnboardingViewModel(
    private val settings: SettingsRepository,
    private val auth: AuthRepository,
) : ViewModel() {
    private val local = MutableStateFlow(StepState())

    val state: StateFlow<OnboardingUiState> = combine(local, settings.settings, auth.account.catch { emit(null) }) { l, s, a ->
        OnboardingUiState(l.step, s, a, l.busy, l.error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingUiState(settings = settings.settings.value))

    fun next() = local.update { it.copy(step = (it.step + 1).coerceAtMost(ONBOARDING_STEPS - 1), error = null) }
    fun back() = local.update { it.copy(step = (it.step - 1).coerceAtLeast(0), error = null) }

    fun setSport(sport: Sport) = change { it.copy(sport = sport) }
    fun setStance(stance: Stance) = change { it.copy(stance = stance) }
    fun setUnits(units: Units) = change { it.copy(units = units) }

    /** [activity] is the Activity Credential Manager needs; it is not kept. */
    fun signInWithGoogle(activity: Any) = signIn { auth.signInWithGoogle(activity) }

    fun signInWithEmail(email: String, password: String, create: Boolean) = signIn { auth.signInWithEmail(email.trim(), password, create) }

    /** Marks onboarding done; navigate away after calling this. */
    fun finish() = change { it.copy(onboarded = true) }

    private fun signIn(block: suspend () -> Result<Account>) {
        if (local.value.busy) return
        local.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val r = block()
            local.update { it.copy(busy = false, error = r.exceptionOrNull()?.let { "Sign-in failed. Check your details and your connection." }) }
            if (r.isSuccess) next()
        }
    }

    private fun change(f: (Settings) -> Settings) { viewModelScope.launch { settings.update(f) } }
}
