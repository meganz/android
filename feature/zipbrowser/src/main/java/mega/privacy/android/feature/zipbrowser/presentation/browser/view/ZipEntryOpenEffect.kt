package mega.privacy.android.feature.zipbrowser.presentation.browser.view

import android.content.res.Resources
import androidx.compose.runtime.Composable
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.StateEventWithContent
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.feature.zipbrowser.model.ZipEntryOpenState
import mega.privacy.android.feature.zipbrowser.model.ZipNotEnoughSpace
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Hands an entry to its viewer once its bytes are on disk, or says why it could not be opened.
 * Running out of space is something the user can fix, so it goes to [onNotEnoughSpace] for the
 * screen to explain in a dialog.
 */
@Composable
internal fun ZipEntryOpenEffect(
    event: StateEventWithContent<ZipEntryOpenState>,
    onConsumed: () -> Unit,
    onOpen: (ZipEntryOpenState.Extracted) -> Unit,
    onNotEnoughSpace: (ZipNotEnoughSpace) -> Unit,
    showMessage: suspend (String) -> Unit,
    resources: Resources,
) {
    EventEffect(event = event, onConsumed = onConsumed) { state ->
        when (state) {
            is ZipEntryOpenState.Extracted -> onOpen(state)

            is ZipEntryOpenState.Failed -> {
                val notEnoughSpace = state.notEnoughSpace
                if (notEnoughSpace != null) {
                    onNotEnoughSpace(notEnoughSpace)
                } else {
                    showMessage(resources.getString(state.cause.messageId))
                }
            }

            is ZipEntryOpenState.Extracting -> Unit
        }
    }
}

private val ZipArchiveException.messageId: Int
    get() = when (this) {
        is ZipArchiveException.InsufficientStorage ->
            sharedR.string.zip_browser_error_insufficient_storage_title

        is ZipArchiveException.UnsupportedFormat ->
            sharedR.string.zip_browser_error_unsupported_format_title

        is ZipArchiveException.PasswordRequired ->
            sharedR.string.zip_browser_password_dialog_message

        is ZipArchiveException.WrongPassword ->
            sharedR.string.zip_browser_password_dialog_error_incorrect

        is ZipArchiveException.RemoteReadFailed ->
            sharedR.string.zip_browser_error_offline_title

        is ZipArchiveException.EntryNameUndecodable ->
            sharedR.string.zip_browser_error_unreadable_name

        else -> sharedR.string.zip_browser_error_entry_failed_title
    }
