package mega.privacy.android.feature.clouddrive.presentation.search.mapper

import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

/**
 * Test class for [SearchPlaceholderMapper]
 *
 * The built-in UI policies are internal to :shared:nodes, so this test registers its own policies.
 * NodeSourceUiPolicyModuleTest checks the search placeholder of each built-in source.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SearchPlaceholderMapperTest {
    private lateinit var underTest: SearchPlaceholderMapper

    private val featureSourceType = NodeSourceType("FEATURE_SOURCE")
    private val sourceWithoutPlaceholder = NodeSourceType("SOURCE_WITHOUT_PLACEHOLDER")

    @BeforeEach
    fun setUp() {
        underTest = SearchPlaceholderMapper(
            nodeSourceUiPolicyRegistry = NodeSourceUiPolicyRegistryImpl(
                setOf(
                    uiPolicy(
                        NodeSourceType.CLOUD_DRIVE,
                        sharedR.string.search_placeholder_cloud_drive,
                    ),
                    uiPolicy(
                        NodeSourceType.RUBBISH_BIN,
                        sharedR.string.search_placeholder_rubbish_bin,
                    ),
                    uiPolicy(featureSourceType, sharedR.string.search_placeholder_links),
                    uiPolicy(sourceWithoutPlaceholder, null),
                )
            )
        )
    }

    @Test
    fun `test that invoke returns the folder placeholder when nodeName is provided`() {
        val nodeName = "My Folder"
        val result = underTest(
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            nodeName = nodeName,
        )

        assertThat(result).isInstanceOf(LocalizedText.StringRes::class.java)
        val stringRes = result as LocalizedText.StringRes
        assertThat(stringRes.resId).isEqualTo(sharedR.string.search_placeholder_folder)
        assertThat(stringRes.formatArgs).containsExactly(nodeName)
    }

    @Test
    fun `test that invoke returns the folder placeholder when the source has no policy and nodeName is provided`() {
        val result = underTest(
            nodeSourceType = NodeSourceType.BACKUPS,
            nodeName = "My Folder",
        )

        assertThat(result.resId).isEqualTo(sharedR.string.search_placeholder_folder)
    }

    @ParameterizedTest(name = "when node source type is {0} and nodeName is \"{1}\"")
    @MethodSource("provideSourcePlaceholderParameters")
    fun `test that invoke returns the placeholder of the source policy when nodeName is null or empty`(
        nodeSourceType: NodeSourceType,
        nodeName: String?,
        expectedResId: Int,
    ) {
        val result = underTest(
            nodeSourceType = nodeSourceType,
            nodeName = nodeName,
        )

        assertThat(result.resId).isEqualTo(expectedResId)
        assertThat(result.formatArgs).isEmpty()
    }

    @Test
    fun `test that invoke returns the default placeholder when the source policy has no placeholder`() {
        val result = underTest(
            nodeSourceType = sourceWithoutPlaceholder,
            nodeName = null,
        )

        assertThat(result.resId).isEqualTo(sharedR.string.search_bar_placeholder_text)
    }

    @Test
    fun `test that invoke throws when the source has no policy and nodeName is null`() {
        assertThrows<IllegalStateException> {
            underTest(
                nodeSourceType = NodeSourceType.BACKUPS,
                nodeName = null,
            )
        }
    }

    private fun provideSourcePlaceholderParameters() = Stream.of(
        Arguments.of(NodeSourceType.CLOUD_DRIVE, null, sharedR.string.search_placeholder_cloud_drive),
        Arguments.of(NodeSourceType.CLOUD_DRIVE, "", sharedR.string.search_placeholder_cloud_drive),
        Arguments.of(NodeSourceType.RUBBISH_BIN, null, sharedR.string.search_placeholder_rubbish_bin),
        Arguments.of(featureSourceType, null, sharedR.string.search_placeholder_links),
    )

    private fun uiPolicy(type: NodeSourceType, searchPlaceholder: Int?) = NodeSourceUiPolicy(
        type = type,
        sortOptions = listOf(NodeSortOption.Name),
        folderSortOptions = listOf(NodeSortOption.Name),
        legacyViewType = null,
        searchPlaceholder = searchPlaceholder,
        allowsUpload = true,
        offersMediaDiscovery = false,
        showsContactVerificationBanner = false,
        offersImportFromAnotherCloud = false,
    )
}
