package app.balise.ui.crew

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.balise.core.model.LatLon
import app.balise.core.model.Units
import app.balise.core.repo.BoardMetric
import app.balise.core.repo.BoardRow
import app.balise.core.repo.BoardScope
import app.balise.core.repo.Friend
import app.balise.core.repo.FriendPosition
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseCard
import app.balise.core.ui.BaliseIcon
import app.balise.core.ui.BaliseSwitch
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType
import app.balise.core.ui.Bubble
import app.balise.core.ui.Caption
import app.balise.core.ui.Manrope
import app.balise.core.ui.PrimaryButton
import app.balise.core.ui.SegmentOption
import app.balise.core.ui.Segmented
import app.balise.core.ui.Sym
import app.balise.ui.snow.grouped
import java.util.Locale
import kotlin.math.roundToInt

private const val INK_ARGB = 0xFF0F1B2AL
private const val MUTED_ARGB = 0xFF51606FL
private val Medals = listOf(Color(0xFFF2C94C), Color(0xFFD5DCE3), Color(0xFFE6B48A))

/**
 * Crew tab: live-location opt-in, friends map and leaderboards.
 * [map] draws the pins; tests pass an empty slot so no osmdroid view is created.
 */
@Composable
fun CrewScreen(
    state: CrewUiState,
    onShareChange: (Boolean) -> Unit,
    onScope: (BoardScope) -> Unit,
    onMetric: (BoardMetric) -> Unit,
    onSignIn: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    map: @Composable (pins: List<MapPin>, selectedId: String?, onPin: (String) -> Unit) -> Unit = { p, s, o -> FriendsMap(p, s, o, Modifier.fillMaxSize()) },
) {
    Column(
        modifier.fillMaxSize().background(Balise.Ground).verticalScroll(rememberScrollState())
            .padding(contentPadding).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!state.signedIn) {
            SignInCard(onSignIn)
            return@Column
        }
        LiveCard(state.sharing, state.friends.size, onShareChange)
        MapCard(state, map)
        BoardCard(state, onScope, onMetric)
        Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BaliseIcon(Sym.Shield, size = 16.dp, tint = Balise.Muted)
            Text(
                if (state.scope == BoardScope.Friends) "Today. Positions are deleted after 24 h."
                else "Today. Only runs on this resort’s pistes count. Mock GPS and speeds over 130 km/h are left out.",
                style = BaliseType.Small.copy(fontSize = 11.sp, lineHeight = 15.sp),
            )
        }
    }
}

@Composable
private fun SignInCard(onSignIn: () -> Unit) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(18.dp)) {
        Bubble(Sym.Group, Balise.TintBlue, Balise.Blue, 48.dp, 26.dp)
        Text("Sign in to ride with your crew", style = BaliseType.num(30, FontWeight.ExtraBold), color = Balise.Ink, modifier = Modifier.padding(top = 12.dp))
        Text("Friends see you on the map, and your days count on the leaderboards. Your tracks stay on this phone.",
            style = BaliseType.Body, color = Balise.Muted, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
        PrimaryButton("Sign in", onSignIn, glyph = Sym.Login)
    }
}

@Composable
private fun LiveCard(sharing: Boolean, friends: Int, onShareChange: (Boolean) -> Unit) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Bubble(Sym.ShareLocation, Balise.TintGreen, Balise.Green, 40.dp, 22.dp)
            Column(Modifier.weight(1f)) {
                Text("Live location", color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text(if (sharing) "Shared with $friends ${if (friends == 1) "friend" else "friends"} until you stop the day" else "Hidden from friends today", style = BaliseType.Small)
            }
            BaliseSwitch(sharing, onShareChange, "Share live location today")
        }
    }
}

@Composable
private fun MapCard(state: CrewUiState, map: @Composable (List<MapPin>, String?, (String) -> Unit) -> Unit) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val pins = pinsOf(state)
    val sel = pins.firstOrNull { it.id == selected }
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxWidth().height(205.dp).shadow(6.dp, shape, ambientColor = Color(0x1A102A4A), spotColor = Color(0x1A102A4A)).clip(shape).background(Color(0xFFDDE7EE))) {
        map(pins, selected) { selected = it }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth()
                .shadow(3.dp, RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.95f), RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BaliseIcon(if (sel != null) Sym.PersonPinCircle else Sym.TouchApp, size = 20.dp, tint = sel?.let { Color(it.colorArgb) } ?: Balise.Muted, filled = true)
            Text(
                sel?.info ?: if (state.sharing) "Tap a friend to see where they are" else "Turn on sharing to see your friends",
                color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp,
            )
        }
    }
}

/** Friends only while sharing is on (the mockup hides them otherwise), then "You". */
internal fun pinsOf(state: CrewUiState): List<MapPin> {
    val friends = state.positions.map { p ->
        MapPin(p.friend.uid, p.friend.name.take(1).uppercase(), p.friend.name, p.friend.colorArgb, p.position,
            "${p.friend.name} ${p.where}, ${ago(state.nowMs - p.updatedMs)}")
    }
    val me = state.me?.let { MapPin(ME, "You", "You", INK_ARGB, it, "You are here, now") }
    return friends + listOfNotNull(me)
}

internal fun ago(ms: Long): String {
    val min = (ms / 60_000).coerceAtLeast(0)
    return when {
        min < 1 -> "now"
        min < 60 -> "$min min ago"
        else -> "${min / 60} h ago"
    }
}

@Composable
private fun BoardCard(state: CrewUiState, onScope: (BoardScope) -> Unit, onMetric: (BoardMetric) -> Unit) {
    BaliseCard(Modifier.fillMaxWidth(), PaddingValues(12.dp)) {
        Caption("Leaderboard", Sym.Leaderboard, Modifier.padding(start = 2.dp))
        Segmented(
            listOf(SegmentOption("Friends", Sym.Group), SegmentOption(state.resort ?: "Resort", Sym.LocationOn)),
            state.scope.ordinal, { onScope(BoardScope.entries[it]) }, Modifier.fillMaxWidth().padding(top = 10.dp), background = Balise.Ground,
        )
        Row(Modifier.padding(vertical = 10.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(BoardMetric.Vertical to Sym.Landscape, BoardMetric.Speed to Sym.Speed, BoardMetric.Air to Sym.FlightTakeoff).forEach { (m, g) ->
                val on = m == state.metric
                val fg = if (on) Color.White else Balise.Ink
                Row(
                    Modifier.height(44.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Balise.Ink else Color.Transparent)
                        .border(BorderStroke(1.5.dp, if (on) Balise.Ink else Color(0xFFC3D0DA)), RoundedCornerShape(18.dp))
                        .selectable(on, role = Role.Tab) { onMetric(m) }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BaliseIcon(g, size = 16.dp, tint = fg)
                    Text(m.name, color = fg, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
        if (state.rows.isEmpty()) {
            Text(
                if (state.scope == BoardScope.Resort && state.resort == null) "You are not at a resort right now." else "No days on this board yet today.",
                style = BaliseType.Body, color = Balise.Muted, modifier = Modifier.padding(6.dp),
            )
        }
        val colors = state.friends.associate { it.uid to it.colorArgb }
        state.rows.forEachIndexed { i, r -> BoardRowView(i + 1, r, if (r.isMe) INK_ARGB else colors[r.uid] ?: MUTED_ARGB, boardValue(state.metric, r.value, state.units)) }
    }
}

@Composable
private fun BoardRowView(rank: Int, row: BoardRow, avatarArgb: Long, value: String) {
    val name = if (row.isMe) "You" else row.name
    Row(
        Modifier.fillMaxWidth().height(42.dp).background(if (row.isMe) Balise.Ground else Color.Transparent, RoundedCornerShape(12.dp)).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(26.dp).background(Medals.getOrElse(rank - 1) { Color.White }, CircleShape).semantics { contentDescription = "Rank $rank" },
            contentAlignment = Alignment.Center,
        ) { Text("$rank", color = Balise.Ink, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
        Box(Modifier.size(30.dp).background(Color(avatarArgb), CircleShape), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), color = Color.White, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        }
        Text(name, Modifier.weight(1f), color = Balise.Ink, fontFamily = Manrope, fontWeight = if (row.isMe) FontWeight.ExtraBold else FontWeight.Medium,
            fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = BaliseType.num(20, FontWeight.ExtraBold), color = Balise.Ink)
    }
}

/** Board values: metres, km/h and seconds, or feet and mph for Imperial. */
internal fun boardValue(metric: BoardMetric, value: Double, units: Units): String = when (metric) {
    BoardMetric.Vertical -> if (units == Units.Metric) "${grouped(value.roundToInt())} m" else "${grouped((value * 3.28084).roundToInt())} ft"
    BoardMetric.Speed -> if (units == Units.Metric) "${value.roundToInt()} km/h" else "${(value * 0.621371).roundToInt()} mph"
    BoardMetric.Air -> String.format(Locale.US, "%.2f s", value)
}

internal val previewCrew = CrewUiState(
    signedIn = true, sharing = true, resort = "[RESORT]", me = LatLon(45.905, 6.91), nowMs = 600_000,
    friends = listOf(Friend("m", "Marta", 0xFF1E8C45), Friend("j", "Jonas", 0xFF1F5FBF), Friend("l", "Léa", 0xFF5B3FC4), Friend("t", "Tomás", 0xFFD7262E)),
    rows = listOf(BoardRow("m", "Marta", 5210.0, false), BoardRow("me", "You", 3840.0, true), BoardRow("j", "Jonas", 3300.0, false),
        BoardRow("l", "Léa", 2950.0, false), BoardRow("t", "Tomás", 1120.0, false)),
).let { s ->
    s.copy(positions = listOf(
        FriendPosition(s.friends[0], LatLon(45.912, 6.905), "on Piste 12", 600_000),
        FriendPosition(s.friends[1], LatLon(45.902, 6.895), "on Lift 4", 540_000),
        FriendPosition(s.friends[2], LatLon(45.914, 6.93), "off-piste in the east bowl", 420_000),
    ))
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun CrewPreview() = BaliseTheme { CrewScreen(previewCrew, {}, {}, {}, {}, PaddingValues()) }

@Preview(widthDp = 390, heightDp = 400)
@Composable
private fun CrewSignedOutPreview() = BaliseTheme { CrewScreen(CrewUiState(), {}, {}, {}, {}, PaddingValues()) }
