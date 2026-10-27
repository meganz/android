package mega.privacy.android.data.repository

import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.CacheGateway
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.assertThrows
import mega.privacy.android.data.gateway.zipremote.RangeReaderGateway
import mega.privacy.android.data.gateway.zipremote.RemoteArchiveUrlGateway
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.zipbrowser.RemoteZipArchiveSource
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import mega.privacy.android.domain.repository.NetworkRepository
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

class ZipArchiveRepositoryImplRemoteTest {

    private var bytesRead = 0L
    private var failReads = false

    @Test
    fun `test that getArchiveIndex lists a remote archive from its end alone`(@TempDir dir: File) =
        runTest {
            val real = realArchive(dir, entries = 300, entryBytes = 50_000)
            val (underTest, path) = remote(dir, real)

            val index = underTest.getArchiveIndex(path)

            assertThat(index.entries.keys).contains("docs/file_150.bin")
            assertThat(bytesRead).isLessThan(real.length() / 10)
        }

    @Test
    fun `test that extractEntryToFolder reads only the entry it extracts`(@TempDir dir: File) = runTest {
        val real = realArchive(dir, entries = 300, entryBytes = 50_000)
        val (underTest, path) = remote(dir, real)
        underTest.getArchiveIndex(path)
        val beforeEntry = bytesRead

        val result = underTest.extractEntryToFolder(path, "docs/file_150.bin", File(dir, "out").path, null).last()

        val extracted = File((result as ZipExtractionState.Completed).absolutePath).readBytes()
        assertThat(extracted).isEqualTo(ByteArray(50_000) { (it + 150).toByte() })
        assertThat(bytesRead - beforeEntry).isLessThan(50_000L + 3 * 64 * 1024)
    }

    @Test
    fun `test that an encrypted remote entry decrypts with its password`(@TempDir dir: File) =
        runTest {
            val real = realArchive(dir, entries = 5, entryBytes = 10_000, password = "123456")
            val (underTest, path) = remote(dir, real)
            underTest.getArchiveIndex(path)

            assertThat(underTest.isPasswordValid(path, "123456".toCharArray())).isTrue()
            val result = underTest
                .extractEntryToFolder(path, "docs/file_2.bin", File(dir, "out").path, "123456".toCharArray())
                .last()
            assertThat(File((result as ZipExtractionState.Completed).absolutePath).readBytes())
                .isEqualTo(ByteArray(10_000) { (it + 2).toByte() })
        }

    @Test
    fun `test that isPasswordValid reports a remote read failure rather than a wrong password`(
        @TempDir dir: File,
    ) = runTest {
        val real = realArchive(dir, entries = 20, entryBytes = 50_000, password = "123456")
        val (underTest, path) = remote(dir, real)
        underTest.getArchiveIndex(path)
        failReads = true

        assertThrows<ZipArchiveException.RemoteReadFailed> {
            underTest.isPasswordValid(path, "123456".toCharArray())
        }
    }

    @Test
    fun `test that extractEntryToFolder reports a remote read failure rather than a broken entry`(
        @TempDir dir: File,
    ) = runTest {
        val real = realArchive(dir, entries = 300, entryBytes = 50_000)
        val (underTest, path) = remote(dir, real)
        underTest.getArchiveIndex(path)
        failReads = true

        val states = underTest.extractEntryToFolder(path, "docs/file_150.bin", File(dir, "out").path, null).toList()

        assertThat((states.last() as ZipExtractionState.Failed).cause)
            .isInstanceOf(ZipArchiveException.RemoteReadFailed::class.java)
    }

    @Test
    fun `test that reading keeps the archive length and time unchanged`(@TempDir dir: File) =
        runTest {
            val real = realArchive(dir, entries = 20, entryBytes = 5_000)
            val (underTest, path) = remote(dir, real)
            val before = File(path).let { it.length() to it.lastModified() }

            underTest.getArchiveIndex(path)
            underTest.extractEntryToFolder(path, "docs/file_3.bin", File(dir, "out").path, null).last()

            assertThat(File(path).let { it.length() to it.lastModified() }).isEqualTo(before)
        }

    @Test
    fun `test that getArchiveIndex reports a remote read failure for a stand-in that is no longer registered`(
        @TempDir dir: File,
    ) = runTest {
        val real = realArchive(dir, entries = 5, entryBytes = 1_000)
        val (underTest, path) = remote(dir, real)
        val orphan = File(File(path).parentFile?.parentFile, "0000000000000000/archive.zip").apply {
            parentFile?.mkdirs()
            RandomAccessFile(this, "rw").use { it.setLength(real.length()) }
        }

        assertThrows<ZipArchiveException.RemoteReadFailed> { underTest.getArchiveIndex(orphan.path) }
    }

    @Test
    fun `test that extractEntryToFolder reports a remote read failure for a stand-in that is no longer registered`(
        @TempDir dir: File,
    ) = runTest {
        val real = realArchive(dir, entries = 5, entryBytes = 1_000)
        val (underTest, path) = remote(dir, real)
        val orphan = File(File(path).parentFile?.parentFile, "0000000000000000/archive.zip").apply {
            parentFile?.mkdirs()
            RandomAccessFile(this, "rw").use { it.setLength(real.length()) }
        }

        val state = underTest.extractEntryToFolder(orphan.path, "docs/file_1.bin", File(dir, "out").path, null)
            .last()

        assertThat((state as ZipExtractionState.Failed).cause)
            .isInstanceOf(ZipArchiveException.RemoteReadFailed::class.java)
    }

    private suspend fun remote(dir: File, real: File): Pair<ZipArchiveRepositoryImpl, String> {
        val root = File(dir, "zip_browser_remote").apply { mkdirs() }
        val cacheGateway = mock<CacheGateway>().stub {
            onBlocking { getOrCreateCacheFolder("zip_browser_remote") } doReturn root
            onBlocking { getCacheFolder("zip_browser_remote") } doReturn root
        }
        val reader = object : RangeReaderGateway {
            override suspend fun copyRange(
                url: String, start: Long, length: Long, destination: File, onBytes: (Long) -> Unit,
            ) {
                if (failReads) throw IOException("dropped")
                val buffer = ByteArray(length.toInt())
                RandomAccessFile(real, "r").use { it.seek(start); it.readFully(buffer) }
                RandomAccessFile(destination, "rw").use { it.seek(start); it.write(buffer) }
                bytesRead += length
                onBytes(length)
            }
        }
        val urls = object : RemoteArchiveUrlGateway {
            override suspend fun urlFor(source: RemoteZipArchiveSource) = "http://local/a.zip"
            override suspend fun ensureServerRunning() = Unit
        }
        val fileGateway = mock<FileGateway> {
            on { allocateBytes(any(), any()) } doAnswer { it.getArgument<File>(0).usableSpace }
        }
        val network = mock<NetworkRepository> { on { isConnectedToInternet() } doReturn true }
        val store = RemoteZipArchiveStore(
            cacheGateway,
            reader,
            urls,
            fileGateway,
            network,
            UnconfinedTestDispatcher(),
        )
        val path = store.prepare(
            RemoteZipArchiveSource(NodeId(1), false, real.name, real.length(), 1_700_000_000_000L)
        )
        val repository = zipArchiveRepository(
            fileGateway = fileGateway,
            remoteZipArchiveStore = store,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
        return repository to path
    }

    private fun realArchive(dir: File, entries: Int, entryBytes: Int, password: String? = null): File {
        val source = File(dir, "src").apply { mkdirs() }
        val zip = ZipFile(File(dir, "real.zip"), password?.toCharArray())
        repeat(entries) { i ->
            val file = File(source, "file_$i.bin").apply { writeBytes(ByteArray(entryBytes) { (it + i).toByte() }) }
            zip.addFile(file, ZipParameters().apply {
                fileNameInZip = "docs/${file.name}"
                compressionMethod = CompressionMethod.STORE
                if (password != null) {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.ZIP_STANDARD
                }
            })
        }
        return zip.file
    }
}
