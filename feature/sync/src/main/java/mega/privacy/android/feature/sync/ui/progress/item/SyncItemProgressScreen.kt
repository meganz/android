package mega.privacy.android.feature.sync.ui.progress.item

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.banner.InlineInfoBanner
import mega.android.core.ui.components.tabs.MegaScrollableTabRow
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.TabItems
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressMenuAction
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.shared.nodes.components.NodesViewSkeleton
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressActiveTabEvent
import mega.privacy.mobile.analytics.event.SyncProgressCompletedTabEvent
import mega.privacy.mobile.analytics.event.SyncProgressIssuesTabEvent
import mega.privacy.mobile.analytics.event.SyncProgressMoreOptionsMenuItemEvent
import mega.privacy.mobile.analytics.event.SyncProgressPauseMenuItemEvent
import mega.privacy.mobile.analytics.event.SyncProgressResumeMenuItemEvent

/**
 * The frame of the progress screen of one sync. Stateless: the selected tab, the bodies, the banner
 * and the pause action all come from [uiState], and every tap becomes an [onAction] call. The
 * bodies and the banner are drawn by [slots].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SyncItemProgressScreen(
    uiState: SyncItemProgressUiState,
    onAction: (SyncItemProgressAction) -> Unit,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    slots: SyncItemProgressSlots = SyncItemProgressSlots(),
) {
    var showMoreSheet by rememberSaveable { mutableStateOf(false) }
    MegaScaffold(
        modifier = modifier,
        topBar = {
            SyncItemProgressTopBar(
                uiState = uiState,
                onNavigateUp = onNavigateUp,
                onAction = onAction,
                onMoreClick = { showMoreSheet = true },
            )
        },
        content = { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                uiState.banner?.let { banner ->
                    Box(modifier = Modifier.testTag(SYNC_ITEM_PROGRESS_BANNER_SLOT_TAG)) {
                        slots.banner(banner, uiState.pauseAction, onAction, Modifier.fillMaxWidth())
                    }
                }
                SyncItemProgressTabs(uiState = uiState, onAction = onAction)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    SyncItemProgressBody(uiState = uiState, onAction = onAction, slots = slots)
                }
            }
            if (showMoreSheet) {
                SyncItemProgressMoreSheet(
                    onClearCompletedClick = { onAction(SyncItemProgressAction.ClearCompleted) },
                    onSyncSettingsClick = { onAction(SyncItemProgressAction.OpenSettings) },
                    onDismiss = { showMoreSheet = false },
                )
            }
        },
    )
}

/**
 * Draws the one banner of the screen. Called only when the state has a banner. [pauseAction] is
 * the state's own value, so that the "Resume" link can be hidden when a tap would pause instead.
 */
internal typealias SyncItemBannerSlot = @Composable (
    banner: SyncProgressBanner,
    pauseAction: SyncPauseAction,
    onAction: (SyncItemProgressAction) -> Unit,
    modifier: Modifier,
) -> Unit

/** Draws the Active tab when it has rows. The shell has already split off Loading and the non-list bodies. */
internal typealias SyncItemActiveTransfersSlot = @Composable (
    body: SyncProgressBody.Transfers,
    inProgressCount: Int,
    queuedCount: Int,
    modifier: Modifier,
) -> Unit

/** Draws the Active tab when it has no rows: Preparing, Busy, Paused, Completed, UpToDate or NoSyncs. It never gets Loading or Transfers. */
internal typealias SyncItemActiveStateSlot = @Composable (
    body: SyncProgressBody,
    modifier: Modifier,
) -> Unit

/** Draws the whole Completed tab, including its Loading and Empty states. */
internal typealias SyncItemCompletedSlot = @Composable (
    body: SyncItemCompletedBody,
    onAction: (SyncItemProgressAction) -> Unit,
    modifier: Modifier,
) -> Unit

/** Draws the whole Issues tab, including its Loading and Empty states. */
internal typealias SyncItemIssuesSlot = @Composable (
    body: SyncItemIssuesBody,
    onAction: (SyncItemProgressAction) -> Unit,
    modifier: Modifier,
) -> Unit

/**
 * The bodies and the banner of the screen. The route builds it once and remembers it. A slot owns
 * its content only: no scaffold, top bar or tab row, and no test tag on the received modifier,
 * because the shell already tags the box around it.
 */
@Immutable
internal class SyncItemProgressSlots(
    val banner: SyncItemBannerSlot = { _, _, _, _ -> },
    val activeTransfers: SyncItemActiveTransfersSlot = { _, _, _, modifier ->
        SyncItemLoadingSkeleton(modifier)
    },
    val activeState: SyncItemActiveStateSlot = { _, modifier -> SyncItemLoadingSkeleton(modifier) },
    val completed: SyncItemCompletedSlot = { _, _, modifier -> SyncItemLoadingSkeleton(modifier) },
    val issues: SyncItemIssuesSlot = { _, _, modifier -> SyncItemLoadingSkeleton(modifier) },
)

/**
 * The placeholder of every body that has no data yet. The tag sits on a wrapping box, so a
 * caller's modifier must carry no test tag.
 */
@Composable
internal fun SyncItemLoadingSkeleton(modifier: Modifier = Modifier) {
    Box(modifier = modifier.testTag(SYNC_ITEM_PROGRESS_LOADING_TAG)) {
        NodesViewSkeleton(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues())
    }
}

@Composable
private fun SyncItemProgressTopBar(
    uiState: SyncItemProgressUiState,
    onNavigateUp: () -> Unit,
    onAction: (SyncItemProgressAction) -> Unit,
    onMoreClick: () -> Unit,
) {
    val pauseAction = uiState.pauseAction
    val isPauseEnabled = uiState.activeBody !is SyncProgressBody.Loading && uiState.isPauseEnabled
    val actions = remember(pauseAction, isPauseEnabled, onAction, onMoreClick) {
        val (pauseMenuAction, pauseEvent) = when (pauseAction) {
            SyncPauseAction.Pause -> SyncItemProgressMenuAction.Pause(enabled = isPauseEnabled) to
                    SyncProgressPauseMenuItemEvent

            SyncPauseAction.Resume -> SyncItemProgressMenuAction.Resume(enabled = isPauseEnabled) to
                    SyncProgressResumeMenuItemEvent
        }
        listOf(
            MenuActionWithClick(pauseMenuAction) {
                Analytics.tracker.trackEvent(pauseEvent)
                onAction(SyncItemProgressAction.TogglePause)
            },
            MenuActionWithClick(CommonMenuAction.More) {
                Analytics.tracker.trackEvent(SyncProgressMoreOptionsMenuItemEvent)
                onMoreClick()
            },
        )
    }
    MegaTopAppBar(
        modifier = Modifier.testTag(SYNC_ITEM_PROGRESS_TOP_BAR_TAG),
        title = uiState.title?.name.orEmpty(),
        subtitle = uiState.title?.syncType?.let { stringResource(it.typeLabelRes()) },
        navigationType = AppBarNavigationType.Back(onNavigateUp),
        actions = actions,
    )
}

@StringRes
private fun SyncType.typeLabelRes(): Int = when (this) {
    SyncType.TYPE_BACKUP -> sharedR.string.sync_add_new_backup_card_sync_type_text
    else -> R.string.sync_two_way
}

@Composable
private fun SyncItemProgressTabs(
    uiState: SyncItemProgressUiState,
    onAction: (SyncItemProgressAction) -> Unit,
) {
    val titles = SyncItemProgressTab.entries.map { tab -> tabTitle(tab, uiState.issuesCount) }
    val items = remember(titles) { titles.map { title -> TabItems(title = title) } }
    MegaScrollableTabRow(
        modifier = Modifier.testTag(SYNC_ITEM_PROGRESS_TAB_ROW_TAG),
        tabIndex = uiState.selectedTab.ordinal,
        items = items,
        onClick = { index ->
            val tab = SyncItemProgressTab.entries[index]
            if (tab != uiState.selectedTab) {
                Analytics.tracker.trackEvent(tab.selectedEvent())
                onAction(SyncItemProgressAction.SelectTab(tab))
            }
        },
    )
}

private fun SyncItemProgressTab.selectedEvent() = when (this) {
    SyncItemProgressTab.Active -> SyncProgressActiveTabEvent
    SyncItemProgressTab.Completed -> SyncProgressCompletedTabEvent
    SyncItemProgressTab.Issues -> SyncProgressIssuesTabEvent
}

@Composable
private fun tabTitle(tab: SyncItemProgressTab, issuesCount: Int): String = when (tab) {
    SyncItemProgressTab.Active ->
        stringResource(sharedR.string.transfers_section_tab_title_active_transfers)

    SyncItemProgressTab.Completed ->
        stringResource(sharedR.string.transfers_section_tab_title_completed_transfers)

    SyncItemProgressTab.Issues -> if (issuesCount > 0) {
        stringResource(R.string.sync_stalled_issues, issuesCount)
    } else {
        stringResource(R.string.sync_stalled_issue_zero)
    }
}

@Composable
private fun SyncItemProgressBody(
    uiState: SyncItemProgressUiState,
    onAction: (SyncItemProgressAction) -> Unit,
    slots: SyncItemProgressSlots,
) {
    when (uiState.selectedTab) {
        // One container for every Active body, so that a screen reader announces a body change:
        // a live region on a node that is new in the frame is not announced.
        SyncItemProgressTab.Active -> Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(SYNC_ITEM_PROGRESS_ACTIVE_BODY_TAG)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            SyncItemProgressActiveDispatch(uiState, slots, Modifier.fillMaxSize())
        }

        SyncItemProgressTab.Completed -> Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(SYNC_ITEM_PROGRESS_COMPLETED_BODY_TAG),
        ) {
            slots.completed(uiState.completedBody, onAction, Modifier.fillMaxSize())
        }

        SyncItemProgressTab.Issues -> Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(SYNC_ITEM_PROGRESS_ISSUES_BODY_TAG),
        ) {
            slots.issues(uiState.issuesBody, onAction, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun SyncItemProgressActiveDispatch(
    uiState: SyncItemProgressUiState,
    slots: SyncItemProgressSlots,
    modifier: Modifier,
) {
    when (val body = uiState.activeBody) {
        SyncProgressBody.Loading -> SyncItemLoadingSkeleton(modifier)
        is SyncProgressBody.Transfers ->
            slots.activeTransfers(body, uiState.inProgressCount, uiState.queuedCount, modifier)

        is SyncProgressBody.Preparing,
        is SyncProgressBody.Busy,
        is SyncProgressBody.Paused,
        SyncProgressBody.Completed,
        is SyncProgressBody.UpToDate,
        SyncProgressBody.NoSyncs,
            -> slots.activeState(body, modifier)
    }
}

internal const val SYNC_ITEM_PROGRESS_TOP_BAR_TAG = "sync_item_progress:top_bar"
internal const val SYNC_ITEM_PROGRESS_PAUSE_ACTION_TAG = "sync_item_progress:action_pause"
internal const val SYNC_ITEM_PROGRESS_RESUME_ACTION_TAG = "sync_item_progress:action_resume"
internal const val SYNC_ITEM_PROGRESS_TAB_ROW_TAG = "sync_item_progress:tab_row"
internal const val SYNC_ITEM_PROGRESS_BANNER_SLOT_TAG = "sync_item_progress:banner_slot"
internal const val SYNC_ITEM_PROGRESS_ACTIVE_BODY_TAG = "sync_item_progress:body_active"
internal const val SYNC_ITEM_PROGRESS_COMPLETED_BODY_TAG = "sync_item_progress:body_completed"
internal const val SYNC_ITEM_PROGRESS_ISSUES_BODY_TAG = "sync_item_progress:body_issues"
internal const val SYNC_ITEM_PROGRESS_LOADING_TAG = "sync_item_progress:loading"

@CombinedThemePreviews
@Composable
private fun SyncItemProgressScreenLoadingPreview() {
    AndroidThemeForPreviews {
        SyncItemProgressScreen(
            uiState = SyncItemProgressUiState(
                title = SyncItemTitle("Assets", SyncType.TYPE_TWOWAY),
            ),
            onAction = {},
            onNavigateUp = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun SyncItemProgressScreenResumeWithBannerPreview() {
    AndroidThemeForPreviews {
        SyncItemProgressScreen(
            uiState = SyncItemProgressUiState(
                title = SyncItemTitle("Photos 2026", SyncType.TYPE_BACKUP),
                activeBody = SyncProgressBody.UpToDate(false),
                pauseAction = SyncPauseAction.Resume,
                banner = SyncProgressBanner.PausedByUser,
                issuesCount = 3,
            ),
            onAction = {},
            onNavigateUp = {},
            slots = SyncItemProgressSlots(
                banner = { _, _, _, modifier ->
                    InlineInfoBanner(body = "Banner slot", showCancelButton = false, modifier = modifier)
                },
            ),
        )
    }
}
