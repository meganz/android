package mega.privacy.android.feature.passcode.components

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Excludes the Compose host view and all its descendants from autofill while this composable is
 * in the composition, and restores the previous value when it leaves.
 *
 * A passcode is a local app lock and not an account credential, so an autofill service must not
 * suggest or save credentials for a passcode input. Semantics on the text field cannot do this,
 * because Compose reports every text field as autofillable on focus and the Compose view always
 * reports itself as important for autofill. The function therefore sets
 * [View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS] on the parent of the Compose view, because
 * the platform then excludes that parent and all its descendants from autofill.
 */
@Composable
fun ExcludeHostViewFromAutofill() {
    val view = LocalView.current
    DisposableEffect(view) {
        val host = view.parent as? View
        val previous = host?.importantForAutofill
        host?.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        onDispose {
            if (host != null && previous != null) host.importantForAutofill = previous
        }
    }
}
