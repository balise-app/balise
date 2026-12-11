package app.balise.ui.live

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.balise.core.fake.Fakes
import app.balise.core.model.Difficulty
import app.balise.core.model.Jump
import app.balise.core.model.LiveState
import app.balise.core.model.Phase
import app.balise.core.model.Sport
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseCard
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType
import app.balise.core.ui.Bubble
import app.balise.core.ui.Caption
import app.balise.core.ui.EqualRow
import app.balise.core.ui.Manrope
import app.balise.core.ui.PrimaryButton
import app.balise.core.ui.SegmentOption
import app.balise.core.ui.Segmented
import app.balise.core.ui.Sym
import app.balise.core.ui.Tile
import app.balise.core.ui.color
import app.balise.ui.common.charts.AltitudeChart
import app.balise.ui.common.charts.Sparkline
import app.balise.ui.common.charts.rememberPulse
import app.balise.ui.day.Fmt
import app.balise.ui.day.number
import java.time.ZoneId
import kotlinx.coroutines.delay

private val LiftInk = Color(0xFF1B2633)
private val SportOptions = listOf(SegmentOption("Ski", Sym.DownhillSkiing), SegmentOption("Board", Sym.Snowboarding))

/** Live tab wired to its ViewModel. */
@Composable
fun LiveRoute(viewModel: LiveViewModel, onOpenSettings: () -> Unit, onOpenAir: () -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    LiveScreen(ui, viewModel::setSport, viewModel::start, viewModel::stop, onOpenSettings, onOpenAir, contentPadding, modifier)
}

/**
 * Live recording. Idle shows a big Start button; recording shows the hero card in the current piste colour,
 * today's tiles, the altitude chart, the last jump and the hold-to-stop button.
 */
@Composable
fun LiveScreen(
    state: LiveUi,
    onSport: (Sport) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAir: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    nowMs: () -> Long = System::currentTimeMillis,
) {
    val live = state.live
    val u = LocalUnits.current
    Column(
        modifier.scrollingScreen(contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Header(live.today?.resortName, state.sport, onSport, onOpenSettings)
        // Idle with a start time is a recording day standing still (queue, lunch): keep the hero and Stop.
        if (live.phase == Phase.Idle && live.startedAtMs == null) {
            IdleHero(state.sport)
            PrimaryButton(if (state.sport == Sport.Ski) "Start skiing" else "Start riding", onStart, Modifier.heightIn(min = 72.dp), glyph = Sym.PlayArrow)
            if (!live.hasBarometer) NoBarometerNote()
            return@Column
        }
        Hero(live, zone, nowMs, u)
        val today = live.today
        EqualRow {
            Tile(Sym.Landscape, Fmt.alt(today?.verticalM ?: 0.0, u), "${Fmt.altUnit(u)} vertical", Modifier.weight(1f))
            Tile(Sym.Speed, Fmt.speed(today?.topSpeedKmh ?: 0.0, u), "${Fmt.speedUnit(u)} top", Modifier.weight(1f))
            Tile(Sym.FlightTakeoff, Fmt.oneDecimal(today?.airtimeTotalS ?: 0.0) + " s", "air today", Modifier.weight(1f))
        }
        if (!live.hasBarometer) NoBarometerNote()
        if (live.altitude.size >= 2) AltitudeCard(live, zone, u)
        live.lastJump?.let { LastJumpCard(it, zone, u, onOpenAir) }
        if (live.phase == Phase.Stopped) PrimaryButton("Start a new day", onStart, Modifier.heightIn(min = 64.dp), glyph = Sym.PlayArrow)
        else HoldToStopButton(onStop)
    }
}

@Composable
private fun Header(resort: String?, sport: Sport, onSport: (Sport) -> Unit, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("BALISE", style = BaliseType.num(22, FontWeight.ExtraBold), letterSpacing = 3.sp, color = Balise.Ink, modifier = Modifier.semantics { heading() })
            if (resort != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BaliseIcon(Sym.LocationOn, size = 16.dp, tint = Balise.Muted)
                Text(resort, style = BaliseType.Body.copy(fontSize = 13.sp), color = Balise.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Segmented(SportOptions, sport.ordinal, { onSport(Sport.entries[it]) }, Modifier.width(206.dp).shadow(1.dp, RoundedCornerShape(16.dp)))
        Box(
            Modifier.padding(start = 8.dp).size(44.dp).shadow(1.dp, CircleShape).background(Color.White, CircleShape)
                .clickable(role = Role.Button, onClick = onOpenSettings).semantics { contentDescription = "Settings" },
            contentAlignment = Alignment.Center,
        ) { BaliseIcon(Sym.Settings) }
    }
}

private val HeroShape = RoundedCornerShape(28.dp)

@Composable
private fun IdleHero(sport: Sport) {
    Column(
        Modifier.fillMaxWidth().shadow(12.dp, HeroShape, spotColor = LiftInk).background(Balise.Ink, HeroShape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BaliseIcon(if (sport == Sport.Ski) Sym.DownhillSkiing else Sym.Snowboarding, size = 40.dp, tint = Color.White)
        Text("READY WHEN YOU ARE", style = BaliseType.Cap, color = Color.White.copy(alpha = 0.85f))
        Text("Press Start in the morning", style = BaliseType.num(30), color = Color.White)
        Text("Runs and lifts split on their own. Hold Stop at the end of the day.", style = BaliseType.Body, color = Color.White.copy(alpha = 0.9f))
    }
}

/** Hero background: the piste colour on a run, dark ink on a lift and off-piste, dark green once saved. */
private fun heroColor(live: LiveState): Color = when {
    live.phase == Phase.Stopped -> Balise.GreenDark
    live.phase == Phase.Lift -> LiftInk
    else -> live.piste?.difficulty?.takeIf { it != Difficulty.OffPiste }?.color() ?: LiftInk
}

@Composable
private fun Hero(live: LiveState, zone: ZoneId, nowMs: () -> Long, u: Units) {
    val bg = heroColor(live)
    val offPiste = live.phase == Phase.Run && live.piste?.difficulty == Difficulty.OffPiste
    Box(
        Modifier.fillMaxWidth().shadow(12.dp, HeroShape, ambientColor = bg, spotColor = bg).background(bg, HeroShape)
            .then(if (offPiste) Modifier.drawBehind {
                // off-piste has no colour: a dashed edge instead of a fill
                drawRoundRect(Color.White.copy(alpha = 0.6f), cornerRadius = CornerRadius(24.dp.toPx()), topLeft = androidx.compose.ui.geometry.Offset(4.dp.toPx(), 4.dp.toPx()),
                    size = size.copy(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
            } else Modifier)
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroIdentity(live, u)
            if (live.phase != Phase.Stopped) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                // Barlow has a tall ascent: pull the big number up under its caption, as in the mockup
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((-18).dp)) {
                    Text("SPEED NOW", style = BaliseType.Cap, color = Color.White.copy(alpha = 0.85f))
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                        Text(Fmt.speed(live.speedKmh, u), style = BaliseType.num(104, FontWeight.ExtraBold).copy(lineHeight = 78.sp, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.Both)), color = Color.White)
                        Text(Fmt.speedUnit(u), style = BaliseType.num(24), color = Color.White.copy(alpha = 0.9f), modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
                    }
                }
                Column(Modifier.width(110.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Sparkline(live.recentSpeedsKmh, Modifier.fillMaxWidth().height(34.dp))
                    Text("LAST 30 S", fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                }
            }
        }
        RecChip(live.startedAtMs, live.phase == Phase.Stopped, live.today?.onHillMs, nowMs, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun HeroIdentity(live: LiveState, u: Units) {
    val white = Color.White
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val piste = live.piste
        when {
            live.phase == Phase.Stopped -> {
                Box(Modifier.size(72.dp).background(white.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) { BaliseIcon(Sym.CheckCircle, size = 40.dp, tint = white, filled = true) }
                val t = live.today
                HeroText("DAY SAVED", if (t == null) "Day saved" else "${Fmt.count(t.runs, "run")}, ${Fmt.alt(t.verticalM, u)} ${Fmt.altUnit(u)}", "Find it in the Day tab")
            }
            live.phase == Phase.Idle -> {
                Box(Modifier.size(72.dp).background(white.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) { BaliseIcon(Sym.RadioButtonChecked, size = 40.dp, tint = white) }
                HeroText("RECORDING", if (live.runNumber == 0) "Waiting for the first lift" else "Standing still", "Runs and lifts split on their own")
            }
            live.phase == Phase.Lift -> {
                Box(Modifier.size(72.dp).background(white.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) { BaliseIcon(Sym.GondolaLift, size = 40.dp, tint = Balise.LiftBright) }
                HeroText("UP FOR RUN ${live.runNumber + 1}", live.liftName ?: "Lift", live.liftRemainingM?.let { "+${Fmt.alt(it, u)} ${Fmt.altUnit(u)} to go" })
            }
            piste == null || piste.difficulty == Difficulty.OffPiste -> {
                Box(
                    Modifier.size(72.dp).drawBehind {
                        drawRoundRect(white, cornerRadius = CornerRadius(18.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                    },
                    contentAlignment = Alignment.Center,
                ) { BaliseIcon(Sym.Landscape, size = 38.dp, tint = white, contentDescription = "Off-piste") }
                HeroText("NOW ON RUN ${live.runNumber}", piste?.label ?: "Off-piste", "No poles here: off the marked pistes")
            }
            else -> {
                Box(Modifier.size(72.dp).background(white, CircleShape), contentAlignment = Alignment.Center) {
                    Text(piste.number() ?: "", style = BaliseType.num(46, FontWeight.ExtraBold), color = piste.difficulty.color())
                }
                val name = Fmt.difficultyName(piste.difficulty)
                HeroText("NOW ON RUN ${live.runNumber}", piste.label, if (piste.way != null) "$name piste on the resort map" else "$name piste", verified = piste.way != null)
            }
        }
    }
}

@Composable
private fun HeroText(cap: String, title: String, sub: String?, verified: Boolean = false) {
    Column(Modifier.padding(end = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // end padding keeps the caption clear of the REC chip in the top corner
        // 28 dp tall like the chip, so a two-line title below never runs under it
        Text(cap, style = BaliseType.Cap, color = Color.White, modifier = Modifier.padding(end = 112.dp).heightIn(min = 28.dp).wrapContentHeight(Alignment.CenterVertically))
        Text(title, style = BaliseType.num(30), color = Color.White, maxLines = 2)
        if (sub != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (verified) BaliseIcon(Sym.Verified, size = 16.dp, tint = Color.White, filled = true)
            Text(sub, style = BaliseType.Body.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.92f))
        }
    }
}

/** REC h:mm:ss with a pulsing dot. The clock ticks here only, so the rest of the screen does not recompose each second. */
@Composable
private fun RecChip(startedAtMs: Long?, saved: Boolean, savedMs: Long?, nowMs: () -> Long, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(nowMs()) }
    LaunchedEffect(saved, startedAtMs) {
        while (!saved && startedAtMs != null) { now = nowMs(); delay(1_000 - now % 1_000) }
    }
    val elapsed = if (saved) savedMs ?: 0L else startedAtMs?.let { now - it } ?: 0L
    val pulse = rememberPulse()
    Row(
        modifier.height(28.dp).background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Spacer(Modifier.size(8.dp).drawBehind {
            val p = if (saved) 0f else pulse.value
            if (p > 0f) drawCircle(Color.White.copy(alpha = 0.7f * (1 - p)), radius = size.minDimension / 2 * (1 + 1.8f * p))
            drawCircle(Color.White)
        })
        Text((if (saved) "SAVED " else "REC ") + Fmt.clock(elapsed), fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 0.5.sp, color = Color.White)
    }
}

@Composable
private fun AltitudeCard(live: LiveState, zone: ZoneId, u: Units) {
    val recording = live.phase == Phase.Run || live.phase == Phase.Lift
    BaliseCard(padding = PaddingValues(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Caption("Altitude today", Sym.Terrain, Modifier.weight(1f))
            live.altitudeM?.let { Text("${Fmt.alt(it, u)} ${Fmt.altUnit(u)} now", fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = Balise.Ink) }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            AltitudeChart(live.altitude, live = recording, modifier = Modifier.fillMaxWidth().height(64.dp))
            if (recording) Text("You", fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Balise.Red, modifier = Modifier.align(Alignment.TopEnd).padding(top = 14.dp))
        }
        Row(Modifier.fillMaxWidth()) {
            Text(Fmt.time(live.altitude.first().first, zone), style = BaliseType.Small.copy(fontSize = 11.sp))
            Text("Up = lift, down = run", style = BaliseType.Small.copy(fontSize = 11.sp), modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(Fmt.time(live.altitude.last().first, zone), style = BaliseType.Small.copy(fontSize = 11.sp))
        }
    }
}

@Composable
private fun LastJumpCard(jump: Jump, zone: ZoneId, u: Units, onOpenAir: () -> Unit) {
    val c = jump.difficulty.color()
    BaliseCard(Modifier.fillMaxWidth().heightIn(min = 64.dp), PaddingValues(horizontal = 14.dp, vertical = 10.dp), onClick = onOpenAir) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Bubble(Sym.FlightTakeoff, c.copy(alpha = 0.14f), c, size = 40.dp, iconSize = 22.dp)
            Column(Modifier.weight(1f)) {
                Text("Last jump ${Fmt.twoDecimals(jump.airtimeS)} s", style = BaliseType.Title, color = Balise.Ink)
                Text("About ${Fmt.height(jump.heightM, u)} ${Fmt.altUnit(u)} high at ${Fmt.time(jump.timeMs, zone)}", style = BaliseType.Small.copy(fontSize = 13.sp))
            }
            BaliseIcon(Sym.ChevronRight, size = 24.dp, tint = Balise.Muted)
        }
    }
}

@Composable
private fun NoBarometerNote() {
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BaliseIcon(Sym.Info, size = 18.dp, tint = Balise.Muted)
        Text("No barometer: altitude comes from the map, jump height from airtime only.", style = BaliseType.Small)
    }
}

private fun previewUi(live: LiveState) = LiveUi(live, Sport.Ski)
private val PreviewNow = Fakes.live.startedAtMs!! + 13_261_000L

@Preview(widthDp = 390, heightDp = 1100)
@Composable
private fun LiveRunPreview() = BaliseTheme {
    LiveScreen(previewUi(Fakes.live), {}, {}, {}, {}, {}, PaddingValues(), zone = ZoneId.of("UTC"), nowMs = { PreviewNow })
}

@Preview(widthDp = 390, heightDp = 1100)
@Composable
private fun LiveLiftPreview() = BaliseTheme {
    LiveScreen(previewUi(Fakes.live.copy(phase = Phase.Lift, speedKmh = 14.0, liftName = "Lift 4", liftRemainingM = 412.0, hasBarometer = false)), {}, {}, {}, {}, {}, PaddingValues(), zone = ZoneId.of("UTC"), nowMs = { PreviewNow })
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun LiveIdlePreview() = BaliseTheme { LiveScreen(previewUi(LiveState()), {}, {}, {}, {}, {}, PaddingValues()) }
