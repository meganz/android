package mega.privacy.android.shared.nodes.dialog.stopbackup

import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed

/**
 * @property isSelectingDestination True after the user selected "Move folder to Cloud drive". The
 * dialog stays hidden from then on, so that a second tap cannot open the picker again and the
 * dialog does not show again when the picker closes.
 * @property openPickerEvent Opens the destination picker. The content is true to use the Cloud
 * explorer picker.
 * @property closeEvent Closes the dialog.
 */
data class StopBackupDialogUiState(
    val isSelectingDestination: Boolean = false,
    val openPickerEvent: StateEventWithContent<Boolean> = consumed(),
    val closeEvent: StateEvent = consumed,
)
