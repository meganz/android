package mega.privacy.android.feature.sync.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.analytics.decorator.withScreenViewEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssueTarget
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.progress.item.SyncItemProgressRoute
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.metadata.buildMetadata
import mega.privacy.android.navigation.destination.SyncSettingsNavKey
import mega.privacy.android.navigation.destination.SyncStalledIssueResolutionNavKey
import mega.privacy.mobile.analytics.event.SyncProgressScreenEvent

/**
 * Registers the sync progress screen behind [ApiFeatures.SyncProgress]. When the flag is off the key
 * is removed, because the syncs screen it was opened from is still below it.
 *
 * @param content the screen of one key; the default is the real route, a test replaces it
 */
internal fun EntryProviderScope<NavKey>.syncProgressScreen(
    navigationHandler: NavigationHandler,
    openUpgradeAccountPage: () -> Unit,
    content: @Composable (SyncProgressNavKey, SyncProgressNavigator) -> Unit = { key, navigator ->
        SyncItemProgressRoute(
            syncId = key.syncId,
            initialTab = key.initialTab.toSyncItemProgressTab(),
            onNavigateUp = navigator::back,
            onOpenIssue = navigator::openIssue,
            onOpenSettings = navigator::openSettings,
            onOpenUpgrade = navigator::openUpgrade,
            onClosed = navigator::closed,
            completedActionsNavigationHandler = navigationHandler,
            modifier = Modifier.fillMaxSize(),
        )
    },
) {
    entry<SyncProgressNavKey>(
        metadata = buildMetadata {
            withScreenViewEvent(SyncProgressScreenEvent)
        }
    ) { key ->
        val navigator = remember(key, navigationHandler, openUpgradeAccountPage) {
            SyncProgressNavigator(key, navigationHandler, openUpgradeAccountPage)
        }
        FeatureFlagGate(
            feature = ApiFeatures.SyncProgress,
            disabled = { LaunchedEffect(key) { navigationHandler.remove(key) } },
        ) {
            content(key, navigator)
        }
    }
}

/**
 * Maps the one-shot events of the sync progress screen to navigation.
 *
 * [closed] removes the key instead of going back, because the event can arrive while the issue
 * resolution sheet is on top, and going back would then close the sheet.
 */
internal class SyncProgressNavigator(
    private val key: SyncProgressNavKey,
    private val navigationHandler: NavigationHandler,
    private val openUpgradeAccountPage: () -> Unit,
) {
    fun back() = navigationHandler.back()

    fun openIssue(target: SyncItemIssueTarget) = navigationHandler.navigate(
        SyncStalledIssueResolutionNavKey(issueId = target.issueId, syncId = target.syncId),
    )

    fun openSettings() = navigationHandler.navigate(SyncSettingsNavKey)

    fun openUpgrade() = openUpgradeAccountPage()

    fun closed() = navigationHandler.remove(key)
}

internal fun SyncProgressInitialTab.toSyncItemProgressTab() = when (this) {
    SyncProgressInitialTab.Active -> SyncItemProgressTab.Active
    SyncProgressInitialTab.Issues -> SyncItemProgressTab.Issues
}
