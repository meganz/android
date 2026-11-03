package mega.privacy.android.app.presentation.settings.passcode

import android.content.Intent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.destination.PasscodeSettingsNavKey

/**
 * Opens the Navigation 2 [PasscodeSettingsActivity] for [PasscodeSettingsNavKey].
 */
fun EntryProviderScope<NavKey>.passcodeSettingsNavigationDestination(removeDestination: () -> Unit) {
    entry<PasscodeSettingsNavKey>(
        metadata = transparentMetadata()
    ) {
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            context.startActivity(Intent(context, PasscodeSettingsActivity::class.java))
            removeDestination()
        }
    }
}
