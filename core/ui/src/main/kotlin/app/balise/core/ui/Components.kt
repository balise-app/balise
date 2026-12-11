package app.balise.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.balise.core.model.Difficulty

/** A Material Symbols Rounded glyph. Pass a [Sym] constant. Decorative unless [contentDescription] is set. */
@Composable
fun BaliseIcon(glyph: String, modifier: Modifier = Modifier, size: Dp = 22.dp, tint: Color = Balise.Ink, filled: Boolean = false, contentDescription: String? = null) {
    Text(
        glyph,
        modifier = if (contentDescription != null) modifier.semantics { this.contentDescription = contentDescription } else modifier,
        color = tint,
        fontFamily = if (filled) SymbolsFilled else SymbolsOutline,
        fontSize = size.value.sp,
        lineHeight = size.value.sp,
    )
}

/**
 * Body of a scrolling tab screen on the sky-tint ground. The status bar inset sits outside the scroller, so scrolled
 * content stops at the bar instead of running under its icons; the bottom inset (floating nav) stays inside it.
 */
@Composable
fun Modifier.scrollingScreen(contentPadding: PaddingValues, bottom: Dp = 16.dp): Modifier =
    fillMaxSize().background(Balise.Ground)
        .padding(top = contentPadding.calculateTopPadding())
        .verticalScroll(rememberScrollState())
        .padding(bottom = contentPadding.calculateBottomPadding())
        .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = bottom)

val CardShape = RoundedCornerShape(20.dp)

/** White rounded card with the soft shadow (CARD in build.py). */
@Composable
fun BaliseCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(16.dp), onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .shadow(6.dp, CardShape, ambientColor = Color(0x1A102A4A), spotColor = Color(0x1A102A4A))
            .background(Balise.Card, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Round tinted icon (bubble() in build.py). */
@Composable
fun Bubble(glyph: String, tint: Color, iconColor: Color, size: Dp = 36.dp, iconSize: Dp = 20.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(tint, CircleShape), contentAlignment = Alignment.Center) { BaliseIcon(glyph, size = iconSize, tint = iconColor) }
}

/** Stat tile: icon, big number, small label (tile() in build.py). [compact] fits four tiles in a row: 22 sp number, 10 dp padding. */
@Composable
fun Tile(glyph: String, value: String, label: String, modifier: Modifier = Modifier, compact: Boolean = false) {
    BaliseCard(modifier, PaddingValues(if (compact) 10.dp else 14.dp)) {
        BaliseIcon(glyph, size = 20.dp, tint = Balise.Ink)
        val big = if (compact) 22 else 30
        // A long value ("−2 330 ft") shrinks to fit the tile rather than wrapping.
        Text(value, style = BaliseType.num(big), color = Balise.Ink, modifier = Modifier.padding(top = 8.dp), maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = big.sp))
        Text(label, style = BaliseType.Small.let { if (compact) it.copy(fontSize = 11.sp) else it })
    }
}

/** Numbered piste disc in the piste colour; off-piste is a dashed outline with a landscape icon. */
@Composable
fun PisteDisc(difficulty: Difficulty, number: String?, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    if (difficulty == Difficulty.OffPiste) {
        Box(
            modifier.size(size).drawBehind {
                drawRoundRect(Balise.OffPiste, cornerRadius = CornerRadius(10.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
            },
            contentAlignment = Alignment.Center,
        ) { BaliseIcon(Sym.Landscape, size = size * 0.55f, tint = Balise.Muted, contentDescription = "Off-piste") }
    } else {
        Box(modifier.size(size).background(difficulty.color(), CircleShape), contentAlignment = Alignment.Center) {
            Text(number ?: "", color = Color.White, style = BaliseType.num((size.value * 0.5f).toInt(), FontWeight.ExtraBold), textAlign = TextAlign.Center)
        }
    }
}

data class SegmentOption(val label: String, val glyph: String? = null)

/** Segmented control (seg() in build.py). 44 dp tall: glove-sized. */
@Composable
fun Segmented(options: List<SegmentOption>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, background: Color = Color.White) {
    Row(
        modifier.background(background, RoundedCornerShape(16.dp)).padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Row(
                Modifier.weight(1f).heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (on) Balise.Ink else Color.Transparent)
                    .selectable(on, role = Role.Tab) { onSelect(i) }
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                if (o.glyph != null) BaliseIcon(o.glyph, size = 20.dp, tint = if (on) Color.White else Balise.Ink, modifier = Modifier.padding(end = 6.dp))
                Text(o.label, color = if (on) Color.White else Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

/** Small uppercase section caption with an optional icon. */
@Composable
fun Caption(text: String, glyph: String? = null, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (glyph != null) BaliseIcon(glyph, size = 16.dp, tint = Balise.Muted)
        Text(text.uppercase(), style = BaliseType.Cap)
    }
}

enum class Tab(val label: String, val glyph: String) {
    Live("Live", Sym.RadioButtonChecked), Day("Day", Sym.CalendarMonth), Air("Air", Sym.FlightTakeoff), Snow("Snow", Sym.AcUnit), Crew("Crew", Sym.Group)
}

/** Floating bottom nav (nav() in build.py): white pill card, active tab in a tinted capsule. */
@Composable
fun BottomNav(active: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)
            .shadow(10.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x26102A4A), spotColor = Color(0x26102A4A))
            .background(Color.White, RoundedCornerShape(26.dp)).height(68.dp).padding(horizontal = 6.dp).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { t ->
            val on = t == active
            Column(
                // No ripple: the capsule moving to the tapped tab is the feedback, and a rectangle would spill past it.
                Modifier.weight(1f).heightIn(min = 56.dp).selectable(on, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(t) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.background(if (on) Balise.TintBlue else Color.Transparent, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 3.dp)) {
                    BaliseIcon(t.glyph, size = 22.dp, filled = on)
                }
                Text(t.label.uppercase(), fontFamily = Manrope, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.6.sp, color = if (on) Balise.Ink else Balise.Muted)
            }
        }
    }
}

/** Switch with a 44 dp touch area; off track meets 3:1. */
@Composable
fun BaliseSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    Box(
        modifier.size(64.dp, 44.dp).clip(RoundedCornerShape(22.dp)).selectable(checked, role = Role.Switch) { onChange(!checked) }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(52.dp, 32.dp).background(if (checked) Balise.Green else Balise.SwitchOff, RoundedCornerShape(16.dp)).padding(3.dp), contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(26.dp).shadow(2.dp, CircleShape).background(Color.White, CircleShape))
        }
    }
}

/** Primary dark button, 56 dp. [glyph] goes before the text, [trailingGlyph] after it. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, glyph: String? = null, color: Color = Balise.Ink, trailingGlyph: String? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).shadow(4.dp, RoundedCornerShape(18.dp)).background(color, RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) BaliseIcon(glyph, tint = Color.White, modifier = Modifier.padding(end = 8.dp))
        Text(text, color = Color.White, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        if (trailingGlyph != null) BaliseIcon(trailingGlyph, tint = Color.White, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Secondary white button with a hairline. */
@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, glyph: String? = null, content: Color = Balise.Ink) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).background(Color.White, RoundedCornerShape(16.dp)).border(BorderStroke(1.dp, Balise.Line), RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) BaliseIcon(glyph, tint = content, modifier = Modifier.padding(end = 8.dp))
        Text(text, color = content, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** Row helper for weighted children. */
@Composable
fun EqualRow(modifier: Modifier = Modifier, gap: Dp = 10.dp, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap), content = content)
