package mega.privacy.android.feature.zipbrowser.presentation.extractall.mapper

import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllFailureReason
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllStopReason
import javax.inject.Inject

/**
 * Maps the last [ZipBatchExtractionState] of a batch to the [ZipExtractAllOutcome] for the user.
 */
class ZipExtractAllOutcomeMapper @Inject constructor() {

    operator fun invoke(state: ZipBatchExtractionState?): ZipExtractAllOutcome = when (state) {
        is ZipBatchExtractionState.Finished -> ZipExtractAllOutcome.Finished(
            totalCount = state.filesTotal,
            succeededCount = state.succeededCount,
            failedNames = state.failures.keys.map { it.substringAfterLast('/') },
            failureReason = state.failures.values
                .map { it.toFailureReason() }
                .distinct()
                .let { reasons ->
                    when (reasons.size) {
                        0 -> null
                        1 -> reasons.single()
                        else -> ZipExtractAllFailureReason.Mixed
                    }
                },
        )

        is ZipBatchExtractionState.Failed -> ZipExtractAllOutcome.Stopped(state.cause.toStopReason())

        // A batch only ends without a terminal state when it was never started.
        is ZipBatchExtractionState.InProgress, null ->
            ZipExtractAllOutcome.Stopped(ZipExtractAllStopReason.Unreadable)
    }

    private fun ZipArchiveException.toFailureReason() = when (this) {
        ZipArchiveException.PasswordRequired, ZipArchiveException.WrongPassword ->
            ZipExtractAllFailureReason.PasswordProtected

        is ZipArchiveException.UnsafeEntryPath -> ZipExtractAllFailureReason.Unsafe
        is ZipArchiveException.EntryCopyFailed,
        is ZipArchiveException.InsufficientStorage,
            -> ZipExtractAllFailureReason.NotSaved

        else -> ZipExtractAllFailureReason.Damaged
    }

    private fun ZipArchiveException.toStopReason() = when (this) {
        is ZipArchiveException.RemoteReadFailed -> ZipExtractAllStopReason.NoConnection
        is ZipArchiveException.InsufficientStorage -> ZipExtractAllStopReason.NotEnoughSpace
        else -> ZipExtractAllStopReason.Unreadable
    }
}
