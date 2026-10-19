package mega.privacy.android.data.mapper.zipbrowser

import com.google.common.truth.Truth.assertThat
import net.lingala.zip4j.model.FileHeader
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipArchiveEntryMapperTest {

    private val underTest = ZipArchiveEntryMapper()

    @Test
    fun `test that invoke maps a nested file header to an entry with its parent path`() {
        val header = header("docs/sub/notes.txt", size = 42L, dosTime = DOS_TIME)

        val actual = underTest(header, index = 3)

        assertThat(actual.index).isEqualTo(3)
        assertThat(actual.path).isEqualTo("docs/sub/notes.txt")
        assertThat(actual.name).isEqualTo("notes.txt")
        assertThat(actual.parentPath).isEqualTo("docs/sub")
        assertThat(actual.size).isEqualTo(42L)
        assertThat(actual.modificationTime).isEqualTo(header.lastModifiedTimeEpoch)
        assertThat(actual.modificationTime).isGreaterThan(0L)
        assertThat(actual.isDirectory).isFalse()
    }

    @Test
    fun `test that invoke gives a root level entry a null parent path`() {
        assertThat(underTest(header("readme.md"), index = 0).parentPath).isNull()
    }

    @Test
    fun `test that invoke strips the trailing separator from a directory header`() {
        val actual = underTest(header("docs/", isDirectory = true), index = 0)

        assertThat(actual.path).isEqualTo("docs")
        assertThat(actual.name).isEqualTo("docs")
        assertThat(actual.isDirectory).isTrue()
    }

    @Test
    fun `test that invoke marks a name holding a replacement character as undecodable`() {
        assertThat(underTest(header("\uFFFD\uFFFD.txt"), index = 0).isNameDecodable).isFalse()
    }

    @Test
    fun `test that invoke marks a name holding a control character as undecodable`() {
        assertThat(underTest(header("a\u0001b.txt"), index = 0).isNameDecodable).isFalse()
    }

    @Test
    fun `test that invoke marks a decodable CJK name as decodable`() {
        assertThat(underTest(header("测试文件.txt"), index = 0).isNameDecodable).isTrue()
    }

    @Test
    fun `test that folder builds a synthetic directory entry with no size or timestamp`() {
        val actual = underTest.folder("one/two", index = 7)

        assertThat(actual.index).isEqualTo(7)
        assertThat(actual.path).isEqualTo("one/two")
        assertThat(actual.name).isEqualTo("two")
        assertThat(actual.parentPath).isEqualTo("one")
        assertThat(actual.isDirectory).isTrue()
        assertThat(actual.size).isEqualTo(0L)
        assertThat(actual.modificationTime).isEqualTo(0L)
        assertThat(actual.isEncrypted).isFalse()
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
        // lastModifiedTimeEpoch is derived; the writable field carries the DOS encoded value.
        lastModifiedTime = dosTime
        this.isDirectory = isDirectory
        this.isEncrypted = isEncrypted
    }

    private companion object {
        // 2026-01-01 00:00:00 in the DOS date and time encoding zip headers use.
        const val DOS_TIME = 0x5C210000L
    }
}
