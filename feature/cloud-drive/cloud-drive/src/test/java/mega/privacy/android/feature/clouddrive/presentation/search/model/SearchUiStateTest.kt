package mega.privacy.android.feature.clouddrive.presentation.search.model

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import kotlin.time.Duration.Companion.seconds

class SearchUiStateTest {

    @Test
    fun `test that isFilterAllowed returns true for cloud drive, home and folder link source types`() {
        val allowed = listOf(
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.HOME,
            NodeSourceType.FOLDER_LINK,
        )
        listOf(
            NodeSourceType.HOME,
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.LINKS,
            NodeSourceType.RUBBISH_BIN,
            NodeSourceType.BACKUPS,
            NodeSourceType.OUTGOING_SHARES,
            NodeSourceType.INCOMING_SHARES,
            NodeSourceType.FAVOURITES,
            NodeSourceType.DOCUMENTS,
            NodeSourceType.AUDIO,
            NodeSourceType.OTHER,
            NodeSourceType.OFFLINE,
            NodeSourceType.VIDEOS,
            NodeSourceType.SEARCH,
            NodeSourceType.VIDEO_PLAYLISTS,
            NodeSourceType.RECENTS_BUCKET,
            NodeSourceType.TIMELINE,
            NodeSourceType.VIDEO_RECENTLY_WATCHED,
            NodeSourceType.FOLDER_LINK,
            NodeSourceType.FILE_LINK,
            NodeSourceType.CHAT,
            NodeSourceType.MEDIA_PLAYER_DEFAULT,
            NodeSourceType.MEDIA_PLAYER_VERSIONS,
            NodeSourceType.VERSIONS,
            NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER,
            NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
            NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
            NodeSourceType.ZIP_BROWSER,
        ).forEach { sourceType ->
            val state = SearchUiState(nodeSourceType = sourceType)
            assertThat(state.isFilterAllowed).isEqualTo(sourceType in allowed)
        }
    }

    @Test
    fun `test that isEmpty returns true when no visible items and not loading and searchedQuery is not empty`() {
        val items = createTestItems(0)

        val state = SearchUiState(
            items = items,
            searchedQuery = "test",
            nodesLoadingState = NodesLoadingState.FullyLoaded,
            isHiddenNodeSettingsLoading = false,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.isEmpty).isTrue()
    }

    @Test
    fun `test that isEmpty returns false when no visible items but loading`() {
        val items = createTestItems(0)

        val state = SearchUiState(
            items = items,
            searchedQuery = "test",
            nodesLoadingState = NodesLoadingState.Loading,
            isHiddenNodeSettingsLoading = false,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun `test that isEmpty returns false when searchedQuery is empty`() {
        val state = SearchUiState(
            items = emptyList(),
            searchedQuery = "",
            nodesLoadingState = NodesLoadingState.FullyLoaded,
            isHiddenNodeSettingsLoading = false
        )

        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun `test that isEmpty returns false when has visible items`() {
        val items = createTestItems(1)

        val state = SearchUiState(
            items = items,
            nodesLoadingState = NodesLoadingState.FullyLoaded,
            isHiddenNodeSettingsLoading = false,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun `test that isPreSearch returns true when nodesLoadingState is Idle and searchText is empty`() {
        val state = SearchUiState(
            searchText = "",
            searchedQuery = "",
            nodesLoadingState = NodesLoadingState.Idle
        )

        assertThat(state.isPreSearch).isTrue()
    }

    @Test
    fun `test that isPreSearch returns true when nodesLoadingState is Idle and searchedQuery is empty`() {
        val state = SearchUiState(
            searchText = "test",
            searchedQuery = "",
            nodesLoadingState = NodesLoadingState.Idle
        )

        assertThat(state.isPreSearch).isTrue()
    }

    @Test
    fun `test that isPreSearch returns false when search has been performed`() {
        val state = SearchUiState(
            searchText = "test",
            searchedQuery = "test",
            nodesLoadingState = NodesLoadingState.FullyLoaded
        )

        assertThat(state.isPreSearch).isFalse()
    }

    @Test
    fun `test that isPreSearch returns false when loading`() {
        val state = SearchUiState(
            searchText = "test",
            searchedQuery = "",
            nodesLoadingState = NodesLoadingState.Loading
        )

        assertThat(state.isPreSearch).isFalse()
    }

    @Test
    fun `test that visibleMediaNodeIds returns image and video ids in display order`() {
        val items = listOf(
            createFileItem(id = 30L, type = StaticImageFileTypeInfo("image/jpeg", "jpg")),
            createFileItem(id = 10L, type = PdfFileTypeInfo),
            createTestItems(1).first(),
            createFileItem(id = 20L, type = VideoFileTypeInfo("video/mp4", "mp4", 1.seconds)),
            createFileItem(id = 5L, type = StaticImageFileTypeInfo("image/png", "png")),
        )

        val state = SearchUiState(items = items)

        assertThat(state.visibleMediaNodeIds).containsExactly(30L, 20L, 5L).inOrder()
    }

    private fun createFileItem(
        id: Long,
        type: FileTypeInfo,
    ): NodeViewItem<TypedNode> {
        val node = mock<TypedFileNode> {
            on { this.id } doReturn NodeId(id)
            on { this.type } doReturn type
        }
        return NodeViewItem(node = node)
    }

    private fun createTestItems(count: Int): List<NodeViewItem<TypedNode>> =
        List(count) { index ->
            val node = mock<TypedFolderNode> {
                on { id } doReturn NodeId((index + 1).toLong())
                on { name } doReturn "Item ${index + 1}"
            }
            NodeViewItem(node = node)
        }
}