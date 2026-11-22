package mega.privacy.android.domain.usecase.node.sort

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.preference.FolderPreference
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.SortingPreference
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.SetOthersSortOrder
import mega.privacy.android.domain.usecase.folderpreference.SetFolderPreferenceUseCase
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
class SetSharedItemsSortOrderUseCaseTest {
    private lateinit var underTest: SetSharedItemsSortOrderUseCase

    private val monitorSortingPreferenceUseCase = mock<MonitorSortingPreferenceUseCase>()
    private val setFolderPreferenceUseCase = mock<SetFolderPreferenceUseCase>()
    private val setOthersSortOrder = mock<SetOthersSortOrder>()

    @BeforeAll
    fun setUp() {
        underTest = SetSharedItemsSortOrderUseCase(
            monitorSortingPreferenceUseCase = monitorSortingPreferenceUseCase,
            setFolderPreferenceUseCase = setFolderPreferenceUseCase,
            setOthersSortOrder = setOthersSortOrder,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorSortingPreferenceUseCase,
            setFolderPreferenceUseCase,
            setOthersSortOrder,
        )
    }

    @Test
    fun `test that invoke saves the order under the shared items key when per folder`() =
        runTest {
            whenever(monitorSortingPreferenceUseCase())
                .thenReturn(flowOf(SortingPreference.PerFolder))

            underTest(SortOrder.ORDER_LINK_CREATION_DESC)

            verify(setFolderPreferenceUseCase).invoke(
                FolderPreference(
                    folderKey = FolderPreferenceKeys.SHARED_ITEMS,
                    sortOrder = SortOrder.ORDER_LINK_CREATION_DESC,
                    viewType = ViewType.LIST,
                )
            )
            verify(setOthersSortOrder, never()).invoke(any())
        }

    @Test
    fun `test that invoke saves the others order when the sorting preference is all folders`() =
        runTest {
            whenever(monitorSortingPreferenceUseCase())
                .thenReturn(flowOf(SortingPreference.AllFolders))

            underTest(SortOrder.ORDER_SIZE_DESC)

            verify(setOthersSortOrder).invoke(SortOrder.ORDER_SIZE_DESC)
            verify(setFolderPreferenceUseCase, never()).invoke(any())
        }
}
