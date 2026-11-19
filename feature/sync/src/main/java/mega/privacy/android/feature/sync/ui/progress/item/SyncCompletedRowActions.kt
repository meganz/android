package mega.privacy.android.feature.sync.ui.progress.item

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.feature.sync.ui.mapper.progress.item.SyncCompletedTransferActionsMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.state.LocalCompletedTransferActionsSheet
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper

/**
 * The actions sheet of one completed sync row, drawn by the app through
 * [LocalCompletedTransferActionsSheet]. Clear gives [onClear] the tag of the row.
 *
 * @param previewUri The thumbnail of the row, or null to draw its file type icon
 */
@Composable
internal fun SyncCompletedRowActions(
    row: SyncCompletedTransferUiModel,
    navigationHandler: NavigationHandler?,
    onClear: (tag: Int) -> Unit,
    onDismiss: () -> Unit,
    previewUri: Uri? = null,
) {
    val sheet = LocalCompletedTransferActionsSheet.current
    val sizeText = formatFileSize(row.sizeBytes, LocalContext.current)
    val mapper = remember { SyncCompletedTransferActionsMapper() }
    val completedTransfer = remember(row, sizeText) { mapper(row, sizeText) }
    val fileTypeIconMapper = remember { FileTypeIconMapper() }
    val fileTypeResId = remember(row.fileName) {
        fileTypeIconMapper(row.fileName.substringAfterLast('.', ""))
    }
    sheet(
        completedTransfer,
        fileTypeResId,
        previewUri,
        navigationHandler,
        { onClear(row.tag) },
        onDismiss,
    )
}
