package mega.privacy.android.data.facade.call

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import mega.privacy.android.data.R
import mega.privacy.android.domain.entity.call.CallCue
import mega.privacy.android.domain.entity.call.CallTone
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.MockedConstruction
import org.mockito.MockedStatic
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallSoundPlayerFacadeTest {

    private lateinit var underTest: CallSoundPlayerFacade

    private val context = mock<Context>()
    private val audioAttributes = mock<AudioAttributes>()

    private lateinit var players: MutableMap<Int, MutableList<MediaPlayer>>
    private lateinit var mediaPlayer: MockedStatic<MediaPlayer>
    private lateinit var audioAttributesBuilders: MockedConstruction<AudioAttributes.Builder>

    @BeforeEach
    fun setUp() {
        players = mutableMapOf()
        mediaPlayer = mockStatic(MediaPlayer::class.java)
        mediaPlayer.`when`<MediaPlayer?> {
            MediaPlayer.create(any(), any<Int>(), anyOrNull(), any())
        }.thenAnswer { invocation ->
            mock<MediaPlayer>().also {
                players.getOrPut(invocation.getArgument(1)) { mutableListOf() }.add(it)
            }
        }
        audioAttributesBuilders = mockConstruction(AudioAttributes.Builder::class.java) { builder, _ ->
            whenever(builder.setUsage(any())).thenReturn(builder)
            whenever(builder.setContentType(any())).thenReturn(builder)
            whenever(builder.build()).thenReturn(audioAttributes)
        }
        underTest = CallSoundPlayerFacade(context = context)
    }

    @AfterEach
    fun tearDown() {
        mediaPlayer.close()
        audioAttributesBuilders.close()
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toneSounds")
    fun `test that playTone plays the sound of the tone in a loop`(
        tone: CallTone,
        soundResId: Int,
    ) {
        underTest.playTone(tone)

        mediaPlayer.verify {
            MediaPlayer.create(
                context,
                soundResId,
                audioAttributes,
                AudioManager.AUDIO_SESSION_ID_GENERATE,
            )
        }
        val player = players.getValue(soundResId).single()
        inOrder(player) {
            verify(player).isLooping = true
            verify(player).start()
        }
    }

    @Test
    fun `test that the sounds use the call signalling attributes`() {
        underTest.playTone(CallTone.Ringback)

        val builder = audioAttributesBuilders.constructed().single()
        verify(builder).setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING)
        verify(builder).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    }

    @Test
    fun `test that playTone releases the previous tone`() {
        underTest.playTone(CallTone.Ringback)
        underTest.playTone(CallTone.CallWaiting)

        verify(players.getValue(R.raw.call_sound_ringback).single()).release()
        verify(players.getValue(R.raw.call_sound_call_waiting).single(), never()).release()
    }

    @Test
    fun `test that stopTone releases the tone`() {
        underTest.playTone(CallTone.Ringback)
        underTest.stopTone()

        verify(players.getValue(R.raw.call_sound_ringback).single()).release()
    }

    @Test
    fun `test that stopTone releases the tone only one time`() {
        underTest.playTone(CallTone.Ringback)
        underTest.stopTone()
        underTest.stopTone()

        verify(players.getValue(R.raw.call_sound_ringback).single()).release()
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cueSounds")
    fun `test that playCue plays the sound of the cue one time`(cue: CallCue, soundResId: Int) {
        underTest.playCue(cue)

        val player = players.getValue(soundResId).single()
        verify(player).start()
        verify(player, never()).isLooping = true
    }

    @Test
    fun `test that playCue releases the previous cue`() {
        underTest.playCue(CallCue.ParticipantJoined)
        underTest.playCue(CallCue.ParticipantLeft)

        verify(players.getValue(R.raw.call_sound_participant_joined).single()).release()
        verify(players.getValue(R.raw.call_sound_participant_left).single(), never()).release()
    }

    @Test
    fun `test that playCue does not release the tone`() {
        underTest.playTone(CallTone.Ringback)
        underTest.playCue(CallCue.Reconnecting)

        verify(players.getValue(R.raw.call_sound_ringback).single(), never()).release()
    }

    private fun toneSounds(): Stream<Arguments> = Stream.of(
        Arguments.of(CallTone.Ringback, R.raw.call_sound_ringback),
        Arguments.of(CallTone.CallWaiting, R.raw.call_sound_call_waiting),
    )

    private fun cueSounds(): Stream<Arguments> = Stream.of(
        Arguments.of(CallCue.CallEnded, R.raw.call_sound_call_ended),
        Arguments.of(CallCue.ParticipantJoined, R.raw.call_sound_participant_joined),
        Arguments.of(CallCue.ParticipantLeft, R.raw.call_sound_participant_left),
        Arguments.of(CallCue.Reconnecting, R.raw.call_sound_reconnecting),
        Arguments.of(CallCue.WaitingRoomUserEntered, R.raw.call_sound_waiting_room_user_entered),
    )
}
