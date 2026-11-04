package mega.privacy.android.domain.usecase.sortorder

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.usecase.GetOfflineSortOrder
import mega.privacy.android.domain.usecase.node.sort.GetOutgoingSharesSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorLinksSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorOthersSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorSortOrderByNodeSourceTypeUseCaseTest {

    private lateinit var underTest: MonitorSortOrderByNodeSourceTypeUseCase

    private val monitorSortCloudOrderUseCase = mock<MonitorSortCloudOrderUseCase>()
    private val monitorOthersSortOrderUseCase = mock<MonitorOthersSortOrderUseCase>()
    private val monitorLinksSortOrderUseCase = mock<MonitorLinksSortOrderUseCase>()
    private val getOutgoingSharesSortOrderUseCase = mock<GetOutgoingSharesSortOrderUseCase>()
    private val getOfflineSortOrder = mock<GetOfflineSortOrder>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorSortOrderByNodeSourceTypeUseCase(
            nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(BuiltInNodeSourcePolicies.policies),
            monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
            monitorOthersSortOrderUseCase = monitorOthersSortOrderUseCase,
            monitorLinksSortOrderUseCase = monitorLinksSortOrderUseCase,
            getOutgoingSharesSortOrderUseCase = getOutgoingSharesSortOrderUseCase,
            getOfflineSortOrder = getOfflineSortOrder,
        )
    }

    @BeforeEach
    fun resetMocks() = reset(
        monitorSortCloudOrderUseCase,
        monitorOthersSortOrderUseCase,
        monitorLinksSortOrderUseCase,
        getOutgoingSharesSortOrderUseCase,
        getOfflineSortOrder,
    )

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["CLOUD_DRIVE", "FAVOURITES", "HOME", "RUBBISH_BIN", "BACKUPS"])
    fun `test that invoke emits the cloud order when the source uses the cloud order`(
        type: String,
    ) = runTest {
        whenever(monitorSortCloudOrderUseCase()).thenReturn(
            flowOf(null, SortOrder.ORDER_SIZE_DESC, SortOrder.ORDER_LABEL_ASC)
        )

        underTest(NodeSourceType(type)).test {
            assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
            assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_LABEL_ASC)
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits the others order when the source is incoming shares`() = runTest {
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_LABEL_ASC))
        whenever(monitorOthersSortOrderUseCase()).thenReturn(
            flowOf(null, SortOrder.ORDER_MODIFICATION_DESC)
        )

        underTest(NodeSourceType.INCOMING_SHARES).test {
            assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_MODIFICATION_DESC)
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits the links order when the source is links`() = runTest {
        whenever(monitorLinksSortOrderUseCase()).thenReturn(
            flowOf(null, SortOrder.ORDER_LINK_CREATION_DESC)
        )

        underTest(NodeSourceType.LINKS).test {
            assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_LINK_CREATION_DESC)
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits the outgoing shares order when the cloud order changes`() =
        runTest {
            val cloudOrder = MutableStateFlow<SortOrder?>(SortOrder.ORDER_DEFAULT_ASC)
            whenever(monitorSortCloudOrderUseCase()).thenReturn(cloudOrder)
            whenever(monitorOthersSortOrderUseCase()).thenReturn(emptyFlow())
            whenever(getOutgoingSharesSortOrderUseCase()).thenReturn(SortOrder.ORDER_DEFAULT_ASC)

            underTest(NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)

                whenever(getOutgoingSharesSortOrderUseCase()).thenReturn(SortOrder.ORDER_SIZE_ASC)
                cloudOrder.value = SortOrder.ORDER_SIZE_ASC

                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_SIZE_ASC)
            }
        }

    @Test
    fun `test that invoke emits the outgoing shares order when the others order changes`() =
        runTest {
            val othersOrder = MutableStateFlow<SortOrder?>(SortOrder.ORDER_DEFAULT_ASC)
            whenever(monitorSortCloudOrderUseCase()).thenReturn(emptyFlow())
            whenever(monitorOthersSortOrderUseCase()).thenReturn(othersOrder)
            whenever(getOutgoingSharesSortOrderUseCase()).thenReturn(SortOrder.ORDER_DEFAULT_ASC)

            underTest(NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)

                whenever(getOutgoingSharesSortOrderUseCase())
                    .thenReturn(SortOrder.ORDER_SHARE_CREATION_DESC)
                othersOrder.value = SortOrder.ORDER_SHARE_CREATION_DESC

                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_SHARE_CREATION_DESC)
            }
        }

    @Test
    fun `test that invoke emits the outgoing shares order once when both orders emit the same result`() =
        runTest {
            whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_SIZE_ASC))
            whenever(monitorOthersSortOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_LABEL_ASC))
            whenever(getOutgoingSharesSortOrderUseCase()).thenReturn(SortOrder.ORDER_SIZE_ASC)

            underTest(NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_SIZE_ASC)
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits the offline order when the cloud order changes`() = runTest {
        val cloudOrder = MutableStateFlow<SortOrder?>(SortOrder.ORDER_DEFAULT_ASC)
        whenever(monitorSortCloudOrderUseCase()).thenReturn(cloudOrder)
        whenever(getOfflineSortOrder()).thenReturn(SortOrder.ORDER_DEFAULT_ASC)

        underTest(NodeSourceType.OFFLINE).test {
            assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)

            whenever(getOfflineSortOrder()).thenReturn(SortOrder.ORDER_MODIFICATION_DESC)
            cloudOrder.value = SortOrder.ORDER_MODIFICATION_DESC

            assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_MODIFICATION_DESC)
        }
    }

    @Test
    fun `test that invoke emits the fixed order when the source has a fixed order`() = runTest {
        underTest(NodeSourceType.TIMELINE).test {
            assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_MODIFICATION_DESC)
            awaitComplete()
        }
    }
}
