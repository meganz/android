package mega.privacy.android.navigation.destination

import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.NoNodeNavKey

/**
 * Dialog that asks the user to confirm the logout.
 */
@Serializable
data object LogoutConfirmationDialogM3NavKey : NoNodeNavKey
