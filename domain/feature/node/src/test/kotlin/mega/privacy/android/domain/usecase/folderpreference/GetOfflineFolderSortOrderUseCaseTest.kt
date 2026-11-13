package mega.privacy.android.domain.usecase.folderpreference

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.usecase.GetOfflineSortOrder
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetOfflineFolderSortOrderUseCaseTest {
    private lateinit var underTest: GetOfflineFolderSortOrderUseCase

    private val monitorFolderSortOrderUseCase = mock<MonitorFolderSortOrderUseCase>()
    private val getOfflineFolderPreferenceKeyUseCase = mock<GetOfflineFolderPreferenceKeyUseCase>()
    private val getOfflineSortOrder = mock<GetOfflineSortOrder>()

    @BeforeAll
    fun setUp() {
        underTest = GetOfflineFolderSortOrderUseCase(
            monitorFolderSortOrderUseCase = monitorFolderSortOrderUseCase,
            getOfflineFolderPreferenceKeyUseCase = getOfflineFolderPreferenceKeyUseCase,
            getOfflineSortOrder = getOfflineSortOrder,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorFolderSortOrderUseCase, getOfflineFolderPreferenceKeyUseCase, getOfflineSortOrder)
    }

    @Test
    fun `test that invoke returns the folder sort order for the folder key`() = runTest {
        whenever(getOfflineFolderPreferenceKeyUseCase(FOLDER_ID)).thenReturn(KEY)
        whenever(monitorFolderSortOrderUseCase(eq(KEY), any()))
            .thenReturn(flowOf(SortOrder.ORDER_SIZE_DESC))

        assertThat(underTest(FOLDER_ID)).isEqualTo(SortOrder.ORDER_SIZE_DESC)
    }

    @Test
    fun `test that invoke returns the global offline sort order when per folder sorting is off`() =
        runTest {
            whenever(getOfflineFolderPreferenceKeyUseCase(FOLDER_ID)).thenReturn(KEY)
            whenever(getOfflineSortOrder()).thenReturn(SortOrder.ORDER_MODIFICATION_DESC)
            whenever(monitorFolderSortOrderUseCase(eq(KEY), any())).thenAnswer {
                it.getArgument<Flow<SortOrder>>(1)
            }

            assertThat(underTest(FOLDER_ID)).isEqualTo(SortOrder.ORDER_MODIFICATION_DESC)
        }

    @Test
    fun `test that invoke uses a null folder key when the folder key cannot be resolved`() =
        runTest {
            whenever(getOfflineFolderPreferenceKeyUseCase(FOLDER_ID))
                .thenThrow(RuntimeException())
            whenever(getOfflineSortOrder()).thenReturn(SortOrder.ORDER_SIZE_ASC)
            whenever(monitorFolderSortOrderUseCase(isNull(), any())).thenAnswer {
                it.getArgument<Flow<SortOrder>>(1)
            }

            assertThat(underTest(FOLDER_ID)).isEqualTo(SortOrder.ORDER_SIZE_ASC)
        }

    private companion object {
        const val FOLDER_ID = 42
        const val KEY = "offline:cloud:/folder/"
    }
}
