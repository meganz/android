package mega.privacy.android.app.presentation.achievements.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import mega.privacy.android.app.activities.destinations.achievement
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.navigation.ConditionallyEnabled
import mega.privacy.android.domain.entity.navigation.MultiFlagged
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.MonitorAchievementsEnabledUseCase
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.NavigationUiController
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.destination.AchievementNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.core.event.identifier.NavigationEventIdentifier
import mega.privacy.mobile.analytics.event.AchievementsBottomNavigationItemEvent
import mega.privacy.mobile.analytics.event.MyMenuAchievementsNavigationItemEvent
import timber.log.Timber

/**
 * Main navigation item for the Achievements section.
 *
 * Has no default slot; it only appears in the navigation bar when the user adds it via the
 * navigation items preference. It also requires [ApiFeatures.ContactComposeFeature], because
 * without it the [AchievementNavKey] entry only starts the legacy achievements activity, which
 * cannot be shown inside the navigation bar. Like the Menu row, it is only enabled when
 * achievements are enabled for the account.
 *
 * @param monitorAchievementsEnabledUseCase monitors whether achievements are enabled for the
 * account.
 */
class AchievementsNavItem(
    private val monitorAchievementsEnabledUseCase: MonitorAchievementsEnabledUseCase,
) : MainNavItem, MultiFlagged, ConditionallyEnabled {
    override val id: String = "achievements"
    override val feature: Feature = ApiFeatures.CustomisableBottomNavigation
    override val additionalFeatures: Set<Feature> = setOf(ApiFeatures.ContactComposeFeature)
    override val destination: MainNavItemNavKey = AchievementNavKey
    override val screen: EntryProviderScope<NavKey>.(NavigationHandler, NavigationUiController, TransferHandler) -> Unit =
        { navigationHandler, _, _ ->
            achievement(navigationHandler)
        }

    override val icon: ImageVector = IconPack.Medium.Thin.Outline.Rocket
    override val selectedIcon: ImageVector? = null
    override val badge: Flow<MainNavItemBadge?>? = null

    @StringRes
    override val label: Int = sharedR.string.general_section_achievements
    override val preferredSlot: PreferredSlot = PreferredSlot.None
    override val availableOffline: Boolean = false
    override val analyticsEventIdentifier: NavigationEventIdentifier =
        AchievementsBottomNavigationItemEvent
    override val drawerAnalyticsEventIdentifier: NavigationEventIdentifier =
        MyMenuAchievementsNavigationItemEvent

    override fun monitorEnabled(): Flow<Boolean> =
        monitorAchievementsEnabledUseCase()
            .catch {
                Timber.e(it, "Error checking whether achievements are enabled")
                emit(false)
            }
}
