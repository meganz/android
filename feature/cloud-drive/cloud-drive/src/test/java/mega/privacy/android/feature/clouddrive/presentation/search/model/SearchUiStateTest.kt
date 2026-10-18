package mega.privacy.android.feature.clouddrive.presentation.search.model

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.shared.nodes.model.NodeUiItem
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
    fun `test that visibleItemsCount returns total count when all items are visible`() {
        val items = createTestItems(
            selected = listOf(false, false, false),
            sensitive = listOf(false, false, false)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = true,
            isHiddenNodesEnabled = true
        )

        assertThat(state.visibleItemsCount).isEqualTo(3)
    }

    @Test
    fun `test that visibleItemsCount returns total count when hidden nodes disabled`() {
        val items = createTestItems(
            selected = listOf(false, false, false),
            sensitive = listOf(true, false, true)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = false,
            isHiddenNodesEnabled = false
        )

        assertThat(state.visibleItemsCount).isEqualTo(3)
    }

    @Test
    fun `test that visibleItemsCount filters out sensitive items when hidden nodes enabled`() {
        val items = createTestItems(
            selected = listOf(false, false, false),
            sensitive = listOf(true, false, true)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.visibleItemsCount).isEqualTo(1)
    }

    @Test
    fun `test that selectedItemsCount returns correct count when all items are visible`() {
        val items = createTestItems(
            selected = listOf(true, false, true),
            sensitive = listOf(false, false, false)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = true,
            isHiddenNodesEnabled = true
        )

        assertThat(state.selectedItemsCount).isEqualTo(2)
    }

    @Test
    fun `test that selectedItemsCount returns zero when all selected items are sensitive`() {
        val items = createTestItems(
            selected = listOf(true, false, true),
            sensitive = listOf(true, false, true)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.selectedItemsCount).isEqualTo(0)
    }

    @Test
    fun `test that selectedItemsCount returns correct count with mixed sensitive and selected items`() {
        val items = createTestItems(
            selected = listOf(true, true, false, true),
            sensitive = listOf(false, true, false, true)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.selectedItemsCount).isEqualTo(1)
    }

    @Test
    fun `test that isInSelectionMode returns false when no items are selected`() {
        val items = createTestItems(
            selected = listOf(false, false, false),
            sensitive = listOf(false, false, false)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.isInSelectionMode).isFalse()
    }

    @Test
    fun `test that isInSelectionMode returns true when visible items are selected`() {
        val items = createTestItems(
            selected = listOf(true, false, false),
            sensitive = listOf(false, false, false)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.isInSelectionMode).isTrue()
    }

    @Test
    fun `test that isInSelectionMode returns false when only sensitive items are selected`() {
        val items = createTestItems(
            selected = listOf(true, false, false),
            sensitive = listOf(true, false, false)
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.isInSelectionMode).isFalse()
    }

    @Test
    fun `test that isEmpty returns true when no visible items and not loading and searchedQuery is not empty`() {
        val items = createTestItems(
            selected = listOf(),
            sensitive = listOf()
        )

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
        val items = createTestItems(
            selected = listOf(),
            sensitive = listOf()
        )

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
        val items = createTestItems(
            selected = listOf(false),
            sensitive = listOf(false)
        )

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
    fun `test that complex scenario with mixed states works correctly`() {
        val items = createTestItems(
            selected = listOf(true, false, true, false, true),
            sensitive = listOf(false, true, false, true, false)
        )

        val state = SearchUiState(
            items = items,
            nodesLoadingState = NodesLoadingState.FullyLoaded,
            isHiddenNodeSettingsLoading = false,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        // Only non-sensitive items are visible (items 0, 2, 4)
        assertThat(state.visibleItemsCount).isEqualTo(3)
        // Only selected non-sensitive items (items 0, 2, 4 are selected and non-sensitive)
        assertThat(state.selectedItemsCount).isEqualTo(3)
        assertThat(state.isInSelectionMode).isTrue()
        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun `test that edge case with empty items list works correctly`() {
        val state = SearchUiState(
            items = emptyList(),
            searchedQuery = "test",
            nodesLoadingState = NodesLoadingState.FullyLoaded,
            isHiddenNodeSettingsLoading = false,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true
        )

        assertThat(state.visibleItemsCount).isEqualTo(0)
        assertThat(state.selectedItemsCount).isEqualTo(0)
        assertThat(state.isInSelectionMode).isFalse()
        assertThat(state.isEmpty).isTrue()
    }

    @Test
    fun `test that isAllSelected is true when all items are selected`() {
        val items = createTestItems(
            selected = listOf(true, true, true),
            sensitive = listOf(false, false, false)
        )

        val state = SearchUiState(items = items)

        assertThat(state.isAllSelected).isTrue()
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
            createTestItems(selected = listOf(false), sensitive = listOf(false)).first(),
            createFileItem(id = 20L, type = VideoFileTypeInfo("video/mp4", "mp4", 1.seconds)),
            createFileItem(id = 5L, type = StaticImageFileTypeInfo("image/png", "png")),
        )

        val state = SearchUiState(items = items)

        assertThat(state.visibleMediaNodeIds).containsExactly(30L, 20L, 5L).inOrder()
    }

    @Test
    fun `test that visibleMediaNodeIds excludes sensitive items when hidden nodes are not shown`() {
        val image = StaticImageFileTypeInfo("image/jpeg", "jpg")
        val items = listOf(
            createFileItem(id = 1L, type = image, isSensitive = true),
            createFileItem(id = 2L, type = image),
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = false,
            isHiddenNodesEnabled = true,
        )

        assertThat(state.visibleMediaNodeIds).containsExactly(2L)
    }

    @Test
    fun `test that visibleMediaNodeIds includes sensitive items when hidden nodes are shown`() {
        val image = StaticImageFileTypeInfo("image/jpeg", "jpg")
        val items = listOf(
            createFileItem(id = 1L, type = image, isSensitive = true),
            createFileItem(id = 2L, type = image),
        )

        val state = SearchUiState(
            items = items,
            showHiddenNodes = true,
            isHiddenNodesEnabled = true,
        )

        assertThat(state.visibleMediaNodeIds).containsExactly(1L, 2L).inOrder()
    }

    private fun createFileItem(
        id: Long,
        type: FileTypeInfo,
        isSensitive: Boolean = false,
    ): NodeUiItem<TypedNode> {
        val node = mock<TypedFileNode> {
            on { this.id } doReturn NodeId(id)
            on { this.type } doReturn type
        }
        return NodeUiItem(node = node, isSelected = false, isSensitive = isSensitive)
    }

    private fun createTestItems(
        selected: List<Boolean>,
        sensitive: List<Boolean>,
    ): List<NodeUiItem<TypedNode>> {
        require(selected.size == sensitive.size) { "Lists must have same size" }

        return selected.zip(sensitive).mapIndexed { index, (isSelected, isSensitive) ->
            val node = mock<TypedFolderNode> {
                on { id } doReturn NodeId((index + 1).toLong())
                on { name } doReturn "Item ${index + 1}"
            }

            NodeUiItem(
                node = node,
                isSelected = isSelected,
                isSensitive = isSensitive
            )
        }
    }
}