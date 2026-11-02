package mega.privacy.android.data.facade.chat

import android.media.AudioAttributes
import android.media.MediaPlayer
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VoiceClipPlayerFacadeTest {

    private lateinit var underTest: VoiceClipPlayerFacade

    private val mediaPlayer = mock<MediaPlayer>()
    private val audioAttributes = mock<AudioAttributes>()
    private val audioAttributesUsages = mutableListOf<Int>()

    @BeforeEach
    fun setUp() {
        reset(mediaPlayer)
        audioAttributesUsages.clear()
        underTest = VoiceClipPlayerFacade(
            createMediaPlayer = { mediaPlayer },
            createAudioAttributes = { usage ->
                audioAttributesUsages.add(usage)
                audioAttributes
            },
        )
    }

    @Test
    fun `test that play starts the player at the start position and emits the position`() =
        runTest {
            whenever(mediaPlayer.currentPosition).thenReturn(START_POSITION_MS)

            play().test {
                assertThat(awaitItem()).isEqualTo(START_POSITION_MS)
                inOrder(mediaPlayer) {
                    verify(mediaPlayer).setAudioAttributes(audioAttributes)
                    verify(mediaPlayer).setDataSource(PATH)
                    verify(mediaPlayer).prepare()
                    verify(mediaPlayer).seekTo(START_POSITION_MS)
                    verify(mediaPlayer).start()
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @ParameterizedTest(name = "{0} plays as usage {1}")
    @MethodSource("provideUsages")
    fun `test that play sets the audio attributes usage of the voice clip usage`(
        usage: VoiceClipAudioUsage,
        expectedUsage: Int,
    ) = runTest {
        play(usage).test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        assertThat(audioAttributesUsages).containsExactly(expectedUsage)
    }

    private fun provideUsages() = Stream.of(
        Arguments.of(VoiceClipAudioUsage.Media, AudioAttributes.USAGE_MEDIA),
        Arguments.of(
            VoiceClipAudioUsage.VoiceCommunication,
            AudioAttributes.USAGE_VOICE_COMMUNICATION,
        ),
    )

    @Test
    fun `test that play completes and releases the player when the voice clip ends`() = runTest {
        play().test {
            awaitItem()
            completionListener().onCompletion(mediaPlayer)

            cancelAndConsumeRemainingEvents()
        }

        verify(mediaPlayer).release()
    }

    @Test
    fun `test that play fails and releases the player when the player reports an error`() =
        runTest {
            play().test {
                awaitItem()
                errorListener().onError(mediaPlayer, 1, -1004)

                assertThat(awaitError()).isInstanceOf(IOException::class.java)
            }

            verify(mediaPlayer).release()
        }

    @Test
    fun `test that play releases the player when the collection is cancelled`() = runTest {
        play().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        verify(mediaPlayer).release()
    }

    @Test
    fun `test that play fails and releases the player when the file cannot be prepared`() =
        runTest {
            whenever(mediaPlayer.prepare()).thenThrow(IOException("Cannot read the file"))

            play().test {
                assertThat(awaitError()).isInstanceOf(IOException::class.java)
            }

            verify(mediaPlayer, never()).start()
            verify(mediaPlayer).release()
        }

    private fun play(usage: VoiceClipAudioUsage = VoiceClipAudioUsage.Media) = underTest.play(
        path = PATH,
        startPositionMs = START_POSITION_MS,
        usage = usage,
    )

    private fun completionListener(): MediaPlayer.OnCompletionListener =
        argumentCaptor<MediaPlayer.OnCompletionListener>().apply {
            verify(mediaPlayer).setOnCompletionListener(capture())
        }.firstValue

    private fun errorListener(): MediaPlayer.OnErrorListener =
        argumentCaptor<MediaPlayer.OnErrorListener>().apply {
            verify(mediaPlayer).setOnErrorListener(capture())
        }.firstValue
}

private const val PATH = "/cache/voiceClips/voice_clip.m4a"
private const val START_POSITION_MS = 1500
