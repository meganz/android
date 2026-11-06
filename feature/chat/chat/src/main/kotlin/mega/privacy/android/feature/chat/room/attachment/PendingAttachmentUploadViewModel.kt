package mega.privacy.android.feature.chat.room.attachment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.transfers.chatuploads.MonitorPendingMessageTransferEventsUseCase
import mega.privacy.android.domain.usecase.transfers.chatuploads.MonitorPendingMessagesCompressionProgressUseCase
import mega.privacy.android.feature.chat.room.attachment.model.PendingAttachmentUploadUiState
import timber.log.Timber

/**
 * Follows the upload of the file of one pending attachment message.
 *
 * A video is compressed before it uploads. While the compression runs, the progress is the mean
 * of the compression progress and the upload progress, so that the progress does not go back to
 * zero when the upload starts.
 */
@HiltViewModel(assistedFactory = PendingAttachmentUploadViewModel.Factory::class)
class PendingAttachmentUploadViewModel @AssistedInject constructor(
    private val monitorPendingMessageTransferEventsUseCase: MonitorPendingMessageTransferEventsUseCase,
    private val monitorPendingMessagesCompressionProgressUseCase: MonitorPendingMessagesCompressionProgressUseCase,
    @Assisted private val pendingMessageId: Long,
) : ViewModel() {

    /**
     * Creates a [PendingAttachmentUploadViewModel] for a pending message.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param pendingMessageId Id of the pending attachment message.
         */
        fun create(pendingMessageId: Long): PendingAttachmentUploadViewModel
    }

    val uiState: StateFlow<PendingAttachmentUploadUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorUploadProgress(),
            monitorCompressionProgress(),
        ) { uploadProgress, compressionProgress ->
            PendingAttachmentUploadUiState(
                progress = if (compressionProgress == null) {
                    uploadProgress
                } else {
                    (compressionProgress + (uploadProgress ?: 0f)) / 2
                },
            )
        }.distinctUntilChanged().asUiStateFlow(
            viewModelScope,
            PendingAttachmentUploadUiState(progress = null),
        )
    }

    private fun monitorUploadProgress(): Flow<Float?> =
        monitorPendingMessageTransferEventsUseCase()
            .mapNotNull { (pendingMessageIds, transfer) ->
                transfer.progress.floatValue.takeIf { pendingMessageId in pendingMessageIds }
            }
            .onStart<Float?> { emit(null) }
            .catch { Timber.e(it, "Failed to monitor the upload of the pending message") }

    // The compression progress stays after the compression ends, as the last value, so that the
    // progress keeps the same scale until the upload ends.
    private fun monitorCompressionProgress(): Flow<Float?> =
        monitorPendingMessagesCompressionProgressUseCase()
            .mapNotNull { it[pendingMessageId]?.floatValue }
            .onStart<Float?> { emit(null) }
            .catch { Timber.e(it, "Failed to monitor the compression of the pending message") }
}
