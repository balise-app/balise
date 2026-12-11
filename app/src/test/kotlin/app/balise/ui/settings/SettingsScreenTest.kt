package app.balise.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.balise.core.model.Settings
import app.balise.core.model.Sport
import app.balise.core.ui.BaliseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h1800dp")
class SettingsScreenTest {
    @get:Rule val rule = createComposeRule()

    private fun show(initial: Settings = Settings()) {
        rule.setContent {
            var s by remember { mutableStateOf(initial) }
            BaliseTheme {
                SettingsScreen(
                    SettingsUiState(settings = s), hasBarometer = false, permissionsOk = true,
                    actions = SettingsActions(onSport = { s = s.copy(sport = it) }, onStepAirtime = { s = s.copy(minAirtimeS = stepAirtime(s.minAirtimeS, it)) }),
                    contentPadding = PaddingValues(), version = "0.1.0",
                )
            }
        }
    }

    @Test fun stanceRowOnlyForBoard() {
        show()
        rule.onNodeWithText("Stance").assertDoesNotExist()
        rule.onNodeWithText("Board").performClick()
        rule.onNodeWithText("Stance").assertExists()
        rule.onNodeWithText("Ski").performClick()
        rule.onNodeWithText("Stance").assertDoesNotExist()
    }

    @Test fun stepperStaysBetweenOneAndFiveTenths() {
        show()
        repeat(6) { rule.onNodeWithContentDescription("More airtime").performScrollTo().performClick() }
        rule.onNodeWithText("0.5 s").assertExists()
        rule.onNodeWithContentDescription("More airtime").assertIsNotEnabled()
        repeat(6) { rule.onNodeWithContentDescription("Less airtime").performClick() }
        rule.onNodeWithText("0.1 s").assertExists()
        rule.onNodeWithContentDescription("Less airtime").assertIsNotEnabled()
    }

    @Test fun noBarometerExplains() {
        show(Settings(sport = Sport.Board))
        rule.onNodeWithText("Not found").assertExists()
        rule.onNodeWithText("Not on this phone. Altitude comes from map elevation data, jump height from airtime only.").assertExists()
    }

    @Test fun stepAirtimeMath() {
        assertEquals(0.3, stepAirtime(0.2, 1), 0.0)
        assertEquals(0.5, stepAirtime(0.5, 1), 0.0)
        assertEquals(0.1, stepAirtime(0.1, -1), 0.0)
    }
}
