package mega.privacy.android.data.gateway.chat

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage

/**
 * Plays voice clip files with the media player of the platform.
 */
internal interface VoiceClipPlayerGateway {

    /**
     * Plays the file at [path] from [startPositionMs] while the flow is collected. Each collection
     * uses a new player, which is released when the collection stops.
     *
     * @param path Absolute path of the voice clip file.
     * @param startPositionMs The position to start the playback from, in milliseconds.
     * @param usage The kind of audio that the voice clip plays as.
     * @return The play position in milliseconds while the voice clip plays. The flow completes
     * when the voice clip plays to the end, and fails when the player cannot play the file.
     */
    fun play(path: String, startPositionMs: Int, usage: VoiceClipAudioUsage): Flow<Int>
}
