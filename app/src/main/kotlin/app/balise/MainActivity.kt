package app.balise

import app.balise.ui.day.LocalUnits
import androidx.compose.runtime.CompositionLocalProvider
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.balise.core.model.Difficulty
import app.balise.core.model.RunSegment
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BottomNav
import app.balise.core.ui.Tab
import app.balise.recording.rememberRecordingPermissions
import app.balise.ui.air.AirRoute
import app.balise.ui.air.AirViewModel
import app.balise.ui.crew.CrewScreen
import app.balise.ui.crew.CrewViewModel
import app.balise.ui.day.DayRoute
import app.balise.ui.day.DayViewModel
import app.balise.ui.live.LiveRoute
import app.balise.ui.live.LiveViewModel
import app.balise.ui.onboarding.OnboardingActions
import app.balise.ui.onboarding.OnboardingScreen
import app.balise.ui.onboarding.OnboardingViewModel
import app.balise.ui.onboarding.PermissionStatus
import app.balise.ui.run.RunRoute
import app.balise.ui.run.RunViewModel
import app.balise.ui.settings.SettingsActions
import app.balise.ui.settings.SettingsScreen
import app.balise.ui.settings.SettingsViewModel
import app.balise.ui.snow.SnowScreen
import app.balise.ui.snow.SnowViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

/** Shown from Settings and the Play listing. Hosted outside the app. */
const val PRIVACY_POLICY_URL = "https://balise-app.github.io/balise/privacy.html"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = (application as BaliseApp).graph
        // Read once: the start screen must not change while the app is open.
        val onboarded = graph.settings.settings.value.onboarded
        setContent { BaliseTheme { BaliseNav(graph, this, onboarded) } }
    }
}

private object Routes {
    const val ONBOARDING = "onboarding"
    const val SETTINGS = "settings"
    const val RUN = "run/{dayId}/{runIndex}"
    fun run(dayId: Long, runIndex: Int) = "run/$dayId/$runIndex"
}

private fun Tab.route() = name.lowercase()

@Composable
private fun BaliseNav(graph: AppGraph, activity: ComponentActivity, onboarded: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val activeTab = Tab.entries.firstOrNull { it.route() == entry?.destination?.route }
    val start = if (onboarded) Tab.Live.route() else Routes.ONBOARDING
    val scope = rememberCoroutineScope()
    val permissions = rememberRecordingPermissions()

    fun shareDay(dayId: Long) = scope.launch {
        val detail = graph.days.observeDay(dayId).first() ?: return@launch
        // The stripe takes the hardest marked piste of the day; off-piste has no pole colour.
        val stripe = detail.segments.filterIsInstance<RunSegment>().map { it.piste.difficulty }
            .filter { it != Difficulty.OffPiste }.maxByOrNull { it.ordinal } ?: Difficulty.Blue
        val bmp = graph.share.render(detail.summary, stripe, graph.settings.settings.value.units)
        activity.startActivity(graph.share.shareIntent(activity, bmp, detail.summary.dateEpochDay))
    }

    fun exportLatestGpx() = scope.launch {
        val day = graph.days.observeDays().first().maxByOrNull { it.dateEpochDay } ?: return@launch
        val file = File(activity.cacheDir, "share/balise-${day.dateEpochDay}.gpx").apply { parentFile?.mkdirs(); writeText(graph.days.gpx(day.dayId)) }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.share", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/gpx+xml").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        activity.startActivity(Intent.createChooser(send, null))
    }

    fun NavHostController.openTab(tab: Tab) = navigate(tab.route()) {
        popUpTo(Tab.Live.route()) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    val units by graph.settings.settings.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalUnits provides units.units) { Scaffold(
        containerColor = Balise.Ground,
        bottomBar = { activeTab?.let { BottomNav(active = it, onSelect = { t -> nav.openTab(t) }) } },
    ) { pad: PaddingValues ->
        NavHost(nav, startDestination = start, modifier = Modifier) {
            composable(Routes.ONBOARDING) {
                val vm = viewModel { OnboardingViewModel(graph.settings, graph.auth) }
                val state by vm.state.collectAsStateWithLifecycle()
                val p = permissions.status
                OnboardingScreen(
                    state = state,
                    permissions = PermissionStatus(location = p.location && p.backgroundLocation, notifications = p.notifications, battery = p.batteryExempt),
                    actions = OnboardingActions(
                        onNext = vm::next, onBack = vm::back,
                        onGoogle = { vm.signInWithGoogle(activity) },
                        onEmail = vm::signInWithEmail,
                        onSport = vm::setSport, onStance = vm::setStance, onUnits = vm::setUnits,
                        // Android grants background location only after foreground location.
                        onRequestLocation = { if (!p.location) permissions.requestLocation() else permissions.requestBackgroundLocation() },
                        onRequestNotifications = permissions::requestNotifications,
                        onRequestBattery = permissions::requestBatteryExemption,
                        onDone = {
                            vm.finish()
                            nav.navigate(Tab.Live.route()) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                        },
                    ),
                    contentPadding = pad,
                )
            }
            composable(Tab.Live.route()) {
                LiveRoute(viewModel { LiveViewModel(graph.recorder, graph.settings) }, onOpenSettings = { nav.navigate(Routes.SETTINGS) }, onOpenAir = { nav.openTab(Tab.Air) }, contentPadding = pad)
            }
            composable(Tab.Day.route()) {
                DayRoute(viewModel { DayViewModel(graph.days) }, onOpenRun = { d, r -> nav.navigate(Routes.run(d, r)) }, onShare = { shareDay(it) }, contentPadding = pad)
            }
            composable(Routes.RUN) { e ->
                val dayId = e.arguments?.getString("dayId")?.toLongOrNull() ?: return@composable
                val runIndex = e.arguments?.getString("runIndex")?.toIntOrNull() ?: return@composable
                RunRoute(viewModel { RunViewModel(graph.days, dayId, runIndex) }, onBack = { nav.popBackStack() }, contentPadding = pad)
            }
            composable(Tab.Air.route()) { AirRoute(viewModel { AirViewModel(graph.days) }, contentPadding = pad) }
            composable(Tab.Snow.route()) {
                val vm = viewModel { SnowViewModel(graph.snow, graph.pistes, graph.days, graph::lastPosition) }
                val state by vm.state.collectAsStateWithLifecycle()
                SnowScreen(state, onSelectDay = vm::selectDay, onPowderAnswer = vm::answerPowder, onPowderUndo = vm::undoPowder, onRetry = vm::refresh, contentPadding = pad)
            }
            composable(Tab.Crew.route()) {
                val vm = viewModel { CrewViewModel(graph.auth, graph.friends, graph.boards, graph.live, graph.settings, graph.pistes, graph::lastPosition, graph.sharingToday) }
                val state by vm.state.collectAsStateWithLifecycle()
                CrewScreen(state, onShareChange = vm::setSharing, onScope = vm::setScope, onMetric = vm::setMetric, onSignIn = { nav.navigate(Routes.ONBOARDING) }, contentPadding = pad)
            }
            composable(Routes.SETTINGS) {
                val vm = viewModel { SettingsViewModel(graph.settings, graph.auth, graph.friends, graph.pistes) }
                val state by vm.state.collectAsStateWithLifecycle()
                SettingsScreen(
                    state = state,
                    hasBarometer = graph.hasBarometer,
                    permissionsOk = permissions.status.allGranted,
                    actions = SettingsActions(
                        onBack = { nav.popBackStack() },
                        onSport = vm::setSport, onStance = vm::setStance, onUnits = vm::setUnits,
                        onAutoSplit = vm::setAutoSplit, onStepAirtime = vm::stepMinAirtime,
                        onPowderSensor = vm::setPowderSensor, onResortBoards = vm::setResortBoards,
                        onAccount = { nav.navigate(Routes.ONBOARDING) },
                        onFixPermissions = permissions::openAppSettings,
                        onOpenFriends = { nav.openTab(Tab.Crew) },
                        onExport = { exportLatestGpx() },
                        onDeleteAll = {
                            scope.launch {
                                val err = graph.deleteAll()
                                // Firebase refuses to delete an account after a stale sign-in: the user signs in again and retries.
                                val msg = if (err == null) "All data deleted" else "Phone data deleted. Sign in again to delete your account."
                                Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onOpenPrivacy = { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))) },
                        onSignOut = {
                            // Live position must go before the account does.
                            scope.launch { runCatching { graph.live.stopSharing() }; graph.sharingToday.value = false; vm.signOut() }
                        },
                    ),
                    contentPadding = pad,
                )
            }
        }
    } }
}
