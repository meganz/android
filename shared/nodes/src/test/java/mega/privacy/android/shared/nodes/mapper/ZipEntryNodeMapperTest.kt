package mega.privacy.android.shared.nodes.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipEntryNodeMapperTest {

    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()
    private lateinit var underTest: ZipEntryNodeMapper

    @BeforeEach
    fun setUp() {
        whenever(getFileTypeInfoByNameUseCase(any(), any()))
            .thenReturn(UnMappedFileTypeInfo(extension = "bin"))
        underTest = ZipEntryNodeMapper(getFileTypeInfoByNameUseCase)
    }

    @AfterEach
    fun resetMocks() {
        reset(getFileTypeInfoByNameUseCase)
    }

    @Test
    fun `test that invoke gives two entries whose paths share a hash code different node ids`() {
        // "Aa" and "BB" have the same hash code, so a path hash cannot identify an entry.
        val index = indexOf(entry(0, "Aa.txt"), entry(1, "BB.txt"))

        val ids = index.entries.values.map { underTest(it, index).id.longValue }

        assertThat(ids).containsNoDuplicates()
    }

    @Test
    fun `test that invoke uses the entry index as the node id`() {
        val index = indexOf(entry(7, "first.txt"))

        assertThat(underTest(index.entries.values.single(), index).id.longValue).isEqualTo(7L)
    }

    @Test
    fun `test that invoke maps a file entry to a file node carrying its entry path`() {
        val index = indexOf(entry(0, "docs/readme.txt", size = 42L, modificationTime = 1_764_000_000_000L))
        whenever(getFileTypeInfoByNameUseCase(any(), any()))
            .thenReturn(TextFileTypeInfo("text/plain", "txt"))

        val actual = underTest(index.entries.getValue("docs/readme.txt"), index)

        assertThat(actual).isInstanceOf(ZipEntryTypedFileNode::class.java)
        actual as ZipEntryTypedFileNode
        assertThat(actual.entryPath).isEqualTo("docs/readme.txt")
        assertThat(actual.archivePath).isEqualTo(ARCHIVE)
        assertThat(actual.name).isEqualTo("readme.txt")
        assertThat(actual.size).isEqualTo(42L)
        // Seconds, not the milliseconds a zip header carries.
        assertThat(actual.modificationTime).isEqualTo(1_764_000_000L)
        assertThat(actual.type).isInstanceOf(TextFileTypeInfo::class.java)
    }

    @Test
    fun `test that invoke resolves the file type from the entry name`() {
        val index = indexOf(entry(0, "photo.JPG"))

        underTest(index.entries.values.single(), index)

        verify(getFileTypeInfoByNameUseCase).invoke("photo.JPG", 0)
    }

    @Test
    fun `test that invoke maps a folder entry to a folder node with its direct folder count and recursive file count`() {
        val index = indexOf(
            entry(0, "docs", isDirectory = true),
            entry(1, "docs/a.txt"),
            entry(2, "docs/sub", isDirectory = true),
            entry(3, "docs/sub/b.txt"),
        )

        val actual = underTest(index.entries.getValue("docs"), index)

        assertThat(actual).isInstanceOf(TypedFolderNode::class.java)
        actual as TypedFolderNode
        assertThat(actual.childFolderCount).isEqualTo(1)
        assertThat(actual.childFileCount).isEqualTo(2)
    }

    @Test
    fun `test that invoke gives an empty folder zero child counts`() {
        val index = indexOf(entry(0, "empty", isDirectory = true))

        val actual = underTest(index.entries.values.single(), index) as TypedFolderNode

        assertThat(actual.childFolderCount).isEqualTo(0)
        assertThat(actual.childFileCount).isEqualTo(0)
    }

    private fun entry(
        index: Int,
        path: String,
        isDirectory: Boolean = false,
        size: Long = 1L,
        modificationTime: Long = 0L,
    ) = ZipArchiveEntry(
        index = index,
        path = path,
        name = path.substringAfterLast('/'),
        parentPath = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() },
        size = size,
        modificationTime = modificationTime,
        isDirectory = isDirectory,
        isEncrypted = false,
        isNameDecodable = true,
    )

    private fun indexOf(vararg entries: ZipArchiveEntry) = ZipArchiveIndex(
        archivePath = ARCHIVE,
        entries = entries.associateBy { it.path },
        isEncrypted = false,
    )

    private companion object {
        const val ARCHIVE = "/storage/a.zip"
    }
}
