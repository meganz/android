package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import mega.privacy.android.data.facade.ZipArchiveFacade
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.data.repository.zipbrowser.ZipDestinationWriter
import mega.privacy.android.data.repository.zipbrowser.ZipExtractionCache
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.RemoteZipArchiveSource
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.spy
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipArchiveRepositoryImplTest {

    private val zipArchiveGateway = spy(ZipArchiveFacade())
    private val fileGateway = mock<FileGateway>()
    private val zipExtractionCache = mock<ZipExtractionCache>()
    private val remoteZipArchiveStore = mock<RemoteZipArchiveStore>()
    private val zipDestinationWriter = mock<ZipDestinationWriter>()
    private val ioDispatcher = UnconfinedTestDispatcher()
    private val underTest = zipArchiveRepository(
        fileGateway = fileGateway,
        remoteZipArchiveStore = remoteZipArchiveStore,
        ioDispatcher = ioDispatcher,
        zipArchiveGateway = zipArchiveGateway,
        zipExtractionCache = zipExtractionCache,
        zipDestinationWriter = zipDestinationWriter,
    )

    @BeforeEach
    fun resetMocks() {
        reset(
            zipArchiveGateway,
            fileGateway,
            zipExtractionCache,
            remoteZipArchiveStore,
            zipDestinationWriter,
        )
        fileGateway.stub {
            on { allocateBytes(any(), any()) } doAnswer { it.getArgument<File>(0).usableSpace }
        }
        remoteZipArchiveStore.stub { onBlocking { isUnderRemoteRoot(any()) } doReturn false }
    }

    @Test
    fun `test that copyExtractedFile writes through the destination gateway`() = runTest {
        zipDestinationWriter.stub {
            onBlocking { copyFile(File("/staging/a.txt"), "content://tree", "zip/a.txt") } doReturn
                    "zip/a (1).txt"
        }

        val written = underTest.copyExtractedFile(
            sourcePath = "/staging/a.txt",
            destination = UriPath("content://tree"),
            relativePath = "zip/a.txt",
        )

        assertThat(written).isEqualTo("zip/a (1).txt")
    }

    @Test
    fun `test that getUniqueChildName asks the destination gateway`() = runTest {
        zipDestinationWriter.stub {
            onBlocking { freeChildName("/out", "Summer Trip") } doReturn "Summer Trip (1)"
        }

        assertThat(underTest.getUniqueChildName(UriPath("/out"), "Summer Trip"))
            .isEqualTo("Summer Trip (1)")
    }

    @Test
    fun `test that prepareRemoteArchive delegates to the remote store`() = runTest {
        val source = RemoteZipArchiveSource(NodeId(1), false, "a.zip", 10L, 20L)
        remoteZipArchiveStore.stub { onBlocking { prepare(source) } doReturn "/cache/a.zip" }

        assertThat(underTest.prepareRemoteArchive(source)).isEqualTo("/cache/a.zip")
    }

    @Test
    fun `test that clearRemoteArchives clears the remote store`() = runTest {
        underTest.clearRemoteArchives()

        verify(remoteZipArchiveStore).clear()
    }

    @Test
    fun `test that getArchiveIndex returns the index read by the gateway`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir)

        val index = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(index.archivePath).isEqualTo(archive.absolutePath)
        assertThat(index.entries.keys).containsExactly("docs", ENTRY)
        assertThat(index.isEncrypted).isFalse()
    }

    @Test
    fun `test that getArchiveIndex reads the archive only once while it is unchanged`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir)

        repeat(3) { underTest.getArchiveIndex(archive.absolutePath) }

        verify(zipArchiveGateway).openArchive(archive.absolutePath)
    }

    @Test
    fun `test that getArchiveIndex re-reads the archive when it changed on disk`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir)
        underTest.getArchiveIndex(archive.absolutePath)

        archive.delete()
        archive(dir, content = "a different archive altogether")
        underTest.getArchiveIndex(archive.absolutePath)

        verify(zipArchiveGateway, times(2)).openArchive(archive.absolutePath)
    }

    @Test
    fun `test that the index is reused while a remote archive is filling`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir)
        remoteZipArchiveStore.stub { on { identityOf(archive.absolutePath) } doReturn (10L to 20L) }
        archive.setLastModified(1_000_000L)
        underTest.getArchiveIndex(archive.absolutePath)

        archive.setLastModified(2_000_000L)
        underTest.getArchiveIndex(archive.absolutePath)

        verify(zipArchiveGateway).openArchive(archive.absolutePath)
    }

    @Test
    fun `test that getArchiveIndex throws Corrupted when the archive can no longer be read`(
        @TempDir dir: File,
    ) = runTest {
        val archive = File(dir, "a.zip").apply { writeText("not an archive any more") }

        assertThrows<ZipArchiveException.Corrupted> {
            underTest.getArchiveIndex(archive.absolutePath)
        }
    }

    @Test
    fun `test that getArchiveIndex throws Corrupted when the file is empty`(
        @TempDir dir: File,
    ) = runTest {
        val archive = File(dir, "a.zip").apply { createNewFile() }

        assertThrows<ZipArchiveException.Corrupted> {
            underTest.getArchiveIndex(archive.absolutePath)
        }
    }

    @Test
    fun `test that extractEntry returns the cached file without extracting it again`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val cached = File(dir, "cached.txt").apply { writeText("hit") }
        zipExtractionCache.stub {
            onBlocking { existing(archive, ENTRY) } doReturn cached
        }

        val states = underTest.extractEntry(archive, ENTRY).toList()

        assertThat(states).containsExactly(ZipExtractionState.Completed(cached.absolutePath))
    }

    @Test
    fun `test that extractEntry fails instead of returning a cached file when the index cannot be read`(
        @TempDir dir: File,
    ) = runTest {
        val cached = File(dir, "cached.txt").apply { writeText("hit") }
        zipExtractionCache.stub {
            onBlocking { existing(any(), any(), any()) } doReturn cached
        }

        val states = underTest.extractEntry(ARCHIVE, ENTRY).toList()

        assertThat(states.single()).isInstanceOf(ZipExtractionState.Failed::class.java)
        verify(zipExtractionCache, never()).touch(any())
    }

    @Test
    fun `test that extractEntry touches a cached file so it is evicted last`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val cached = File(dir, "cached.txt").apply { writeText("hit") }
        zipExtractionCache.stub {
            onBlocking { existing(archive, ENTRY) } doReturn cached
        }

        underTest.extractEntry(archive, ENTRY).toList()

        verify(zipExtractionCache).touch(cached)
    }

    @Test
    fun `test that extractEntry extracts into the archive folder when the entry is not cached`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val archiveFolder = File(dir, "archive-folder").apply { mkdirs() }
        stubMiss(archive, archiveFolder)

        underTest.extractEntry(archive, ENTRY).toList()

        assertThat(File(archiveFolder, ENTRY).readText()).isEqualTo(CONTENT)
    }

    @Test
    fun `test that extractEntry does not write to the cache path before the entry is complete`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val archiveFolder = File(dir, "archive-folder").apply { mkdirs() }
        stubMiss(archive, archiveFolder)
        val target = File(archiveFolder, ENTRY)
        val existedWhileInProgress = mutableListOf<Boolean>()

        // Collected on the IO dispatcher so that flowOn adds no buffer, and each state is
        // observed before the extraction goes on.
        withContext(ioDispatcher) {
            underTest.extractEntry(archive, ENTRY).collect { state ->
                if (state is ZipExtractionState.InProgress) existedWhileInProgress += target.exists()
            }
        }

        assertThat(existedWhileInProgress).containsExactly(false)
        assertThat(target.readText()).isEqualTo(CONTENT)
        assertThat(target.parentFile?.list()).asList().containsExactly(target.name)
    }

    @Test
    fun `test that extractEntry leaves no file behind when the collection stops during the copy`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val archiveFolder = File(dir, "archive-folder").apply { mkdirs() }
        stubMiss(archive, archiveFolder)

        withContext(ioDispatcher) { underTest.extractEntry(archive, ENTRY).take(1).toList() }

        assertThat(archiveFolder.walkTopDown().filter { it.isFile }.toList()).isEmpty()
    }

    @Test
    fun `test that extractEntry waits for a running extraction of the same entry and returns its file`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val archiveFolder = File(dir, "archive-folder").apply { mkdirs() }
        val target = File(archiveFolder, ENTRY)
        zipExtractionCache.stub {
            onBlocking { existing(archive, ENTRY) } doAnswer { target.takeIf { it.isFile } }
            onBlocking { archiveFolderFor(archive) } doReturn archiveFolder
        }
        val firstCopyGate = CompletableDeferred<Unit>()
        val first = launch(ioDispatcher) {
            underTest.extractEntry(archive, ENTRY).collect { state ->
                if (state is ZipExtractionState.InProgress) firstCopyGate.await()
            }
        }
        runCurrent()
        val second = async(ioDispatcher) { underTest.extractEntry(archive, ENTRY).toList() }
        runCurrent()

        assertThat(second.isCompleted).isFalse()
        firstCopyGate.complete(Unit)
        first.join()
        assertThat(second.await())
            .containsExactly(ZipExtractionState.Completed(target.absolutePath))
    }

    @Test
    fun `test that extractEntry reports a failure when the cache folder cannot be created`() =
        runTest {
            zipExtractionCache.stub {
                onBlocking { existing(ARCHIVE, ENTRY) } doReturn null
                onBlocking { archiveFolderFor(ARCHIVE) } doAnswer {
                    throw IllegalStateException("Could not create the zip extraction cache folder")
                }
            }

            val states = underTest.extractEntry(ARCHIVE, ENTRY).toList()

            assertThat(states.last()).isInstanceOf(ZipExtractionState.Failed::class.java)
        }

    @Test
    fun `test that extractEntry prunes the cache but keeps the entry it just extracted`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val archiveFolder = linkedFolder(dir, "archive-folder")
        stubMiss(archive, archiveFolder)

        underTest.extractEntry(archive, ENTRY).toList()

        verify(zipExtractionCache).prune(argThat { contains(File(archiveFolder, ENTRY).absolutePath) })
    }

    @Test
    fun `test that extractEntry keeps an archive that was listed when it prunes the cache`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val archiveFolder = linkedFolder(dir, "archive-folder")
        stubMiss(archive, archiveFolder)
        underTest.getArchiveIndex(archive)

        underTest.extractEntry(archive, ENTRY).toList()

        verify(zipExtractionCache).prune(
            argThat { containsAll(listOf(File(archiveFolder, ENTRY).absolutePath, archive)) }
        )
    }

    @Test
    fun `test that extractEntryToFolder returns the path below the destination when it is reached through a link`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val destination = linkedFolder(dir, "staging")

        val states = underTest.extractEntryToFolder(archive, ENTRY, destination.path, null).toList()

        assertThat(states.last())
            .isEqualTo(ZipExtractionState.Completed(File(destination, ENTRY).absolutePath))
        assertThat(File(destination, ENTRY).readText()).isEqualTo(CONTENT)
    }

    @Test
    fun `test that extractEntryToFolder reads the archive once for the entries of a batch`(
        @TempDir dir: File,
    ) = runTest {
        val archive = File(dir, "batch.zip").also { file ->
            ZipFile(file).apply {
                listOf("a.txt", "b.txt", "c.txt").forEach { name ->
                    addStream(name.byteInputStream(), ZipParameters().apply { fileNameInZip = name })
                }
            }
        }.absolutePath
        val destination = File(dir, "out").apply { mkdirs() }

        listOf("a.txt", "b.txt", "c.txt").forEach { entry ->
            underTest.extractEntryToFolder(archive, entry, destination.path, null).toList()
        }

        verify(zipArchiveGateway).openArchive(archive)
        assertThat(File(destination, "c.txt").readText()).isEqualTo("c.txt")
    }

    @Test
    fun `test that extractEntryToFolder reads the archive again when it changed on disk`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir)
        val destination = File(dir, "out").apply { mkdirs() }
        underTest.extractEntryToFolder(archive.absolutePath, ENTRY, destination.path, null).toList()

        archive.delete()
        archive(dir, content = "a different archive altogether")
        underTest.extractEntryToFolder(archive.absolutePath, ENTRY, destination.path, null).toList()

        verify(zipArchiveGateway, times(2)).openArchive(archive.absolutePath)
        assertThat(File(destination, ENTRY).readText()).isEqualTo("a different archive altogether")
    }

    @Test
    fun `test that extractEntry does not prune the cache when the entry failed`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir, entry = "other.txt").absolutePath
        val archiveFolder = File(dir, "archive-folder").apply { mkdirs() }
        stubMiss(archive, archiveFolder)

        underTest.extractEntry(archive, ENTRY).toList()

        verify(zipExtractionCache, never()).prune(any())
    }

    @Test
    fun `test that extractEntry asks for the password when a decrypted entry is cached`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir, password = PASSWORD).absolutePath
        stubCachedEncryptedEntry(archive, dir)

        val states = underTest.extractEntry(archive, ENTRY, password = null).toList()

        assertThat(states)
            .containsExactly(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired))
    }

    @Test
    fun `test that extractEntry rejects a wrong password when a decrypted entry is cached`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir, password = PASSWORD).absolutePath
        stubCachedEncryptedEntry(archive, dir)

        val states = underTest.extractEntry(archive, ENTRY, "wrong".toCharArray()).toList()

        assertThat(states)
            .containsExactly(ZipExtractionState.Failed(ZipArchiveException.WrongPassword))
    }

    @Test
    fun `test that extractEntry returns a cached decrypted entry when the password is right`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir, password = PASSWORD).absolutePath
        val cached = stubCachedEncryptedEntry(archive, dir)

        val states = underTest.extractEntry(archive, ENTRY, PASSWORD.toCharArray()).toList()

        assertThat(states).containsExactly(ZipExtractionState.Completed(cached.absolutePath))
    }

    @Test
    fun `test that extractEntry does not check a password again once it unlocked the archive`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir, password = PASSWORD).absolutePath
        val cached = stubCachedEncryptedEntry(archive, dir)

        repeat(3) { underTest.extractEntry(archive, ENTRY, PASSWORD.toCharArray()).toList() }

        verify(zipExtractionCache, times(3)).touch(cached)
    }

    @Test
    fun `test that extractEntry checks the password again when another archive replaced it`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir, password = PASSWORD)
        val cached = stubCachedEncryptedEntry(archive.absolutePath, dir)
        underTest.extractEntry(archive.absolutePath, ENTRY, PASSWORD.toCharArray()).toList()

        archive.delete()
        archive(dir, password = "another", content = "a different archive at the same path")
        val states =
            underTest.extractEntry(archive.absolutePath, ENTRY, PASSWORD.toCharArray()).toList()

        assertThat(states)
            .containsExactly(ZipExtractionState.Failed(ZipArchiveException.WrongPassword))
        verify(zipExtractionCache).touch(cached)
    }

    @Test
    fun `test that extractEntry extracts an encrypted entry into the protected folder`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir, password = PASSWORD).absolutePath
        val protectedFolder = File(dir, "protected").apply { mkdirs() }
        zipExtractionCache.stub {
            onBlocking { existing(archive, ENTRY, true) } doReturn null
            onBlocking { archiveFolderFor(archive, true) } doReturn protectedFolder
        }

        underTest.extractEntry(archive, ENTRY, PASSWORD.toCharArray()).toList()

        assertThat(File(protectedFolder, ENTRY).readText()).isEqualTo(CONTENT)
    }

    @Test
    fun `test that extractEntry forwards the progress emitted by the gateway`(
        @TempDir dir: File,
    ) = runTest {
        val archive = archive(dir).absolutePath
        val archiveFolder = File(dir, "archive-folder").apply { mkdirs() }
        stubMiss(archive, archiveFolder)

        val states = underTest.extractEntry(archive, ENTRY).toList()

        assertThat(states.first()).isEqualTo(
            ZipExtractionState.InProgress(CONTENT.length.toLong(), CONTENT.length.toLong())
        )
        assertThat(states.last())
            .isEqualTo(ZipExtractionState.Completed(File(archiveFolder, ENTRY).absolutePath))
    }

    @Test
    fun `test that getCachedEntryPath returns null when the entry is not cached`() = runTest {
        zipExtractionCache.stub { onBlocking { existing(ARCHIVE, ENTRY) } doReturn null }

        assertThat(underTest.getCachedEntryPath(ARCHIVE, ENTRY)).isNull()
    }

    @Test
    fun `test that clearExtractionCache clears the cache gateway`() = runTest {
        underTest.clearExtractionCache()

        verify(zipExtractionCache).clear()
    }

    @Test
    fun `test that clearProtectedExtractions clears only the protected entries`() = runTest {
        underTest.clearProtectedExtractions()

        verify(zipExtractionCache).clearProtected()
        verify(zipExtractionCache, never()).clear()
    }

    @Test
    fun `test that getDestinationFreeBytes asks for the free space of the closest existing folder`(
        @TempDir dir: File,
    ) = runTest {
        val destination = "content://tree/primary%3ADownload"
        fileGateway.stub {
            onBlocking { getExternalPathByUri(destination) } doReturn File(dir, "new/folder").path
            on { allocatableBytes(dir) } doReturn 42L
        }

        assertThat(underTest.getDestinationFreeBytes(UriPath(destination))).isEqualTo(42L)
    }

    @Test
    fun `test that getDestinationFreeBytes returns null when the destination has no path`() =
        runTest {
            val destination = "content://com.other.provider/tree/folder"
            fileGateway.stub { onBlocking { getExternalPathByUri(destination) } doReturn null }

            assertThat(underTest.getDestinationFreeBytes(UriPath(destination))).isNull()
        }

    /**
     * A folder reached through a symbolic link, as the app cache folder is on Android, so its path
     * differs from its canonical path.
     */
    private fun linkedFolder(dir: File, name: String): File {
        val target = File(dir, "$name-target").apply { mkdirs() }
        val link = File(dir, name)
        Files.createSymbolicLink(link.toPath(), target.toPath())
        return link
    }

    private fun stubMiss(archive: String, archiveFolder: File) {
        zipExtractionCache.stub {
            onBlocking { existing(archive, ENTRY) } doReturn null
            onBlocking { archiveFolderFor(archive) } doReturn archiveFolder
        }
    }

    private fun stubCachedEncryptedEntry(archive: String, dir: File): File {
        val cached = File(dir, "cached.txt").apply { writeText(CONTENT) }
        zipExtractionCache.stub {
            onBlocking { existing(archive, ENTRY, true) } doReturn cached
        }
        return cached
    }

    private fun archive(
        dir: File,
        entry: String = ENTRY,
        content: String = CONTENT,
        password: String? = null,
    ) = File(dir, "a.zip").also { file ->
        ZipFile(file, password?.toCharArray()).addStream(
            content.byteInputStream(),
            ZipParameters().apply {
                fileNameInZip = entry
                if (password != null) {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.ZIP_STANDARD
                }
            },
        )
    }

    private companion object {
        const val ARCHIVE = "/storage/a.zip"
        const val ENTRY = "docs/notes.txt"
        const val CONTENT = "plaintext"
        const val PASSWORD = "secret"
    }
}
