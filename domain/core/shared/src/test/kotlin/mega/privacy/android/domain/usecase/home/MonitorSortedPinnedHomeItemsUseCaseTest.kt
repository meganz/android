package mega.privacy.android.domain.usecase.home

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.home.PinnedHomeItemsSortField
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedFolderNode
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorSortedPinnedHomeItemsUseCaseTest {
    private lateinit var underTest: MonitorSortedPinnedHomeItemsUseCase

    private val monitorPinnedHomeItemsUseCase = mock<MonitorPinnedHomeItemsUseCase>()
    private val monitorPinnedItemsSortPreferenceUseCase =
        mock<MonitorPinnedItemsSortPreferenceUseCase>()

    // Pinned as Clients (position 0, oldest), Billing (1, newest), archive (2).
    private val clients = pinnedItem(1L, "Clients", position = 0, pinnedAt = 100L)
    private val billing = pinnedItem(2L, "Billing Invoices", position = 1, pinnedAt = 300L)
    private val archive = pinnedItem(3L, "archive", position = 2, pinnedAt = 200L)
    private val items = listOf(billing, archive, clients)

    @BeforeAll
    fun setUp() {
        underTest = MonitorSortedPinnedHomeItemsUseCase(
            monitorPinnedHomeItemsUseCase = monitorPinnedHomeItemsUseCase,
            monitorPinnedItemsSortPreferenceUseCase = monitorPinnedItemsSortPreferenceUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorPinnedHomeItemsUseCase, monitorPinnedItemsSortPreferenceUseCase)
        whenever(monitorPinnedHomeItemsUseCase()).thenReturn(flowOf(items))
    }

    @Test
    fun `test that invoke orders by position when the preference is Custom ascending`() =
        runTest {
            stubPreference(PinnedHomeItemsSortField.Custom, SortDirection.Ascending)

            underTest().test {
                assertThat(awaitItem()).containsExactly(clients, billing, archive).inOrder()
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke reverses the position order when the preference is Custom descending`() =
        runTest {
            stubPreference(PinnedHomeItemsSortField.Custom, SortDirection.Descending)

            underTest().test {
                assertThat(awaitItem()).containsExactly(archive, billing, clients).inOrder()
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke orders by name ignoring case when the preference is Name`() = runTest {
        stubPreference(PinnedHomeItemsSortField.Name, SortDirection.Ascending)

        underTest().test {
            assertThat(awaitItem()).containsExactly(archive, billing, clients).inOrder()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke orders newest first when the preference is DateAdded descending`() =
        runTest {
            stubPreference(PinnedHomeItemsSortField.DateAdded, SortDirection.Descending)

            underTest().test {
                assertThat(awaitItem()).containsExactly(billing, archive, clients).inOrder()
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke re-sorts when the preference changes`() = runTest {
        val preference =
            MutableStateFlow(PinnedHomeItemsSortField.Custom to SortDirection.Ascending)
        whenever(monitorPinnedItemsSortPreferenceUseCase()).thenReturn(preference)

        underTest().test {
            assertThat(awaitItem().first()).isEqualTo(clients)
            preference.value = PinnedHomeItemsSortField.Name to SortDirection.Ascending
            assertThat(awaitItem().first()).isEqualTo(archive)
        }
    }

    private fun stubPreference(field: PinnedHomeItemsSortField, direction: SortDirection) {
        whenever(monitorPinnedItemsSortPreferenceUseCase()).thenReturn(flowOf(field to direction))
    }

    private fun pinnedItem(handle: Long, name: String, position: Int, pinnedAt: Long): PinnedHomeItem {
        val node = mock<TypedFolderNode> {
            on { this.id } doReturn NodeId(handle)
            on { this.name } doReturn name
        }
        return PinnedHomeItem(
            nodeId = NodeId(handle),
            position = position,
            pinnedAt = pinnedAt,
            isAccessible = true,
            node = node,
        )
    }
}
