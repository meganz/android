package mega.privacy.mobile.home.presentation.recents.bucket.model

import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.nodes.model.NodeViewItem
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RecentsBucketUiStateTest {

    private val testNodeSourceType = NodeSourceType.CLOUD_DRIVE

    private fun createMockFileNode(
        name: String = "testFile.txt",
        id: Long = 1L,
    ): TypedFileNode = mock {
        on { it.name }.thenReturn(name)
        on { it.id }.thenReturn(NodeId(id))
        val fileTypeInfo = TextFileTypeInfo("text/plain", "txt")
        on { it.type }.thenReturn(fileTypeInfo)
    }

    private fun createNodeItem(node: TypedFileNode): NodeViewItem<TypedNode> =
        NodeViewItem(node = node)

    @Test
    fun `test that isEmpty returns true when fileCount is zero and not loading`() {
        val state = RecentsBucketUiState(
            fileCount = 0,
            isLoading = false,
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
        )
        assertThat(state.isEmpty).isTrue()
    }

    @Test
    fun `test that isEmpty returns false when items count is greater than zero`() {
        val state = RecentsBucketUiState(
            fileCount = 1,
            items = listOf(mock(), mock()),
            isLoading = false,
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
        )
        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun `test that isEmpty returns false when loading`() {
        val state = RecentsBucketUiState(
            fileCount = 0,
            isLoading = true,
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
        )
        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun `test that isEmpty returns false when fileCount is greater than zero and loading`() {
        val state = RecentsBucketUiState(
            fileCount = 3,
            isLoading = true,
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
        )
        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun `test that default values are set correctly`() {
        val state = RecentsBucketUiState(
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
        )

        assertThat(state.items).isEmpty()
        assertThat(state.isMediaBucket).isFalse()
        assertThat(state.isLoading).isTrue()
        assertThat(state.fileCount).isEqualTo(0)
        assertThat(state.timestamp).isEqualTo(0L)
        assertThat(state.parentFolderName).isEqualTo(LocalizedText.Literal(""))
        assertThat(state.parentFolderHandle).isEqualTo(-1L)
        assertThat(state.isHiddenNodesEnabled).isFalse()
        assertThat(state.showHiddenNodes).isFalse()
        assertThat(state.excludeSensitives).isFalse()
        assertThat(state.navigateBack).isEqualTo(consumed)
    }

    @Test
    fun `test that all properties can be set correctly`() {
        val node1 = createMockFileNode(name = "file1.txt", id = 1L)
        val item1 = createNodeItem(node1)
        val parentFolderName = LocalizedText.Literal("Test Folder")

        val state = RecentsBucketUiState(
            items = listOf(item1),
            isMediaBucket = true,
            isLoading = false,
            fileCount = 5,
            timestamp = 1234567890L,
            parentFolderName = parentFolderName,
            parentFolderHandle = 999L,
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
            isHiddenNodesEnabled = true,
            showHiddenNodes = false,
            navigateBack = triggered
        )

        assertThat(state.items).hasSize(1)
        assertThat(state.isMediaBucket).isTrue()
        assertThat(state.isLoading).isFalse()
        assertThat(state.fileCount).isEqualTo(5)
        assertThat(state.timestamp).isEqualTo(1234567890L)
        assertThat(state.parentFolderName).isEqualTo(parentFolderName)
        assertThat(state.parentFolderHandle).isEqualTo(999L)
        assertThat(state.isHiddenNodesEnabled).isTrue()
        assertThat(state.showHiddenNodes).isFalse()
        assertThat(state.excludeSensitives).isTrue()
        assertThat(state.navigateBack).isEqualTo(triggered)
    }

    @Test
    fun `test that excludeSensitives is true when isHiddenNodesEnabled is true and showHiddenNodes is false`() {
        val state = RecentsBucketUiState(
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
            isHiddenNodesEnabled = true,
            showHiddenNodes = false,
        )
        assertThat(state.excludeSensitives).isTrue()
    }

    @Test
    fun `test that excludeSensitives is false when isHiddenNodesEnabled is true and showHiddenNodes is true`() {
        val state = RecentsBucketUiState(
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
            isHiddenNodesEnabled = true,
            showHiddenNodes = true,
        )
        assertThat(state.excludeSensitives).isFalse()
    }

    @Test
    fun `test that excludeSensitives is false when isHiddenNodesEnabled is false`() {
        val state = RecentsBucketUiState(
            nodeSourceType = testNodeSourceType,
            isSharedSource = false,
            isHiddenNodesEnabled = false,
            showHiddenNodes = false,
        )
        assertThat(state.excludeSensitives).isFalse()
    }
}

