package mega.privacy.android.navigation.destination

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key for the login screen that adds another account to the account switcher.
 *
 * Not a [mega.privacy.android.navigation.contract.navkey.NoSessionNavKey], because the current
 * account stays logged in and back returns to its screen.
 */
@Serializable
data object AddAccountLoginNavKey : NavKey
