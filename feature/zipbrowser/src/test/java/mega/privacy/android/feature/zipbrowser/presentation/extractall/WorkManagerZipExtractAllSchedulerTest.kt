package mega.privacy.android.feature.zipbrowser.presentation.extractall

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.Operation
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.google.common.util.concurrent.Futures
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

class WorkManagerZipExtractAllSchedulerTest {

    private lateinit var underTest: WorkManagerZipExtractAllScheduler

    private val workManager = mock<WorkManager>()
    private lateinit var coordinator: ZipExtractAllCoordinator

    private val request = ZipExtractAllRequest(
        archivePath = "/storage/a.zip",
        archiveName = "a.zip",
        destination = ZipExtractAllDestination.Device("content://tree/primary%3ADownload"),
    )

    @BeforeEach
    fun setUp() {
        coordinator = ZipExtractAllCoordinator()
        val operation = mock<Operation> {
            on { result } doReturn Futures.immediateFuture(Operation.SUCCESS)
        }
        whenever(
            workManager.enqueueUniqueWork(any<String>(), any(), any<OneTimeWorkRequest>())
        ).thenReturn(operation)
        underTest = WorkManagerZipExtractAllScheduler({ workManager }, coordinator)
    }

    @Test
    fun `test that enqueue starts unique work named after the archive and keeps running work`() =
        runTest {
            stubWorkInfoById(isKnown = true)

            underTest.enqueue(request, password = null)

            verify(workManager).enqueueUniqueWork(
                eq("zip_extract_all:/storage/a.zip"),
                eq(ExistingWorkPolicy.KEEP),
                any<OneTimeWorkRequest>(),
            )
        }

    @Test
    fun `test that enqueue returns true and holds the password when the work is started`() =
        runTest {
            stubWorkInfoById(isKnown = true)

            val isStarted = underTest.enqueue(request, "secret".toCharArray())

            assertThat(isStarted).isTrue()
            assertThat(coordinator.takePassword(enqueuedWorkId())?.concatToString())
                .isEqualTo("secret")
        }

    @Test
    fun `test that enqueue returns false and drops the password when the archive is being extracted`() =
        runTest {
            stubWorkInfoById(isKnown = false)

            val isStarted = underTest.enqueue(request, "secret".toCharArray())

            assertThat(isStarted).isFalse()
            assertThat(coordinator.takePassword(enqueuedWorkId())).isNull()
        }

    @Test
    fun `test that monitorIsExtracting emits true while the archive has unfinished work`() =
        runTest {
            whenever(workManager.getWorkInfosForUniqueWorkFlow("zip_extract_all:/storage/a.zip"))
                .thenReturn(flowOf(listOf(workInfo(WorkInfo.State.RUNNING))))

            underTest.monitorIsExtracting("/storage/a.zip").test {
                assertThat(awaitItem()).isTrue()
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorIsExtracting emits false when the archive's work is finished`() =
        runTest {
            whenever(workManager.getWorkInfosForUniqueWorkFlow("zip_extract_all:/storage/a.zip"))
                .thenReturn(flowOf(listOf(workInfo(WorkInfo.State.SUCCEEDED))))

            underTest.monitorIsExtracting("/storage/a.zip").test {
                assertThat(awaitItem()).isFalse()
                awaitComplete()
            }
        }

    private fun stubWorkInfoById(isKnown: Boolean) {
        whenever(workManager.getWorkInfoByIdFlow(any()))
            .thenReturn(flowOf(if (isKnown) workInfo(WorkInfo.State.ENQUEUED) else null))
    }

    private fun enqueuedWorkId(): String {
        val captor = argumentCaptor<OneTimeWorkRequest>()
        verify(workManager).enqueueUniqueWork(any<String>(), any(), captor.capture())
        return captor.firstValue.id.toString()
    }

    private fun workInfo(state: WorkInfo.State) = WorkInfo(UUID.randomUUID(), state, emptySet())
}
