package mega.privacy.android.domain.di

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.entity.node.isSharedSource
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.usecase.GetCloudSortOrder
import mega.privacy.android.domain.usecase.GetLinksSortOrderUseCase
import mega.privacy.android.domain.usecase.GetOfflineSortOrder
import mega.privacy.android.domain.usecase.GetOthersSortOrder
import mega.privacy.android.domain.usecase.sortorder.GetSortOrderByNodeSourceTypeUseCase
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeSourcePolicyModuleTest {

    private val builtInPolicies = BuiltInNodeSourcePolicies.policies

    private val registry = NodeSourcePolicyRegistryImpl(builtInPolicies)

    private val cloudSortOrder = SortOrder.ORDER_DEFAULT_ASC
    private val linksSortOrder = SortOrder.ORDER_LINK_CREATION_DESC
    private val othersSortOrder = SortOrder.ORDER_DEFAULT_DESC
    private val offlineSortOrder = SortOrder.ORDER_SIZE_ASC

    private val getSortOrderByNodeSourceTypeUseCase = GetSortOrderByNodeSourceTypeUseCase(
        getCloudSortOrder = mock<GetCloudSortOrder> { onBlocking { invoke() } doReturn cloudSortOrder },
        getLinksSortOrderUseCase = mock<GetLinksSortOrderUseCase> {
            onBlocking { invoke(any()) } doReturn linksSortOrder
        },
        getOthersSortOrder = mock<GetOthersSortOrder> { onBlocking { invoke() } doReturn othersSortOrder },
        getOfflineSortOrder = mock<GetOfflineSortOrder> { onBlocking { invoke() } doReturn offlineSortOrder },
    )

    /**
     * Reads the constants from the companion with reflection, so that a new built-in constant
     * without a policy fails the tests below.
     */
    fun builtInTypes(): List<NodeSourceType> =
        NodeSourceType.Companion::class.java.declaredMethods
            .filter { it.parameterCount == 0 && it.returnType == NodeSourceType::class.java }
            .map { it.invoke(NodeSourceType.Companion) as NodeSourceType }

    @Test
    fun `test that builtInTypes finds the companion constants`() {
        assertThat(builtInTypes()).containsAtLeast(
            NodeSourceType.HOME,
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        )
    }

    @Test
    fun `test that provideBuiltInNodeSourcePolicies contributes the built-in policies`() {
        assertThat(NodeSourcePolicyModule.provideBuiltInNodeSourcePolicies())
            .containsExactlyElementsIn(builtInPolicies)
    }

    @Test
    fun `test that the built-in policies contain exactly one policy for each companion constant`() {
        assertThat(builtInPolicies.map { it.type }).containsExactlyElementsIn(builtInTypes())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that isShared matches isSharedSource`(type: NodeSourceType) {
        assertThat(registry[type].isShared).isEqualTo(type.isSharedSource())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that sortOrderPreference resolves to the sort order of GetSortOrderByNodeSourceTypeUseCase`(
        type: NodeSourceType,
    ) = runTest {
        val resolved = when (val preference = registry[type].sortOrderPreference) {
            SortOrderPreference.Cloud -> cloudSortOrder
            SortOrderPreference.Links -> linksSortOrder
            SortOrderPreference.Others -> othersSortOrder
            SortOrderPreference.Offline -> offlineSortOrder
            is SortOrderPreference.Fixed -> preference.sortOrder
        }

        assertThat(resolved).isEqualTo(getSortOrderByNodeSourceTypeUseCase(type))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that searchTarget matches NodeSourceTypeToSearchTargetMapper`(type: NodeSourceType) {
        val expected = when (type) {
            NodeSourceType.INCOMING_SHARES -> SearchTarget.INCOMING_SHARE
            NodeSourceType.OUTGOING_SHARES -> SearchTarget.OUTGOING_SHARE
            NodeSourceType.LINKS -> SearchTarget.LINKS_SHARE
            else -> SearchTarget.ROOT_NODES
        }

        assertThat(registry[type].searchTarget).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that searchRoot matches the parent node of SearchUseCase`(type: NodeSourceType) {
        val expected = when (type) {
            NodeSourceType.CLOUD_DRIVE -> SearchRoot.CloudRoot
            NodeSourceType.RUBBISH_BIN -> SearchRoot.RubbishRoot
            NodeSourceType.BACKUPS -> SearchRoot.BackupsRoot
            else -> SearchRoot.None
        }

        assertThat(registry[type].searchRoot).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that tracksOfflineAvailability is false only for public links and the media player zip file`(
        type: NodeSourceType,
    ) {
        val expected = type != NodeSourceType.FOLDER_LINK &&
                type != NodeSourceType.FILE_LINK &&
                type != NodeSourceType.MEDIA_PLAYER_ZIP_FILE

        assertThat(registry[type].tracksOfflineAvailability).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that nodesAreOfflineCopies is true only for offline`(type: NodeSourceType) {
        assertThat(registry[type].nodesAreOfflineCopies).isEqualTo(type == NodeSourceType.OFFLINE)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that downloadsAsPublicNodes is true only for public links`(type: NodeSourceType) {
        val expected = type == NodeSourceType.FOLDER_LINK || type == NodeSourceType.FILE_LINK

        assertThat(registry[type].downloadsAsPublicNodes).isEqualTo(expected)
    }
}
