package mega.privacy.android.data.repository.chat

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.chat.VoiceClipPlayerGateway
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VoiceClipPlayerRepositoryImplTest {

    private lateinit var underTest: VoiceClipPlayerRepositoryImpl

    private val voiceClipPlayerGateway = mock<VoiceClipPlayerGateway>()

    @BeforeAll
    fun setUp() {
        underTest = VoiceClipPlayerRepositoryImpl(
            voiceClipPlayerGateway = voiceClipPlayerGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(voiceClipPlayerGateway)
    }

    @Test
    fun `test that playVoiceClip plays the file path from the start position in milliseconds`() =
        runTest {
            val file = File("/cache/voiceClips/voice_clip.m4a")
            whenever(
                voiceClipPlayerGateway.play(
                    path = file.absolutePath,
                    startPositionMs = 1500,
                    usage = VoiceClipAudioUsage.VoiceCommunication,
                )
            ).thenReturn(flowOf(1500, 1550))

            underTest.playVoiceClip(
                file = file,
                startPosition = 1.5.seconds,
                usage = VoiceClipAudioUsage.VoiceCommunication,
            ).test {
                assertThat(awaitItem()).isEqualTo(1500.milliseconds)
                assertThat(awaitItem()).isEqualTo(1550.milliseconds)
                awaitComplete()
            }
        }
}
