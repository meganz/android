package mega.privacy.android.domain.usecase.node.sort

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.SortOrderRepository
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetOutgoingSharesSortOrderUseCaseTest {

    private lateinit var underTest: GetOutgoingSharesSortOrderUseCase

    private val sortOrderRepository = mock<SortOrderRepository>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = GetOutgoingSharesSortOrderUseCase(
            sortOrderRepository = sortOrderRepository,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() = reset(sortOrderRepository, getFeatureFlagValueUseCase)

    private suspend fun stubSharedItemsSortOrderFlag(enabled: Boolean) {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)).thenReturn(enabled)
    }

    @Test
    fun `test that invoke returns the cloud order when the flag is disabled`() = runTest {
        stubSharedItemsSortOrderFlag(false)
        whenever(sortOrderRepository.getCloudSortOrder()).thenReturn(SortOrder.ORDER_SIZE_DESC)
        whenever(sortOrderRepository.getOthersSortOrder()).thenReturn(SortOrder.ORDER_LABEL_ASC)

        assertThat(underTest()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
    }

    @Test
    fun `test that invoke returns the default order when the flag is disabled and no cloud order is stored`() =
        runTest {
            stubSharedItemsSortOrderFlag(false)
            whenever(sortOrderRepository.getCloudSortOrder()).thenReturn(null)

            assertThat(underTest()).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
        }

    @Test
    fun `test that invoke does not read the others order when the flag is disabled`() = runTest {
        stubSharedItemsSortOrderFlag(false)
        whenever(sortOrderRepository.getCloudSortOrder()).thenReturn(SortOrder.ORDER_SIZE_DESC)

        underTest()

        verify(sortOrderRepository, never()).getOthersSortOrder()
    }

    @Test
    fun `test that invoke returns the others order when the flag is enabled`() = runTest {
        stubSharedItemsSortOrderFlag(true)
        whenever(sortOrderRepository.getCloudSortOrder()).thenReturn(SortOrder.ORDER_SIZE_DESC)
        whenever(sortOrderRepository.getOthersSortOrder())
            .thenReturn(SortOrder.ORDER_SHARE_CREATION_DESC)

        assertThat(underTest()).isEqualTo(SortOrder.ORDER_SHARE_CREATION_DESC)
    }

    @Test
    fun `test that invoke returns the default order when the flag is enabled and no others order is stored`() =
        runTest {
            stubSharedItemsSortOrderFlag(true)
            whenever(sortOrderRepository.getCloudSortOrder()).thenReturn(SortOrder.ORDER_SIZE_DESC)
            whenever(sortOrderRepository.getOthersSortOrder()).thenReturn(null)

            assertThat(underTest()).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
        }
}
