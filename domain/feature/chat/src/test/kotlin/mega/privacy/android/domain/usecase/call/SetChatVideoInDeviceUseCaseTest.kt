package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.CallRepository
import mega.privacy.android.domain.repository.CameraDeviceRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SetChatVideoInDeviceUseCaseTest {

    private lateinit var underTest: SetChatVideoInDeviceUseCase

    private val callRepository = mock<CallRepository>()
    private val cameraDeviceRepository = mock<CameraDeviceRepository>()

    @BeforeAll
    fun setUp() {
        underTest = SetChatVideoInDeviceUseCase(
            callRepository = callRepository,
            cameraDeviceRepository = cameraDeviceRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(callRepository, cameraDeviceRepository)
    }

    @Test
    fun `test that invoke sets the front camera by default`() = runTest {
        whenever(cameraDeviceRepository.getFrontCameraDeviceName()).thenReturn("front")
        whenever(cameraDeviceRepository.getBackCameraDeviceName()).thenReturn("back")

        underTest()

        verify(callRepository).setChatVideoInDevice("front")
    }

    @Test
    fun `test that invoke sets the back camera when isFrontCamera is false`() = runTest {
        whenever(cameraDeviceRepository.getFrontCameraDeviceName()).thenReturn("front")
        whenever(cameraDeviceRepository.getBackCameraDeviceName()).thenReturn("back")

        underTest(isFrontCamera = false)

        verify(callRepository).setChatVideoInDevice("back")
    }

    @Test
    fun `test that invoke sets the back camera when there is no front camera`() = runTest {
        whenever(cameraDeviceRepository.getFrontCameraDeviceName()).thenReturn(null)
        whenever(cameraDeviceRepository.getBackCameraDeviceName()).thenReturn("back")

        underTest(isFrontCamera = true)

        verify(callRepository).setChatVideoInDevice("back")
    }

    @Test
    fun `test that invoke sets the front camera when there is no back camera`() = runTest {
        whenever(cameraDeviceRepository.getFrontCameraDeviceName()).thenReturn("front")
        whenever(cameraDeviceRepository.getBackCameraDeviceName()).thenReturn(null)

        underTest(isFrontCamera = false)

        verify(callRepository).setChatVideoInDevice("front")
    }

    @Test
    fun `test that invoke throws when there is no camera`() = runTest {
        whenever(cameraDeviceRepository.getFrontCameraDeviceName()).thenReturn(null)
        whenever(cameraDeviceRepository.getBackCameraDeviceName()).thenReturn(null)

        assertThrows<IllegalStateException> { underTest() }

        verify(callRepository, never()).setChatVideoInDevice(any())
    }
}
