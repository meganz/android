package mega.privacy.android.navigation.destination

import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.NoNodeNavKey

/**
 * Change password screen, where the signed-in user sets a new password for the account.
 */
@Serializable
data object ChangePasswordNavKey : NoNodeNavKey
