package mega.privacy.android.navigation.destination

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Opens the mobile-web migration tool in a Custom Tab or a browser, signed in to the current
 * account.
 */
@Serializable
data object MigrationToolNavKey : NavKey
