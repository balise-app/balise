package app.balise.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.balise.core.model.Settings
import app.balise.core.model.Sport
import app.balise.core.model.Stance
import app.balise.core.model.Units
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SharedPrefsSettingsRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun defaultsThenRoundTrip() = runTest {
        val repo = SharedPrefsSettingsRepository(context)
        assertEquals(Settings(), repo.settings.value)
        val changed = Settings(Sport.Board, Stance.Goofy, Units.Imperial, false, 0.35, false, true, true)
        repo.update { changed }
        assertEquals(changed, repo.settings.value)
        // A fresh instance reads the same values back from disk.
        assertEquals(changed, SharedPrefsSettingsRepository(context).settings.value)
    }
}
