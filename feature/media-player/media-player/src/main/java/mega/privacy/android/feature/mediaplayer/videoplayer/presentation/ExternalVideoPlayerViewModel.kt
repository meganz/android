package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.file.CopyExternalContentToCacheUseCase
import mega.privacy.android.domain.usecase.file.DeleteExternalContentCopyUseCase
import mega.privacy.android.domain.usecase.file.GetFileUriUseCase
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.feature.mediaplayer.videoplayer.navigation.VideoPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.ExternalVideoPlayerUiState
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.ExternalVideoSaveRequest
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.ExternalVideoPlayerNavKey
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import java.io.File
import java.util.UUID

/**
 * Plays a video that another app sent to MEGA, and saves it to MEGA.
 *
 * The player plays the uri that the other app sent, so the video starts without a copy. "Save to
 * MEGA" copies the video into the app cache first, while the read grant of the uri is still valid,
 * because the upload can continue after the player closes and the grant is removed. The copy is
 * made once and reused if the user saves again.
 *
 * When the player leaves the back stack, the copy is deleted, unless an upload of the copy was
 * requested. That copy is kept until `CopyExternalContentToCacheUseCase` deletes it as a stale copy.
 *
 * @property key the destination of the player
 * @property fileProviderAuthority the authority of the app FileProvider. The upload rejects a file
 * in app private storage, so it reads the copy through this provider.
 */
@HiltViewModel(assistedFactory = ExternalVideoPlayerViewModel.Factory::class)
internal class ExternalVideoPlayerViewModel @AssistedInject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val launchSourceHolder: VideoPlayerLaunchSourceHolder,
    private val copyExternalContentToCacheUseCase: CopyExternalContentToCacheUseCase,
    private val getFileUriUseCase: GetFileUriUseCase,
    private val deleteExternalContentCopyUseCase: DeleteExternalContentCopyUseCase,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val key: ExternalVideoPlayerNavKey,
    @Assisted private val fileProviderAuthority: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExternalVideoPlayerUiState(launchId = createLaunch()))

    /**
     * UI state
     */
    val uiState: StateFlow<ExternalVideoPlayerUiState> = _uiState.asStateFlow()

    private var saveJob: Job? = null

    /**
     * Stores the launch source of the video for the player, and returns its id.
     *
     * The id is saved, and the source is stored again for each new instance, because the holder
     * is in memory only and is empty after process death.
     */
    private fun createLaunch(): String {
        val launchId = savedStateHandle.get<String>(KEY_LAUNCH_ID)
            ?: UUID.randomUUID().toString().also { savedStateHandle[KEY_LAUNCH_ID] = it }
        launchSourceHolder.put(
            launchId,
            VideoPlayerLaunchSource(
                contentUri = Uri.parse(key.contentUri),
                handle = EXTERNAL_VIDEO_HANDLE,
                fileName = key.fileName,
                sourceType = VideoPlayerLaunchSourceType.External,
                isPlaylist = false,
            ),
        )
        return launchId
    }

    /**
     * Copies the video, then requests the upload of the copy.
     *
     * A tap while the copy is in progress does nothing.
     */
    fun onSaveToMegaClick() {
        if (saveJob?.isActive == true) return
        val cancelledJob = saveJob
        saveJob = viewModelScope.launch {
            _uiState.update { it.copy(isPreparingSave = true) }
            // A cancelled copy continues until its next cancellation check. The new copy must
            // wait for it, so that two copies of a large video are not written at the same time.
            cancelledJob?.join()
            runCatching {
                val copy = getOrCreateCopy()
                    ?: throw IllegalStateException("The copy of the external video is missing")
                getFileUriUseCase(copy, fileProviderAuthority)
            }.onSuccess { copyUri ->
                // Set before the upload starts, so that the copy is not deleted when the player
                // closes and the upload still reads it.
                savedStateHandle[KEY_UPLOAD_REQUESTED] = true
                val request = ExternalVideoSaveRequest(copyUri = copyUri, isLoggedIn = isLoggedIn())
                _uiState.update { it.copy(isPreparingSave = false, saveEvent = triggered(request)) }
            }.onFailure {
                // A cancel from onCancelSave is not an error, so it shows no message.
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to copy the external video")
                _uiState.update { state -> state.copy(isPreparingSave = false) }
                runCatching { snackbarEventQueue.queueMessage(sharedR.string.general_text_error) }
                    .onFailure { e -> Timber.e(e, "Failed to show the copy error") }
            }
        }
    }

    /**
     * Stops the copy, for example when the user dismisses the progress dialog.
     */
    fun onCancelSave() {
        saveJob?.cancel()
        _uiState.update { it.copy(isPreparingSave = false) }
    }

    /**
     * Marks the save event as consumed.
     */
    fun onSaveEventConsumed() {
        _uiState.update { it.copy(saveEvent = consumed()) }
    }

    private suspend fun getOrCreateCopy(): File? {
        savedStateHandle.get<String>(KEY_COPY_PATH)
            ?.let { File(it) }
            ?.takeIf { it.exists() }
            ?.let { return it }
        return copyExternalContentToCacheUseCase(UriPath(key.contentUri), key.fileName)
            ?.also { savedStateHandle[KEY_COPY_PATH] = it.absolutePath }
    }

    private suspend fun isLoggedIn(): Boolean =
        runCatching { isUserLoggedInUseCase() }.getOrDefault(false)

    override fun onCleared() {
        val copyPath = savedStateHandle.get<String>(KEY_COPY_PATH)
        val isUploadRequested = savedStateHandle.get<Boolean>(KEY_UPLOAD_REQUESTED) == true
        if (copyPath != null && !isUploadRequested) {
            // applicationScope is used because viewModelScope is cancelled at this point.
            applicationScope.launch {
                runCatching { deleteExternalContentCopyUseCase(copyPath) }
                    .onFailure { Timber.e(it, "Failed to delete the external video copy") }
            }
        }
        super.onCleared()
    }

    /**
     * Factory for [ExternalVideoPlayerViewModel]
     */
    @AssistedFactory
    interface Factory {
        /**
         * Creates the view model for the player of [key].
         */
        fun create(
            key: ExternalVideoPlayerNavKey,
            fileProviderAuthority: String,
        ): ExternalVideoPlayerViewModel
    }

    private companion object {
        const val KEY_LAUNCH_ID = "external_video_launch_id"
        const val KEY_COPY_PATH = "external_video_copy_path"
        const val KEY_UPLOAD_REQUESTED = "external_video_upload_requested"

        /**
         * An external video has no node. The handle is only the media id of the one item in the
         * queue, and the player rejects a launch with an invalid handle.
         */
        const val EXTERNAL_VIDEO_HANDLE = 0L
    }
}
