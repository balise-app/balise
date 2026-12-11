package app.balise.ui.live

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.balise.core.fake.Fakes
import app.balise.core.model.LiveState
import app.balise.core.model.Sport
import app.balise.core.ui.BaliseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// SDK 34: Robolectric's SDK 35+ sandboxes need Java 21 and the test JVM is 17.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h2400dp")
class LiveScreenTest {
    @get:Rule val rule = createComposeRule()

    private var stops = 0
    private var starts = 0

    private fun show(live: LiveState) = rule.setContent {
        BaliseTheme { LiveScreen(LiveUi(live, Sport.Ski), {}, { starts++ }, { stops++ }, {}, {}, PaddingValues(), nowMs = { live.startedAtMs ?: 0L }) }
    }

    private fun hold(ms: Long) {
        rule.mainClock.autoAdvance = false
        val button = rule.onNodeWithContentDescription("Hold for 1.5 seconds to stop the day")
        button.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(ms)
        button.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(100)
    }

    @Test fun releasingEarlyDoesNotStop() {
        show(Fakes.live)
        hold(1_000)
        assertEquals(0, stops)
        rule.onNodeWithText("Hold to stop the day").assertExists()
    }

    @Test fun fullHoldStopsOnce() {
        show(Fakes.live)
        hold(1_600)
        assertEquals(1, stops)
    }

    @Test fun idleShowsStart() {
        show(LiveState())
        rule.onNodeWithText("Start skiing").performClick()
        assertEquals(1, starts)
    }
}
