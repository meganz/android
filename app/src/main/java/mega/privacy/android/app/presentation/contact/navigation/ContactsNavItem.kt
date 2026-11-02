package mega.privacy.android.app.presentation.contact.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.navigation.MultiFlagged
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.contactrequest.MonitorContactRequestsUseCase
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.DefaultNumberBadge
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.NavigationUiController
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.destination.ContactsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.core.event.identifier.NavigationEventIdentifier
import mega.privacy.mobile.analytics.event.ContactsBottomNavigationItemEvent
import mega.privacy.mobile.analytics.event.MyMenuContactsNavigationItemEvent
import timber.log.Timber

/**
 * Main navigation item for the Contacts section.
 *
 * Has no default slot; it only appears in the navigation bar when the user adds it via the
 * navigation items preference. It also requires [ApiFeatures.ContactComposeFeature], because
 * without it the [ContactsNavKey] entry only starts the legacy contacts activity, which cannot be
 * shown inside the navigation bar.
 *
 * @param monitorContactRequestsUseCase monitors the incoming contact requests shown as the badge.
 */
class ContactsNavItem(
    monitorContactRequestsUseCase: MonitorContactRequestsUseCase,
) : MainNavItem, MultiFlagged {
    override val id: String = "contacts"
    override val feature: Feature = ApiFeatures.CustomisableBottomNavigation
    override val additionalFeatures: Set<Feature> = setOf(ApiFeatures.ContactComposeFeature)
    override val destination: MainNavItemNavKey = ContactsNavKey
    override val screen: EntryProviderScope<NavKey>.(NavigationHandler, NavigationUiController, TransferHandler) -> Unit =
        { navigationHandler, _, _ ->
            contactsListDestination(navigationHandler)
        }

    override val icon: ImageVector = IconPack.Medium.Thin.Outline.UserSquare
    override val selectedIcon: ImageVector? = null
    override val badge: Flow<MainNavItemBadge?> =
        monitorContactRequestsUseCase()
            .map { contactRequestLists ->
                val count = contactRequestLists.incomingContactRequests.size
                DefaultNumberBadge(count).takeIf { count > 0 }
            }
            .catch { Timber.e(it) }

    @StringRes
    override val label: Int = sharedR.string.general_section_contacts
    override val preferredSlot: PreferredSlot = PreferredSlot.None
    override val availableOffline: Boolean = false
    override val analyticsEventIdentifier: NavigationEventIdentifier =
        ContactsBottomNavigationItemEvent
    override val drawerAnalyticsEventIdentifier: NavigationEventIdentifier =
        MyMenuContactsNavigationItemEvent
}
