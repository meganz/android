package mega.privacy.android.feature.sync.ui.model.progress.item

import androidx.compose.runtime.Immutable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody

/**
 * The state of the progress screen of one sync: typed values only, no text. The three bodies are always
 * filled, so a tab switch changes only [selectedTab]. [inProgressCount] and [queuedCount] are 0 unless
 * [activeBody] is `Transfers`; [queuedCount] counts the queued rows only, because the footer has its own count.
 */
@Immutable
internal data class SyncItemProgressUiState(
    val title: SyncItemTitle? = null,
    val selectedTab: SyncItemProgressTab = SyncItemProgressTab.Active,
    val activeBody: SyncProgressBody = SyncProgressBody.Loading,
    val completedBody: SyncItemCompletedBody = SyncItemCompletedBody.Loading,
    val issuesBody: SyncItemIssuesBody = SyncItemIssuesBody.Loading,
    val inProgressCount: Int = 0,
    val queuedCount: Int = 0,
    val issuesCount: Int = 0,
    val banner: SyncProgressBanner? = null,
    val pauseAction: SyncPauseAction = SyncPauseAction.Pause,
    val isPauseEnabled: Boolean = true,
    val openIssueEvent: StateEventWithContent<SyncItemIssueTarget> = consumed(),
    val openSettingsEvent: StateEventWithContent<Long> = consumed(),
    val openUpgradeEvent: StateEvent = consumed,
    val closedEvent: StateEvent = consumed,
)

/** The header of the screen: the name and the type of the sync. */
@Immutable
internal data class SyncItemTitle(val name: String, val syncType: SyncType)
