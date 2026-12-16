package mega.privacy.android.feature.photos.presentation.mediadiscovery

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.navigation.destination.LegacyImageViewerNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MediaDiscoveryImageViewerNavKeyTest {

    private val nodeHandle = 2L
    private val folderId = 100L
    private val folderLinkUrl = "https://mega.nz/folder/abc#def"
    private val displayedMediaIds = listOf(3L, 2L, 1L)

    @Test
    fun `test that mediaDiscoveryImageViewerNavKey returns a folder link key when fromFolderLink is true`() {
        val actual = mediaDiscoveryImageViewerNavKey(
            nodeHandle = nodeHandle,
            folderId = folderId,
            fromFolderLink = true,
            folderLinkUrl = folderLinkUrl,
            displayedMediaIds = displayedMediaIds,
        )

        assertThat(actual).isEqualTo(
            LegacyImageViewerNavKey(
                nodeHandle = nodeHandle,
                parentNodeHandle = folderId,
                nodeSourceType = NodeSourceTypeInt.FOLDER_LINK_ADAPTER,
                nodeIds = displayedMediaIds,
                url = folderLinkUrl,
                preserveNodeIdsOrder = true,
            )
        )
    }

    @Test
    fun `test that mediaDiscoveryImageViewerNavKey returns a key without source type when fromFolderLink is false`() {
        val actual = mediaDiscoveryImageViewerNavKey(
            nodeHandle = nodeHandle,
            folderId = folderId,
            fromFolderLink = false,
            folderLinkUrl = null,
            displayedMediaIds = displayedMediaIds,
        )

        assertThat(actual).isEqualTo(
            LegacyImageViewerNavKey(
                nodeHandle = nodeHandle,
                parentNodeHandle = -1L,
                nodeIds = displayedMediaIds,
                preserveNodeIdsOrder = true,
            )
        )
    }
}
