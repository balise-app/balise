package app.balise.ui.run

import app.balise.core.ui.scrollingScreen
import app.balise.ui.day.LocalUnits
import app.balise.core.model.Units
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.balise.core.fake.Fakes
import app.balise.core.model.Difficulty
import app.balise.core.model.RunSegment
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseCard
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType
import app.balise.core.ui.Caption
import app.balise.core.ui.EqualRow
import app.balise.core.ui.Manrope
import app.balise.core.ui.PisteDisc
import app.balise.core.ui.Sym
import app.balise.core.ui.Tile
import app.balise.core.ui.color
import app.balise.ui.common.charts.SpeedChart
import app.balise.ui.day.Fmt
import app.balise.ui.day.number
import java.time.ZoneId

/** Run detail wired to its ViewModel. */
@Composable
fun RunRoute(viewModel: RunViewModel, onBack: () -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    RunScreen(ui, onBack, contentPadding, modifier)
}

@Composable
fun RunScreen(state: RunUi, onBack: () -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier, zone: ZoneId = ZoneId.systemDefault()) {
    Column(
        modifier.scrollingScreen(contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val u = LocalUnits.current
        val run = state.run
        Header(state, run, zone, onBack)
        if (run == null) return@Column
        MapCard(state, run.piste.difficulty)
        SpeedCard(state.speedProfile, run, u)
        EqualRow {
            Tile(Sym.TrendingDown, Fmt.drop(run.verticalM, u), "vertical", Modifier.weight(1f))
            Tile(Sym.Route, "${Fmt.dist(run.distanceM / 1000, u)} ${Fmt.distUnit(u)}", "distance", Modifier.weight(1f))
            Tile(Sym.Speed, Fmt.speed(run.avgSpeedKmh, u), "${Fmt.speedUnit(u)} avg", Modifier.weight(1f))
        }
        EqualRow {
            Tile(Sym.Bolt, Fmt.speed(run.topSpeedKmh, u), "${Fmt.speedUnit(u)} top", Modifier.weight(1f))
            Tile(Sym.FlightTakeoff, state.jumps.size.toString(), "jumps", Modifier.weight(1f))
            Tile(Sym.Timer, Fmt.minutesSeconds(run.endMs - run.startMs), "min", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Header(state: RunUi, run: RunSegment?, zone: ZoneId, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(44.dp).shadow(1.dp, CircleShape).background(Color.White, CircleShape)
                .clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back to day" },
            contentAlignment = Alignment.Center,
        ) { BaliseIcon(Sym.ArrowBack) }
        if (run == null) {
            if (!state.loading) Text("Run not found", style = BaliseType.num(30), color = Balise.Ink)
            return@Row
        }
        val d = run.piste.difficulty
        PisteDisc(d, run.piste.number(), Modifier.then(if (d != Difficulty.OffPiste) Modifier.shadow(6.dp, CircleShape, spotColor = d.color()) else Modifier), size = 52.dp)
        Column(Modifier.weight(1f)) {
            Text(run.piste.label, style = BaliseType.num(30), color = Balise.Ink, maxLines = 2, modifier = Modifier.semantics { heading() })
            Text(
                "${Fmt.difficultyName(d)}, run ${state.index + 1} of ${state.runCount}, ${Fmt.time(run.startMs, zone)}–${Fmt.time(run.endMs, zone)}",
                style = BaliseType.Body.copy(fontSize = 13.sp), color = Balise.Muted,
            )
        }
    }
}

@Composable
private fun MapCard(state: RunUi, difficulty: Difficulty) {
    val mapState = remember { RunMapState() }
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxWidth().height(226.dp).shadow(6.dp, shape, ambientColor = Color(0x1A102A4A), spotColor = Color(0x1A102A4A)).clip(shape).background(Color(0xFFDDE7EE))) {
        // Nothing to frame (no matched piste, no jump spots): a map would show the Gulf of Guinea at zoom 15.
        if (state.track.isEmpty() && state.jumps.isEmpty()) {
            Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BaliseIcon(Sym.Map, size = 32.dp, tint = Balise.Muted)
                Text("No map for this run", style = BaliseType.Title, color = Balise.Ink)
                Text("It did not match a marked piste and had no jumps to place.", style = BaliseType.Small, textAlign = TextAlign.Center)
            }
            return@Box
        }
        RunMap(state.track, state.jumps, difficulty, mapState, Modifier.semantics { contentDescription = "Map of the run with ${Fmt.count(state.jumps.size, "jump spot")}" })
        Text(
            "© OpenStreetMap contributors, OpenSnowMap", fontSize = 10.sp, color = Color(0xFF2E3338), fontFamily = Manrope,
            modifier = Modifier.padding(8.dp).background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
        )
        Box(
            Modifier.align(Alignment.TopEnd).padding(10.dp).size(44.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape)
                .clickable(role = Role.Button) { mapState.recenter() }.semantics { contentDescription = "Center map" },
            contentAlignment = Alignment.Center,
        ) { BaliseIcon(Sym.MyLocation) }
        Legend(difficulty, Modifier.align(Alignment.BottomStart).padding(10.dp))
    }
}

@Composable
private fun Legend(difficulty: Difficulty, modifier: Modifier) {
    Column(
        modifier.shadow(2.dp, RoundedCornerShape(12.dp)).background(Color.White, RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val off = difficulty == Difficulty.OffPiste
        LegendRow("Your run") {
            val c = if (off) Balise.Ink else difficulty.color()
            drawLine(c, Offset(0f, center.y), Offset(size.width, center.y), 4.dp.toPx(), pathEffect = if (off) PathEffect.dashPathEffect(floatArrayOf(8f, 5f)) else null)
        }
        LegendRow("Lift") { drawLine(Balise.Lift, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))) }
        LegendRow("Other pistes, by color") {
            drawLine(Brush.horizontalGradient(0.5f to Balise.Green.copy(alpha = 0.5f), 0.5f to Balise.Black.copy(alpha = 0.35f)), Offset(0f, center.y), Offset(size.width, center.y), 4.dp.toPx())
        }
    }
}

@Composable
private fun LegendRow(text: String, swatch: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Spacer(Modifier.width(18.dp).height(6.dp).drawBehind(swatch))
        Text(text, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Balise.Ink)
    }
}

@Composable
private fun SpeedCard(profile: List<Pair<Double, Double>>, run: RunSegment, u: Units) {
    val c = run.piste.difficulty.takeIf { it != Difficulty.OffPiste }?.color() ?: Balise.Ink
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Caption("Speed along the run", Sym.ShowChart, Modifier.weight(1f))
            Text("Top ${Fmt.speed(run.topSpeedKmh, u)} ${Fmt.speedUnit(u)}", fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = c)
        }
        if (profile.size >= 2) {
            SpeedChart(profile, Modifier.fillMaxWidth().height(70.dp).padding(top = 8.dp), color = c)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text("0 ${Fmt.distUnit(u)}", style = BaliseType.Small.copy(fontSize = 11.sp))
                Text("Distance down the run", style = BaliseType.Small.copy(fontSize = 11.sp), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Text("${Fmt.dist(profile.last().first, u)} ${Fmt.distUnit(u)}", style = BaliseType.Small.copy(fontSize = 11.sp))
            }
        } else {
            Text("The speed trace shows here once the run's track is saved.", style = BaliseType.Small, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun RunPreview() = BaliseTheme {
    val profile = listOf(0.0 to 18.0, 0.3 to 34.0, 0.6 to 42.0, 0.9 to 38.0, 1.2 to 54.0, 1.5 to 46.0, 1.8 to 58.0, 2.0 to 64.0, 2.3 to 60.0, 2.6 to 44.0, 2.9 to 20.0)
    RunScreen(runUi(Fakes.dayDetail, 1).copy(speedProfile = profile), {}, PaddingValues(), zone = ZoneId.of("UTC"))
}
