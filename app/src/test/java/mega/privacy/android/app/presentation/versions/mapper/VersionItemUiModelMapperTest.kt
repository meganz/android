package mega.privacy.android.app.presentation.versions.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.nodes.model.NodeSubtitleText
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

class VersionItemUiModelMapperTest {
    private lateinit var underTest: VersionItemUiModelMapper

    private val fileTypeIconMapper = mock<FileTypeIconMapper>()

    @BeforeEach
    fun setUp() {
        underTest = VersionItemUiModelMapper(
            fileTypeIconMapper = fileTypeIconMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(fileTypeIconMapper)
    }

    @Test
    fun `test that invoke maps the fields of the version`() {
        whenever(fileTypeIconMapper("jpg")).thenReturn(ICON)
        val version = createFileNode(id = 1L, name = "photo.jpg", size = 100L, time = 200L)

        val result = underTest(version, isCurrentVersion = true)

        assertThat(result.id).isEqualTo(NodeId(1L))
        assertThat(result.name).isEqualTo("photo.jpg")
        assertThat(result.subtitle).isEqualTo(
            NodeSubtitleText.FileSubtitle(
                fileSizeValue = 100L,
                modificationTime = 200L,
                showPublicLinkCreationTime = false,
            )
        )
        assertThat(result.iconRes).isEqualTo(ICON)
        assertThat(result.isCurrentVersion).isTrue()
    }

    @Test
    fun `test that invoke returns a thumbnail request when the version has a thumbnail`() {
        val version = createFileNode(id = 1L, hasThumbnail = true)

        val result = underTest(version, isCurrentVersion = false)

        assertThat(result.thumbnailData).isEqualTo(ThumbnailRequest(id = NodeId(1L)))
    }

    @Test
    fun `test that invoke returns no thumbnail data when the version has no thumbnail`() {
        val version = createFileNode(id = 1L, hasThumbnail = false)

        val result = underTest(version, isCurrentVersion = false)

        assertThat(result.thumbnailData).isNull()
    }

    @Test
    fun `test that invoke marks only the first version of the list as current`() {
        val versions = listOf(
            createFileNode(id = 1L),
            createFileNode(id = 2L),
            createFileNode(id = 3L),
        )

        val result = underTest(versions)

        assertThat(result.map { it.isCurrentVersion }).containsExactly(true, false, false)
            .inOrder()
        assertThat(result.map { it.id.longValue }).containsExactly(1L, 2L, 3L).inOrder()
    }

    @Test
    fun `test that invoke skips the nodes that are not files`() {
        val folder = mock<FolderNode>()
        val versions = listOf(createFileNode(id = 1L), folder, createFileNode(id = 2L))

        val result = underTest(versions)

        assertThat(result.map { it.id.longValue }).containsExactly(1L, 2L).inOrder()
    }

    private fun createFileNode(
        id: Long,
        name: String = "file.jpg",
        size: Long = 0L,
        time: Long = 0L,
        hasThumbnail: Boolean = false,
    ) = mock<FileNode> {
        on { this.id }.thenReturn(NodeId(id))
        on { this.name }.thenReturn(name)
        on { this.size }.thenReturn(size)
        on { modificationTime }.thenReturn(time)
        on { type }.thenReturn(StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg"))
        on { this.hasThumbnail }.thenReturn(hasThumbnail)
    }

    private companion object {
        const val ICON = 123
    }
}
