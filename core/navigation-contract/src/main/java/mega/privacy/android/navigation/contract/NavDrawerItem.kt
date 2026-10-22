package mega.privacy.android.navigation.contract

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.Feature
import mega.privacy.mobile.analytics.core.event.identifier.NavigationEventIdentifier

/**
 * Sealed interface representing different types of navigation drawer items.
 */
sealed interface NavDrawerItem {
    val destination: Any
    val icon: ImageVector
    val title: Int
    val availableOffline: Boolean

    /**
     * Feature that makes this item usable without a connection. The item stays disabled while
     * offline until the feature is on, so the behaviour cannot change before the feature ships.
     */
    val offlineFeature: Feature? get() = null
    val analyticsEventIdentifier: NavigationEventIdentifier?

    /**
     * Standard navigation drawer item for account-related features.
     *
     * @property destination Navigation destination
     * @property icon the item's icon
     * @property title Display title for the item
     * @property subTitle Optional subtitle displayed below the title
     * @property badge Optional badge text to display on the item
     * @property actionLabel Optional action label for the item
     */
    open class Account(
        override val destination: NavKey,
        override val icon: ImageVector,
        @StringRes override val title: Int,
        val subTitle: Flow<String?>? = null,
        val badge: Flow<MainNavItemBadge?>? = null,
        @StringRes val actionLabel: Int? = null,
        override val availableOffline: Boolean = false,
        override val offlineFeature: Feature? = null,
        override val analyticsEventIdentifier: NavigationEventIdentifier? = null,
    ) : NavDrawerItem

    /**
     * Navigation drawer item for privacy suite features.
     *
     * @property destination Navigation destination
     * @property icon the item's icon
     * @property title Display title for the item
     * @property subTitle Optional subtitle displayed below the title
     * @property link External link URL for the privacy suite feature
     */
    open class PrivacySuite(
        override val destination: NavKey,
        override val icon: ImageVector,
        @StringRes override val title: Int,
        @StringRes val subTitle: Int,
        val link: String,
        val appPackage: String? = null,
        override val availableOffline: Boolean = false,
        override val analyticsEventIdentifier: NavigationEventIdentifier? = null,
    ) : NavDrawerItem
}

