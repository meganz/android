package mega.privacy.android.domain.usecase.node.sort

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.SortOrderRepository
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorLinksSortOrderUseCaseTest {

    private val sortOrderRepository = mock<SortOrderRepository>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val underTest = MonitorLinksSortOrderUseCase(
        sortOrderRepository = sortOrderRepository,
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
    )

    @BeforeEach
    fun resetMocks() = reset(sortOrderRepository, getFeatureFlagValueUseCase)

    @Test
    fun `test that invoke emits the links sort order from the repository when the flag is disabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)).thenReturn(false)
            whenever(sortOrderRepository.monitorLinksSortOrder())
                .thenReturn(flowOf(SortOrder.ORDER_SIZE_ASC))
            whenever(sortOrderRepository.monitorOthersSortOrder())
                .thenReturn(flowOf(SortOrder.ORDER_LABEL_ASC))

            underTest().test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_SIZE_ASC)
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits the others sort order from the repository when the flag is enabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)).thenReturn(true)
            whenever(sortOrderRepository.monitorLinksSortOrder())
                .thenReturn(flowOf(SortOrder.ORDER_SIZE_ASC))
            whenever(sortOrderRepository.monitorOthersSortOrder())
                .thenReturn(flowOf(SortOrder.ORDER_LINK_CREATION_DESC))

            underTest().test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_LINK_CREATION_DESC)
                awaitComplete()
            }
        }
}
