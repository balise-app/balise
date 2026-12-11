package app.balise.ui.snow

import app.balise.core.ui.scrollingScreen
import app.balise.ui.day.LocalUnits
import app.balise.ui.day.Fmt
import app.balise.core.model.Units
import android.provider.Settings as AndroidSettings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.balise.core.fake.Fakes
import app.balise.core.model.SnowDay
import app.balise.core.model.SnowReport
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseCard
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType
import app.balise.core.ui.Bubble
import app.balise.core.ui.Caption
import app.balise.core.ui.Manrope
import app.balise.core.ui.SoftButton
import app.balise.core.ui.Sym
import app.balise.core.ui.Tile
import java.time.LocalDate
import java.time.format.TextStyle as DateStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SnowScreen(
    state: SnowUiState,
    onSelectDay: (Int) -> Unit,
    onPowderAnswer: (Boolean) -> Unit,
    onPowderUndo: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val u = LocalUnits.current
    Column(
        modifier.scrollingScreen(contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val report = state.report
        when {
            report != null -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BaliseIcon(Sym.LocationOn, size = 16.dp, tint = Balise.Muted)
                    Text("${state.resort?.let { "$it, f" } ?: "F"}orecast at ${Fmt.alt(report.elevationM, u)} ${Fmt.altUnit(u)}", style = BaliseType.Cap)
                }
                SnowHero(report, u)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tile(Sym.Layers, report.baseCm?.let { Fmt.snow(it, u) } ?: "–", "${Fmt.snowUnit(u)} base", Modifier.weight(1f), compact = true)
                    Tile(Sym.AcUnit, Fmt.snow(report.new48hCm, u), "${Fmt.snowUnit(u)} new, 48 h", Modifier.weight(1f), compact = true)
                    Tile(Sym.Thermostat, "${Fmt.temp(report.tempC, u)}${Fmt.tempUnit(u)}", "air temp", Modifier.weight(1f), compact = true)
                    Tile(Sym.Air, Fmt.speed(report.windKmh, u), "${Fmt.speedUnit(u)} wind", Modifier.weight(1f), compact = true)
                }
                ForecastCard(report.forecast, state.selectedDay, u, onSelectDay)
            }
            state.loading -> BaliseCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = Balise.Blue, strokeWidth = 3.dp)
                    Text("Loading the snow report", style = BaliseType.Title, color = Balise.Ink)
                }
            }
            else -> BaliseCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Bubble(Sym.CloudySnowing, Balise.Ground, Balise.Muted, 40.dp, 22.dp)
                    Column(Modifier.weight(1f)) {
                        Text("No snow report", style = BaliseType.Title, color = Balise.Ink)
                        Text("The forecast needs a connection and a location fix. Try again when you have signal.", style = BaliseType.Small)
                    }
                }
                SoftButton("Try again", onRetry, Modifier.padding(top = 12.dp), glyph = Sym.Refresh)
            }
        }
        state.powder?.let { PowderCard(it, state.powderAnswer, onPowderAnswer, onPowderUndo) }
    }
}

private val Flakes = listOf( // left fraction, size dp, alpha, fall seconds, delay seconds: the mockup's flakes
    floatArrayOf(.74f, 5f, .7f, 4.2f, 4.5f), floatArrayOf(.79f, 4f, .9f, 6.5f, 7.6f), floatArrayOf(.77f, 6f, .9f, 5.6f, 7.8f),
    floatArrayOf(.62f, 3f, .9f, 7.4f, 2.3f), floatArrayOf(.72f, 3f, .9f, 4.5f, 2.5f), floatArrayOf(.91f, 3f, .5f, 4.4f, 4.6f),
    floatArrayOf(.76f, 5f, .7f, 4.4f, 5.7f), floatArrayOf(.76f, 3f, .5f, 6.5f, 4.0f), floatArrayOf(.72f, 4f, .7f, 7.1f, 3.7f),
    floatArrayOf(.62f, 3f, .7f, 5.2f, 6.4f), floatArrayOf(.93f, 3f, .5f, 4.3f, 2.4f), floatArrayOf(.67f, 6f, .7f, 6.9f, 2.3f),
    floatArrayOf(.65f, 6f, .5f, 6.0f, 1.3f), floatArrayOf(.90f, 3f, .5f, 7.7f, 3.4f), floatArrayOf(.89f, 4f, .5f, 7.1f, 4.6f),
    floatArrayOf(.88f, 3f, .7f, 6.8f, 4.8f),
)

@Composable
private fun SnowHero(report: SnowReport, u: Units) {
    val reduced = rememberReducedMotion()
    val shape = RoundedCornerShape(28.dp)
    val snowing = if (reduced) null else rememberInfiniteTransition(label = "snow").animateFloat(
        0f, 3600f, infiniteRepeatable(tween(3_600_000, easing = LinearEasing)), label = "t",
    )
    Row(
        Modifier.fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Balise.Blue, spotColor = Balise.Blue)
            .background(Balise.Blue, shape).clip(shape)
            .drawBehind {
                val t = snowing?.value ?: return@drawBehind // read in draw only: no recomposition per frame
                for (f in Flakes) {
                    val phase = ((t + f[4]) / f[3]) % 1f
                    val y = (-10 - 30 + 290 * phase).dp.toPx()
                    drawCircle(Color.White.copy(alpha = f[2]), f[1].dp.toPx() / 2, Offset(size.width * f[0], y))
                }
            }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BaliseIcon(Sym.WeatherSnowy, size = 18.dp, tint = Color.White)
                Text("NEW SNOW IN 24 H", style = BaliseType.Cap.copy(color = Color.White.copy(alpha = 0.85f)))
            }
            Text("${Fmt.snow(report.new24hCm, u)} ${Fmt.snowUnit(u)}", style = BaliseType.num(92, FontWeight.ExtraBold).copy(lineHeight = 80.sp), color = Color.White, maxLines = 1, softWrap = false)
            if (report.isPowderDay) Row(
                Modifier.background(Color.White, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BaliseIcon(Sym.AcUnit, size = 16.dp, tint = Balise.Blue)
                Text("Powder day", color = Balise.Blue, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendItem(Color.White, "last 24 h")
                LegendItem(Color.White.copy(alpha = 0.45f), "day before")
            }
        }
        SnowGauge(report.new24hCm, report.previous24hCm, reduced, u)
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Text(label, color = Color.White, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}

/** 0–40 cm gauge, the mockup's 76 × 150 SVG: day-before band at the bottom, last 24 h stacked on top. */
@Composable
private fun SnowGauge(new24hCm: Double, previousCm: Double, reduced: Boolean, units: Units) {
    val grow = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(1000)) }
    val measurer = rememberTextMeasurer()
    val label = TextStyle(fontFamily = Manrope, fontSize = 10.sp, color = Color.White)
    Box(
        Modifier.size(76.dp, 150.dp)
            .semantics { contentDescription = "Snow gauge in ${Fmt.snowUnit(units)}: ${Fmt.snow(new24hCm, units)} ${Fmt.snowUnit(units)} in the last 24 hours on top of ${Fmt.snow(previousCm, units)} ${Fmt.snowUnit(units)} from the day before" }
            .drawBehind {
                val u = 1.dp.toPx()
                val perCm = 3.2f * u
                val bottom = 146 * u
                drawRoundRect(Color.White.copy(alpha = 0.15f), Offset(14 * u, 2 * u), Size(20 * u, 146 * u), CornerRadius(6 * u))
                drawRoundRect(Color.White, Offset(14 * u, 2 * u), Size(20 * u, 146 * u), CornerRadius(6 * u), style = Stroke(2 * u))
                val prev = previousCm.coerceIn(0.0, 40.0).toFloat() * perCm
                val top = (new24hCm.coerceIn(0.0, 40.0 - previousCm.coerceIn(0.0, 40.0))).toFloat() * perCm * grow.value
                if (prev > 0) drawRoundRect(Color.White.copy(alpha = 0.45f), Offset(16 * u, bottom - prev), Size(16 * u, prev), CornerRadius(3 * u))
                if (top > 0) drawRoundRect(Color.White, Offset(16 * u, bottom - prev - top), Size(16 * u, top), CornerRadius(3 * u))
                for (i in 0..4) {
                    val y = (146 - 32 * i) * u
                    drawLine(Color.White, Offset(36 * u, y), Offset(44 * u, y), 2 * u)
                }
                listOf(0 to "0", 2 to Fmt.snow(20.0, units), 4 to "${Fmt.snow(40.0, units)} ${Fmt.snowUnit(units)}").forEach { (i, s) ->
                    val m = measurer.measure(s, label)
                    drawText(m, topLeft = Offset(47 * u, (146 - 32 * i) * u - m.size.height / 2f))
                }
            },
    )
}

@Composable
private fun ForecastCard(days: List<SnowDay>, selected: Int, u: Units, onSelect: (Int) -> Unit) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Caption("New snow, next 7 days", Sym.CalendarMonth)
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEachIndexed { i, d ->
                val on = i == selected
                val cm = d.snowCm.roundToInt()
                val c = when { cm >= 10 -> Balise.Blue; cm > 0 -> Balise.Ink; else -> Balise.Muted }
                val date = LocalDate.ofEpochDay(d.dateEpochDay)
                Column(
                    Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (on) Balise.TintBlue else Color.Transparent)
                        .selectable(on, role = Role.Tab) { onSelect(i) }
                        .semantics(mergeDescendants = true) { contentDescription = "${date.dayOfWeek.getDisplayName(DateStyle.FULL, Locale.ENGLISH)}, ${Fmt.snow(d.snowCm, u)} ${Fmt.snowUnit(u)}" }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(date.dayOfWeek.getDisplayName(DateStyle.SHORT, Locale.ENGLISH).uppercase(), color = Balise.Muted, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    BaliseIcon(if (cm > 0) Sym.WeatherSnowy else Sym.Sunny, size = 24.dp, tint = c, filled = true)
                    Text(Fmt.snow(d.snowCm, u), style = BaliseType.num(18, FontWeight.ExtraBold), color = c)
                }
            }
        }
        days.getOrNull(selected)?.let { Text(forecastDetail(it, u), color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        Text("New snow in ${Fmt.snowUnit(u)} per day. Blue means ${Fmt.snow(10.0, u)} ${Fmt.snowUnit(u)} or more. Data from Open-Meteo.", style = BaliseType.Small.copy(fontSize = 11.sp), modifier = Modifier.padding(top = 6.dp))
    }
}

internal fun forecastDetail(d: SnowDay, u: Units = Units.Metric): String {
    val day = LocalDate.ofEpochDay(d.dateEpochDay).dayOfWeek.getDisplayName(DateStyle.FULL, Locale.ENGLISH)
    val cm = d.snowCm.roundToInt()
    return "$day: " + if (cm > 0) "${Fmt.snow(d.snowCm, u)} ${Fmt.snowUnit(u)} of new snow expected" + (if (cm >= 10) ", a powder day" else "") else "no new snow expected"
}

@Composable
private fun PowderCard(candidate: PowderCandidate, answer: Boolean?, onAnswer: (Boolean) -> Unit, onUndo: () -> Unit) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Bubble(Sym.Vibration, Balise.TintPurple, Balise.Purple)
            Text("Powder sensor", Modifier.weight(1f), color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Text("EXPERIMENTAL", Modifier.background(Balise.TintPurple, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                color = Balise.Purple, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (answer == null) {
            Text("Your ${candidate.run} felt smooth and soft, like deep snow. Was it powder?", style = BaliseType.Body.copy(fontSize = 13.sp), color = Balise.Muted)
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnswerButton("Yes, powder", Sym.Check, Balise.Ink, Color.White, Modifier.weight(1f)) { onAnswer(true) }
                AnswerButton("No", Sym.Close, Balise.Ground, Balise.Ink, Modifier.weight(1f)) { onAnswer(false) }
            }
        } else {
            val fg = if (answer) Balise.GreenDark else Balise.Muted
            Row(
                Modifier.fillMaxWidth().background(if (answer) Balise.TintGreen else Balise.Ground, RoundedCornerShape(14.dp)).padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BaliseIcon(if (answer) Sym.CheckCircle else Sym.DoNotDisturbOn, size = 22.dp, tint = fg, filled = true)
                Text(if (answer) "Tagged as powder. The sensor learns from this." else "Not powder. The sensor learns from this.",
                    Modifier.weight(1f), color = fg, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).clickable(role = Role.Button, onClick = onUndo).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Undo", color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun AnswerButton(text: String, glyph: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(bg).clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        BaliseIcon(glyph, size = 18.dp, tint = fg, modifier = Modifier.padding(end = 6.dp))
        Text(text, color = fg, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

/** "5 210": groups of three with a no-break space, the same on every device locale. */
internal fun grouped(n: Int): String {
    val digits = kotlin.math.abs(n).toString().reversed().chunked(3).joinToString(" ").reversed()
    return if (n < 0) "−$digits" else digits
}

/** True when the user turned animations off (Developer options or Remove animations in Accessibility). */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    return remember(context) {
        !inspection && AndroidSettings.Global.getFloat(context.contentResolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

@Preview(widthDp = 390, heightDp = 1000)
@Composable
private fun SnowPreview() = BaliseTheme {
    SnowScreen(
        SnowUiState(loading = false, resort = "[RESORT]", report = Fakes.snow, selectedDay = 4, powder = PowderCandidate(1, "off-piste run at 10:40")),
        {}, {}, {}, {}, PaddingValues(),
    )
}

@Preview(widthDp = 390, heightDp = 400)
@Composable
private fun SnowOfflinePreview() = BaliseTheme { SnowScreen(SnowUiState(loading = false, offline = true), {}, {}, {}, {}, PaddingValues()) }
