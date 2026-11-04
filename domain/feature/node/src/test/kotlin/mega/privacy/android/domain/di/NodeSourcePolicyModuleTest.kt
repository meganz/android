package mega.privacy.android.domain.di

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeSourcePolicyModuleTest {

    private val builtInPolicies = BuiltInNodeSourcePolicies.policies

    private val registry = NodeSourcePolicyRegistryImpl(builtInPolicies)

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
    fun `test that isShared is true only for shares and links`(type: NodeSourceType) {
        val sharedTypes = setOf(
            NodeSourceType.INCOMING_SHARES,
            NodeSourceType.OUTGOING_SHARES,
            NodeSourceType.LINKS,
        )

        assertThat(registry[type].isShared).isEqualTo(type in sharedTypes)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that sortOrderPreference matches the stored sort order of each source`(
        type: NodeSourceType,
    ) {
        val expected = when (type) {
            NodeSourceType.LINKS -> SortOrderPreference.Links
            NodeSourceType.INCOMING_SHARES -> SortOrderPreference.Others
            NodeSourceType.OUTGOING_SHARES -> SortOrderPreference.OutgoingShares
            NodeSourceType.OFFLINE -> SortOrderPreference.Offline
            NodeSourceType.TIMELINE -> SortOrderPreference.Fixed(SortOrder.ORDER_MODIFICATION_DESC)
            else -> SortOrderPreference.Cloud
        }

        assertThat(registry[type].sortOrderPreference).isEqualTo(expected)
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
    fun `test that tracksOfflineAvailability is false only for public links and archive entries`(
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

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that searchesPublicNodes is true only for folder link`(type: NodeSourceType) {
        assertThat(registry[type].searchesPublicNodes).isEqualTo(type == NodeSourceType.FOLDER_LINK)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that excludesHiddenNodes is false only for shares, links, the rubbish bin and folder links`(
        type: NodeSourceType,
    ) {
        val expected = type !in setOf(
            NodeSourceType.INCOMING_SHARES,
            NodeSourceType.OUTGOING_SHARES,
            NodeSourceType.LINKS,
            NodeSourceType.RUBBISH_BIN,
            NodeSourceType.FOLDER_LINK,
        )

        assertThat(registry[type].excludesHiddenNodes).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that showsContactVerification is true only for incoming and outgoing shares`(
        type: NodeSourceType,
    ) {
        val expected = type == NodeSourceType.INCOMING_SHARES ||
                type == NodeSourceType.OUTGOING_SHARES

        assertThat(registry[type].showsContactVerification).isEqualTo(expected)
    }
}
