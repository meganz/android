package mega.privacy.android.core.nodecomponents.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.nodecomponents.policy.builtInNodeSourceUiPolicyRegistry
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeSourceTypeToViewTypeMapperTest {
    private val underTest = NodeSourceTypeToViewTypeMapper(builtInNodeSourceUiPolicyRegistry())

    @ParameterizedTest(name = "NodeSourceType {0} maps to {1}")
    @MethodSource("provideNodeSourceTypeMappings")
    fun `test that nodeSource type maps to expected view type`(
        nodeSourceType: NodeSourceType,
        expected: Int?,
    ) {
        val actual = underTest(nodeSourceType)
        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that invoke returns the legacy view type of a source that another module contributes`() {
        val featureSource = NodeSourceType("FEATURE_OWNED_SOURCE")
        val featurePolicy = NodeSourceUiPolicy(
            type = featureSource,
            sortOptions = emptyList(),
            folderSortOptions = emptyList(),
            legacyViewType = NodeSourceTypeInt.FILE_BROWSER_ADAPTER,
            searchPlaceholder = null,
            allowsUpload = true,
            offersMediaDiscovery = false,
            showsContactVerificationBanner = false,
            offersImportFromAnotherCloud = false,
        )
        val registry = NodeSourceUiPolicyRegistryImpl(
            BuiltInNodeSourceUiPolicies.policies + featurePolicy
        )

        assertThat(NodeSourceTypeToViewTypeMapper(registry)(featureSource))
            .isEqualTo(NodeSourceTypeInt.FILE_BROWSER_ADAPTER)
    }

    private fun provideNodeSourceTypeMappings() = Stream.of(
        Arguments.of(NodeSourceType.CLOUD_DRIVE, NodeSourceTypeInt.FILE_BROWSER_ADAPTER),
        Arguments.of(NodeSourceType.HOME, NodeSourceTypeInt.FILE_BROWSER_ADAPTER),
        Arguments.of(NodeSourceType.RUBBISH_BIN, NodeSourceTypeInt.RUBBISH_BIN_ADAPTER),
        Arguments.of(NodeSourceType.LINKS, NodeSourceTypeInt.LINKS_ADAPTER),
        Arguments.of(NodeSourceType.INCOMING_SHARES, NodeSourceTypeInt.INCOMING_SHARES_ADAPTER),
        Arguments.of(NodeSourceType.OUTGOING_SHARES, NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER),
        Arguments.of(NodeSourceType.BACKUPS, NodeSourceTypeInt.BACKUPS_ADAPTER),
        Arguments.of(NodeSourceType.FAVOURITES, NodeSourceTypeInt.FAVOURITES_ADAPTER),
        Arguments.of(NodeSourceType.DOCUMENTS, NodeSourceTypeInt.DOCUMENTS_BROWSE_ADAPTER),
        Arguments.of(NodeSourceType.AUDIO, NodeSourceTypeInt.AUDIO_BROWSE_ADAPTER),
        Arguments.of(NodeSourceType.VIDEOS, NodeSourceTypeInt.VIDEO_BROWSE_ADAPTER),
        Arguments.of(NodeSourceType.SEARCH, NodeSourceTypeInt.SEARCH_BY_ADAPTER),
        Arguments.of(NodeSourceType.VIDEO_PLAYLISTS, NodeSourceTypeInt.VIDEO_PLAYLISTS_ADAPTER),
        Arguments.of(NodeSourceType.CHAT, NodeSourceTypeInt.CHAT_ADAPTER),
        Arguments.of(
            NodeSourceType.VIDEO_RECENTLY_WATCHED,
            NodeSourceTypeInt.VIDEO_RECENTLY_WATCHED_ADAPTER
        ),
        Arguments.of(NodeSourceType.RECENTS_BUCKET, NodeSourceTypeInt.RECENTS_BUCKET_ADAPTER),
        Arguments.of(NodeSourceType.FOLDER_LINK, NodeSourceTypeInt.FOLDER_LINK_ADAPTER),
        Arguments.of(NodeSourceType.FILE_LINK, NodeSourceTypeInt.FILE_LINK_ADAPTER),
        Arguments.of(NodeSourceType.OFFLINE, null),
        Arguments.of(NodeSourceType.OTHER, null),
        Arguments.of(NodeSourceType.TIMELINE, null),
        Arguments.of(NodeSourceType.MEDIA_PLAYER_DEFAULT, null),
        Arguments.of(NodeSourceType.MEDIA_PLAYER_VERSIONS, null),
        Arguments.of(NodeSourceType.VERSIONS, null),
        Arguments.of(NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER, null),
        Arguments.of(NodeSourceType.MEDIA_PLAYER_ZIP_FILE, null),
        Arguments.of(NodeSourceType.CONTINUE_WHERE_LEFT_OFF, null),
    )
}
