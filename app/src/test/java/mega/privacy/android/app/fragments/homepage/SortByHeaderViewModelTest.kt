package mega.privacy.android.app.fragments.homepage

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.usecase.GetCameraSortOrder
import mega.privacy.android.domain.usecase.GetCloudSortOrder
import mega.privacy.android.domain.usecase.GetOfflineSortOrder
import mega.privacy.android.domain.usecase.GetOthersSortOrder
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.mock

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SortByHeaderViewModelTest {
    private lateinit var underTest: SortByHeaderViewModel

    @BeforeEach
    fun setUp() {
        underTest = SortByHeaderViewModel(
            getCameraSortOrder = GetCameraSortOrder { SortOrder.ORDER_MODIFICATION_DESC },
            getCloudSortOrder = GetCloudSortOrder { SortOrder.ORDER_DEFAULT_ASC },
            getOthersSortOrder = GetOthersSortOrder { SortOrder.ORDER_DEFAULT_ASC },
            getOfflineSortOrder = GetOfflineSortOrder { SortOrder.ORDER_DEFAULT_ASC },
            monitorViewType = MonitorViewType { emptyFlow() },
            setCameraSortOrder = mock(),
            setCloudSortOrder = mock(),
            setOthersSortOrder = mock(),
            setOfflineSortOrder = mock(),
            setViewType = mock(),
        )
    }

    @Test
    fun `test that showDialogEvent is null when showSortByDialog is not called`() {
        assertThat(underTest.showDialogEvent.value).isNull()
    }

    @Test
    fun `test that showDialogEvent emits a new event when showSortByDialog is called twice`() =
        runTest {
            underTest.showDialogEvent.test {
                assertThat(awaitItem()).isNull()

                underTest.showSortByDialog()
                assertThat(awaitItem()?.getContentIfNotHandled()).isEqualTo(Unit)

                underTest.showSortByDialog()
                assertThat(awaitItem()?.getContentIfNotHandled()).isEqualTo(Unit)
            }
        }
}
