package mega.privacy.android.app.presentation.meeting.chat.view

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberPermissionState
import mega.privacy.android.app.presentation.meeting.chat.view.dialog.EnableGeolocationDialog
import mega.privacy.android.app.presentation.meeting.chat.view.navigation.INVALID_LOCATION_MESSAGE_ID
import mega.privacy.android.app.presentation.meeting.chat.view.navigation.openLocationPicker
import mega.privacy.android.app.utils.permission.canRequestPreciseLocation

/**
 * ChatLocationView where pick location action is managed.
 *
 * When precise location is missing, the view requests it with the permission dialog if
 * [isPreciseLocationRequestable] is true. Otherwise, or when the user denies it,
 * [onLocationPermissionMissing] is called and the view is dismissed. From API 37, only a tap on the
 * system location button in the attach panel can grant precise location.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ChatLocationView(
    isGeolocationEnabled: Boolean,
    onEnableGeolocation: () -> Unit,
    onSendLocationMessage: (Intent?) -> Unit,
    onDismissView: () -> Unit,
    onLocationPermissionMissing: () -> Unit,
    msgId: Long = INVALID_LOCATION_MESSAGE_ID,
    isPreciseLocationRequestable: Boolean = canRequestPreciseLocation(),
) {
    val context = LocalContext.current
    var showEnableGeolocationDialog by rememberSaveable { mutableStateOf(!isGeolocationEnabled) }
    var waitingForLocation by rememberSaveable {
        mutableStateOf(false)
    }
    // Not saveable and read again on every resume, because the system revokes the one-time
    // location button grant after the app leaves the foreground.
    var hasLocationPermission by remember { mutableStateOf(isFineLocationGranted(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasLocationPermission = isFineLocationGranted(context)
    }
    val locationPickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) {
            it.data?.let { location -> onSendLocationMessage(location) }
            onDismissView()
        }
    val locationPermissionState =
        rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION) { isGranted ->
            if (isGranted) {
                waitingForLocation = true
                openLocationPicker(context, locationPickerLauncher, msgId)
            } else {
                onLocationPermissionMissing()
                onDismissView()
            }
        }

    Spacer(modifier = Modifier.testTag(CHAT_LOCATION_VIEW_TAG))

    if (!waitingForLocation) {
        when {
            !hasLocationPermission && isPreciseLocationRequestable -> {
                // LaunchedEffect sends the request once. A request on every recomposition shows
                // the dialog again after a denial, because onLocationPermissionMissing updates the
                // chat state before the view is dismissed.
                LaunchedEffect(Unit) {
                    locationPermissionState.launchPermissionRequest()
                }
            }

            !hasLocationPermission -> {
                LaunchedEffect(Unit) {
                    onLocationPermissionMissing()
                    onDismissView()
                }
            }

            showEnableGeolocationDialog -> {
                EnableGeolocationDialog(
                    onConfirm = {
                        onEnableGeolocation()
                        waitingForLocation = true
                        openLocationPicker(context, locationPickerLauncher, msgId)
                    },
                    onDismiss = {
                        showEnableGeolocationDialog = false
                        // The dialog also calls onDismiss after onConfirm. The view must stay
                        // until the location picker returns, or its result is lost.
                        if (!waitingForLocation) onDismissView()
                    },
                )
            }

            else -> {
                SideEffect {
                    waitingForLocation = true
                    openLocationPicker(context, locationPickerLauncher, msgId)
                }
            }
        }
    }

}

private fun isFineLocationGranted(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

internal const val CHAT_LOCATION_VIEW_TAG = "chat:location_view"
