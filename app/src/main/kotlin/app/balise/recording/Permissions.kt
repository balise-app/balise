package app.balise.recording

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/** What recording needs, checked live every time (never cached: grants change in Settings). */
object RecordingPermissions {
    /** Asked together. Precise location is required: approximate fixes cannot split runs from lifts. */
    val foregroundLocation = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasLocation(context: Context) = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)

    /** Asked separately, only after foreground location (API 29+; Android 11+ sends the user to Settings). */
    fun hasBackgroundLocation(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || granted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    fun hasNotifications(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || granted(context, Manifest.permission.POST_NOTIFICATIONS)

    fun isIgnoringBatteryOptimizations(context: Context) =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    /**
     * Direct exemption prompt. Play allows REQUEST_IGNORE_BATTERY_OPTIMIZATIONS when the core function breaks
     * under Doze/App Standby; a day-long GPS recorder whose fixes stop when the phone idles in a pocket is that case.
     * Declare it in the Play Console permissions form.
     */
    @SuppressLint("BatteryLife")
    fun batteryOptimizationIntent(context: Context) =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))

    /** For permanently denied permissions. */
    fun appSettingsIntent(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

@Immutable
data class PermissionStatus(
    val location: Boolean,
    val backgroundLocation: Boolean,
    val notifications: Boolean,
    val batteryExempt: Boolean,
    /** Denied with "don't ask again": the request button should open [RecordingPermissionsState.openAppSettings]. */
    val locationBlocked: Boolean = false,
    val notificationsBlocked: Boolean = false,
) {
    val allGranted get() = location && backgroundLocation && notifications && batteryExempt
}

/** Onboarding / Live screen handle: read [status], call a request per step. */
@Stable
class RecordingPermissionsState internal constructor(
    private val context: Context,
    private val current: MutableState<PermissionStatus>,
    private val requestLocation: () -> Unit,
    private val requestBackground: () -> Unit,
    private val requestNotifications: () -> Unit,
    private val requestBattery: () -> Unit,
) {
    val status: PermissionStatus get() = current.value

    fun requestLocation() = requestLocation.invoke()

    /** Does nothing until foreground location is granted: Android rejects asking both at once. */
    fun requestBackgroundLocation() {
        if (status.location && !status.backgroundLocation) requestBackground()
    }

    fun requestNotifications() {
        if (!status.notifications) requestNotifications.invoke()
    }

    fun requestBatteryExemption() {
        if (!status.batteryExempt) requestBattery()
    }

    fun openAppSettings() = context.startActivity(RecordingPermissions.appSettingsIntent(context))
}

@Composable
fun rememberRecordingPermissions(): RecordingPermissionsState {
    val context = LocalContext.current
    val current = remember { mutableStateOf(readStatus(context)) }
    fun refresh(locationBlocked: Boolean? = null, notificationsBlocked: Boolean? = null) {
        val old = current.value
        val now = readStatus(context)
        current.value = now.copy(
            locationBlocked = !now.location && (locationBlocked ?: old.locationBlocked),
            notificationsBlocked = !now.notifications && (notificationsBlocked ?: old.notificationsBlocked),
        )
    }
    // Denied and no rationale after a request means "don't ask again".
    fun deniedForGood(permission: String) =
        context.findActivity()?.shouldShowRequestPermissionRationale(permission) == false &&
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED

    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh(locationBlocked = deniedForGood(Manifest.permission.ACCESS_FINE_LOCATION))
    }
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) refresh(notificationsBlocked = deniedForGood(Manifest.permission.POST_NOTIFICATIONS))
    }
    val battery = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }
    LifecycleResumeEffect(context) {
        refresh()
        onPauseOrDispose { }
    }
    return remember(context, location, background, notifications, battery) {
        RecordingPermissionsState(
            context = context,
            current = current,
            requestLocation = { location.launch(RecordingPermissions.foregroundLocation) },
            requestBackground = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            },
            requestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            requestBattery = { battery.launch(RecordingPermissions.batteryOptimizationIntent(context)) },
        )
    }
}

private fun readStatus(context: Context) = PermissionStatus(
    location = RecordingPermissions.hasLocation(context),
    backgroundLocation = RecordingPermissions.hasBackgroundLocation(context),
    notifications = RecordingPermissions.hasNotifications(context),
    batteryExempt = RecordingPermissions.isIgnoringBatteryOptimizations(context),
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
