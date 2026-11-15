package mega.privacy.android.data.repository

import mega.privacy.android.data.gateway.FileGateway
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.facade.ZipArchiveFacade
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipArchiveRepositoryImplExtractionTest {

    private val underTest = zipArchiveRepository(
        fileGateway = usableSpaceFileGateway(),
        remoteZipArchiveStore = localOnlyStore(),
        ioDispatcher = UnconfinedTestDispatcher(),
    )

    @Test
    fun `test that extractEntryToFolder writes only the requested entry`(@TempDir dir: File) = runTest {
        val archive = archiveOf(dir, "a.txt" to "A", "b.txt" to "B", "sub/c.txt" to "C")
        val destination = File(dir, "cache")

        val states = underTest.extractEntryToFolder(archive.absolutePath, "a.txt", destination.path, null).toList()

        assertThat(states.last()).isInstanceOf(ZipExtractionState.Completed::class.java)
        assertThat(destination.walkTopDown().filter { it.isFile }.map { it.name }.toList())
            .containsExactly("a.txt")
    }

    @Test
    fun `test that extractEntryToFolder reports InsufficientStorage when the volume cannot hold the entry`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archiveOf(dir, "a.txt" to "hello world")
        val destination = File(dir, "cache")
        val full = zipArchiveRepository(
            fileGateway = mock<FileGateway> { on { allocateBytes(any(), any()) } doReturn 3L },
            remoteZipArchiveStore = localOnlyStore(),
            ioDispatcher = UnconfinedTestDispatcher(),
        )

        val state = full.extractEntryToFolder(archive.absolutePath, "a.txt", destination.path, null)
            .toList()
            .last() as ZipExtractionState.Failed

        val cause = state.cause as ZipArchiveException.InsufficientStorage
        assertThat(cause.requiredBytes).isEqualTo(11L)
        assertThat(cause.availableBytes).isEqualTo(3L)
        assertThat(File(destination, "a.txt").exists()).isFalse()
    }

    @Test
    fun `test that extractEntryToFolder asks for room for the entry before writing it`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archiveOf(dir, "a.txt" to "hello world")
        val destination = File(dir, "cache")
        val requested = mutableListOf<Long>()
        val recording = zipArchiveRepository(
            fileGateway = mock<FileGateway> {
                on { allocateBytes(any(), any()) } doAnswer {
                    requested += it.getArgument<Long>(1)
                    it.getArgument<File>(0).usableSpace
                }
            },
            remoteZipArchiveStore = localOnlyStore(),
            ioDispatcher = UnconfinedTestDispatcher(),
        )

        recording.extractEntryToFolder(archive.absolutePath, "a.txt", destination.path, null).toList()

        assertThat(requested).containsExactly(11L)
    }

    @Test
    fun `test that extractEntryToFolder writes the entry content unchanged`(@TempDir dir: File) = runTest {
        val archive = archiveOf(dir, "sub/c.txt" to "hello world")
        val destination = File(dir, "cache")

        val completed = underTest
            .extractEntryToFolder(archive.absolutePath, "sub/c.txt", destination.path, null)
            .toList()
            .last() as ZipExtractionState.Completed

        assertThat(File(completed.absolutePath).readText()).isEqualTo("hello world")
    }

    @Test
    fun `test that extractEntryToFolder emits progress before completing`(@TempDir dir: File) = runTest {
        val archive = archiveOf(dir, "big.bin" to "x".repeat(512 * 1024))

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "big.bin", File(dir, "cache").path, null)
            .toList()

        assertThat(states.filterIsInstance<ZipExtractionState.InProgress>()).isNotEmpty()
        assertThat(states.last()).isInstanceOf(ZipExtractionState.Completed::class.java)
    }

    @Test
    fun `test that extractEntryToFolder reports progress against the uncompressed size`(
        @TempDir dir: File,
    ) = runTest {
        val content = "x".repeat(512 * 1024)
        val archive = archiveOf(dir, "big.bin" to content)

        val progress = underTest
            .extractEntryToFolder(archive.absolutePath, "big.bin", File(dir, "cache").path, null)
            .toList()
            .filterIsInstance<ZipExtractionState.InProgress>()

        assertThat(progress.last().totalBytes).isEqualTo(content.length.toLong())
        assertThat(progress.last().bytesExtracted).isAtMost(progress.last().totalBytes)
    }

    @Test
    fun `test that extractEntryToFolder fails when the entry path escapes the destination`(
        @TempDir dir: File,
    ) = runTest {
        val archive = File(dir, "evil.zip").also { file ->
            ZipFile(file).addStream(
                "pwned".byteInputStream(),
                ZipParameters().apply { fileNameInZip = "../../escaped.txt" },
            )
        }
        val destination = File(dir, "cache")

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "../../escaped.txt", destination.path, null)
            .toList()

        val failure = states.last() as ZipExtractionState.Failed
        assertThat(failure.cause)
            .isInstanceOf(ZipArchiveException.UnsafeEntryPath::class.java)
        assertThat(File(dir.parentFile, "escaped.txt").exists()).isFalse()
        assertThat(File(dir, "escaped.txt").exists()).isFalse()
    }

    @Test
    fun `test that extractEntryToFolder fails when the entry does not exist`(@TempDir dir: File) = runTest {
        val archive = archiveOf(dir, "a.txt" to "A")

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "missing.txt", File(dir, "cache").path, null)
            .toList()

        assertThat((states.last() as ZipExtractionState.Failed).cause)
            .isInstanceOf(ZipArchiveException.EntryExtractionFailed::class.java)
    }

    @Test
    fun `test that extractEntryToFolder fails with Corrupted when the archive cannot be read`(
        @TempDir dir: File,
    ) = runTest {
        val notAnArchive = File(dir, "a.zip").apply { writeText("plain text") }

        val states = underTest
            .extractEntryToFolder(notAnArchive.absolutePath, "a.txt", File(dir, "cache").path, null)
            .toList()

        assertThat((states.last() as ZipExtractionState.Failed).cause)
            .isInstanceOf(ZipArchiveException.Corrupted::class.java)
    }

    @Test
    fun `test that extractEntryToFolder fails with PasswordRequired when no password is given`(
        @TempDir dir: File,
    ) = runTest {
        val archive = encryptedArchive(dir)

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "secret.txt", File(dir, "cache").path, null)
            .toList()

        assertThat((states.last() as ZipExtractionState.Failed).cause)
            .isEqualTo(ZipArchiveException.PasswordRequired)
    }

    @Test
    fun `test that extractEntryToFolder fails with WrongPassword when the password does not match`(
        @TempDir dir: File,
    ) = runTest {
        val archive = encryptedArchive(dir)

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "secret.txt", File(dir, "cache").path, WRONG_PASSWORD)
            .toList()

        assertThat((states.last() as ZipExtractionState.Failed).cause)
            .isEqualTo(ZipArchiveException.WrongPassword)
    }

    @Test
    fun `test that extractEntryToFolder fails with WrongPassword when a ZipCrypto password passes the header check`(
        @TempDir dir: File,
    ) = runTest {
        val archive = zipCryptoArchive(dir)
        val headerOnlyMatch = passwordPassingTheHeaderCheck(archive)

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "secret.txt", File(dir, "cache").path, headerOnlyMatch)
            .toList()

        assertThat((states.last() as ZipExtractionState.Failed).cause)
            .isEqualTo(ZipArchiveException.WrongPassword)
    }

    @Test
    fun `test that extractEntryToFolder fails with EntryExtractionFailed when an encrypted entry is damaged`(
        @TempDir dir: File,
    ) = runTest {
        val archive = encryptedArchiveWithDamagedEntry(dir)

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "big.txt", File(dir, "cache").path, PASSWORD)
            .toList()

        assertThat((states.last() as ZipExtractionState.Failed).cause)
            .isInstanceOf(ZipArchiveException.EntryExtractionFailed::class.java)
    }

    @Test
    fun `test that extractEntryToFolder fails with UnsupportedFormat when the compression method is unknown`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archiveOf(dir, "a.txt" to "content")
        setCompressionMethod(archive, DEFLATE64)

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "a.txt", File(dir, "cache").path, null)
            .toList()

        assertThat((states.last() as ZipExtractionState.Failed).cause)
            .isInstanceOf(ZipArchiveException.UnsupportedFormat::class.java)
    }

    @Test
    fun `test that extractEntryToFolder succeeds with the correct password`(@TempDir dir: File) = runTest {
        val archive = encryptedArchive(dir)

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "secret.txt", File(dir, "cache").path, PASSWORD)
            .toList()

        val completed = states.last() as ZipExtractionState.Completed
        assertThat(File(completed.absolutePath).readText()).isEqualTo("classified")
    }

    @Test
    fun `test that extractEntryToFolder leaves no partial file behind when the entry fails part way`(
        @TempDir dir: File,
    ) = runTest {
        // A wrong password on an AES entry fails only once the content has been streamed and its
        // MAC checked, so this exercises the same clean-up path a cancelled extraction takes.
        val archive = encryptedArchive(dir, content = "x".repeat(512 * 1024))
        val destination = File(dir, "cache")

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "secret.txt", destination.path, WRONG_PASSWORD)
            .toList()

        assertThat(states.last()).isInstanceOf(ZipExtractionState.Failed::class.java)
        assertThat(destination.walkTopDown().filter { it.isFile }.toList()).isEmpty()
    }

    @Test
    fun `test that extractEntryToFolder stops writing when the collector is cancelled`(
        @TempDir dir: File,
    ) = runTest {
        val content = "x".repeat(4 * 1024 * 1024)
        val archive = archiveOf(dir, "big.bin" to content)
        val destination = File(dir, "cache")

        // Taking a single emission cancels the flow; whatever survives must never be a half file.
        underTest.extractEntryToFolder(archive.absolutePath, "big.bin", destination.path, null).first()

        val survivors = destination.walkTopDown().filter { it.isFile }.toList()
        assertThat(survivors.all { it.length() == content.length.toLong() }).isTrue()
    }

    @Test
    fun `test that extractEntryToFolder keeps the file when the collector stops at Completed`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archiveOf(dir, "notes.txt" to "hello")
        val destination = File(dir, "out")

        val completed = underTest
            .extractEntryToFolder(archive.absolutePath, "notes.txt", destination.path, null)
            .first { it is ZipExtractionState.Completed } as ZipExtractionState.Completed

        assertThat(File(completed.absolutePath).readText()).isEqualTo("hello")
    }

    @Test
    fun `test that extractEntryToFolder passes on a failure that the collector throws`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archiveOf(dir, "notes.txt" to "hello")
        val destination = File(dir, "out")

        assertThrows<CollectorFailure> {
            underTest
                .extractEntryToFolder(archive.absolutePath, "notes.txt", destination.path, null)
                .collect { if (it is ZipExtractionState.InProgress) throw CollectorFailure() }
        }
    }

    @Test
    fun `test that isPasswordValid rejects a ZipCrypto password that passes the header check`(
        @TempDir dir: File,
    ) = runTest {
        val archive = zipCryptoArchive(dir)
        val headerOnlyMatch = passwordPassingTheHeaderCheck(archive)

        assertThat(underTest.isPasswordValid(archive.absolutePath, headerOnlyMatch)).isFalse()
    }

    @Test
    fun `test that isPasswordValid throws Corrupted when the file is not an archive`(
        @TempDir dir: File,
    ) = runTest {
        val notAnArchive = File(dir, "plain.zip").apply { writeText("not a zip") }

        assertThrows<ZipArchiveException.Corrupted> {
            underTest.isPasswordValid(notAnArchive.absolutePath, PASSWORD)
        }
    }

    @Test
    fun `test that isPasswordValid accepts the correct password`(@TempDir dir: File) = runTest {
        assertThat(underTest.isPasswordValid(encryptedArchive(dir).absolutePath, PASSWORD)).isTrue()
    }

    @Test
    fun `test that isPasswordValid rejects a wrong password`(@TempDir dir: File) = runTest {
        assertThat(underTest.isPasswordValid(encryptedArchive(dir).absolutePath, WRONG_PASSWORD))
            .isFalse()
    }

    private fun archiveOf(dir: File, vararg entries: Pair<String, String>) =
        File(dir, "archive.zip").also { file ->
            ZipFile(file).apply {
                entries.forEach { (name, content) ->
                    addStream(
                        content.byteInputStream(),
                        ZipParameters().apply { fileNameInZip = name },
                    )
                }
            }
        }

    private fun encryptedArchive(dir: File, content: String = "classified") =
        File(dir, "enc.zip").also { file ->
        ZipFile(file, PASSWORD).addStream(
            content.byteInputStream(),
            ZipParameters().apply {
                fileNameInZip = "secret.txt"
                isEncryptFiles = true
                encryptionMethod = EncryptionMethod.AES
            },
        )
    }

    private fun zipCryptoArchive(dir: File) = File(dir, "zipcrypto.zip").also { file ->
        ZipFile(file, PASSWORD).addStream(
            "z".repeat(4096).byteInputStream(),
            ZipParameters().apply {
                fileNameInZip = "secret.txt"
                isEncryptFiles = true
                encryptionMethod = EncryptionMethod.ZIP_STANDARD
                compressionMethod = CompressionMethod.STORE
            },
        )
    }

    /**
     * A wrong password that zip4j's one-byte ZipCrypto header check accepts. About one candidate in
     * 128 does, so the search ends quickly.
     */
    private fun passwordPassingTheHeaderCheck(archive: File): CharArray {
        val facade = ZipArchiveFacade()
        val header = facade.getFileHeaders(archive.absolutePath).single()
        return generateSequence(0) { it + 1 }
            .take(10_000)
            .map { "wrong$it".toCharArray() }
            .first { candidate ->
                runCatching {
                    facade.getInputStream(archive.absolutePath, header, candidate)
                        .use { it.read(ByteArray(32)) }
                }.isSuccess
            }
    }

    /**
     * Two AES entries: a small one that proves the password, and a stored one whose data has one
     * byte changed, so its MAC check fails although the password is correct.
     */
    private fun encryptedArchiveWithDamagedEntry(dir: File) =
        File(dir, "damaged.zip").also { file ->
            val parameters = { name: String ->
                ZipParameters().apply {
                    fileNameInZip = name
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    compressionMethod = CompressionMethod.STORE
                }
            }
            ZipFile(file, PASSWORD).apply {
                addStream("b".repeat(64 * 1024).byteInputStream(), parameters("big.txt"))
                addStream("small".byteInputStream(), parameters("small.txt"))
            }
            val bytes = file.readBytes()
            bytes[32 * 1024] = (bytes[32 * 1024] + 1).toByte()
            file.writeBytes(bytes)
        }

    /**
     * Writes [method] into every local and central directory header, as an archiver that uses a
     * method zip4j does not know would.
     */
    private fun setCompressionMethod(archive: File, method: Int) {
        val bytes = archive.readBytes()
        val signatures = mapOf(LOCAL_HEADER_SIGNATURE to 8, CENTRAL_HEADER_SIGNATURE to 10)
        for (offset in 0..bytes.size - 4) {
            val signature = (bytes[offset].toInt() and 0xFF) or
                    ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
                    ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
                    ((bytes[offset + 3].toInt() and 0xFF) shl 24)
            val methodOffset = signatures[signature] ?: continue
            bytes[offset + methodOffset] = method.toByte()
            bytes[offset + methodOffset + 1] = 0
        }
        archive.writeBytes(bytes)
    }

    private class CollectorFailure : Exception()

    private fun localOnlyStore() = mock<RemoteZipArchiveStore>().stub {
        onBlocking { isUnderRemoteRoot(any()) } doReturn false
    }

    private companion object {
        val PASSWORD = "123456".toCharArray()
        val WRONG_PASSWORD = "nope".toCharArray()
        const val DEFLATE64 = 9
        const val LOCAL_HEADER_SIGNATURE = 0x04034b50
        const val CENTRAL_HEADER_SIGNATURE = 0x02014b50
    }

    private fun usableSpaceFileGateway() = mock<FileGateway> {
        on { allocateBytes(any(), any()) } doAnswer { it.getArgument<File>(0).usableSpace }
    }
}
