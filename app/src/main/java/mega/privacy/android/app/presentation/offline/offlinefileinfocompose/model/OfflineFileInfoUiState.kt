package mega.privacy.android.app.presentation.offline.offlinefileinfocompose.model

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.offline.OfflineFileInformation

/**
 * UI state for the OfflineFileInfoComposeViewModel
 *
 * @property offlineFileInformation OfflineFileInformation
 * @property isLoading true if the node information is loading
 * @property errorEvent event to show an error message
 * @property themeMode the theme mode chosen in the app settings
 * @property audioMetadata the title, artist and album tags of an audio file, or null when the
 * file is not an audio file, the tags have not been read yet, or reading the tags failed
 */
data class OfflineFileInfoUiState(
    val offlineFileInformation: OfflineFileInformation? = null,
    val isLoading: Boolean = true,
    val errorEvent: StateEventWithContent<Boolean> = consumed(),
    val themeMode: ThemeMode = ThemeMode.System,
    val audioMetadata: AudioMetadata? = null,
)
