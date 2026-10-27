package mega.privacy.android.app.utils.permission

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PermissionViewModelTest {

    private lateinit var underTest: PermissionViewModel

    @BeforeEach
    fun setUp() {
        underTest = PermissionViewModel()
    }

    @Test
    fun `test that awaitPermissionRequestResult returns the result posted for the request`() =
        runTest {
            val requestId = underTest.startPermissionRequest()
            val result = async { underTest.awaitPermissionRequestResult(requestId) }
            runCurrent()

            underTest.postPermissionRequestResult(mapOf(CAMERA to PermissionResult.GRANTED))

            assertThat(result.await()).containsExactly(CAMERA, PermissionResult.GRANTED)
        }

    @Test
    fun `test that awaitPermissionRequestResult returns a result posted before it is called`() =
        runTest {
            val requestId = underTest.startPermissionRequest()
            underTest.postPermissionRequestResult(mapOf(CAMERA to PermissionResult.DENIED))

            assertThat(underTest.awaitPermissionRequestResult(requestId))
                .containsExactly(CAMERA, PermissionResult.DENIED)
        }

    @Test
    fun `test that awaitPermissionRequestResult returns null when a newer request gets a result`() =
        runTest {
            val oldRequestId = underTest.startPermissionRequest()
            val oldResult = async { underTest.awaitPermissionRequestResult(oldRequestId) }
            runCurrent()

            val newRequestId = underTest.startPermissionRequest()
            val newResult = async { underTest.awaitPermissionRequestResult(newRequestId) }
            runCurrent()
            underTest.postPermissionRequestResult(mapOf(CAMERA to PermissionResult.GRANTED))

            assertThat(oldResult.await()).isNull()
            assertThat(newResult.await()).containsExactly(CAMERA, PermissionResult.GRANTED)
        }

    @Test
    fun `test that startPermissionRequest clears the result of the previous request`() = runTest {
        underTest.startPermissionRequest()
        underTest.postPermissionRequestResult(mapOf(CAMERA to PermissionResult.DENIED))

        val requestId = underTest.startPermissionRequest()
        val result = async { underTest.awaitPermissionRequestResult(requestId) }
        runCurrent()
        assertThat(result.isCompleted).isFalse()

        underTest.postPermissionRequestResult(mapOf(CAMERA to PermissionResult.DENIED))
        assertThat(result.await()).containsExactly(CAMERA, PermissionResult.DENIED)
    }

    companion object {
        private const val CAMERA = "android.permission.CAMERA"
    }
}
