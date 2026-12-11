package app.balise.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.balise.core.model.Sport
import app.balise.core.model.Stance
import app.balise.core.model.Units
import app.balise.core.ui.BarlowCondensed
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseCard
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType
import app.balise.core.ui.Bubble
import app.balise.core.ui.Caption
import app.balise.core.ui.Manrope
import app.balise.core.ui.PrimaryButton
import app.balise.core.ui.SegmentOption
import app.balise.core.ui.Segmented
import app.balise.core.ui.SoftButton
import app.balise.core.ui.Sym

/** Onboarding events. Wire onGoogle to OnboardingViewModel.signInWithGoogle(activity), onDone to finish() plus navigation. */
data class OnboardingActions(
    val onNext: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onGoogle: () -> Unit = {},
    val onEmail: (email: String, password: String, create: Boolean) -> Unit = { _, _, _ -> },
    val onSport: (Sport) -> Unit = {},
    val onStance: (Stance) -> Unit = {},
    val onUnits: (Units) -> Unit = {},
    val onRequestLocation: () -> Unit = {},
    val onRequestNotifications: () -> Unit = {},
    val onRequestBattery: () -> Unit = {},
    val onDone: () -> Unit = {},
)

private val H1 = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 40.sp, color = Balise.Ink)
private val Lead = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 22.sp, color = Balise.Muted)

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    permissions: PermissionStatus,
    actions: OnboardingActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val step = state.step
    Column(
        modifier.fillMaxSize().background(Balise.Ground).padding(contentPadding).imePadding().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "Step ${step + 1} of $ONBOARDING_STEPS" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(ONBOARDING_STEPS) { i ->
                    Box(Modifier.size(if (i == step) 28.dp else 8.dp, 8.dp).background(if (i <= step) Balise.Ink else Color(0xFF7A8997), RoundedCornerShape(4.dp)))
                }
            }
            if (step > 0) Row(
                Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = actions.onBack).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BaliseIcon(Sym.ArrowBack, size = 18.dp, tint = Balise.Muted)
                Text("Back", color = Balise.Muted, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        AnimatedContent(
            step, Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { (fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 60 }) togetherWith fadeOut(tween(150)) },
            label = "step",
        ) { s ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val h = maxHeight
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (s) {
                        0 -> Welcome(fill(h, 0.6f, 220.dp))
                        1 -> SignIn(state, fill(h, 0.3f, 180.dp), actions)
                        2 -> Ride(state, fill(h, 0.5f, 180.dp), actions)
                        else -> Permissions(permissions, fill(h, 0.2f, 130.dp), actions)
                    }
                }
            }
        }

        when (step) {
            0 -> PrimaryButton("Get started", actions.onNext, trailingGlyph = Sym.ArrowForward)
            1 -> if (state.account != null) PrimaryButton("Continue", actions.onNext, trailingGlyph = Sym.ArrowForward) else Box(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = actions.onNext),
                contentAlignment = Alignment.Center,
            ) { Text("Skip for now", color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
            2 -> PrimaryButton("Continue", actions.onNext, trailingGlyph = Sym.ArrowForward)
            else -> PrimaryButton("Start riding", actions.onDone, glyph = Sym.PlayArrow)
        }
    }
}

/** Hero height: a share of the step area, never below [min]; the step scrolls when the screen is short. */
private fun fill(h: Dp, share: Float, min: Dp): Dp = maxOf(min, h * share)

@Composable
private fun Welcome(heroHeight: Dp) {
    val measurer = rememberTextMeasurer()
    Box(Modifier.fillMaxWidth().height(heroHeight).shadow(14.dp, RoundedCornerShape(28.dp), spotColor = Balise.Blue).clip(RoundedCornerShape(28.dp)).hill(measurer))
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("BALISE", style = BaliseType.num(22, FontWeight.ExtraBold).copy(letterSpacing = 3.sp), color = Balise.Blue)
        Text("Press Start at the first lift. Balise logs the rest.", style = H1, modifier = Modifier.semantics { heading() })
        Text("Runs and lifts split on their own, each run gets its piste name, and jumps are timed from the phone in your pocket.", style = Lead)
    }
}

/** The mockup's mountain: four pistes in their colours under a sun, cropped from the bottom like SVG "xMidYMax slice". */
private fun Modifier.hill(measurer: TextMeasurer) = semantics { contentDescription = "Mountain with four pistes in green, blue, red and black" }.then(
    Modifier.drawWithCache {
        val s = maxOf(size.width / 358f, size.height / 400f)
        val dx = (size.width - 358f * s) / 2f
        val dy = size.height - 400f * s
        fun poly(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close() }
        val far = poly(0f, 210f, 70f, 120f, 120f, 170f, 190f, 70f, 250f, 150f, 300f, 110f, 358f, 170f, 358f, 400f, 0f, 400f)
        val mid = poly(0f, 250f, 60f, 200f, 150f, 110f, 220f, 190f, 290f, 150f, 358f, 210f, 358f, 400f, 0f, 400f)
        val snow = poly(0f, 300f, 90f, 220f, 170f, 150f, 250f, 230f, 358f, 260f, 358f, 400f, 0f, 400f)
        fun curve(x0: Float, y0: Float, a: Float, b: Float, c: Float, d: Float, x: Float, y: Float) = Path().apply { moveTo(x0, y0); cubicTo(a, b, c, d, x, y) }
        val pistes = listOf(
            Balise.Green to curve(166f, 160f, 140f, 220f, 110f, 260f, 60f, 330f),
            Balise.Blue to curve(170f, 162f, 160f, 230f, 150f, 290f, 130f, 380f),
            Balise.Red to curve(174f, 160f, 200f, 220f, 220f, 270f, 230f, 370f),
            Balise.Black to curve(178f, 156f, 230f, 200f, 280f, 250f, 320f, 330f),
        )
        val zig = Path().apply { moveTo(170f, 150f); lineTo(180f, 158f); lineTo(168f, 166f); lineTo(180f, 172f) }
        val lift = Path().apply { moveTo(40f, 400f); lineTo(150f, 180f) }
        val discs = listOf(Triple(74f, 312f, Balise.Green) to "3", Triple(136f, 350f, Balise.Blue) to "8", Triple(226f, 330f, Balise.Red) to "12", Triple(306f, 306f, Balise.Black) to "21")
        val numStyle = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = (16f * s).toSp(), color = Color.White)
        val numbers = discs.map { (d, n) -> Offset(dx + d.first * s, dy + d.second * s) to measurer.measure(n, numStyle) }
        onDrawBehind {
            drawRect(Balise.Blue)
            translate(dx, dy) {
                scale(s, s, pivot = Offset.Zero) {
                    drawCircle(Balise.LiftBright, 34f, Offset(282f, 78f))
                    drawPath(far, Color(0xFF5E8DD6)); drawPath(mid, Color(0xFF9DB9E8)); drawPath(snow, Color(0xFFF7FAFC))
                    drawPath(zig, Color(0xFFDDE7EE), style = Stroke(3f))
                    pistes.forEach { (c, p) -> drawPath(p, c, style = Stroke(5f, cap = StrokeCap.Round)) }
                    drawPath(lift, Balise.Lift, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))))
                    discs.forEach { (d, _) -> drawCircle(d.third, 15f, Offset(d.first, d.second)) }
                }
            }
            numbers.forEach { (c, t) -> drawText(t, topLeft = Offset(c.x - t.size.width / 2f, c.y - t.size.height / 2f)) }
        }
    },
)

@Composable
private fun SignIn(state: OnboardingUiState, mapHeight: Dp, actions: OnboardingActions) {
    var emailOpen by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().height(mapHeight).shadow(10.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(Color(0xFFDDE7EE)).crewSketch()) {
        MiniPin("M", Balise.Green, 140.dp, 50.dp)
        MiniPin("J", Balise.Blue, 44.dp, 120.dp)
        MiniPin("L", Balise.Purple, 262.dp, 36.dp)
        MiniPin("You", Balise.Ink, 176.dp, 136.dp)
    }
    Text("Sign in to ride with your crew", style = H1.copy(fontSize = 36.sp, lineHeight = 36.sp), modifier = Modifier.semantics { heading() })
    Text("Friends see you on the map, and your days count on the leaderboards.", style = Lead.copy(fontSize = 14.sp))
    val account = state.account
    if (account != null) {
        BaliseCard(Modifier.fillMaxWidth(), PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Bubble(Sym.CheckCircle, Balise.TintGreen, Balise.GreenDark, 40.dp, 22.dp)
                Text("Signed in as ${account.displayName}", style = BaliseType.Title, color = Balise.Ink)
            }
        }
    } else {
        SoftButton("Continue with Google", { if (!state.busy) actions.onGoogle() }, glyph = Sym.AccountCircle, modifier = Modifier.heightIn(min = 56.dp))
        if (!emailOpen) SoftButton("Continue with email", { emailOpen = true }, glyph = Sym.Mail, modifier = Modifier.heightIn(min = 56.dp))
        else EmailForm(state.busy, actions.onEmail)
        state.error?.let { Text(it, color = Balise.Danger, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
    }
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Bubble(Sym.Lock, Balise.TintGreen, Balise.Green, 40.dp, 22.dp)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Balise.Ink, fontWeight = FontWeight.ExtraBold)) { append("Your tracks stay on this phone.") }
                    append(" Only day totals, and your live spot when you switch it on, go to the server.")
                },
                style = BaliseType.Body.copy(fontSize = 13.sp), color = Balise.Muted,
            )
        }
    }
}

@Composable
private fun EmailForm(busy: Boolean, onEmail: (String, String, Boolean) -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val valid = email.contains('@') && password.length >= 6
    val colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
        focusedBorderColor = Balise.Ink, unfocusedBorderColor = Color(0xFFC3D0DA), focusedLabelColor = Balise.Ink, unfocusedLabelColor = Balise.Muted,
    )
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(14.dp)) {
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true, colors = colors,
            shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next))
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Password, 6 characters or more") }, singleLine = true,
            colors = colors, shape = RoundedCornerShape(14.dp), visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(if (busy) "Signing in" else "Sign in", { if (valid && !busy) onEmail(email, password, false) }, Modifier.weight(1f),
                color = if (valid) Balise.Ink else Balise.SwitchOff)
            SoftButton("Create account", { if (valid && !busy) onEmail(email, password, true) }, Modifier.weight(1f).heightIn(min = 56.dp))
        }
    }
}

@Composable
private fun MiniPin(label: String, color: Color, x: Dp, y: Dp) {
    Box(
        Modifier.offset(x, y).heightIn(min = 40.dp).widthIn(min = 40.dp).shadow(4.dp, CircleShape).background(color, RoundedCornerShape(20.dp))
            .border(3.dp, Color.White, RoundedCornerShape(20.dp)).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
}

private fun Modifier.crewSketch() = drawWithCache {
    val s = maxOf(size.width / 358f, size.height / 230f)
    val dx = (size.width - 358f * s) / 2f
    val dy = (size.height - 230f * s) / 2f
    val green = Path().apply { moveTo(40f, 0f); cubicTo(60f, 80f, 30f, 150f, 70f, 230f) }
    val red = Path().apply { moveTo(170f, 0f); cubicTo(200f, 60f, 150f, 120f, 190f, 170f); cubicTo(230f, 220f, 180f, 210f, 200f, 230f) }
    val black = Path().apply { moveTo(310f, 0f); cubicTo(290f, 80f, 320f, 150f, 290f, 230f) }
    val lift = Path().apply { moveTo(250f, 0f); lineTo(120f, 230f) }
    onDrawBehind {
        translate(dx, dy) {
            scale(s, s, pivot = Offset.Zero) {
                drawPath(green, Balise.Green.copy(alpha = .5f), style = Stroke(5f, cap = StrokeCap.Round))
                drawPath(red, Balise.Red.copy(alpha = .5f), style = Stroke(5f, cap = StrokeCap.Round))
                drawPath(black, Balise.Black.copy(alpha = .35f), style = Stroke(5f, cap = StrokeCap.Round))
                drawPath(lift, Balise.Lift, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))))
            }
        }
    }
}

@Composable
private fun Ride(state: OnboardingUiState, cardsHeight: Dp, actions: OnboardingActions) {
    val sport = state.settings.sport
    Text("What do you ride?", style = H1, modifier = Modifier.semantics { heading() })
    Text("You can switch every morning on the Live screen.", style = Lead)
    Row(Modifier.fillMaxWidth().height(cardsHeight).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(Triple(Sport.Ski, "Ski", Sym.DownhillSkiing), Triple(Sport.Board, "Snowboard", Sym.Snowboarding)).forEach { (sp, label, glyph) ->
            val on = sp == sport
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier.weight(1f).fillMaxSize().shadow(6.dp, shape, ambientColor = Color(0x1A102A4A), spotColor = Color(0x1A102A4A))
                    .background(if (on) Balise.Ink else Color.White, shape).border(3.dp, if (on) Balise.Ink else Color.White, shape).clip(shape)
                    .selectable(on, role = Role.RadioButton) { actions.onSport(sp) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            ) {
                BaliseIcon(glyph, size = minOf(120.dp, cardsHeight * 0.55f), tint = if (on) Color.White else Balise.Ink, filled = true)
                Text(label, color = if (on) Color.White else Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
    }
    if (sport == Sport.Board) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Caption("Stance")
        Segmented(listOf(SegmentOption("Regular"), SegmentOption("Goofy")), state.settings.stance.ordinal, { actions.onStance(Stance.entries[it]) }, Modifier.fillMaxWidth())
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Caption("Units")
        Segmented(listOf(SegmentOption("Metric"), SegmentOption("Imperial")), state.settings.units.ordinal, { actions.onUnits(Units.entries[it]) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Permissions(p: PermissionStatus, heroHeight: Dp, actions: OnboardingActions) {
    Box(
        Modifier.fillMaxWidth().height(heroHeight).shadow(14.dp, RoundedCornerShape(28.dp), spotColor = Balise.Blue)
            .clip(RoundedCornerShape(28.dp)).background(Balise.Blue),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(220.dp).background(Color.White.copy(alpha = 0.08f), CircleShape))
        Box(Modifier.size(150.dp).background(Color.White.copy(alpha = 0.1f), CircleShape))
        BaliseIcon(Sym.ScreenLockPortrait, size = 84.dp, tint = Color.White, filled = true)
        Bubble(Sym.LocationOn, Color.White, Balise.Blue, 48.dp, 26.dp, Modifier.align(Alignment.TopStart).offset(44.dp, 30.dp))
        Bubble(Sym.Notifications, Color.White, Balise.Lift, 48.dp, 26.dp, Modifier.align(Alignment.TopEnd).offset((-44).dp, 46.dp))
        Bubble(Sym.BatteryChargingFull, Color.White, Balise.Green, 48.dp, 26.dp, Modifier.align(Alignment.BottomStart).offset(84.dp, (-22).dp))
    }
    Text("Before your first run", style = H1, modifier = Modifier.semantics { heading() })
    Text("Tracking keeps running with the screen off and the phone in your jacket.", style = Lead)
    PermissionCard(Sym.LocationOn, Balise.TintBlue, Balise.Blue, "Location, all the time", "Needed to split runs and lifts while the phone is locked.", p.location, actions.onRequestLocation)
    PermissionCard(Sym.Notifications, Balise.TintGold, Balise.Gold, "Notifications", "Shows that a day is recording, with a stop button.", p.notifications, actions.onRequestNotifications)
    PermissionCard(Sym.BatteryChargingFull, Balise.TintGreen, Balise.Green, "No battery limits", "Stops Android from pausing the recording at lunch.", p.battery, actions.onRequestBattery)
    Row(Modifier.fillMaxWidth().background(Balise.TintBlue, RoundedCornerShape(20.dp)).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BaliseIcon(Sym.DownloadForOffline, size = 26.dp, tint = Balise.Blue, filled = true)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append("Works without signal.") }
                append(" When you press Start, the resort’s pistes download, so runs get their names even with no coverage at the top.")
            },
            style = BaliseType.Body.copy(fontSize = 13.sp), color = Balise.Ink,
        )
    }
}

@Composable
private fun PermissionCard(glyph: String, tint: Color, iconColor: Color, title: String, why: String, granted: Boolean, onAllow: () -> Unit) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) { BaliseIcon(glyph, size = 24.dp, tint = iconColor, filled = true) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text(why, style = BaliseType.Small.copy(lineHeight = 17.sp))
            }
            Row(
                Modifier.height(44.dp).widthIn(min = 72.dp).clip(RoundedCornerShape(12.dp)).background(if (granted) Balise.TintGreen else Balise.Ink)
                    .clickable(enabled = !granted, role = Role.Button, onClick = onAllow)
                    .semantics(mergeDescendants = true) { contentDescription = if (granted) "$title is on" else "Allow $title" }
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                val fg = if (granted) Balise.GreenDark else Color.White
                BaliseIcon(if (granted) Sym.Check else Sym.Add, size = 18.dp, tint = fg, modifier = Modifier.padding(end = 4.dp))
                Text(if (granted) "On" else "Allow", color = fg, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun WelcomePreview() = BaliseTheme { OnboardingScreen(OnboardingUiState(), PermissionStatus(), OnboardingActions(), PaddingValues()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun RidePreview() = BaliseTheme {
    OnboardingScreen(OnboardingUiState(step = 2, settings = app.balise.core.model.Settings(sport = Sport.Board)), PermissionStatus(), OnboardingActions(), PaddingValues())
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun PermissionsPreview() = BaliseTheme { OnboardingScreen(OnboardingUiState(step = 3), PermissionStatus(location = true), OnboardingActions(), PaddingValues()) }
