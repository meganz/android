package mega.privacy.android.domain.usecase.node.sort

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.preference.FolderPreference
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.SortingPreference
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderPreferenceUseCase
import mega.privacy.android.domain.usecase.setting.MonitorSortingPreferenceUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorSharedItemsSortOrderUseCaseTest {
    private lateinit var underTest: MonitorSharedItemsSortOrderUseCase

    private val monitorSortingPreferenceUseCase = mock<MonitorSortingPreferenceUseCase>()
    private val monitorFolderPreferenceUseCase = mock<MonitorFolderPreferenceUseCase>()
    private val monitorOthersSortOrderUseCase = mock<MonitorOthersSortOrderUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorSharedItemsSortOrderUseCase(
            monitorSortingPreferenceUseCase = monitorSortingPreferenceUseCase,
            monitorFolderPreferenceUseCase = monitorFolderPreferenceUseCase,
            monitorOthersSortOrderUseCase = monitorOthersSortOrderUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorSortingPreferenceUseCase,
            monitorFolderPreferenceUseCase,
            monitorOthersSortOrderUseCase,
        )
    }

    @Test
    fun `test that invoke emits the shared items order when per folder and it is saved`() =
        runTest {
            stubPerFolder(
                sharedItems = SortOrder.ORDER_MODIFICATION_DESC,
                incomingShares = SortOrder.ORDER_SIZE_DESC,
            )

            assertThat(underTest().first()).isEqualTo(SortOrder.ORDER_MODIFICATION_DESC)
            verify(monitorOthersSortOrderUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke emits the incoming shares order when per folder and no shared items order is saved`() =
        runTest {
            stubPerFolder(sharedItems = null, incomingShares = SortOrder.ORDER_SIZE_DESC)

            assertThat(underTest().first()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
        }

    @Test
    fun `test that invoke emits name ascending when per folder and no order is saved`() =
        runTest {
            stubPerFolder(sharedItems = null, incomingShares = null)

            assertThat(underTest().first()).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
        }

    @Test
    fun `test that invoke emits the new order when the shared items order is saved after the incoming shares order`() =
        runTest {
            val sharedItems = MutableStateFlow<FolderPreference?>(null)
            whenever(monitorSortingPreferenceUseCase())
                .thenReturn(flowOf(SortingPreference.PerFolder))
            whenever(monitorFolderPreferenceUseCase(FolderPreferenceKeys.SHARED_ITEMS))
                .thenReturn(sharedItems)
            whenever(monitorFolderPreferenceUseCase(FolderPreferenceKeys.INCOMING_SHARES))
                .thenReturn(flowOf(preference(INCOMING, SortOrder.ORDER_SIZE_DESC)))

            underTest().test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
                sharedItems.value = preference(SHARED, SortOrder.ORDER_LINK_CREATION_ASC)
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_LINK_CREATION_ASC)
            }
        }

    @Test
    fun `test that invoke emits the others order when the sorting preference is all folders`() =
        runTest {
            whenever(monitorSortingPreferenceUseCase())
                .thenReturn(flowOf(SortingPreference.AllFolders))
            whenever(monitorOthersSortOrderUseCase())
                .thenReturn(flowOf(null, SortOrder.ORDER_CREATION_DESC))

            assertThat(underTest().take(1).toList()).containsExactly(SortOrder.ORDER_CREATION_DESC)
            verify(monitorFolderPreferenceUseCase, never()).invoke(any())
        }

    private fun stubPerFolder(sharedItems: SortOrder?, incomingShares: SortOrder?) {
        whenever(monitorSortingPreferenceUseCase())
            .thenReturn(flowOf(SortingPreference.PerFolder))
        whenever(monitorFolderPreferenceUseCase(FolderPreferenceKeys.SHARED_ITEMS))
            .thenReturn(flowOf(sharedItems?.let { preference(SHARED, it) }))
        whenever(monitorFolderPreferenceUseCase(FolderPreferenceKeys.INCOMING_SHARES))
            .thenReturn(flowOf(incomingShares?.let { preference(INCOMING, it) }))
    }

    private fun preference(key: String, sortOrder: SortOrder) = FolderPreference(
        folderKey = key,
        sortOrder = sortOrder,
        viewType = ViewType.GRID,
    )

    companion object {
        private const val SHARED = FolderPreferenceKeys.SHARED_ITEMS
        private const val INCOMING = FolderPreferenceKeys.INCOMING_SHARES
    }
}
