package app.balise.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.Manrope
import app.balise.core.ui.Sym
import kotlinx.coroutines.launch

/** How long the rider holds before the day stops: long enough that a glove bump never ends a day. */
internal const val HOLD_TO_STOP_MS = 1_500L

private val Shape = RoundedCornerShape(20.dp)

/**
 * Press and hold for [HOLD_TO_STOP_MS] to call [onStop]; releasing early resets the fill.
 * Timing comes from the frame clock, not an animation, so "remove animations" cannot shorten the hold.
 * TalkBack users get a "Stop the day" custom action instead.
 */
@Composable
fun HoldToStopButton(onStop: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnStop by rememberUpdatedState(onStop)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val progress = remember { mutableFloatStateOf(0f) }
    val holding by remember { derivedStateOf { progress.floatValue > 0f } }
    Row(
        modifier.fillMaxWidth().height(64.dp).shadow(8.dp, Shape, spotColor = Balise.Ink).clip(Shape).background(Balise.Ink)
            .drawBehind { drawRect(Balise.Red, size = size.copy(width = size.width * progress.floatValue)) }
            .semantics {
                role = Role.Button
                contentDescription = "Hold for 1.5 seconds to stop the day"
                customActions = listOf(CustomAccessibilityAction("Stop the day") { currentOnStop(); true })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val hold = scope.launch {
                        val start = androidx.compose.runtime.withFrameMillis { it }
                        while (true) {
                            val f = ((androidx.compose.runtime.withFrameMillis { it } - start).toFloat() / HOLD_TO_STOP_MS).coerceAtMost(1f)
                            progress.floatValue = f
                            if (f >= 1f) break
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnStop()
                    }
                    waitForUpOrCancellation()
                    if (hold.isActive) { hold.cancel(); progress.floatValue = 0f }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BaliseIcon(Sym.StopCircle, size = 26.dp, tint = Color.White, filled = true)
        Text(if (holding) "Keep holding" else "Hold to stop the day", color = Color.White, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
    }
}
