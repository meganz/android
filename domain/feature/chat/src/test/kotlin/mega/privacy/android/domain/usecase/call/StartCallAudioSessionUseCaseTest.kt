package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.repository.CallAudioRouteRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StartCallAudioSessionUseCaseTest {

    private lateinit var underTest: StartCallAudioSessionUseCase

    private val callAudioRouteRepository = mock<CallAudioRouteRepository>()

    @BeforeAll
    fun setUp() {
        underTest = StartCallAudioSessionUseCase(
            callAudioRouteRepository = callAudioRouteRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(callAudioRouteRepository)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(AudioDevice::class, names = ["None"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that invoke starts the session with the preferred device`(
        preferredDevice: AudioDevice,
    ) = runTest {
        underTest(preferredDevice)

        verify(callAudioRouteRepository).startSession(preferredDevice)
    }

    @ParameterizedTest(name = "isSystemCallExpected {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke passes whether the system call integration adds the call`(
        isSystemCallExpected: Boolean,
    ) = runTest {
        underTest(AudioDevice.Earpiece, isSystemCallExpected)

        verify(callAudioRouteRepository).startSession(AudioDevice.Earpiece, isSystemCallExpected)
    }

    @Test
    fun `test that invoke throws and does not start a session when the preferred device is none`() =
        runTest {
            assertThrows<IllegalArgumentException> { underTest(AudioDevice.None) }

            verifyNoInteractions(callAudioRouteRepository)
        }

    @Test
    fun `test that invoke throws when the repository fails`() = runTest {
        whenever(callAudioRouteRepository.startSession(AudioDevice.Earpiece))
            .thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(AudioDevice.Earpiece) }
    }
}
