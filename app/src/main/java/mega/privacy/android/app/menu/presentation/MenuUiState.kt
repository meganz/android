package mega.privacy.android.app.menu.presentation

import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import mega.privacy.android.feature.auth.presentation.accountswitch.model.RegisteredAccountItem
import mega.privacy.android.shared.account.presentation.model.AvatarContent
import mega.privacy.android.navigation.contract.NavDrawerItem
import mega.privacy.mobile.analytics.core.event.identifier.NavigationEventIdentifier
import mega.privacy.mobile.home.presentation.home.widget.banner.model.SubscriptionOfferBannerUiModel
import kotlin.reflect.KClass

data class MenuUiState(
    val myAccountItems: ImmutableList<NavDrawerItem.Account> = persistentListOf(),
    val privacySuiteItems: Map<Int, NavDrawerItem.PrivacySuite> = emptyMap(),
    val name: String? = null,
    val email: String? = null,
    val avatarContent: AvatarContent? = null,
    val lastModifiedTime: Long = 0L,
    val isConnectedToNetwork: Boolean = true,
    val showTestPasswordScreenEvent: StateEvent = consumed,
    val showLogoutConfirmationEvent: StateEvent = consumed,
    val isLoggingOut: Boolean = false,
    val unreadNotificationsCount: Int = 0,
    val analyticsEventIdentifier: NavigationEventIdentifier? = null,
    val offerBanner: SubscriptionOfferBannerUiModel? = null,
    val offlineAvailableDestinations: ImmutableSet<KClass<out NavKey>> = persistentSetOf(),
    val isSwitchAccountEnabled: Boolean = false,
    val isSwitchAccountSheetVisible: Boolean = false,
    val isLoadingRegisteredAccounts: Boolean = false,
    val registeredAccounts: ImmutableList<RegisteredAccountItem> = persistentListOf(),
    val currentAccountHandle: String? = null,
    val accountHandlePendingRemoval: String? = null,
) {
    /**
     * True when the switch account button can be clicked. The row of the current account in the
     * switch account sheet is built from [email], so the button is disabled until [email] is loaded.
     */
    val isSwitchAccountButtonEnabled: Boolean
        get() = isConnectedToNetwork && email != null
}
