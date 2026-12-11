package app.balise.ui.common.charts

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** True when the user turned animations off (Settings > Accessibility > Remove animations sets the scale to 0). */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * 0 to 1 once, on first composition only: recomposition does not restart it.
 * Read `.value` in the draw phase so the animation never recomposes.
 */
@Composable
fun rememberEntrance(durationMs: Int = 1200, delayMs: Int = 0): State<Float> {
    val reduced = rememberReducedMotion()
    val anim = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduced) anim.snapTo(1f) else anim.animateTo(1f, tween(durationMs, delayMs, FastOutSlowInEasing))
    }
    return anim.asState()
}

/** The mockup's "rise": fade in while sliding up 10 dp, once. Static with reduced motion. */
@Composable
fun Modifier.riseIn(delayMs: Int = 0, durationMs: Int = 450): Modifier {
    val progress = rememberEntrance(durationMs, delayMs)
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 10.dp.toPx()
    }
}

private val PulseSpec: InfiniteRepeatableSpec<Float> = infiniteRepeatable(tween(1400, easing = LinearOutSlowInEasing), RepeatMode.Restart)

/** Pulse ring progress 0 to 1 that repeats; a constant 0 with reduced motion. */
@Composable
fun rememberPulse(): State<Float> {
    if (rememberReducedMotion()) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, PulseSpec, label = "pulse")
}
