package mega.privacy.android.feature.sync.ui.model.progress

import androidx.compose.runtime.Immutable
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry

/**
 * One completed sync transfer, keyed by [tag].
 *
 * @property location The name of the folder that holds the file; empty when it is not known
 * @property finishedAtMillis The app clock time in milliseconds
 * @property path The full path as the SDK reported it, kept as raw text; empty when unknown
 * @property nodeHandle The cloud node of the file; [SyncTransferEntry.NO_HANDLE] when unknown
 * @property parentHandle The cloud folder of the file; [SyncTransferEntry.NO_HANDLE] when unknown
 */
@Immutable
internal data class SyncCompletedTransferUiModel(
    val tag: Int,
    val fileName: String,
    val direction: SyncTransferDirection,
    val location: String,
    val sizeBytes: Long,
    val finishedAtMillis: Long,
    val averageSpeed: Long,
    val path: String = "",
    val nodeHandle: Long = SyncTransferEntry.NO_HANDLE,
    val parentHandle: Long = SyncTransferEntry.NO_HANDLE,
)
