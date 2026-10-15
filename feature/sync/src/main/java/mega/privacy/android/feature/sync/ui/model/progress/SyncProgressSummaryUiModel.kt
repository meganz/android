package mega.privacy.android.feature.sync.ui.model.progress

import androidx.compose.runtime.Immutable
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferBatchProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection

/**
 * The whole sync run at a glance. Each speed is in bytes per second, null while its direction has nothing pending.
 *
 * @property percent episode percent, floored, 0..99 while files are left and 100 when completed; null = indeterminate
 * @property batchProgress desktop's "(ongoing + completed) / total"; null while the batch is empty
 * @property batchArrow direction of the pill's arrow; null = no arrow
 */
@Immutable
internal data class SyncProgressSummaryUiModel(
    val percent: Int?,
    val batchProgress: SyncTransferBatchProgress?,
    val batchArrow: SyncTransferDirection?,
    val uploadSpeed: Long?,
    val downloadSpeed: Long?,
)
