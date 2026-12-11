package app.balise.ui.crew

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.balise.core.model.Units
import app.balise.core.repo.BoardMetric
import app.balise.core.ui.BaliseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h1400dp")
class CrewScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun metricChipsSwitchTheUnit() {
        rule.setContent {
            var metric by remember { mutableStateOf(BoardMetric.Vertical) }
            BaliseTheme {
                CrewScreen(previewCrew.copy(metric = metric), {}, {}, { metric = it }, {}, PaddingValues(), map = { _, _, _ -> })
            }
        }
        rule.onNodeWithText("5 210 m").assertIsDisplayed()
        rule.onNodeWithText("Speed").performClick()
        rule.onNodeWithText("5210 km/h").assertIsDisplayed()
        rule.onNodeWithText("Air").performClick()
        rule.onNodeWithText("5210.00 s").assertIsDisplayed()
    }

    @Test fun signedOutShowsSignIn() {
        var asked = false
        rule.setContent { BaliseTheme { CrewScreen(CrewUiState(), {}, {}, {}, { asked = true }, PaddingValues(), map = { _, _, _ -> }) } }
        rule.onNodeWithText("Sign in").performClick()
        assertEquals(true, asked)
    }

    @Test fun formats() {
        assertEquals("3 840 m", boardValue(BoardMetric.Vertical, 3840.0, Units.Metric))
        assertEquals("44 mph", boardValue(BoardMetric.Speed, 71.0, Units.Imperial))
        assertEquals("0.94 s", boardValue(BoardMetric.Air, 0.94, Units.Metric))
        assertEquals("now", ago(30_000))
        assertEquals("3 min ago", ago(180_000))
    }
}
