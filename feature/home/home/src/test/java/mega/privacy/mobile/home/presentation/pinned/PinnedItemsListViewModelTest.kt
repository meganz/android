package mega.privacy.mobile.home.presentation.pinned

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.home.PinnedHomeItemsSortField
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.home.MonitorPinnedItemsSortPreferenceUseCase
import mega.privacy.android.domain.usecase.home.MonitorSortedPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.SetPinnedItemsSortUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.mobile.home.presentation.pinned.mapper.PinnedItemsSortMapper
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class PinnedItemsListViewModelTest {
    private lateinit var underTest: PinnedItemsListViewModel

    private val monitorSortedPinnedHomeItemsUseCase = mock<MonitorSortedPinnedHomeItemsUseCase>()
    private val monitorPinnedItemsSortPreferenceUseCase =
        mock<MonitorPinnedItemsSortPreferenceUseCase>()
    private val setPinnedItemsSortUseCase = mock<SetPinnedItemsSortUseCase>()
    private val monitorViewTypeUseCase = mock<MonitorViewType>()
    private val setViewTypeUseCase = mock<SetViewType>()
    private val fileTypeIconMapper = mock<FileTypeIconMapper>()

    private val sortPreference =
        MutableStateFlow(PinnedHomeItemsSortField.Custom to SortDirection.Ascending)
    private val viewType = MutableStateFlow(ViewType.LIST)

    private val items = listOf(
        pinnedItem(1L, "Clients"),
        pinnedItem(2L, "Billing Invoices"),
    )

    @BeforeEach
    fun setUp() {
        whenever(monitorPinnedItemsSortPreferenceUseCase()).thenReturn(sortPreference)
        whenever(monitorViewTypeUseCase()).thenReturn(viewType)
        whenever(monitorSortedPinnedHomeItemsUseCase()).thenReturn(flow {
            emit(items)
            awaitCancellation()
        })
        underTest = PinnedItemsListViewModel(
            monitorSortedPinnedHomeItemsUseCase = monitorSortedPinnedHomeItemsUseCase,
            monitorPinnedItemsSortPreferenceUseCase = monitorPinnedItemsSortPreferenceUseCase,
            setPinnedItemsSortUseCase = setPinnedItemsSortUseCase,
            monitorViewTypeUseCase = monitorViewTypeUseCase,
            setViewTypeUseCase = setViewTypeUseCase,
            pinnedItemsSortMapper = PinnedItemsSortMapper(),
            fileTypeIconMapper = fileTypeIconMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            monitorSortedPinnedHomeItemsUseCase,
            monitorPinnedItemsSortPreferenceUseCase,
            setPinnedItemsSortUseCase,
            monitorViewTypeUseCase,
            setViewTypeUseCase,
            fileTypeIconMapper,
        )
        sortPreference.value = PinnedHomeItemsSortField.Custom to SortDirection.Ascending
        viewType.value = ViewType.LIST
    }

    @Test
    fun `test that initial state is loading`() = runTest {
        assertThat(underTest.uiState.value.isLoading).isTrue()
    }

    @Test
    fun `test that uiState keeps the order the use case emits`() = runTest {
        underTest.uiState.test {
            val state = awaitLoaded()
            assertThat(state.items.map { it.node.name })
                .containsExactly("Clients", "Billing Invoices").inOrder()
            assertThat(state.sortConfiguration.sortOption).isEqualTo(NodeSortOption.Custom)
        }
    }

    @Test
    fun `test that uiState maps the sort preference to the sort configuration`() = runTest {
        sortPreference.value = PinnedHomeItemsSortField.DateAdded to SortDirection.Descending

        underTest.uiState.test {
            assertThat(awaitLoaded().sortConfiguration).isEqualTo(
                NodeSortConfiguration(NodeSortOption.Created, SortDirection.Descending)
            )
        }
    }

    @Test
    fun `test that uiState drops items without a node and keeps accessibility`() = runTest {
        // Build the items before stubbing because Mockito throws UnfinishedStubbingException
        // when a mock is created inside thenReturn().
        val items = listOf(
            pinnedItem(1L, "Clients", isAccessible = false),
            PinnedHomeItem(NodeId(2L), 1, 200L, isAccessible = true, node = null),
        )
        whenever(monitorSortedPinnedHomeItemsUseCase()).thenReturn(flowOf(items))

        underTest.uiState.test {
            val state = awaitLoaded()
            assertThat(state.items.map { it.nodeId }).containsExactly(NodeId(1L))
            assertThat(state.items.single().isAccessible).isFalse()
        }
    }

    @Test
    fun `test that uiState reflects the view type`() = runTest {
        viewType.value = ViewType.GRID

        underTest.uiState.test {
            assertThat(awaitLoaded().currentViewType).isEqualTo(ViewType.GRID)
        }
    }

    @Test
    fun `test that uiState is empty and loaded when monitoring fails`() = runTest {
        whenever(monitorSortedPinnedHomeItemsUseCase()).thenReturn(flow { throw RuntimeException() })

        underTest.uiState.test {
            assertThat(awaitLoaded().items).isEmpty()
        }
    }

    @Test
    fun `test that updateSortConfiguration persists the mapped field and direction`() = runTest {
        underTest.updateSortConfiguration(
            NodeSortConfiguration(NodeSortOption.Created, SortDirection.Ascending)
        )

        verify(setPinnedItemsSortUseCase)
            .invoke(PinnedHomeItemsSortField.DateAdded, SortDirection.Ascending)
    }

    @Test
    fun `test that updateSortConfiguration does not crash when persisting fails`() = runTest {
        whenever(setPinnedItemsSortUseCase(any(), any())).thenThrow(RuntimeException())

        underTest.updateSortConfiguration(
            NodeSortConfiguration(NodeSortOption.Name, SortDirection.Ascending)
        )

        verify(setPinnedItemsSortUseCase).invoke(PinnedHomeItemsSortField.Name, SortDirection.Ascending)
    }

    @Test
    fun `test that changeViewType switches list to grid`() = runTest {
        underTest.uiState.test { awaitLoaded() }

        underTest.changeViewType()

        verify(setViewTypeUseCase).invoke(ViewType.GRID)
    }

    @Test
    fun `test that changeViewType switches grid to list`() = runTest {
        viewType.value = ViewType.GRID
        underTest.uiState.test { awaitLoaded() }

        underTest.changeViewType()

        verify(setViewTypeUseCase).invoke(ViewType.LIST)
    }

    private suspend fun ReceiveTurbine<PinnedItemsListUiState>.awaitLoaded(): PinnedItemsListUiState {
        var item = awaitItem()
        while (item.isLoading) {
            item = awaitItem()
        }
        return item
    }

    private fun pinnedItem(
        handle: Long,
        name: String,
        isAccessible: Boolean = true,
    ): PinnedHomeItem {
        val node = mock<TypedFolderNode> {
            on { this.id } doReturn NodeId(handle)
            on { this.name } doReturn name
        }
        return PinnedHomeItem(
            nodeId = NodeId(handle),
            position = handle.toInt(),
            pinnedAt = handle * 100L,
            isAccessible = isAccessible,
            node = node,
        )
    }
}
