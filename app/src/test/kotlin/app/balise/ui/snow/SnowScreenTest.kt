package app.balise.ui.snow

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.balise.core.fake.Fakes
import app.balise.core.ui.BaliseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h1400dp")
class SnowScreenTest {
    @get:Rule val rule = createComposeRule()

    // Fakes.snow starts on a Thursday: THU 4, FRI 0, SAT 0, SUN 12, MON 18, TUE 2, WED 0.
    @Test fun selectingADayUpdatesTheDetailLine() {
        rule.setContent {
            var sel by remember { mutableIntStateOf(4) }
            BaliseTheme {
                SnowScreen(SnowUiState(loading = false, resort = "[RESORT]", report = Fakes.snow, selectedDay = sel), { sel = it }, {}, {}, {}, PaddingValues())
            }
        }
        rule.onNodeWithText("Monday: 18 cm of new snow expected, a powder day").assertIsDisplayed()
        rule.onNodeWithText("FRI", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Friday: no new snow expected").assertIsDisplayed()
        rule.onNodeWithText("THU", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Thursday: 4 cm of new snow expected").assertIsDisplayed()
    }

    @Test fun groupedUsesSpacesAndTrueMinus() {
        assertEquals("5 210", grouped(5210))
        assertEquals("−6", grouped(-6))
        assertEquals("140", grouped(140))
    }
}
