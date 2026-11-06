package mega.privacy.android.feature.chat.room.attachment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.chat.ChatFile
import mega.privacy.android.domain.usecase.chat.message.GetCachedOriginalPathUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetPreviewUseCase
import mega.privacy.android.feature.chat.room.attachment.model.NodeAttachmentPreviewUiState
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber

/**
 * Loads the preview image of the file of one node attachment message.
 *
 * An image or a video whose original file is in the cache shows that file, so that the row does
 * not wait for the preview to download. Otherwise a file with a preview shows the preview from
 * the local cache or from the server.
 */
@HiltViewModel(assistedFactory = NodeAttachmentPreviewViewModel.Factory::class)
class NodeAttachmentPreviewViewModel @AssistedInject constructor(
    private val getCachedOriginalPathUseCase: GetCachedOriginalPathUseCase,
    private val getPreviewUseCase: GetPreviewUseCase,
    @Assisted private val file: ChatFile,
) : ViewModel() {

    /**
     * Creates a [NodeAttachmentPreviewViewModel] for the file of a message.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param file The file of the node attachment message.
         */
        fun create(file: ChatFile): NodeAttachmentPreviewViewModel
    }

    val uiState: StateFlow<NodeAttachmentPreviewUiState> by lazy(LazyThreadSafetyMode.NONE) {
        flow {
            val previewPath = getCachedOriginalPath() ?: getPreviewPath()
            emit(NodeAttachmentPreviewUiState(previewPath = previewPath))
        }.asUiStateFlow(
            viewModelScope,
            NodeAttachmentPreviewUiState(previewPath = null),
        )
    }

    private fun getCachedOriginalPath(): String? {
        if (file.type !is ImageFileTypeInfo && file.type !is VideoFileTypeInfo) return null
        return runCatching { getCachedOriginalPathUseCase(file)?.value }
            .onFailure { Timber.e(it, "Failed to get the cached original file") }
            .getOrNull()
    }

    private suspend fun getPreviewPath(): String? {
        if (!file.hasPreview) return null
        return runCatchingCancellable { getPreviewUseCase(file)?.absolutePath }
            .onFailure { Timber.e(it, "Failed to get the preview of the file") }
            .getOrNull()
    }
}
