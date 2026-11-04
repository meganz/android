package mega.privacy.android.app.presentation.imagepreview

import android.os.Bundle
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.FETCHER_PARAMS
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_NODE_FETCHER_SOURCE
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_PREVIEW_MENU_OPTIONS
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_ID_VALUE
import mega.privacy.android.app.presentation.imagepreview.fetcher.ZipImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.file.DeleteExternalContentCopyUseCase
import timber.log.Timber
import java.io.File

/**
 * Owns the copy of an image that another app sent to MEGA, for as long as its viewer is in the
 * back stack.
 *
 * It gives [ImagePreviewViewModel] the same arguments that [ImagePreviewActivity] gets from its
 * intent, so that the viewer shows only the copy through the ZIP source. When the viewer leaves the
 * back stack, it releases those arguments and deletes the copy, unless an upload of the copy was
 * started. An upload reads the copy after the viewer closes, so that copy is kept until
 * `CopyExternalContentToCacheUseCase` deletes it as a stale copy.
 *
 * @property localFilePath the path of the copy in the app cache
 */
@HiltViewModel(assistedFactory = ExternalImageViewerViewModel.Factory::class)
internal class ExternalImageViewerViewModel @AssistedInject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val largeBundleHolder: LargeBundleHolder,
    private val deleteExternalContentCopyUseCase: DeleteExternalContentCopyUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val localFilePath: String,
) : ViewModel() {

    /**
     * The arguments for [ImagePreviewViewModel].
     */
    val imagePreviewArgs: Bundle = createImagePreviewArgs()

    private fun createImagePreviewArgs(): Bundle {
        val copy = File(localFilePath)
        // The key is saved, so that the same arguments are used after process death.
        val fetcherParamsKey = savedStateHandle.get<String>(KEY_FETCHER_PARAMS)
            ?: largeBundleHolder.put(bundleOf(ZipImageNodeFetcher.URI to copy.toUri().toString()))
                .also { savedStateHandle[KEY_FETCHER_PARAMS] = it }
        return bundleOf(
            IMAGE_NODE_FETCHER_SOURCE to ImagePreviewFetcherSource.ZIP,
            IMAGE_PREVIEW_MENU_OPTIONS to ImagePreviewMenuSource.ZIP,
            PARAMS_CURRENT_IMAGE_NODE_ID_VALUE to copy.hashCode().toLong(),
            FETCHER_PARAMS to fetcherParamsKey,
        )
    }

    /**
     * Keeps the copy when the viewer closes, because the upload reads it.
     */
    fun onUploadStarted() {
        savedStateHandle[KEY_UPLOAD_STARTED] = true
    }

    override fun onCleared() {
        val fetcherParamsKey = savedStateHandle.get<String>(KEY_FETCHER_PARAMS)
        val isUploadStarted = savedStateHandle.get<Boolean>(KEY_UPLOAD_STARTED) == true
        // applicationScope is used because viewModelScope is cancelled at this point.
        applicationScope.launch {
            fetcherParamsKey?.let { largeBundleHolder.release(it) }
            if (isUploadStarted) return@launch
            runCatching { deleteExternalContentCopyUseCase(localFilePath) }
                .onFailure { Timber.e(it, "Failed to delete the external content copy") }
        }
        super.onCleared()
    }

    /**
     * Factory for [ExternalImageViewerViewModel]
     */
    @AssistedFactory
    interface Factory {
        /**
         * Creates the view model for the copy at [localFilePath].
         */
        fun create(localFilePath: String): ExternalImageViewerViewModel
    }

    private companion object {
        const val KEY_FETCHER_PARAMS = "external_image_fetcher_params"
        const val KEY_UPLOAD_STARTED = "external_image_upload_started"
    }
}
