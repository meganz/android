package mega.privacy.android.feature.mediaplayer.presentation

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.feature.mediaplayer.navigation.AudioPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.presentation.mapper.ExternalAudioFileTypeMapper
import mega.privacy.android.feature.mediaplayer.presentation.model.ExternalAudioPlayerUiState
import mega.privacy.android.navigation.destination.ExternalAudioPlayerNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.EXTERNAL_FILE_ADAPTER
import mega.privacy.mobile.analytics.event.ExternalAudioOpenedEvent
import java.io.File
import java.util.UUID

/**
 * Starts the playback of an audio file that another app sent to MEGA.
 *
 * The launch has no node handle, so the audio player service plays the copy of the file as a
 * queue of one item, and the player shows "Save to MEGA" instead of the node actions.
 *
 * The copy is not deleted when the player closes, because playback continues in the background
 * and the mini player can open the player again. `CopyExternalContentToCacheUseCase` deletes it as a
 * stale copy.
 *
 * @property key the destination of the player
 */
@HiltViewModel(assistedFactory = ExternalAudioPlayerViewModel.Factory::class)
internal class ExternalAudioPlayerViewModel @AssistedInject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val launchSourceHolder: AudioPlayerLaunchSourceHolder,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
    externalAudioFileTypeMapper: ExternalAudioFileTypeMapper,
    @Assisted private val key: ExternalAudioPlayerNavKey,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExternalAudioPlayerUiState(launchId = createLaunch()))

    /**
     * UI state
     */
    val uiState: StateFlow<ExternalAudioPlayerUiState> = _uiState.asStateFlow()

    init {
        // `KEY_OPEN_TRACKED` is saved, so that the ViewModel that is recreated after process death
        // does not send `ExternalAudioOpenedEvent` again when the user opens the file only once.
        if (savedStateHandle.get<Boolean>(KEY_OPEN_TRACKED) != true) {
            savedStateHandle[KEY_OPEN_TRACKED] = true
            val fileType = externalAudioFileTypeMapper(File(key.localFilePath).name)
            viewModelScope.launch {
                Analytics.tracker.trackEvent(ExternalAudioOpenedEvent(fileType, isLoggedIn()))
            }
        }
    }

    /**
     * Stores the launch of the copy for the player, and returns its id.
     *
     * The id is saved, and the launch is stored again for each new instance, because the holder is
     * in memory only and is empty after process death.
     */
    private fun createLaunch(): String {
        val launchId = savedStateHandle.get<String>(KEY_LAUNCH_ID)
            ?: UUID.randomUUID().toString().also { savedStateHandle[KEY_LAUNCH_ID] = it }
        launchSourceHolder.put(launchId, buildLaunchIntent())
        return launchId
    }

    private fun buildLaunchIntent() = Intent().apply {
        setDataAndType(Uri.fromFile(File(key.localFilePath)), key.mimeType)
        putExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, EXTERNAL_FILE_ADAPTER)
        putExtra(INTENT_EXTRA_KEY_FILE_NAME, key.fileName)
        putExtra(INTENT_EXTRA_KEY_IS_PLAYLIST, false)
        putExtra(URL_LOCAL_FILE_PATH, key.localFilePath)
    }

    private suspend fun isLoggedIn(): Boolean =
        runCatching { isUserLoggedInUseCase() }.getOrDefault(false)

    /**
     * Factory for [ExternalAudioPlayerViewModel]
     */
    @AssistedFactory
    interface Factory {
        /**
         * Creates the view model for the player of [key].
         */
        fun create(key: ExternalAudioPlayerNavKey): ExternalAudioPlayerViewModel
    }

    private companion object {
        const val KEY_LAUNCH_ID = "external_audio_launch_id"
        const val KEY_OPEN_TRACKED = "external_audio_open_tracked"

        // Intent extra keys. They must match the values in :app Constants, because the audio
        // player service in :app reads them.
        const val INTENT_EXTRA_KEY_ADAPTER_TYPE = "adapterType"
        const val INTENT_EXTRA_KEY_FILE_NAME = "FILENAME"
        const val INTENT_EXTRA_KEY_IS_PLAYLIST = "IS_PLAYLIST"
        const val URL_LOCAL_FILE_PATH = "URL_LOCAL_FILE_PATH"
    }
}
