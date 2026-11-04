package mega.privacy.android.feature.cloudexplorer.presentation.components

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.GifFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.components.previewdata.previewFileNodeUiItem
import mega.privacy.android.shared.nodes.components.previewdata.previewFolderNodeUiItem
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SelectableNodeIdsTest {
    private val folder = previewFolderNodeUiItem(FOLDER_ID.longValue)
    private val file = previewFileNodeUiItem(FILE_ID.longValue)

    @Test
    fun `test that folders are excluded by default`() {
        val result = selectableNodeIds(
            items = listOf(folder, file),
            disabledNodeIds = emptySet(),
            videosOnly = false,
        )

        assertThat(result).containsExactly(FILE_ID)
    }

    @Test
    fun `test that folders are included when folder selection is allowed`() {
        val result = selectableNodeIds(
            items = listOf(folder, file),
            disabledNodeIds = emptySet(),
            videosOnly = false,
            allowsFolderSelection = true,
        )

        assertThat(result).containsExactly(FOLDER_ID, FILE_ID)
    }

    @Test
    fun `test that selectableNodeIds excludes GIF and non-image files when images only`() {
        val image = fileItem(IMAGE_ID, StaticImageFileTypeInfo("image/jpeg", "jpg"))
        val gif = fileItem(GIF_ID, GifFileTypeInfo("image/gif", "gif"))

        val result = selectableNodeIds(
            items = listOf(folder, file, image, gif),
            disabledNodeIds = emptySet(),
            videosOnly = false,
            imagesOnly = true,
        )

        assertThat(result).containsExactly(IMAGE_ID)
    }

    private fun fileItem(id: NodeId, type: FileTypeInfo): NodeViewItem<TypedNode> =
        previewFileNodeUiItem(id.longValue).copy(
            node = mock<TypedFileNode> {
                on { this.id } doReturn id
                on { this.type } doReturn type
            },
        )

    private companion object {
        val FOLDER_ID = NodeId(1L)
        val FILE_ID = NodeId(10L)
        val IMAGE_ID = NodeId(20L)
        val GIF_ID = NodeId(30L)
    }
}
