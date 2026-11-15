package mega.privacy.android.app.appstate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import mega.privacy.android.feature.passcode.check.model.PasscodeCheckState

/**
 * Checks for app updates once for each session, after the passcode is unlocked.
 *
 * The update flow opens a Play Store activity on top of the app. If the Play Store activity
 * opens while the passcode is locked, the biometric prompt cannot start or is cancelled, and
 * the user cannot unlock the app.
 */
@Composable
internal fun InAppUpdateCheckEffect(
    session: Any?,
    passcodeState: PasscodeCheckState,
    onCheckForAppUpdates: () -> Unit,
) {
    val currentPasscodeState by rememberUpdatedState(passcodeState)
    val currentOnCheckForAppUpdates by rememberUpdatedState(onCheckForAppUpdates)
    LaunchedEffect(session) {
        if (session == null) return@LaunchedEffect
        snapshotFlow { currentPasscodeState }.first { it is PasscodeCheckState.UnLocked }
        currentOnCheckForAppUpdates()
    }
}
