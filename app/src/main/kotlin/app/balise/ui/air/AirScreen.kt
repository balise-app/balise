package app.balise.ui.air

import app.balise.core.ui.scrollingScreen
import app.balise.ui.day.LocalUnits
import app.balise.core.model.Units
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.balise.core.fake.Fakes
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseCard
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType
import app.balise.core.ui.Bubble
import app.balise.core.ui.Caption
import app.balise.core.ui.Manrope
import app.balise.core.ui.SegmentOption
import app.balise.core.ui.Segmented
import app.balise.core.ui.Sym
import app.balise.ui.common.charts.JumpBars
import app.balise.ui.common.charts.rememberPulse
import app.balise.ui.day.Fmt

private val PeriodOptions = AirPeriod.entries.map { SegmentOption(it.label) }

/** Air tab wired to its ViewModel. */
@Composable
fun AirRoute(viewModel: AirViewModel, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    AirScreen(ui, viewModel::selectPeriod, contentPadding, modifier)
}

@Composable
fun AirScreen(state: AirUi, onPeriod: (AirPeriod) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val u = LocalUnits.current
    Column(
        modifier.scrollingScreen(contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Hero(state, u)
        Segmented(PeriodOptions, state.period.ordinal, { onPeriod(AirPeriod.entries[it]) }, Modifier.fillMaxWidth().shadow(1.dp, RoundedCornerShape(16.dp)))
        if (state.jumps.isNotEmpty()) BaliseCard(Modifier.fillMaxWidth(), PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
            Caption(state.listCap, Sym.FormatListNumbered, Modifier.padding(vertical = 4.dp))
            ColumnHeaders()
            JumpBars(state.jumps, state.jumps.first().airtimeS)
        }
        val best = state.seasonBest
        val today = state.best
        if (best != null) BaliseCard(Modifier.fillMaxWidth(), PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Bubble(Sym.WorkspacePremium, Balise.TintGold, Balise.Gold, size = 44.dp, iconSize = 26.dp)
                Column(Modifier.weight(1f)) {
                    Text("Season best ${Fmt.twoDecimals(best.jump.airtimeS)} s", fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Balise.Ink)
                    Text("${Fmt.height(best.jump.heightM, u)} ${Fmt.altUnit(u)} high, ${Fmt.dayMonth(best.epochDay)}", style = BaliseType.Small)
                }
                val gap = best.jump.airtimeS - (today?.jump?.airtimeS ?: 0.0)
                Text(
                    if (gap > 0.005) "${Fmt.twoDecimals(gap)} s to beat it" else "That was today",
                    fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = Balise.GreenDark,
                    modifier = Modifier.background(Balise.TintGreen, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BaliseIcon(Sym.Info, size = 20.dp, tint = Balise.Muted)
            Text("Height is estimated from airtime and checked by the barometer. Phones without one show airtime only.", style = BaliseType.Small.copy(lineHeight = 17.sp))
        }
    }
}

private val HeroShape = RoundedCornerShape(28.dp)

@Composable
private fun Hero(state: AirUi, u: Units) {
    val pulse = rememberPulse()
    Row(
        Modifier.fillMaxWidth().shadow(12.dp, HeroShape, spotColor = Balise.Ink).background(Balise.Ink, HeroShape).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(state.heroCap, style = BaliseType.Cap, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.semantics { heading() })
            val best = state.best
            if (best != null) Row(verticalAlignment = Alignment.Bottom) {
                Text(Fmt.twoDecimals(best.jump.airtimeS), style = BaliseType.num(96, FontWeight.ExtraBold).copy(lineHeight = 84.sp), color = Color.White)
                Text("s", style = BaliseType.num(26), color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
            }
            Text(state.best?.let { listOf("About ${Fmt.height(it.jump.heightM, u)} ${Fmt.altUnit(u)} high", state.heroSub).filter(String::isNotEmpty).joinToString(", ") } ?: state.heroSub, style = BaliseType.Body.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.85f))
        }
        Box(
            Modifier.size(76.dp).background(Color.White.copy(alpha = 0.1f), CircleShape).drawBehind {
                val p = pulse.value
                drawCircle(Color.White.copy(alpha = 0.35f * (1 - p)), radius = size.minDimension / 2 * (1 + 0.6f * p), style = Stroke(2.dp.toPx()))
            },
            contentAlignment = Alignment.Center,
        ) { BaliseIcon(Sym.FlightTakeoff, size = 40.dp, tint = Color.White) }
    }
}

@Composable
private fun ColumnHeaders() {
    val s = BaliseType.Small.copy(fontSize = 11.sp)
    Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(12.dp))
        Text("Air, s", style = s, modifier = Modifier.width(40.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Piste color, or", style = s, maxLines = 1)
            Box(Modifier.size(8.dp).background(Balise.OffPiste, CircleShape))
            Text("off-piste", style = s, maxLines = 1)
        }
        Text("Height", style = s, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
    }
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun AirPreview() = BaliseTheme {
    AirScreen(airUi(listOf(Fakes.dayDetail), AirPeriod.Today), {}, PaddingValues())
}
