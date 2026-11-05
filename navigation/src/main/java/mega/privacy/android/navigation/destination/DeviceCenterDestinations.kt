package mega.privacy.android.navigation.destination

import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.navkey.NoNodeNavKey

/**
 * Device centre route args. It is a [NoNodeNavKey] so that it stays reachable without a root node,
 * which the SDK cannot provide while the device is offline.
 */
@Serializable
data object DeviceCenterNavKey : MainNavItemNavKey, NoNodeNavKey
