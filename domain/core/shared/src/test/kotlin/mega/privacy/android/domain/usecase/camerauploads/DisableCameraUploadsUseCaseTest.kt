package mega.privacy.android.domain.usecase.camerauploads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import mega.privacy.android.domain.repository.CameraUploadsRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Test class for [DisableCameraUploadsUseCase]
 */
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DisableCameraUploadsUseCaseTest {
    private lateinit var underTest: DisableCameraUploadsUseCase

    private val disableCameraUploadsSettingsUseCase = mock<DisableCameraUploadsSettingsUseCase>()
    private val cameraUploadsRepository = mock<CameraUploadsRepository>()

    @BeforeAll
    fun setUp() {
        underTest = DisableCameraUploadsUseCase(
            disableCameraUploadsSettingsUseCase = disableCameraUploadsSettingsUseCase,
            cameraUploadsRepository = cameraUploadsRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            disableCameraUploadsSettingsUseCase,
            cameraUploadsRepository,
        )
    }

    @Test
    fun `test that disabling camera uploads in the database are executed by use cases in a specific order`() =
        runTest {
            underTest()

            with(
                inOrder(
                    disableCameraUploadsSettingsUseCase,
                )
            ) {
                verify(disableCameraUploadsSettingsUseCase).invoke()
            }
        }

    @Test
    fun `test that invoke cancels the work and the heartbeat after disabling the settings`() =
        runTest {
            underTest()

            inOrder(disableCameraUploadsSettingsUseCase, cameraUploadsRepository) {
                verify(disableCameraUploadsSettingsUseCase).invoke()
                verify(cameraUploadsRepository).stopCameraUploadsAndBackupHeartbeat()
            }
        }

    @Test
    fun `test that invoke cancels the work and the heartbeat when disabling the settings fails`() =
        runTest {
            whenever(disableCameraUploadsSettingsUseCase()).thenThrow(IllegalStateException())

            assertThrows<IllegalStateException> { underTest() }

            verify(cameraUploadsRepository).stopCameraUploadsAndBackupHeartbeat()
        }

    @Test
    fun `test that invoke finishes cancelling the work when the cancel also cancels the caller`() =
        runTest {
            lateinit var caller: Job
            var isCancelFinished = false
            whenever(cameraUploadsRepository.stopCameraUploadsAndBackupHeartbeat()).doSuspendableAnswer {
                caller.cancel()
                yield()
                isCancelFinished = true
            }

            caller = launch { underTest() }
            caller.join()

            assertThat(isCancelFinished).isTrue()
        }
}
