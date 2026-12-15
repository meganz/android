package mega.privacy.android.app.appstate.global.initialisation.appstart

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.globalmanagement.ActivityLifecycleHandler
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@OptIn(ExperimentalCoroutinesApi::class)
class OverDiskQuotaPaywallLauncherImplTest {

    private val inForegroundFlow = MutableStateFlow(true)
    private val resumedFlow = MutableStateFlow(false)
    private val activityLifecycleHandler = mock<ActivityLifecycleHandler> {
        on { isAppInForeground } doReturn inForegroundFlow
        on { isActivityResumed } doReturn resumedFlow
    }
    private val storageStateEventFlow = MutableStateFlow(
        StorageStateEvent(handle = 1L, storageState = StorageState.PayWall)
    )
    private val monitorStorageStateEventUseCase = mock<MonitorStorageStateEventUseCase> {
        on { invoke() } doReturn storageStateEventFlow
    }

    @Test
    fun `test that launch returns without reading the activity when the app is in the background`() =
        runTest(UnconfinedTestDispatcher()) {
            inForegroundFlow.value = false

            val job = startLaunch()

            assertThat(job.isCompleted).isTrue()
            verify(activityLifecycleHandler, never()).getCurrentActivity()
        }

    @Test
    fun `test that launch waits while no activity is resumed`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = startLaunch()

            assertThat(job.isActive).isTrue()
            verify(activityLifecycleHandler, never()).getCurrentActivity()
        }

    @Test
    fun `test that launch stops waiting when the app goes to the background`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = startLaunch()

            inForegroundFlow.value = false

            assertThat(job.isCompleted).isTrue()
            verify(activityLifecycleHandler, never()).getCurrentActivity()
        }

    @Test
    fun `test that launch reads the current activity when an activity resumes`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = startLaunch()

            resumedFlow.value = true

            assertThat(job.isCompleted).isTrue()
            verify(activityLifecycleHandler).getCurrentActivity()
        }

    @Test
    fun `test that launch does not read the activity when storage state is no longer PayWall`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = startLaunch()

            storageStateEventFlow.value = StorageStateEvent(
                handle = 1L,
                storageState = StorageState.Green,
            )
            resumedFlow.value = true

            assertThat(job.isCompleted).isTrue()
            verify(activityLifecycleHandler, never()).getCurrentActivity()
        }

    private fun TestScope.startLaunch() = backgroundScope.launch {
        OverDiskQuotaPaywallLauncherImpl(
            activityLifecycleHandler = activityLifecycleHandler,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            mainImmediateDispatcher = UnconfinedTestDispatcher(testScheduler),
        ).launch()
    }
}
