package mega.privacy.android.data.repository

import mega.privacy.android.data.gateway.FileGateway
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import java.io.File
import java.nio.charset.Charset

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipArchiveRepositoryImplIndexTest {

    private val underTest = zipArchiveRepository(
        fileGateway = usableSpaceFileGateway(),
        remoteZipArchiveStore = localOnlyStore(),
        ioDispatcher = UnconfinedTestDispatcher(),
    )

    @Test
    fun `test that getArchiveIndex lists the entries of a flat archive`(@TempDir dir: File) = runTest {
        val archive = archiveOf(dir, "a.txt" to "A", "b.txt" to "BB")

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.entries.keys).containsExactly("a.txt", "b.txt")
        assertThat(actual.entries.getValue("b.txt").size).isEqualTo(2L)
        assertThat(actual.isEncrypted).isFalse()
    }

    @Test
    fun `test that getArchiveIndex reads a local archive that the remote store has not registered`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archiveOf(dir, "a.txt" to "A")

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.entries.keys).containsExactly("a.txt")
    }

    @Test
    fun `test that getArchiveIndex builds a folder for a path segment that has no entry of its own`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archiveOf(dir, "one/two/three.txt" to "x")

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.entries.keys).containsExactly("one", "one/two", "one/two/three.txt")
        assertThat(actual.entries.getValue("one").isDirectory).isTrue()
        assertThat(actual.entries.getValue("one").parentPath).isNull()
        assertThat(actual.entries.getValue("one/two").parentPath).isEqualTo("one")
    }

    @Test
    fun `test that getArchiveIndex reports the archive as encrypted without needing a password`(
        @TempDir dir: File,
    ) = runTest {
        val payload = File(dir, "secret.txt").apply { writeText("x") }
        val archive = File(dir, "enc.zip").also { file ->
            ZipFile(file, PASSWORD).addFile(
                payload,
                ZipParameters().apply {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                },
            )
        }

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.isEncrypted).isTrue()
        assertThat(actual.entries.keys).containsExactly("secret.txt")
        assertThat(actual.entries.getValue("secret.txt").isEncrypted).isTrue()
    }

    @Test
    fun `test that getArchiveIndex throws Corrupted when the file is not an archive`(
        @TempDir dir: File,
    ) = runTest {
        val notAnArchive = File(dir, "a.zip").apply { writeText("plain text") }

        assertThrows<ZipArchiveException.Corrupted> {
            underTest.getArchiveIndex(notAnArchive.absolutePath)
        }
    }

    @Test
    fun `test that getArchiveIndex throws Corrupted when the archive does not exist`(
        @TempDir dir: File,
    ) = runTest {
        assertThrows<ZipArchiveException.Corrupted> {
            underTest.getArchiveIndex(File(dir, "gone.zip").absolutePath)
        }
    }

    @Test
    fun `test that getArchiveIndex decodes CJK entry names`(@TempDir dir: File) = runTest {
        val archive = archiveOf(dir, "中文/文件.txt" to "x")

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.entries.keys).containsExactly("中文", "中文/文件.txt")
        assertThat(actual.entries.values.all { it.isNameDecodable }).isTrue()
    }

    @Test
    fun `test that getArchiveIndex falls back to GBK for a CJK name written without the utf8 flag`(
        @TempDir dir: File,
    ) = runTest {
        // What Windows Chinese archivers produce: the name is GBK bytes and no charset is declared,
        // so reading it as UTF-8 yields replacement characters.
        val archive = File(dir, "gbk.zip").also { file ->
            ZipFile(file).apply {
                charset = Charset.forName("GBK")
                addStream("x".byteInputStream(), parametersFor("测试文件.txt"))
            }
        }

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.entries.keys).containsExactly("测试文件.txt")
        assertThat(actual.entries.values.single().isNameDecodable).isTrue()
    }

    private fun archiveOf(dir: File, vararg entries: Pair<String, String>) =
        File(dir, "archive.zip").also { file ->
            ZipFile(file).apply {
                entries.forEach { (name, content) ->
                    addStream(content.byteInputStream(), parametersFor(name))
                }
            }
        }

    private fun parametersFor(name: String) = ZipParameters().apply { fileNameInZip = name }

    private fun localOnlyStore() = mock<RemoteZipArchiveStore>().stub {
        on { isRemote(any()) } doReturn false
        onBlocking { isUnderRemoteRoot(any()) } doReturn false
        onBlocking { ensureDirectory(any()) } doThrow ZipArchiveException.RemoteReadFailed()
    }

    private companion object {
        val PASSWORD = "123456".toCharArray()
    }

    private fun usableSpaceFileGateway() = mock<FileGateway> {
        on { allocateBytes(any(), any()) } doAnswer { it.getArgument<File>(0).usableSpace }
    }
}
