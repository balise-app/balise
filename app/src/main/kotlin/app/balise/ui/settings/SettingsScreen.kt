package app.balise.ui.settings

import app.balise.core.ui.scrollingScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.balise.BuildConfig
import app.balise.core.model.Sport
import app.balise.core.model.Stance
import app.balise.core.model.Units
import app.balise.core.repo.Account
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseCard
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.BaliseSwitch
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType
import app.balise.core.ui.Bubble
import app.balise.core.ui.Caption
import app.balise.core.ui.Manrope
import app.balise.core.ui.SegmentOption
import app.balise.core.ui.Segmented
import app.balise.core.ui.Sym
import java.util.Locale

/** Everything the Settings screen can ask for. ViewModel-backed ones are wired by the caller, navigation ones by the nav graph. */
data class SettingsActions(
    val onBack: () -> Unit = {},
    val onSport: (Sport) -> Unit = {},
    val onStance: (Stance) -> Unit = {},
    val onUnits: (Units) -> Unit = {},
    val onAutoSplit: (Boolean) -> Unit = {},
    val onStepAirtime: (Int) -> Unit = {},
    val onPowderSensor: (Boolean) -> Unit = {},
    val onResortBoards: (Boolean) -> Unit = {},
    val onAccount: () -> Unit = {},
    val onFixPermissions: () -> Unit = {},
    val onOpenFriends: () -> Unit = {},
    /** Null hides the Manage button: nothing to manage until the piste cache can be cleared. */
    val onManageOffline: (() -> Unit)? = null,
    val onExport: () -> Unit = {},
    val onDeleteAll: () -> Unit = {},
    val onOpenPrivacy: () -> Unit = {},
    val onSignOut: () -> Unit = {},
)

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    hasBarometer: Boolean,
    permissionsOk: Boolean,
    actions: SettingsActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    version: String = BuildConfig.VERSION_NAME,
) {
    val s = state.settings
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier.scrollingScreen(contentPadding, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(44.dp).shadow(1.dp, CircleShape).background(Color.White, CircleShape).clickable(role = Role.Button, onClick = actions.onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) { BaliseIcon(Sym.ArrowBack) }
            Text("Settings", style = BaliseType.num(34, FontWeight.ExtraBold), color = Balise.Ink, modifier = Modifier.semantics { heading() })
        }

        AccountCard(state.account, actions.onAccount)

        Group("Riding") {
            SRow(Sym.DownhillSkiing, Balise.TintBlue, Balise.Blue, "Default sport", "Used when you press Start") {
                Choice(listOf("Ski", "Board"), s.sport.ordinal) { actions.onSport(Sport.entries[it]) }
            }
            if (s.sport == Sport.Board) SRow(Sym.Snowboarding, Balise.TintBlue, Balise.Blue, "Stance", "For switch riding stats") {
                Choice(listOf("Regular", "Goofy"), s.stance.ordinal) { actions.onStance(Stance.entries[it]) }
            }
            SRow(Sym.Straighten, Balise.TintBlue, Balise.Blue, "Units", null, last = true) {
                Choice(listOf("Metric", "Imperial"), s.units.ordinal) { actions.onUnits(Units.entries[it]) }
            }
        }

        Group("Recording") {
            SRow(Sym.Route, Balise.TintGreen, Balise.Green, "Split runs and lifts on its own", "Off: tap Start and Stop for each run") {
                BaliseSwitch(s.autoSplit, actions.onAutoSplit, "Split runs and lifts on its own")
            }
            SRow(Sym.FlightTakeoff, Balise.TintGreen, Balise.Green, "Smallest jump", "Shorter air is ignored") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepButton(Sym.Remove, "Less airtime", s.minAirtimeS > 0.15) { actions.onStepAirtime(-1) }
                    Text(String.format(Locale.US, "%.1f s", s.minAirtimeS), Modifier.widthIn(min = 40.dp), style = BaliseType.num(18, FontWeight.ExtraBold), color = Balise.Ink, textAlign = TextAlign.Center)
                    StepButton(Sym.Add, "More airtime", s.minAirtimeS < 0.45) { actions.onStepAirtime(1) }
                }
            }
            if (hasBarometer) SRow(Sym.Compress, Balise.TintGreen, Balise.Green, "Barometer", "Used for altitude and jump height") { Pill("Found", Balise.GreenDark, Balise.TintGreen) }
            else SRow(Sym.Compress, Balise.Ground, Balise.Muted, "Barometer", "Not on this phone. Altitude comes from map elevation data, jump height from airtime only.") {
                Pill("Not found", Balise.Muted, Balise.Ground)
            }
            if (permissionsOk) SRow(Sym.VerifiedUser, Balise.TintGreen, Balise.Green, "Permissions", "Location all the time, notifications, battery") { Pill("All set", Balise.GreenDark, Balise.TintGreen) }
            else SRow(Sym.Warning, Balise.TintRed, Balise.Danger, "Permissions", "Recording may stop with the screen off", onClick = actions.onFixPermissions) {
                SmallButton("Fix", actions.onFixPermissions, Balise.Ink, Color.White)
            }
            SRow(Sym.Vibration, Balise.TintPurple, Balise.Purple, "Powder sensor", "Experimental. Asks after soft, smooth runs", last = true) {
                BaliseSwitch(s.powderSensor, actions.onPowderSensor, "Powder sensor")
            }
        }

        Group("Privacy") {
            SRow(Sym.ShareLocation, Balise.TintGold, Balise.Lift, "Live location", "Chosen friends, ends at Stop") {
                Text("Ask each day", color = Balise.Muted, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            SRow(Sym.Leaderboard, Balise.TintGold, Balise.Lift, "Resort leaderboards", "Your day totals show on public boards") {
                BaliseSwitch(s.resortLeaderboards, actions.onResortBoards, "Resort leaderboards")
            }
            SRow(Sym.Group, Balise.TintGold, Balise.Lift, "Friends", friendsLine(state.friends, state.requests), last = true, onClick = actions.onOpenFriends) { Chevron() }
        }

        Group("Data") {
            SRow(Sym.DownloadForOffline, Balise.TintBlue, Balise.Blue, "Offline pistes",
                if (state.offlineAreas.isEmpty()) "Saved when you press Start" else "Saved for ${state.offlineAreas.joinToString(", ") { offlineAreaLabel(it) }}") {
                actions.onManageOffline?.let { SmallButton("Manage", it, Balise.Ground, Balise.Ink) }
            }
            SRow(Sym.IosShare, Balise.TintBlue, Balise.Blue, "Export all days", "GPX files, for Strava and other apps", onClick = actions.onExport) { Chevron() }
            SRow(Sym.Delete, Balise.TintRed, Balise.Danger, "Delete all my data", "Tracks on this phone and your account", last = true, titleColor = Balise.Danger,
                onClick = { confirmDelete = true }) { Chevron() }
        }

        Group("About") {
            SRow(Sym.Info, Balise.Ground, Balise.Ink, "Balise $version", "Map data © OpenStreetMap contributors, OpenSnowMap. Weather from Open-Meteo.") {}
            SRow(Sym.Policy, Balise.Ground, Balise.Ink, "Privacy policy", null, last = true, onClick = actions.onOpenPrivacy) { Chevron() }
        }

        if (state.account != null) Row(
            Modifier.fillMaxWidth().height(52.dp).shadow(3.dp, RoundedCornerShape(18.dp)).background(Color.White, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = actions.onSignOut),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            BaliseIcon(Sym.Logout, tint = Balise.Danger, modifier = Modifier.padding(end = 8.dp))
            Text("Sign out", color = Balise.Danger, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        icon = { BaliseIcon(Sym.Delete, tint = Balise.Danger) },
        title = { Text("Delete all your data?") },
        text = { Text("This removes every day and track on this phone, and your account with its friends and leaderboard totals. It cannot be undone.") },
        confirmButton = {
            TextButton({ confirmDelete = false; actions.onDeleteAll() }, Modifier.heightIn(min = 48.dp)) {
                Text("Delete everything", color = Balise.Danger, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = { TextButton({ confirmDelete = false }, Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = Balise.Ink, fontWeight = FontWeight.Bold) } },
        containerColor = Color.White,
    )
}

/** Resort names pass through; an unnamed area arrives as bare coordinates ("45.9, 7.6"). */
internal fun offlineAreaLabel(area: String): String =
    if (Regex("-?[\\d.]+, -?[\\d.]+").matches(area)) "the area near $area" else area.replace(" · ", ", ")

internal fun friendsLine(friends: Int, requests: Int): String {
    val f = if (friends == 1) "1 friend" else "$friends friends"
    return when (requests) { 0 -> f; 1 -> "$f, 1 request"; else -> "$f, $requests requests" }
}

@Composable
private fun AccountCard(account: Account?, onClick: () -> Unit) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(14.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(52.dp).background(if (account != null) Balise.Ink else Balise.Ground, CircleShape), contentAlignment = Alignment.Center) {
                if (account != null) Text(account.displayName.take(1).uppercase(), color = Color.White, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                else BaliseIcon(Sym.AccountCircle, size = 30.dp, tint = Balise.Muted)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(account?.displayName ?: "Not signed in", color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text(
                    when {
                        account == null -> "Sign in for friends and leaderboards"
                        account.provider.contains("google") -> "Signed in with Google"
                        else -> "Signed in with ${account.email ?: "email"}"
                    },
                    style = BaliseType.Small,
                )
            }
            Chevron()
        }
    }
}

@Composable
private fun Group(caption: String, rows: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Caption(caption, modifier = Modifier.padding(start = 4.dp))
        BaliseCard(Modifier.fillMaxWidth(), PaddingValues(horizontal = 14.dp, vertical = 2.dp)) { rows() }
    }
}

/** srow() in build.py: bubble, title and subline, a trailing control; a hairline under every row but the last. */
@Composable
private fun SRow(
    glyph: String, tint: Color, iconColor: Color, title: String, sub: String?,
    last: Boolean = false, titleColor: Color = Balise.Ink, onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .then(if (last) Modifier else Modifier.drawHairline())
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Bubble(glyph, tint, iconColor)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = titleColor, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (sub != null) Text(sub, style = BaliseType.Small.copy(lineHeight = 16.sp))
        }
        trailing()
    }
}

private fun Modifier.drawHairline() = drawBehind {
    drawLine(Balise.Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
}

@Composable
private fun Choice(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Segmented(labels.map { SegmentOption(it) }, selected, onSelect, Modifier.width(IntrinsicSize.Max), background = Balise.Ground)
}

@Composable
private fun StepButton(glyph: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).background(Balise.Ground, CircleShape).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { BaliseIcon(glyph, size = 18.dp, tint = if (enabled) Balise.Ink else Balise.OffPiste) }
}

@Composable
private fun Pill(text: String, fg: Color, bg: Color) {
    Text(text, Modifier.background(bg, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp), color = fg,
        fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1)
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit, bg: Color, fg: Color) {
    Box(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(bg).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
}

@Composable
private fun Chevron() = BaliseIcon(Sym.ChevronRight, tint = Balise.Muted)

internal val previewSettings = SettingsUiState(
    account = Account("u1", "[YOUR NAME]", "you@example.com", "google.com"), friends = 4, requests = 1, offlineAreas = listOf("[RESORT]"),
)

@Preview(widthDp = 390, heightDp = 1680)
@Composable
private fun SettingsPreview() = BaliseTheme {
    SettingsScreen(previewSettings.copy(settings = previewSettings.settings.copy(sport = Sport.Board)), true, true, SettingsActions(), PaddingValues(), version = "0.1.0")
}

@Preview(widthDp = 390, heightDp = 1680)
@Composable
private fun SettingsNoBaroPreview() = BaliseTheme { SettingsScreen(SettingsUiState(), false, false, SettingsActions(), PaddingValues(), version = "0.1.0") }
