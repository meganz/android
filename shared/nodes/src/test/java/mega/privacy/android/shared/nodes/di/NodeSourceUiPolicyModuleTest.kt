package mega.privacy.android.shared.nodes.di

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import mega.privacy.android.shared.resources.R as sharedR

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeSourceUiPolicyModuleTest {

    private val builtInPolicies = NodeSourceUiPolicyModule.provideBuiltInNodeSourceUiPolicies()

    private val registry = NodeSourceUiPolicyRegistryImpl(builtInPolicies)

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
    fun `test that provideBuiltInNodeSourceUiPolicies contributes exactly one policy for each companion constant`() {
        assertThat(builtInPolicies.map { it.type }).containsExactlyElementsIn(builtInTypes())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that sortOptions matches the sort options of each source`(type: NodeSourceType) {
        assertThat(registry[type].sortOptions)
            .containsExactlyElementsIn(expectedSortOptions(type))
            .inOrder()
    }

    /**
     * Folders inside a shared source are ordinary folders, so they use the Cloud Drive options.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that folderSortOptions matches the Cloud Drive options for shared sources`(
        type: NodeSourceType,
    ) {
        val sharedTypes = setOf(
            NodeSourceType.INCOMING_SHARES,
            NodeSourceType.OUTGOING_SHARES,
            NodeSourceType.LINKS,
        )
        val expectedSourceType = if (type in sharedTypes) NodeSourceType.CLOUD_DRIVE else type

        assertThat(registry[type].folderSortOptions)
            .containsExactlyElementsIn(expectedSortOptions(expectedSourceType))
            .inOrder()
    }

    private fun expectedSortOptions(type: NodeSourceType): List<NodeSortOption> = when (type) {
        NodeSourceType.INCOMING_SHARES -> listOf(
            NodeSortOption.Name,
            NodeSortOption.Created,
            NodeSortOption.Modified,
            NodeSortOption.Size,
        )

        NodeSourceType.OUTGOING_SHARES -> listOf(
            NodeSortOption.Name,
            NodeSortOption.Favourite,
            NodeSortOption.Label,
            NodeSortOption.ShareCreated,
            NodeSortOption.Modified,
            NodeSortOption.Size,
        )

        NodeSourceType.LINKS -> listOf(
            NodeSortOption.Name,
            NodeSortOption.Favourite,
            NodeSortOption.Label,
            NodeSortOption.LinkCreated,
            NodeSortOption.Modified,
            NodeSortOption.Size,
        )

        NodeSourceType.OFFLINE -> listOf(
            NodeSortOption.Name,
            NodeSortOption.Size,
            NodeSortOption.Modified,
        )

        NodeSourceType.VIDEO_PLAYLISTS -> listOf(
            NodeSortOption.Name,
            NodeSortOption.Created,
            NodeSortOption.Modified,
        )

        NodeSourceType.CONTINUE_WHERE_LEFT_OFF -> listOf(
            NodeSortOption.Name,
            NodeSortOption.LastAccessed,
        )

        else -> listOf(
            NodeSortOption.Name,
            NodeSortOption.Favourite,
            NodeSortOption.Label,
            NodeSortOption.Created,
            NodeSortOption.Modified,
            NodeSortOption.Size,
        )
    }

    /**
     * Copy of NodeSourceTypeToViewTypeMapper. The mapper is in :core:ui-components:node-components,
     * which this module cannot see.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that legacyViewType matches NodeSourceTypeToViewTypeMapper`(type: NodeSourceType) {
        val expected = when (type) {
            NodeSourceType.CLOUD_DRIVE, NodeSourceType.HOME -> NodeSourceTypeInt.FILE_BROWSER_ADAPTER
            NodeSourceType.RUBBISH_BIN -> NodeSourceTypeInt.RUBBISH_BIN_ADAPTER
            NodeSourceType.LINKS -> NodeSourceTypeInt.LINKS_ADAPTER
            NodeSourceType.INCOMING_SHARES -> NodeSourceTypeInt.INCOMING_SHARES_ADAPTER
            NodeSourceType.OUTGOING_SHARES -> NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER
            NodeSourceType.BACKUPS -> NodeSourceTypeInt.BACKUPS_ADAPTER
            NodeSourceType.FAVOURITES -> NodeSourceTypeInt.FAVOURITES_ADAPTER
            NodeSourceType.DOCUMENTS -> NodeSourceTypeInt.DOCUMENTS_BROWSE_ADAPTER
            NodeSourceType.AUDIO -> NodeSourceTypeInt.AUDIO_BROWSE_ADAPTER
            NodeSourceType.VIDEOS -> NodeSourceTypeInt.VIDEO_BROWSE_ADAPTER
            NodeSourceType.SEARCH -> NodeSourceTypeInt.SEARCH_BY_ADAPTER
            NodeSourceType.VIDEO_PLAYLISTS -> NodeSourceTypeInt.VIDEO_PLAYLISTS_ADAPTER
            NodeSourceType.VIDEO_RECENTLY_WATCHED -> NodeSourceTypeInt.VIDEO_RECENTLY_WATCHED_ADAPTER
            NodeSourceType.CHAT -> NodeSourceTypeInt.CHAT_ADAPTER
            NodeSourceType.RECENTS_BUCKET -> NodeSourceTypeInt.RECENTS_BUCKET_ADAPTER
            NodeSourceType.FOLDER_LINK -> NodeSourceTypeInt.FOLDER_LINK_ADAPTER
            NodeSourceType.FILE_LINK -> NodeSourceTypeInt.FILE_LINK_ADAPTER
            else -> null
        }

        assertThat(registry[type].legacyViewType).isEqualTo(expected)
    }

    /**
     * Copy of SearchPlaceholderMapper. The mapper is in :feature:cloud-drive:cloud-drive, which
     * this module cannot see.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that searchPlaceholder matches SearchPlaceholderMapper`(type: NodeSourceType) {
        val expected = when (type) {
            NodeSourceType.CLOUD_DRIVE -> sharedR.string.search_placeholder_cloud_drive
            NodeSourceType.RUBBISH_BIN -> sharedR.string.search_placeholder_rubbish_bin
            NodeSourceType.HOME -> sharedR.string.search_placeholder_cloud_drive
            NodeSourceType.INCOMING_SHARES -> sharedR.string.search_placeholder_incoming_shares
            NodeSourceType.OUTGOING_SHARES -> sharedR.string.search_placeholder_outgoing_shares
            NodeSourceType.LINKS -> sharedR.string.search_placeholder_links
            NodeSourceType.FAVOURITES -> sharedR.string.search_placeholder_favourites
            NodeSourceType.DOCUMENTS -> sharedR.string.search_placeholder_documents
            NodeSourceType.AUDIO -> sharedR.string.search_placeholder_audios
            NodeSourceType.VIDEOS -> sharedR.string.search_placeholder_videos
            NodeSourceType.BACKUPS -> sharedR.string.search_placeholder_backups
            else -> sharedR.string.search_bar_placeholder_text
        }

        assertThat(registry[type].searchPlaceholder).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that allowsUpload is false only for the rubbish bin, favourites and audio`(
        type: NodeSourceType,
    ) {
        val expected = type !in setOf(
            NodeSourceType.RUBBISH_BIN,
            NodeSourceType.FAVOURITES,
            NodeSourceType.AUDIO,
        )

        assertThat(registry[type].allowsUpload).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that offersMediaDiscovery is true only for the Cloud Drive`(type: NodeSourceType) {
        assertThat(registry[type].offersMediaDiscovery)
            .isEqualTo(type == NodeSourceType.CLOUD_DRIVE)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that offersImportFromAnotherCloud is true only for the Cloud Drive`(type: NodeSourceType) {
        assertThat(registry[type].offersImportFromAnotherCloud)
            .isEqualTo(type == NodeSourceType.CLOUD_DRIVE)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that showsContactVerificationBanner is true only for incoming shares`(
        type: NodeSourceType,
    ) {
        assertThat(registry[type].showsContactVerificationBanner)
            .isEqualTo(type == NodeSourceType.INCOMING_SHARES)
    }
}
