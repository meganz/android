package mega.privacy.android.core.nodecomponents.dialog.delete

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed

/**
 * UI state for the move to rubbish or delete node dialog
 *
 * @property moveToRubbishConfirmedEvent Triggered when the move to rubbish bin has started
 * @property overDiskQuotaPaywallEvent Triggered when the move is blocked because the storage state is PayWall
 */
@Stable
data class MoveToRubbishOrDeleteNodeDialogUiState(
    val moveToRubbishConfirmedEvent: StateEvent = consumed,
    val overDiskQuotaPaywallEvent: StateEvent = consumed,
)
