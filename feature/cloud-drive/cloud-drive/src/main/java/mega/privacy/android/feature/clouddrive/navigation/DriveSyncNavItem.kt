package mega.privacy.android.feature.clouddrive.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.Flow
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.cloudDriveScreen
import mega.privacy.android.feature.clouddrive.presentation.drivesync.driveSyncScreen
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.NavigationUiController
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.destination.DriveSyncNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.core.event.identifier.NavigationEventIdentifier
import mega.privacy.mobile.analytics.event.CloudDriveBottomNavigationItemEvent
import mega.privacy.mobile.analytics.event.MyMenuCloudDriveNavigationItemEvent

class DriveSyncNavItem : MainNavItem {
    override val id: String = "drive"
    override val destination: MainNavItemNavKey = DriveSyncNavKey()
    override val screen: EntryProviderScope<NavKey>.(NavigationHandler, NavigationUiController, TransferHandler) -> Unit =
        { navigationHandler, navigationController, transferHandler ->
            driveSyncScreen(
                navigationHandler = navigationHandler,
                setNavigationVisibility = navigationController::showNavigation,
                onTransfer = transferHandler::setTransferEvent,
            )

            cloudDriveScreen(
                navigationHandler = navigationHandler,
                onBack = navigationHandler::back,
                onTransfer = transferHandler::setTransferEvent,
                setNavigationBarVisibility = navigationController::showNavigation,
            )
        }

    override val icon: ImageVector = IconPack.Medium.Thin.Outline.Folder
    override val selectedIcon: ImageVector? = IconPack.Medium.Thin.Solid.Folder
    override val badge: Flow<MainNavItemBadge?>? = null

    @StringRes
    override val label: Int = sharedR.string.general_drive
    override val preferredSlot: PreferredSlot = PreferredSlot.Ordered(1)
    override val availableOffline: Boolean = false
    override val offlineFeature: Feature = ApiFeatures.OfflineModeMenusPhase1
    override val analyticsEventIdentifier: NavigationEventIdentifier =
        CloudDriveBottomNavigationItemEvent
    override val drawerAnalyticsEventIdentifier: NavigationEventIdentifier =
        MyMenuCloudDriveNavigationItemEvent
}
