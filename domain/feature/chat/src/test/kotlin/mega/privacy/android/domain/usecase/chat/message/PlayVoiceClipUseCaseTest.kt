package mega.privacy.android.domain.usecase.chat.message

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import mega.privacy.android.domain.repository.VoiceClipPlayerRepository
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
class PlayVoiceClipUseCaseTest {

    private lateinit var underTest: PlayVoiceClipUseCase

    private val voiceClipPlayerRepository = mock<VoiceClipPlayerRepository>()

    @BeforeAll
    fun setUp() {
        underTest = PlayVoiceClipUseCase(voiceClipPlayerRepository = voiceClipPlayerRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(voiceClipPlayerRepository)
    }

    @Test
    fun `test that invoke emits the play positions of the repository`() = runTest {
        val file = File("voice_clip.m4a")
        whenever(
            voiceClipPlayerRepository.playVoiceClip(
                file = file,
                startPosition = 1.seconds,
                usage = VoiceClipAudioUsage.Media,
            )
        ).thenReturn(flowOf(1.seconds, 1050.milliseconds))

        underTest(
            file = file,
            startPosition = 1.seconds,
            usage = VoiceClipAudioUsage.Media,
        ).test {
            assertThat(awaitItem()).isEqualTo(1.seconds)
            assertThat(awaitItem()).isEqualTo(1050.milliseconds)
            awaitComplete()
        }
    }
}
