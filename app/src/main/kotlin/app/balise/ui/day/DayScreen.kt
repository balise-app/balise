package app.balise.ui.day

import app.balise.core.ui.scrollingScreen
import app.balise.ui.common.charts.riseIn
import app.balise.core.model.Units
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.balise.core.fake.Fakes
import app.balise.core.model.DayDetail
import app.balise.core.model.DaySummary
import app.balise.core.model.Difficulty
import app.balise.core.model.LiftSegment
import app.balise.core.model.RunSegment
import app.balise.core.model.Sport
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseCard
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType
import app.balise.core.ui.Manrope
import app.balise.core.ui.PisteDisc
import app.balise.core.ui.PrimaryButton
import app.balise.core.ui.Sym
import java.time.ZoneId

/** Day tab wired to its ViewModel. [onOpenRun] gets the day id and the run's index among the day's runs. */
@Composable
fun DayRoute(viewModel: DayViewModel, onOpenRun: (dayId: Long, runIndex: Int) -> Unit, onShare: (dayId: Long) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    DayScreen(ui, viewModel::selectDay, viewModel::togglePowder, onOpenRun, onShare, contentPadding, modifier)
}

@Composable
fun DayScreen(
    state: DayUi,
    onSelectDay: (Long) -> Unit,
    onTogglePowder: () -> Unit,
    onOpenRun: (dayId: Long, runIndex: Int) -> Unit,
    onShare: (dayId: Long) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val detail = state.detail
    val u = LocalUnits.current
    Column(
        modifier.scrollingScreen(contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (state.days.size > 1) DayChips(state.days, detail?.summary?.dayId, onSelectDay, Modifier.riseIn())
        if (detail == null) {
            if (!state.loading) EmptyDay()
            return@Column
        }
        val s = detail.summary
        Title(s, u, onTogglePowder, Modifier.riseIn(50))
        StatsCard(s, u, Modifier.riseIn(100))
        Timeline(detail, zone, u, Modifier.riseIn(150)) { onOpenRun(s.dayId, it) }
        PrimaryButton("Share day image", { onShare(s.dayId) }, Modifier.heightIn(min = 52.dp).riseIn(250), glyph = Sym.IosShare)
    }
}

@Composable
private fun DayChips(days: List<DaySummary>, selected: Long?, onSelect: (Long) -> Unit, modifier: Modifier = Modifier) {
    // Two days on one date (a restart after Stop) would read the same: number them, earliest first.
    val labels = days.associate { d ->
        val same = days.filter { it.dateEpochDay == d.dateEpochDay }.sortedBy { it.dayId }
        d.dayId to Fmt.dayCaption(d.dateEpochDay) + if (same.size > 1) " #${same.indexOf(d) + 1}" else ""
    }
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(days, key = { it.dayId }, contentType = { "day" }) { d ->
            val on = d.dayId == selected
            Row(
                Modifier.heightIn(min = 44.dp).shadow(1.dp, RoundedCornerShape(22.dp)).background(if (on) Balise.Ink else Color.White, RoundedCornerShape(22.dp))
                    .selectable(on, role = Role.Tab) { onSelect(d.dayId) }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Text(labels.getValue(d.dayId), color = if (on) Color.White else Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun Title(s: DaySummary, u: Units, onTogglePowder: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BaliseIcon(if (s.sport == Sport.Ski) Sym.DownhillSkiing else Sym.Snowboarding, size = 16.dp, tint = Balise.Muted)
                Text(listOfNotNull(Fmt.dayCaption(s.dateEpochDay), s.resortName).joinToString(", ").uppercase(), style = BaliseType.Cap, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${Fmt.count(s.runs, "run")}, ${Fmt.alt(s.verticalM, u)} ${Fmt.altUnit(u)}", style = BaliseType.num(34, FontWeight.ExtraBold).copy(lineHeight = 34.sp), color = Balise.Ink, maxLines = 1, modifier = Modifier.semantics { heading() })
        }
        PowderToggle(s.powder, onTogglePowder)
    }
}

@Composable
private fun PowderToggle(on: Boolean, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.height(44.dp).shadow(1.dp, shape).background(if (on) Balise.Blue else Color.White, shape)
            .toggleable(on, role = Role.Switch) { onToggle() }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val fg = if (on) Color.White else Balise.Ink
        BaliseIcon(Sym.WeatherSnowy, size = 18.dp, tint = fg)
        Text(if (on) "Powder day" else "Tag powder", color = fg, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun StatsCard(s: DaySummary, u: Units, modifier: Modifier = Modifier) {
    BaliseCard(modifier.fillMaxWidth(), PaddingValues(horizontal = 6.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Stat(Sym.Speed, Fmt.speed(s.topSpeedKmh, u), "${Fmt.speedUnit(u)} top")
            Stat(Sym.Route, Fmt.dist(s.distanceDownhillM / 1000, u), "${Fmt.distUnit(u)} downhill")
            Stat(Sym.FlightTakeoff, s.jumps.toString(), "jumps")
            Stat(Sym.Schedule, Fmt.hoursMinutes(s.onHillMs), "h on the hill")
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Stat(glyph: String, value: String, label: String) {
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BaliseIcon(glyph, size = 20.dp, tint = Balise.Blue, filled = true)
        Text(value, style = BaliseType.num(24, FontWeight.ExtraBold), color = Balise.Ink)
        Text(label, style = BaliseType.Small.copy(fontSize = 11.sp), maxLines = 1)
    }
}

@Composable
private fun Timeline(detail: DayDetail, zone: ZoneId, u: Units, modifier: Modifier = Modifier, onOpenRun: (Int) -> Unit) {
    BaliseCard(modifier.fillMaxWidth(), PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        var runIndex = 0
        for ((n, seg) in detail.segments.withIndex()) when (seg) {
            is RunSegment -> {
                val i = runIndex++
                val jumps = detail.jumps.count { it.timeMs in seg.startMs..seg.endMs }
                RunRow(seg, jumps, zone, u, Modifier.riseIn(150 + n * 40, 400)) { onOpenRun(i) }
            }
            is LiftSegment -> LiftRow(seg, Modifier.riseIn(150 + n * 40, 400))
        }
    }
}

@Composable
private fun RunRow(run: RunSegment, jumps: Int, zone: ZoneId, u: Units, modifier: Modifier, onClick: () -> Unit) {
    val d = run.piste.difficulty
    val meta = listOfNotNull(
        Fmt.difficultyName(d).takeIf { d != Difficulty.OffPiste },
        Fmt.time(run.startMs, zone),
        "${Fmt.minutes(run.endMs - run.startMs)} min",
        if (jumps > 0) Fmt.count(jumps, "jump") else "${Fmt.speed(run.topSpeedKmh, u)} ${Fmt.speedUnit(u)}",
    ).joinToString(", ")
    Row(
        modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PisteDisc(d, run.piste.number())
        Column(Modifier.weight(1f)) {
            Text(run.piste.label, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Balise.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = BaliseType.Small)
        }
        Text(Fmt.drop(run.verticalM, u), style = BaliseType.num(19, FontWeight.ExtraBold), color = Balise.Ink)
        BaliseIcon(Sym.ChevronRight, size = 20.dp, tint = Balise.Muted)
    }
}

@Composable
private fun LiftRow(lift: LiftSegment, modifier: Modifier) {
    Row(modifier.height(26.dp).padding(start = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BaliseIcon(Sym.GondolaLift, size = 20.dp, tint = Balise.Lift)
        Text("${lift.name ?: "Lift"}, ${Fmt.minutes(lift.endMs - lift.startMs)} min", style = BaliseType.Small)
    }
}

@Composable
private fun EmptyDay() {
    BaliseCard(Modifier.fillMaxWidth()) {
        BaliseIcon(Sym.CalendarMonth, size = 28.dp, tint = Balise.Muted)
        Text("No days yet", style = BaliseType.num(28), color = Balise.Ink, modifier = Modifier.padding(top = 8.dp))
        Text("Press Start on the Live tab in the morning. Your runs show up here.", style = BaliseType.Body, color = Balise.Muted)
    }
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun DayPreview() = BaliseTheme {
    DayScreen(DayUi(listOf(Fakes.today), Fakes.dayDetail, loading = false), {}, {}, { _, _ -> }, {}, PaddingValues(), zone = ZoneId.of("UTC"))
}
