package app.balise.ui.onboarding

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.balise.core.ui.BaliseTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp")
class OnboardingScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun stepsAdvanceAndStanceShowsOnlyForSnowboard() {
        var done = false
        var locationAsked = false
        rule.setContent {
            var s by remember { mutableStateOf(OnboardingUiState()) }
            BaliseTheme {
                OnboardingScreen(
                    s, PermissionStatus(notifications = true),
                    OnboardingActions(
                        onNext = { s = s.copy(step = (s.step + 1).coerceAtMost(3)) },
                        onBack = { s = s.copy(step = s.step - 1) },
                        onSport = { s = s.copy(settings = s.settings.copy(sport = it)) },
                        onRequestLocation = { locationAsked = true },
                        onDone = { done = true },
                    ),
                    PaddingValues(),
                )
            }
        }
        rule.onNodeWithContentDescription("Step 1 of 4").assertExists()
        rule.onNodeWithText("Get started").performClick()
        rule.onNodeWithText("Sign in to ride with your crew").assertExists()
        rule.onNodeWithText("Skip for now").performClick()
        rule.onNodeWithText("What do you ride?").assertExists()
        rule.onNodeWithText("STANCE").assertDoesNotExist()
        rule.onNodeWithText("Snowboard").performClick()
        rule.onNodeWithText("STANCE").assertExists()
        rule.onNodeWithText("Ski").performClick()
        rule.onNodeWithText("STANCE").assertDoesNotExist()
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("Skip for now").assertExists()
        rule.onNodeWithText("Skip for now").performClick()
        rule.onNodeWithText("Continue").performClick()
        rule.onNodeWithText("Before your first run").assertExists()
        rule.onNodeWithContentDescription("Notifications is on").assertExists()
        rule.onNodeWithContentDescription("Allow Location, all the time").performClick()
        rule.onNodeWithText("Start riding").performClick()
        assertTrue(locationAsked)
        assertTrue(done)
    }
}
