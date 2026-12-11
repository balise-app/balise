package app.balise.ui.air

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.balise.core.fake.Fakes
import app.balise.core.ui.BaliseTheme
import app.balise.ui.day.FakeDayRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// SDK 34: Robolectric's SDK 35+ sandboxes need Java 21 and the test JVM is 17.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h2400dp")
class AirScreenTest {
    @get:Rule val rule = createComposeRule()

    /** An earlier day this season with one bigger jump (1.32 s). */
    private val earlier = Fakes.dayDetail.let { d ->
        d.copy(
            summary = d.summary.copy(dayId = 2, dateEpochDay = d.summary.dateEpochDay - 5),
            jumps = listOf(d.jumps.first().copy(timeMs = d.jumps.first().timeMs - 5 * 86_400_000L, airtimeS = 1.32, heightM = 2.1)),
        )
    }

    @Test fun periodSwitchChangesHeroLabel() {
        val vm = AirViewModel(FakeDayRepository(listOf(Fakes.dayDetail, earlier)))
        rule.setContent { BaliseTheme { AirRoute(vm, PaddingValues()) } }

        rule.onNodeWithText("BIGGEST JUMP TODAY").assertExists()
        rule.onNodeWithText("0.94").assertExists()
        rule.onNodeWithText("0.38 s to beat it").assertExists()

        rule.onNodeWithText("Season").performClick()
        rule.onNodeWithText("BIGGEST JUMP THIS SEASON").assertExists()
        rule.onNodeWithText("1.32").assertExists()
        rule.onNodeWithText("TOP 9 OF 10 JUMPS").assertExists()

        rule.onNodeWithText("Best ever").performClick()
        rule.onNodeWithText("BIGGEST JUMP EVER").assertExists()
    }

    @Test fun todayCopyMatchesMockup() {
        val ui = airUi(listOf(Fakes.dayDetail), AirPeriod.Today)
        assertEquals("9 JUMPS, 4.1 S IN THE AIR", ui.listCap)
        // Fakes time jumps every 20 min from 09:32, so the place comes from whichever run covers that time
        assertEquals(true, ui.heroSub.startsWith("About 1.1 m high, "))
        assertNull(airUi(emptyList(), AirPeriod.Today).best)
    }
}
