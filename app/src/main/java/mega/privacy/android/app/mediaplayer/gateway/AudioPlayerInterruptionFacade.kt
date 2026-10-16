package mega.privacy.android.app.mediaplayer.gateway

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.app.mediaplayer.AudioPlayerCommands
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioPlayerInterruptionGateway
import javax.inject.Inject

/**
 * [AudioPlayerInterruptionGateway] backed by [AudioPlayerCommands], which sends the commands to
 * both audio player services, so the caller does not have to know which one holds the playback.
 */
internal class AudioPlayerInterruptionFacade @Inject constructor(
    @ApplicationContext private val context: Context,
) : AudioPlayerInterruptionGateway {

    override fun pause() = AudioPlayerCommands.pauseAudioPlayers(context)

    override fun resume() = AudioPlayerCommands.resumeAudioPlayers(context)
}
