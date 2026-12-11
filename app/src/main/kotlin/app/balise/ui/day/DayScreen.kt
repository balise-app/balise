package app.balise.ui.day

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
    Column(
        modifier.fillMaxSize().background(Balise.Ground).verticalScroll(rememberScrollState())
            .padding(contentPadding).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (state.days.size > 1) DayChips(state.days, detail?.summary?.dayId, onSelectDay)
        if (detail == null) {
            if (!state.loading) EmptyDay()
            return@Column
        }
        val s = detail.summary
        Title(s, onTogglePowder)
        StatsCard(s)
        Timeline(detail, zone) { onOpenRun(s.dayId, it) }
        PrimaryButton("Share day image", { onShare(s.dayId) }, Modifier.heightIn(min = 52.dp), glyph = Sym.IosShare)
    }
}

@Composable
private fun DayChips(days: List<DaySummary>, selected: Long?, onSelect: (Long) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(days, key = { it.dayId }, contentType = { "day" }) { d ->
            val on = d.dayId == selected
            Row(
                Modifier.heightIn(min = 44.dp).shadow(1.dp, RoundedCornerShape(22.dp)).background(if (on) Balise.Ink else Color.White, RoundedCornerShape(22.dp))
                    .selectable(on, role = Role.Tab) { onSelect(d.dayId) }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Text(Fmt.dayCaption(d.dateEpochDay), color = if (on) Color.White else Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun Title(s: DaySummary, onTogglePowder: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BaliseIcon(if (s.sport == Sport.Ski) Sym.DownhillSkiing else Sym.Snowboarding, size = 16.dp, tint = Balise.Muted)
                Text(listOfNotNull(Fmt.dayCaption(s.dateEpochDay), s.resortName).joinToString(", ").uppercase(), style = BaliseType.Cap, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${s.runs} runs, ${Fmt.int(s.verticalM)} m", style = BaliseType.num(34, FontWeight.ExtraBold).copy(lineHeight = 34.sp), color = Balise.Ink, maxLines = 1, modifier = Modifier.semantics { heading() })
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
private fun StatsCard(s: DaySummary) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(horizontal = 6.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Stat(Sym.Speed, Fmt.int(s.topSpeedKmh), "km/h top")
            Stat(Sym.Route, Fmt.oneDecimal(s.distanceDownhillM / 1000), "km downhill")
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
private fun Timeline(detail: DayDetail, zone: ZoneId, onOpenRun: (Int) -> Unit) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        var runIndex = 0
        for (seg in detail.segments) when (seg) {
            is RunSegment -> {
                val i = runIndex++
                val jumps = detail.jumps.count { it.timeMs in seg.startMs..seg.endMs }
                RunRow(seg, jumps, zone) { onOpenRun(i) }
            }
            is LiftSegment -> LiftRow(seg)
        }
    }
}

@Composable
private fun RunRow(run: RunSegment, jumps: Int, zone: ZoneId, onClick: () -> Unit) {
    val d = run.piste.difficulty
    val meta = listOfNotNull(
        Fmt.difficultyName(d).takeIf { d != Difficulty.OffPiste },
        Fmt.time(run.startMs, zone),
        "${Fmt.minutes(run.endMs - run.startMs)} min",
        if (jumps > 0) "$jumps ${if (jumps == 1) "jump" else "jumps"}" else "${Fmt.int(run.topSpeedKmh)} km/h",
    ).joinToString(", ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PisteDisc(d, run.piste.number())
        Column(Modifier.weight(1f)) {
            Text(run.piste.label, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Balise.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = BaliseType.Small)
        }
        Text(Fmt.drop(run.verticalM), style = BaliseType.num(19, FontWeight.ExtraBold), color = Balise.Ink)
        BaliseIcon(Sym.ChevronRight, size = 20.dp, tint = Balise.Muted)
    }
}

@Composable
private fun LiftRow(lift: LiftSegment) {
    Row(Modifier.height(26.dp).padding(start = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
