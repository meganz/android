package mega.privacy.android.data.repository.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import org.webrtc.CameraEnumerator

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CameraDeviceRepositoryImplTest {

    private lateinit var underTest: CameraDeviceRepositoryImpl

    private val cameraEnumerator = mock<CameraEnumerator>()

    @BeforeAll
    fun setUp() {
        underTest = CameraDeviceRepositoryImpl(
            cameraEnumerator = cameraEnumerator,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(cameraEnumerator)
    }

    @Test
    fun `test that getFrontCameraDeviceName returns the first front-facing device`() = runTest {
        whenever(cameraEnumerator.deviceNames).thenReturn(arrayOf("back", "front1", "front2"))
        whenever(cameraEnumerator.isFrontFacing("front1")).thenReturn(true)
        whenever(cameraEnumerator.isFrontFacing("front2")).thenReturn(true)

        assertThat(underTest.getFrontCameraDeviceName()).isEqualTo("front1")
    }

    @Test
    fun `test that getFrontCameraDeviceName returns null when no device is front-facing`() =
        runTest {
            whenever(cameraEnumerator.deviceNames).thenReturn(arrayOf("back"))
            whenever(cameraEnumerator.isBackFacing("back")).thenReturn(true)

            assertThat(underTest.getFrontCameraDeviceName()).isNull()
        }

    @Test
    fun `test that getBackCameraDeviceName returns the first back-facing device`() = runTest {
        whenever(cameraEnumerator.deviceNames).thenReturn(arrayOf("front", "back1", "back2"))
        whenever(cameraEnumerator.isBackFacing("back1")).thenReturn(true)
        whenever(cameraEnumerator.isBackFacing("back2")).thenReturn(true)

        assertThat(underTest.getBackCameraDeviceName()).isEqualTo("back1")
    }

    @Test
    fun `test that getBackCameraDeviceName returns null when no device is back-facing`() =
        runTest {
            whenever(cameraEnumerator.deviceNames).thenReturn(arrayOf("front"))
            whenever(cameraEnumerator.isFrontFacing("front")).thenReturn(true)

            assertThat(underTest.getBackCameraDeviceName()).isNull()
        }
}
