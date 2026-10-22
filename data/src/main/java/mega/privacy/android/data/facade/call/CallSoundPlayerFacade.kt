package mega.privacy.android.data.facade.call

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.annotation.RawRes
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.data.R
import mega.privacy.android.data.gateway.call.CallSoundPlayerGateway
import mega.privacy.android.domain.entity.call.CallCue
import mega.privacy.android.domain.entity.call.CallTone
import javax.inject.Inject

/**
 * [CallSoundPlayerGateway] implementation that plays the sound files with [MediaPlayer].
 *
 * The sounds use [AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING]. While the device is in
 * communication mode, the platform routes this usage to the device of the call, so the sounds
 * follow the call audio route without a device selection here. [MediaPlayer] does not change the
 * audio mode or the audio focus.
 *
 * The tone functions and the cue function use different players, so they can run at the same time.
 * The caller must serialise the calls to the tone functions, and the calls to [playCue].
 */
internal class CallSoundPlayerFacade @Inject constructor(
    @ApplicationContext private val context: Context,
) : CallSoundPlayerGateway {

    private val audioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    private var tonePlayer: MediaPlayer? = null

    // The cue player is released when the next cue plays and not when the cue completes, because a
    // completion listener runs on another thread and can release the player while playCue uses it.
    private var cuePlayer: MediaPlayer? = null

    override fun playTone(tone: CallTone) {
        stopTone()
        tonePlayer = createPlayer(tone.soundResId)?.apply {
            isLooping = true
            start()
        }
    }

    override fun stopTone() {
        tonePlayer?.release()
        tonePlayer = null
    }

    override fun playCue(cue: CallCue) {
        cuePlayer?.release()
        cuePlayer = createPlayer(cue.soundResId)?.apply { start() }
    }

    private fun createPlayer(@RawRes soundResId: Int): MediaPlayer? = MediaPlayer.create(
        context,
        soundResId,
        audioAttributes,
        AudioManager.AUDIO_SESSION_ID_GENERATE,
    )

    private val CallTone.soundResId: Int
        get() = when (this) {
            CallTone.Ringback -> R.raw.call_sound_ringback
            CallTone.CallWaiting -> R.raw.call_sound_call_waiting
        }

    private val CallCue.soundResId: Int
        get() = when (this) {
            CallCue.CallEnded -> R.raw.call_sound_call_ended
            CallCue.ParticipantJoined -> R.raw.call_sound_participant_joined
            CallCue.ParticipantLeft -> R.raw.call_sound_participant_left
            CallCue.Reconnecting -> R.raw.call_sound_reconnecting
            CallCue.WaitingRoomUserEntered -> R.raw.call_sound_waiting_room_user_entered
        }
}
