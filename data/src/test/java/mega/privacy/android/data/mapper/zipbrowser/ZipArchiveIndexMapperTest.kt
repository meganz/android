package mega.privacy.android.data.mapper.zipbrowser

import com.google.common.truth.Truth.assertThat
import net.lingala.zip4j.model.FileHeader
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipArchiveIndexMapperTest {

    private val underTest = ZipArchiveIndexMapper(ZipArchiveEntryMapper())

    @Test
    fun `test that invoke lists the entries of a flat archive`() {
        val actual = underTest(ARCHIVE, listOf(header("a.txt"), header("b.txt")))

        assertThat(actual.archivePath).isEqualTo(ARCHIVE)
        assertThat(actual.entries.keys).containsExactly("a.txt", "b.txt").inOrder()
    }

    @Test
    fun `test that invoke builds the folders of a path that the archive does not declare`() {
        val actual = underTest(ARCHIVE, listOf(header("docs/sub/notes.txt")))

        assertThat(actual.entries.keys).containsExactly("docs", "docs/sub", "docs/sub/notes.txt")
            .inOrder()
        assertThat(actual.entries.getValue("docs").isDirectory).isTrue()
        assertThat(actual.entries.getValue("docs/sub").parentPath).isEqualTo("docs")
    }

    @Test
    fun `test that invoke gives every entry a distinct index when folders are built`() {
        val actual = underTest(
            ARCHIVE,
            listOf(header("docs/a.txt"), header("docs/sub/b.txt"), header("c.txt")),
        )

        val indexes = actual.entries.values.map { it.index }
        assertThat(indexes).containsNoDuplicates()
        assertThat(indexes).hasSize(actual.entries.size)
    }

    @Test
    fun `test that invoke keeps a folder declared after its children with its first index`() {
        val actual = underTest(
            ARCHIVE,
            listOf(header("docs/a.txt"), header("docs/", isDirectory = true, dosTime = DOS_TIME)),
        )

        val folder = actual.entries.getValue("docs")
        assertThat(folder.index).isEqualTo(0)
        assertThat(folder.modificationTime).isGreaterThan(0L)
        assertThat(actual.entries.values.map { it.index }).containsNoDuplicates()
    }

    @Test
    fun `test that invoke keeps one entry with its first index when a path appears twice`() {
        val actual = underTest(
            ARCHIVE,
            listOf(header("a.txt", size = 1L), header("b.txt"), header("a.txt", size = 2L)),
        )

        val entry = actual.entries.getValue("a.txt")
        assertThat(actual.entries.keys).containsExactly("a.txt", "b.txt")
        assertThat(entry.index).isEqualTo(0)
        assertThat(entry.size).isEqualTo(2L)
    }

    @Test
    fun `test that invoke skips a header without a path`() {
        val actual = underTest(ARCHIVE, listOf(header("/"), header("a.txt")))

        assertThat(actual.entries.keys).containsExactly("a.txt")
    }

    @Test
    fun `test that invoke reports the archive as encrypted when one entry is encrypted`() {
        val actual = underTest(ARCHIVE, listOf(header("a.txt"), header("b.txt", isEncrypted = true)))

        assertThat(actual.isEncrypted).isTrue()
    }

    @Test
    fun `test that invoke reports the archive as not encrypted when no entry is encrypted`() {
        assertThat(underTest(ARCHIVE, listOf(header("a.txt"))).isEncrypted).isFalse()
    }

    private fun header(
        name: String,
        size: Long = 0L,
        dosTime: Long = 0L,
        isDirectory: Boolean = false,
        isEncrypted: Boolean = false,
    ) = FileHeader().apply {
        fileName = name
        uncompressedSize = size
        lastModifiedTime = dosTime
        this.isDirectory = isDirectory
        this.isEncrypted = isEncrypted
    }

    private companion object {
        const val ARCHIVE = "/storage/archive.zip"

        // 2026-01-01 00:00:00 in the DOS date and time encoding zip headers use.
        const val DOS_TIME = 0x5C210000L
    }
}
