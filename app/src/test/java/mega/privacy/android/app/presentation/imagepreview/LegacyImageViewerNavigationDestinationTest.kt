package mega.privacy.android.app.presentation.imagepreview

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.imagepreview.fetcher.FolderLinkImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.FolderLinkMediaDiscoveryImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.navigation.destination.LegacyImageViewerNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import org.junit.jupiter.api.Test

class LegacyImageViewerNavigationDestinationTest {

    @Test
    fun `test that folderLinkImagePreviewFetcher uses the folder link source when node ids are not set`() {
        val key = LegacyImageViewerNavKey(
            nodeHandle = NODE_HANDLE,
            parentNodeHandle = PARENT_HANDLE,
            nodeSourceType = NodeSourceTypeInt.FOLDER_LINK_ADAPTER,
        )

        val (source, params) = folderLinkImagePreviewFetcher(key)

        assertThat(source).isEqualTo(ImagePreviewFetcherSource.FOLDER_LINK)
        assertThat(params).containsExactly(FolderLinkImageNodeFetcher.PARENT_ID, PARENT_HANDLE)
    }

    @Test
    fun `test that folderLinkImagePreviewFetcher uses the media discovery source when node ids are set`() {
        val nodeIds = listOf(3L, 1L, 2L)
        val key = LegacyImageViewerNavKey(
            nodeHandle = NODE_HANDLE,
            parentNodeHandle = PARENT_HANDLE,
            nodeSourceType = NodeSourceTypeInt.FOLDER_LINK_ADAPTER,
            nodeIds = nodeIds,
            preserveNodeIdsOrder = true,
        )

        val (source, params) = folderLinkImagePreviewFetcher(key)

        assertThat(source).isEqualTo(ImagePreviewFetcherSource.FOLDER_LINK_MEDIA_DISCOVERY)
        assertThat(params[FolderLinkMediaDiscoveryImageNodeFetcher.PARENT_ID])
            .isEqualTo(PARENT_HANDLE)
        assertThat(params[FolderLinkMediaDiscoveryImageNodeFetcher.NODE_IDS] as LongArray)
            .asList().containsExactlyElementsIn(nodeIds).inOrder()
        assertThat(params[FolderLinkMediaDiscoveryImageNodeFetcher.PRESERVE_ORDER])
            .isEqualTo(true)
    }

    companion object {
        private const val NODE_HANDLE = 1L
        private const val PARENT_HANDLE = 100L
    }
}
