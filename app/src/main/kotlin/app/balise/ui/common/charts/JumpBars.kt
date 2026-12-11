package app.balise.ui.common.charts

import app.balise.ui.day.LocalUnits
import app.balise.ui.day.Fmt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.balise.core.model.Jump
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseType
import app.balise.core.ui.color
import java.util.Locale

/**
 * Jump list rows: piste-colour dot, airtime, a bar scaled to [topS], estimated height.
 * Bars grow once on first composition, staggered top to bottom.
 */
@Composable
fun JumpBars(jumps: List<Jump>, topS: Double, modifier: Modifier = Modifier) {
    Column(modifier) {
        jumps.forEachIndexed { i, j -> JumpBarRow(j, if (topS > 0) (j.airtimeS / topS).toFloat() else 0f, delayMs = 100 + i * 50) }
    }
}

@Composable
private fun JumpBarRow(jump: Jump, fraction: Float, delayMs: Int) {
    val grow by rememberEntrance(700, delayMs)
    val c = jump.difficulty.color()
    val t = "%.2f".format(Locale.US, jump.airtimeS)
    val u = LocalUnits.current
    val h = "~${Fmt.height(jump.heightM, u)} ${Fmt.altUnit(u)}"
    Row(
        Modifier.height(31.dp).clearAndSetSemantics { contentDescription = "$t seconds, about ${h.drop(1)} high" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(12.dp).background(c, CircleShape))
        Text(t, style = BaliseType.num(19, androidx.compose.ui.text.font.FontWeight.ExtraBold), color = Balise.Ink, modifier = Modifier.width(40.dp))
        Spacer(
            Modifier.weight(1f).height(10.dp).drawWithCache {
                val r = CornerRadius(size.height / 2)
                onDrawBehind {
                    drawRoundRect(Balise.Ground, cornerRadius = r)
                    val w = size.width * fraction * grow
                    if (w > 0f) drawRoundRect(c, size = size.copy(width = w), cornerRadius = r)
                }
            },
        )
        Text(h, style = BaliseType.Small, textAlign = TextAlign.End, modifier = Modifier.width(58.dp).padding(start = 2.dp))
    }
}
