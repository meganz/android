package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import de.palm.composestateevents.EventEffect
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.privacy.android.feature.sync.ui.extension.showAutoDurationSnackbar
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssueTarget
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemSolvedIssuesUiState
import mega.privacy.android.feature.sync.ui.synclist.SyncListAction
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.SyncStalledIssuesViewModel
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.hiltSyncStalledIssuesViewModel
import mega.privacy.android.feature.sync.ui.synclist.syncListViewModelStoreOwner
import mega.privacy.android.navigation.contract.NavigationHandler
import java.util.concurrent.atomic.AtomicBoolean

/** Key of the [SyncItemProgressViewModel] of one sync, so no other owner can hand out another sync's instance. */
internal fun syncItemProgressViewModelKey(syncId: Long): String = "SyncItemProgress-$syncId"

/**
 * Binds the sync progress screen to the ViewModel of [syncId] and hands its events to the callbacks.
 *
 * @param completedActionsNavigationHandler navigates for the actions sheet of a completed row
 */
@Composable
internal fun SyncItemProgressRoute(
    syncId: Long,
    initialTab: SyncItemProgressTab,
    onNavigateUp: () -> Unit,
    onOpenIssue: (SyncItemIssueTarget) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onClosed: () -> Unit,
    completedActionsNavigationHandler: NavigationHandler?,
    modifier: Modifier = Modifier,
    viewModel: SyncItemProgressViewModel =
        hiltViewModel<SyncItemProgressViewModel, SyncItemProgressViewModel.Factory>(
            key = syncItemProgressViewModelKey(syncId),
        ) { it.create(syncId) },
    stalledIssuesViewModel: SyncStalledIssuesViewModel = hiltSyncStalledIssuesViewModel(
        viewModelStoreOwner = syncListViewModelStoreOwner(),
        syncId = syncId,
    ),
    solvedIssuesViewModel: SyncItemSolvedIssuesViewModel = hiltSyncItemSolvedIssuesViewModel(
        viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current),
        syncId = syncId,
    ),
    thumbnailViewModel: SyncTransferThumbnailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Retained for the life of the entry, as the selected tab of the ViewModel is: a rotation must
    // not reset the tab the user chose, and a restored process must open on the initial tab again.
    val initialTabSent = retain { AtomicBoolean(false) }
    LaunchedEffect(Unit) {
        if (initialTabSent.compareAndSet(false, true)) {
            viewModel.handleAction(SyncItemProgressAction.SelectTab(initialTab))
        }
    }
    EventEffect(
        event = uiState.openIssueEvent,
        onConsumed = { viewModel.handleAction(SyncItemProgressAction.OpenIssueEventConsumed) },
    ) { target -> onOpenIssue(target) }
    EventEffect(
        event = uiState.openSettingsEvent,
        onConsumed = { viewModel.handleAction(SyncItemProgressAction.OpenSettingsEventConsumed) },
    ) { onOpenSettings() }
    EventEffect(
        event = uiState.openUpgradeEvent,
        onConsumed = { viewModel.handleAction(SyncItemProgressAction.OpenUpgradeEventConsumed) },
    ) { onOpenUpgrade() }
    EventEffect(
        event = uiState.closedEvent,
        onConsumed = { viewModel.handleAction(SyncItemProgressAction.ClosedEventConsumed) },
    ) { onClosed() }

    val slots = remember(
        stalledIssuesViewModel,
        solvedIssuesViewModel,
        thumbnailViewModel,
        completedActionsNavigationHandler,
    ) {
        val rowThumbnail: SyncCompletedRowThumbnailSlot = { row ->
            val thumbnail by thumbnailViewModel.thumbnail(row.nodeHandle)
                .collectAsStateWithLifecycle()
            remember(thumbnail) { thumbnail?.toUri() }
        }
        SyncItemProgressSlots(
            banner = { banner, pauseAction, onAction, slotModifier ->
                SyncItemProgressBanner(banner, pauseAction, onAction, slotModifier)
            },
            activeTransfers = { body, inProgressCount, queuedCount, slotModifier ->
                SyncActiveList(
                    body = body,
                    inProgressCount = inProgressCount,
                    queuedCount = queuedCount,
                    modifier = slotModifier,
                )
            },
            activeState = { body, slotModifier -> SyncActiveStateBody(body, slotModifier) },
            completed = { body, onAction, slotModifier ->
                SyncItemCompletedList(
                    body = body,
                    onAction = onAction,
                    rowActions = { row, dismiss ->
                        SyncCompletedRowActions(
                            row = row,
                            navigationHandler = completedActionsNavigationHandler,
                            onClear = { tag ->
                                onAction(SyncItemProgressAction.ClearCompletedRow(tag))
                            },
                            onDismiss = dismiss,
                            previewUri = rowThumbnail(row),
                        )
                    },
                    rowThumbnail = rowThumbnail,
                    modifier = slotModifier,
                )
            },
            issues = { body, onAction, slotModifier ->
                val stalledState by stalledIssuesViewModel.state.collectAsStateWithLifecycle()
                val solvedState by solvedIssuesViewModel.uiState.collectAsStateWithLifecycle()
                SyncItemIssuesContent(
                    body = body,
                    needsAttention = remember(stalledState.stalledIssues) {
                        stalledState.stalledIssues.toImmutableList()
                    },
                    resolved = (solvedState as? SyncItemSolvedIssuesUiState.Data)?.items
                        ?: persistentListOf(),
                    onAction = onAction,
                    modifier = slotModifier,
                )
            },
        )
    }

    // Collected here and not in the Issues slot, because the message arrives after the resolve job
    // and the user can have selected another tab by then, which removes the slot.
    val resources = LocalResources.current
    val snackBarHostState = LocalSnackBarHostState.current
    val snackbarScope = rememberCoroutineScope()
    val stalledIssuesState by stalledIssuesViewModel.state.collectAsStateWithLifecycle()
    EventEffect(
        event = stalledIssuesState.snackbarMessageContent,
        onConsumed = {},
    ) { content ->
        stalledIssuesViewModel.handleAction(SyncListAction.SnackBarShown)
        snackbarScope.launch {
            snackBarHostState?.showAutoDurationSnackbar(resources.getString(content))
        }
    }

    SyncItemProgressScreen(
        uiState = uiState,
        onAction = viewModel::handleAction,
        onNavigateUp = onNavigateUp,
        modifier = modifier,
        slots = slots,
    )
}
