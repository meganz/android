package mega.privacy.android.navigation.contract.state

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import mega.privacy.android.domain.entity.transfer.CompletedTransfer
import mega.privacy.android.navigation.contract.NavigationHandler

/**
 * Slot rendering the actions sheet of one completed transfer (View in folder, Open with, Share
 * link, Clear). The implementation lives in the app module, so feature modules receive it through
 * [LocalCompletedTransferActionsSheet] instead of depending on it.
 *
 * `onClear` runs when the user picks Clear, before `onDismiss`. The caller decides what Clear removes.
 */
typealias CompletedTransferActionsSheetSlot = @Composable (
    completedTransfer: CompletedTransfer,
    fileTypeResId: Int?,
    previewUri: Uri?,
    navigationHandler: NavigationHandler?,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) -> Unit

/** Defaults to a no-op so previews and screens hosted outside the app shell keep working. */
val LocalCompletedTransferActionsSheet =
    compositionLocalOf<CompletedTransferActionsSheetSlot> { { _, _, _, _, _, _ -> } }
