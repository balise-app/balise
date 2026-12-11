package app.balise.core.data

import android.content.Context
import android.content.SharedPreferences
import app.balise.core.model.Settings
import app.balise.core.repo.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SharedPrefsSettingsRepository(context: Context) : SettingsRepository {
    private val prefs = context.applicationContext.getSharedPreferences("balise_settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(prefs.read())
    private val mutex = Mutex()

    override val settings: StateFlow<Settings> = state.asStateFlow()

    override suspend fun update(change: (Settings) -> Settings) = mutex.withLock {
        val next = change(state.value)
        prefs.edit().apply {
            putString("sport", next.sport.name)
            putString("stance", next.stance.name)
            putString("units", next.units.name)
            putBoolean("autoSplit", next.autoSplit)
            putString("minAirtimeS", next.minAirtimeS.toString())
            putBoolean("powderSensor", next.powderSensor)
            putBoolean("resortLeaderboards", next.resortLeaderboards)
            putBoolean("onboarded", next.onboarded)
        }.apply()
        state.value = next
    }

    private fun SharedPreferences.read(): Settings {
        val d = Settings()
        return Settings(
            sport = enumOr(getString("sport", null), d.sport),
            stance = enumOr(getString("stance", null), d.stance),
            units = enumOr(getString("units", null), d.units),
            autoSplit = getBoolean("autoSplit", d.autoSplit),
            minAirtimeS = getString("minAirtimeS", null)?.toDoubleOrNull() ?: d.minAirtimeS,
            powderSensor = getBoolean("powderSensor", d.powderSensor),
            resortLeaderboards = getBoolean("resortLeaderboards", d.resortLeaderboards),
            onboarded = getBoolean("onboarded", d.onboarded),
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
