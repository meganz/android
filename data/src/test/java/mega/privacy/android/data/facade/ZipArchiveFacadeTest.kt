package mega.privacy.android.data.facade

import com.google.common.truth.Truth.assertThat
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.charset.Charset

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipArchiveFacadeTest {

    private val underTest = ZipArchiveFacade()

    @Test
    fun `test that openArchive returns the entries in archive order`(@TempDir dir: File) {
        val archive = archiveOf(dir, "b.txt" to "BB", "one/a.txt" to "A")

        val actual = underTest.openArchive(archive.absolutePath).fileHeaders

        assertThat(actual.map { it.fileName }).containsExactly("b.txt", "one/a.txt").inOrder()
        assertThat(actual.first().uncompressedSize).isEqualTo(2L)
    }

    @Test
    fun `test that openArchive throws ZipException when the file is not an archive`(
        @TempDir dir: File,
    ) {
        val notAnArchive = File(dir, "a.zip").apply { writeText("plain text") }

        assertThrows<ZipException> { underTest.openArchive(notAnArchive.absolutePath) }
    }

    @Test
    fun `test that openArchive throws ZipException when the archive does not exist`(
        @TempDir dir: File,
    ) {
        assertThrows<ZipException> { underTest.openArchive(File(dir, "gone.zip").absolutePath) }
    }

    @Test
    fun `test that getRawFileName returns the stored bytes of a name without the utf8 flag`(
        @TempDir dir: File,
    ) {
        // What Windows Chinese archivers produce: the name is GBK bytes and no charset is declared.
        val gbk = Charset.forName("GBK")
        val archive = File(dir, "gbk.zip").also { file ->
            ZipFile(file).apply {
                charset = gbk
                addStream("x".byteInputStream(), parametersFor("测试文件.txt"))
            }
        }
        val header = underTest.openArchive(archive.absolutePath).fileHeaders.single()

        val actual = underTest.getRawFileName(header)

        assertThat(header.isFileNameUTF8Encoded).isFalse()
        assertThat(actual).isEqualTo("测试文件.txt".toByteArray(gbk))
    }

    @Test
    fun `test that getRawFileName returns the utf8 bytes of a name with the utf8 flag`(
        @TempDir dir: File,
    ) {
        val archive = archiveOf(dir, "中文/文件.txt" to "x")
        val header = underTest.openArchive(archive.absolutePath).fileHeaders.single()

        val actual = underTest.getRawFileName(header)

        assertThat(header.isFileNameUTF8Encoded).isTrue()
        assertThat(actual).isEqualTo("中文/文件.txt".toByteArray(Charsets.UTF_8))
    }

    @Test
    fun `test that getInputStream reads the content of one entry`(@TempDir dir: File) {
        val archive = archiveOf(dir, "a.txt" to "first", "b.txt" to "second")
        val reader = underTest.openArchive(archive.absolutePath)

        val actual = reader.getInputStream(reader.fileHeaders.last(), null)
            .use { it.readBytes().decodeToString() }

        assertThat(actual).isEqualTo("second")
    }

    @Test
    fun `test that getInputStream decrypts an encrypted entry when the password is correct`(
        @TempDir dir: File,
    ) {
        val archive = encryptedArchiveOf(dir, "secret")
        val reader = underTest.openArchive(archive.absolutePath)
        val header = reader.fileHeaders.single()

        val actual = reader.getInputStream(header, PASSWORD)
            .use { it.readBytes().decodeToString() }

        assertThat(header.isEncrypted).isTrue()
        assertThat(actual).isEqualTo("secret")
    }

    @Test
    fun `test that getInputStream throws ZipException when the password is wrong`(
        @TempDir dir: File,
    ) {
        val archive = encryptedArchiveOf(dir, "secret")
        val reader = underTest.openArchive(archive.absolutePath)

        assertThrows<ZipException> {
            reader.getInputStream(reader.fileHeaders.single(), "wrong".toCharArray())
                .use { it.readBytes() }
        }
    }

    @Test
    fun `test that getInputStream reads every entry of an archive with more entries than one ZipFile serves`(
        @TempDir dir: File,
    ) {
        val entries = (0 until 600).map { "file$it.txt" to "content $it" }.toTypedArray()
        val archive = archiveOf(dir, *entries)
        val reader = underTest.openArchive(archive.absolutePath)

        val actual = reader.fileHeaders.map { header ->
            reader.getInputStream(header, null).use { it.readBytes().decodeToString() }
        }

        assertThat(actual).isEqualTo(entries.map { it.second })
    }

    private fun archiveOf(dir: File, vararg entries: Pair<String, String>) =
        File(dir, "archive.zip").also { file ->
            ZipFile(file).apply {
                entries.forEach { (name, content) ->
                    addStream(content.byteInputStream(), parametersFor(name))
                }
            }
        }

    private fun encryptedArchiveOf(dir: File, content: String) =
        File(dir, "enc.zip").also { file ->
            ZipFile(file, PASSWORD).addStream(
                content.byteInputStream(),
                parametersFor("secret.txt").apply {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                },
            )
        }

    private fun parametersFor(name: String) = ZipParameters().apply { fileNameInZip = name }

    private companion object {
        val PASSWORD = "123456".toCharArray()
    }
}
