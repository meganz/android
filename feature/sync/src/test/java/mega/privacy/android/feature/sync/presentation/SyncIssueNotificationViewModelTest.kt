package mega.privacy.android.feature.sync.presentation

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationMessage
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType
import mega.privacy.android.feature.sync.domain.usecase.notifcation.GetSyncIssueNotificationByTypeUseCase
import mega.privacy.android.feature.sync.domain.usecase.notifcation.MonitorSyncNotificationTypeUseCase
import mega.privacy.android.feature.sync.ui.SyncIssueNotificationViewModel
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncIssueNotificationViewModelTest {

    private val monitorSyncNotificationTypeUseCase: MonitorSyncNotificationTypeUseCase = mock()
    private val getSyncIssueNotificationByTypeUseCase: GetSyncIssueNotificationByTypeUseCase =
        mock()

    private lateinit var underTest: SyncIssueNotificationViewModel

    @BeforeEach
    fun resetMocks() {
        reset(monitorSyncNotificationTypeUseCase, getSyncIssueNotificationByTypeUseCase)
    }

    private fun initViewModel() {
        underTest = SyncIssueNotificationViewModel(
            monitorSyncNotificationTypeUseCase = monitorSyncNotificationTypeUseCase,
            getSyncIssueNotificationByTypeUseCase = getSyncIssueNotificationByTypeUseCase,
        )
    }

    @Test
    fun `test that init sets the change sync root message when the type is CHANGE_SYNC_ROOT`() =
        runTest {
            val message = mock<SyncNotificationMessage>()
            whenever(monitorSyncNotificationTypeUseCase())
                .thenReturn(flowOf(SyncNotificationType.CHANGE_SYNC_ROOT))
            whenever(getSyncIssueNotificationByTypeUseCase(SyncNotificationType.CHANGE_SYNC_ROOT))
                .thenReturn(message)

            initViewModel()

            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.displayNotification).isEqualTo(message)
            }
        }

    @ParameterizedTest(name = "type: {0}")
    @EnumSource(
        value = SyncNotificationType::class,
        names = ["CHANGE_SYNC_ROOT"],
        mode = EnumSource.Mode.EXCLUDE,
    )
    fun `test that init sets no message when the type is not CHANGE_SYNC_ROOT`(
        type: SyncNotificationType,
    ) = runTest {
        whenever(monitorSyncNotificationTypeUseCase()).thenReturn(flowOf(type))

        initViewModel()

        underTest.state.test {
            val state = expectMostRecentItem()
            assertThat(state.displayNotification).isNull()
        }
        verify(getSyncIssueNotificationByTypeUseCase, never()).invoke(any())
    }
}
