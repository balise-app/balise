package app.balise.ui.day

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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

// SDK 34: Robolectric's SDK 35+ sandboxes need Java 21 and the test JVM is 17.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h2400dp")
class DayScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun rendersSixRunsFromFakes() {
        var opened: Pair<Long, Int>? = null
        val vm = DayViewModel(FakeDayRepository(listOf(Fakes.dayDetail)))
        rule.setContent { BaliseTheme { DayRoute(vm, { d, i -> opened = d to i }, {}, PaddingValues()) } }

        rule.onNodeWithText("6 runs, 3 840 m").assertExists()
        rule.onAllNodes(hasText("Piste ", substring = true)).assertCountEquals(5)
        rule.onNodeWithText("Off-piste, east bowl").assertExists()
        rule.onAllNodesWithText("Lift", substring = true).assertCountEquals(5)

        rule.onAllNodesWithText("Piste 12")[1].performClick()
        assertEquals(1L to 2, opened)
    }

    @Test fun powderToggleWritesToRepository() {
        val repo = FakeDayRepository(listOf(Fakes.dayDetail))
        val vm = DayViewModel(repo)
        rule.setContent { BaliseTheme { DayRoute(vm, { _, _ -> }, {}, PaddingValues()) } }
        rule.onNodeWithText("Tag powder").performClick()
        rule.onNodeWithText("Powder day").assertExists()
        assertEquals(true, repo.store.value.single().summary.powder)
    }
}
