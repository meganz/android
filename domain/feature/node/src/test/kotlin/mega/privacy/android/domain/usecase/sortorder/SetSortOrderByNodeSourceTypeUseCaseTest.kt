package mega.privacy.android.domain.usecase.sortorder

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.SetOfflineSortOrder
import mega.privacy.android.domain.usecase.SetOthersSortOrder
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SetSortOrderByNodeSourceTypeUseCaseTest {

    private lateinit var underTest: SetSortOrderByNodeSourceTypeUseCase

    private val setCloudSortOrder = mock<SetCloudSortOrder>()
    private val setOthersSortOrder = mock<SetOthersSortOrder>()
    private val setOfflineSortOrder = mock<SetOfflineSortOrder>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    private val order = SortOrder.ORDER_SIZE_DESC

    @BeforeAll
    fun setUp() {
        underTest = SetSortOrderByNodeSourceTypeUseCase(
            nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(BuiltInNodeSourcePolicies.policies),
            setCloudSortOrder = setCloudSortOrder,
            setOthersSortOrder = setOthersSortOrder,
            setOfflineSortOrder = setOfflineSortOrder,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() = reset(
        setCloudSortOrder,
        setOthersSortOrder,
        setOfflineSortOrder,
        getFeatureFlagValueUseCase,
    )

    private suspend fun stubSharedItemsSortOrderFlag(enabled: Boolean) {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)).thenReturn(enabled)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["CLOUD_DRIVE", "FAVOURITES", "HOME", "RUBBISH_BIN", "BACKUPS"])
    fun `test that invoke saves the cloud order when the source uses the cloud order`(
        type: String,
    ) = runTest {
        underTest(NodeSourceType(type), order)

        verify(setCloudSortOrder).invoke(order)
        verifyNoInteractions(setOthersSortOrder, setOfflineSortOrder, getFeatureFlagValueUseCase)
    }

    @Test
    fun `test that invoke saves the others order when the source is incoming shares`() = runTest {
        underTest(NodeSourceType.INCOMING_SHARES, order)

        verify(setOthersSortOrder).invoke(order)
        verifyNoInteractions(setCloudSortOrder, setOfflineSortOrder, getFeatureFlagValueUseCase)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["LINKS", "OUTGOING_SHARES"])
    fun `test that invoke saves the others order when the shared items sort order flag is enabled`(
        type: String,
    ) = runTest {
        stubSharedItemsSortOrderFlag(true)

        underTest(NodeSourceType(type), order)

        verify(setOthersSortOrder).invoke(order)
        verifyNoInteractions(setCloudSortOrder, setOfflineSortOrder)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["LINKS", "OUTGOING_SHARES"])
    fun `test that invoke saves the cloud order when the shared items sort order flag is disabled`(
        type: String,
    ) = runTest {
        stubSharedItemsSortOrderFlag(false)

        underTest(NodeSourceType(type), order)

        verify(setCloudSortOrder).invoke(order)
        verifyNoInteractions(setOthersSortOrder, setOfflineSortOrder)
    }

    @Test
    fun `test that invoke saves the offline order when the source is offline`() = runTest {
        underTest(NodeSourceType.OFFLINE, order)

        verify(setOfflineSortOrder).invoke(order)
        verifyNoInteractions(setCloudSortOrder, setOthersSortOrder, getFeatureFlagValueUseCase)
    }

    @Test
    fun `test that invoke saves no order when the source has a fixed order`() = runTest {
        underTest(NodeSourceType.TIMELINE, order)

        verifyNoInteractions(
            setCloudSortOrder,
            setOthersSortOrder,
            setOfflineSortOrder,
            getFeatureFlagValueUseCase,
        )
    }
}
