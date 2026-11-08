package mega.privacy.android.app.presentation.imagepreview

import android.os.Bundle
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.FETCHER_PARAMS
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_NODE_FETCHER_SOURCE
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_PREVIEW_MENU_OPTIONS
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_ID_VALUE
import mega.privacy.android.app.presentation.imagepreview.fetcher.ZipImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.mapper.ExternalImageFileTypeMapper
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.file.DeleteExternalContentCopyUseCase
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.android.navigation.destination.ExternalImageViewerNavKey
import mega.privacy.mobile.analytics.event.ExternalImageOpenedEvent
import mega.privacy.mobile.analytics.event.ExternalImageSaveToCloudDriveTappedEvent
import mega.privacy.mobile.analytics.event.ExternalImageUploadStartedEvent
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
 * It also sends the external image analytics events, each with the file type of the image and the
 * login state at the time of the event.
 *
 * @property key the destination of the viewer, with the copy and the MIME type of the image
 */
@HiltViewModel(assistedFactory = ExternalImageViewerViewModel.Factory::class)
internal class ExternalImageViewerViewModel @AssistedInject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val largeBundleHolder: LargeBundleHolder,
    private val deleteExternalContentCopyUseCase: DeleteExternalContentCopyUseCase,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
    private val monitorTransferEventsUseCase: MonitorTransferEventsUseCase,
    getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
    externalImageFileTypeMapper: ExternalImageFileTypeMapper,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val key: ExternalImageViewerNavKey,
) : ViewModel() {

    private val localFilePath = key.localFilePath

    // The file at `localFilePath` always has an image extension, because
    // `ImageExternalContentHandler` adds the extension of the intent MIME type when the file
    // name has none.
    private val fileType = externalImageFileTypeMapper(
        getFileTypeInfoByNameUseCase(File(localFilePath).name)
    )

    private var uploadStartedJob: Job? = null

    /**
     * The arguments for [ImagePreviewViewModel].
     */
    val imagePreviewArgs: Bundle = createImagePreviewArgs()

    init {
        // `KEY_OPEN_TRACKED` is saved, so that a configuration change or process death does not
        // send `ExternalImageOpenedEvent` again when the user opens the image only once.
        if (savedStateHandle.get<Boolean>(KEY_OPEN_TRACKED) != true) {
            savedStateHandle[KEY_OPEN_TRACKED] = true
            viewModelScope.launch {
                Analytics.tracker.trackEvent(ExternalImageOpenedEvent(fileType, isLoggedIn()))
            }
        }
    }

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
     *
     * The upload starts later, when the user selects the destination folder, so the upload started
     * event is sent when the first upload of the copy starts.
     */
    fun onSaveToCloudDrive() {
        savedStateHandle[KEY_UPLOAD_STARTED] = true
        uploadStartedJob?.cancel()
        uploadStartedJob = viewModelScope.launch {
            Analytics.tracker.trackEvent(
                ExternalImageSaveToCloudDriveTappedEvent(fileType, isLoggedIn())
            )
            runCatching {
                monitorTransferEventsUseCase()
                    .filterIsInstance<TransferEvent.TransferStartEvent>()
                    .first { it.transfer.transferType.isUploadType() && isUploadOfCopy(it) }
            }.onSuccess {
                Analytics.tracker.trackEvent(ExternalImageUploadStartedEvent(fileType, isLoggedIn()))
            }.onFailure {
                Timber.e(it, "Failed to monitor the upload of the external image")
            }
        }
    }

    private fun isUploadOfCopy(event: TransferEvent.TransferStartEvent): Boolean =
        event.transfer.localPath.let { it == localFilePath || it == key.copyUri }

    private suspend fun isLoggedIn(): Boolean =
        runCatching { isUserLoggedInUseCase() }.getOrDefault(false)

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
         * Creates the view model for the viewer of [key].
         */
        fun create(key: ExternalImageViewerNavKey): ExternalImageViewerViewModel
    }

    private companion object {
        const val KEY_FETCHER_PARAMS = "external_image_fetcher_params"
        const val KEY_UPLOAD_STARTED = "external_image_upload_started"
        const val KEY_OPEN_TRACKED = "external_image_open_tracked"
    }
}
