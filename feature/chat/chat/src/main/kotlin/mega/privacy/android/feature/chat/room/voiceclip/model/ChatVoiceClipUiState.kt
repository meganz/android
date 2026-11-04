package mega.privacy.android.feature.chat.room.voiceclip.model

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableMap
import kotlin.time.Duration

/**
 * State of the voice clip messages of a chat room.
 *
 * @property voiceClips The state of each voice clip message that was shown, by message id. A
 * message that is not in the map has not started to load.
 */
@Stable
data class ChatVoiceClipUiState(
    val voiceClips: ImmutableMap<Long, VoiceClipUiState>,
)

/**
 * State of one voice clip message.
 */
@Immutable
sealed interface VoiceClipUiState {

    /**
     * The voice clip file downloads.
     *
     * @property progress Download progress from 0 to 1.
     */
    data class Loading(val progress: Float) : VoiceClipUiState

    /**
     * The voice clip file is in the cache and can play.
     *
     * @property duration Duration of the voice clip. It is more than zero.
     * @property position The play position, or null when the voice clip has not started or has
     * played to the end.
     * @property isPlaying True while the voice clip plays.
     * @property timestamp Text of [position], or of [duration] when [position] is null.
     */
    data class Loaded(
        val duration: Duration,
        val position: Duration?,
        val isPlaying: Boolean,
        val timestamp: String,
    ) : VoiceClipUiState {

        /**
         * The play progress from 0 to 1, or null when [position] is null.
         */
        val playProgress: Float?
            get() = position?.let { (it / duration).toFloat().coerceIn(0f, 1f) }
    }

    /**
     * The voice clip file cannot be downloaded or played.
     */
    data object Unavailable : VoiceClipUiState
}
