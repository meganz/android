package mega.privacy.android.feature.mediaplayer.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.usecase.file.GetFileUriUseCase
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.feature.mediaplayer.presentation.mapper.ExternalAudioFileTypeMapper
import mega.privacy.android.feature.mediaplayer.presentation.model.ExternalAudioSaveRequest
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.ExternalAudioSaveToCloudDriveTappedEvent
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * Saves the audio file that another app sent to MEGA.
 *
 * The player plays a copy of the file, so the upload reads that copy. The player screen can be the
 * one that the other app opened, or the one that the mini player opens later, so this is separate
 * from [ExternalAudioPlayerViewModel].
 */
@HiltViewModel
internal class ExternalAudioSaveViewModel @Inject constructor(
    private val getFileUriUseCase: GetFileUriUseCase,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    private val externalAudioUploadStartedTracker: ExternalAudioUploadStartedTracker,
    private val externalAudioFileTypeMapper: ExternalAudioFileTypeMapper,
) : ViewModel() {

    private val _saveEvent =
        MutableStateFlow<StateEventWithContent<ExternalAudioSaveRequest>>(consumed())

    /**
     * Sent when the upload of the copy can start.
     */
    val saveEvent: StateFlow<StateEventWithContent<ExternalAudioSaveRequest>> =
        _saveEvent.asStateFlow()

    private var saveJob: Job? = null

    /**
     * Requests the upload of the copy at [copyPath].
     *
     * The upload starts later, when the user selects the destination folder. Because of this,
     * [ExternalAudioUploadStartedTracker] sends the upload started event when the first upload of
     * the copy starts.
     *
     * @param copyPath the path of the copy that the player plays
     * @param fileProviderAuthority the authority of the app FileProvider
     */
    fun onSaveToMegaClick(copyPath: String, fileProviderAuthority: String) {
        if (saveJob?.isActive == true) return
        val fileType = externalAudioFileTypeMapper(File(copyPath).name)
        saveJob = viewModelScope.launch {
            val isLoggedIn = isLoggedIn()
            Analytics.tracker.trackEvent(
                ExternalAudioSaveToCloudDriveTappedEvent(fileType, isLoggedIn)
            )
            runCatching {
                val copy = File(copyPath).takeIf { it.exists() }
                    ?: throw IllegalStateException("The copy of the external audio file is missing")
                getFileUriUseCase(copy, fileProviderAuthority)
            }.onSuccess { copyUri ->
                externalAudioUploadStartedTracker.track(copyPath, copyUri, fileType)
                _saveEvent.value = triggered(
                    ExternalAudioSaveRequest(copyUri = copyUri, isLoggedIn = isLoggedIn)
                )
            }.onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to save the external audio file")
                runCatching { snackbarEventQueue.queueMessage(sharedR.string.general_text_error) }
                    .onFailure { e -> Timber.e(e, "Failed to show the save error") }
            }
        }
    }

    /**
     * Marks the save event as consumed.
     */
    fun onSaveEventConsumed() {
        _saveEvent.value = consumed()
    }

    private suspend fun isLoggedIn(): Boolean =
        runCatching { isUserLoggedInUseCase() }.getOrDefault(false)
}
