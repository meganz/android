package mega.privacy.android.data.repository.zipbrowser

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.CacheGateway
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import java.io.File
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipExtractionCacheTest {

    @Test
    fun `test that cacheFileFor throws UnsafeEntryPath when the entry path leaves the archive folder`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)

        assertThrows<ZipArchiveException.UnsafeEntryPath> {
            underTest.cacheFileFor(ARCHIVE, "docs/../../outside.txt")
        }
    }

    @Test
    fun `test that cacheFileFor resolves a parent segment that stays inside the archive folder`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)

        val actual = underTest.cacheFileFor(ARCHIVE, "docs/../notes.txt").canonicalFile

        assertThat(actual.name).isEqualTo("notes.txt")
        assertThat(actual.parentFile).isEqualTo(underTest.archiveFolderFor(ARCHIVE).canonicalFile)
    }

    @Test
    fun `test that existing returns null when the entry path leaves the archive folder`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        underTest.archiveFolderFor(ARCHIVE).mkdirs()
        File(dir, "zip_browser/outside.txt").writeText("not an entry")

        assertThat(underTest.existing(ARCHIVE, "../outside.txt")).isNull()
    }

    @Test
    fun `test that cacheFileFor puts two archives of the same name in different folders`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)

        val first = underTest.cacheFileFor("/one/a.zip", "notes.txt")
        val second = underTest.cacheFileFor("/two/a.zip", "notes.txt")

        assertThat(first.parentFile).isNotEqualTo(second.parentFile)
    }

    @Test
    fun `test that cacheFileFor keeps a remote archive in one folder while it fills`(
        @TempDir dir: File,
    ) = runTest {
        val archive = File(dir, "archive.zip").apply { writeBytes(ByteArray(10)) }
        val store = mock<RemoteZipArchiveStore>().stub {
            on { identityOf(archive.absolutePath) } doReturn (10L to 20L)
        }
        val underTest = cache(dir, maxBytes = CAP, remoteZipArchiveStore = store)
        archive.setLastModified(1_000_000L)
        val first = underTest.cacheFileFor(archive.absolutePath, "notes.txt")

        archive.setLastModified(2_000_000L)
        val second = underTest.cacheFileFor(archive.absolutePath, "notes.txt")

        assertThat(second.parentFile).isEqualTo(first.parentFile)
    }

    @Test
    fun `test that cacheFileFor returns the same path for the same entry`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)

        assertThat(underTest.cacheFileFor(ARCHIVE, "a/b.txt"))
            .isEqualTo(underTest.cacheFileFor(ARCHIVE, "a/b.txt"))
    }

    @Test
    fun `test that existing returns null when the entry has never been extracted`(
        @TempDir dir: File,
    ) = runTest {
        assertThat(cache(dir, maxBytes = CAP).existing(ARCHIVE, "nope.txt")).isNull()
    }

    @Test
    fun `test that existing returns the file once the entry has been extracted`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val file = underTest.cacheFileFor(ARCHIVE, "a.txt").write(10)

        assertThat(underTest.existing(ARCHIVE, "a.txt")).isEqualTo(file)
    }

    @Test
    fun `test that prune keeps everything when the cache is within its cap`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = 1_000L)
        val file = underTest.cacheFileFor(ARCHIVE, "a.bin").write(200)

        underTest.prune()

        assertThat(file.exists()).isTrue()
    }

    @Test
    fun `test that prune evicts the least recently touched file first`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = 300L)
        val old = underTest.cacheFileFor(ARCHIVE, "old.bin").write(200)
        val recent = underTest.cacheFileFor(ARCHIVE, "recent.bin").write(200)
        old.setLastModified(1_000L)
        recent.setLastModified(2_000L)

        underTest.prune()

        assertThat(old.exists()).isFalse()
        assertThat(recent.exists()).isTrue()
    }

    @Test
    fun `test that touch moves a file to the most recently used end`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = 300L)
        val first = underTest.cacheFileFor(ARCHIVE, "first.bin").write(200)
        val second = underTest.cacheFileFor(ARCHIVE, "second.bin").write(200)
        first.setLastModified(1_000L)
        second.setLastModified(2_000L)

        underTest.touch(first)
        underTest.prune()

        assertThat(first.exists()).isTrue()
        assertThat(second.exists()).isFalse()
    }

    @Test
    fun `test that prune keeps an excluded file even when it alone exceeds the cap`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = 100L)
        val huge = underTest.cacheFileFor(ARCHIVE, "huge.bin").write(5_000)

        underTest.prune(exclude = setOf(huge.absolutePath))

        assertThat(huge.exists()).isTrue()
    }

    @Test
    fun `test that prune terminates when every remaining file is excluded`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = 1L)
        val first = underTest.cacheFileFor(ARCHIVE, "a.bin").write(500)
        val second = underTest.cacheFileFor(ARCHIVE, "b.bin").write(500)

        underTest.prune(exclude = setOf(first.absolutePath, second.absolutePath))

        assertThat(listOf(first, second).all { it.exists() }).isTrue()
    }

    @Test
    fun `test that clear removes every extracted file`(@TempDir dir: File) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val file = underTest.cacheFileFor(ARCHIVE, "a.bin").write(10)

        underTest.clear()

        assertThat(file.exists()).isFalse()
    }

    @Test
    fun `test that cacheFileFor moves to a new folder when the archive at the same path is replaced`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val archive = File(dir, "a.zip").apply { writeText("first archive") }
        val first = underTest.cacheFileFor(archive.absolutePath, "notes.txt")

        archive.writeText("a different archive downloaded to the same path")
        val second = underTest.cacheFileFor(archive.absolutePath, "notes.txt")

        assertThat(second.parentFile).isNotEqualTo(first.parentFile)
    }

    @Test
    fun `test that existing does not return an entry extracted from the archive previously at the same path`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val archive = File(dir, "a.zip").apply { writeText("first archive") }
        underTest.cacheFileFor(archive.absolutePath, "notes.txt").write(10)

        archive.writeText("a different archive downloaded to the same path")

        assertThat(underTest.existing(archive.absolutePath, "notes.txt")).isNull()
    }

    @Test
    fun `test that cacheFileFor keeps the folder of a nested archive when it is touched`(@TempDir dir: File) =
        runTest {
            val underTest = cache(dir, maxBytes = CAP)
            val nested = underTest.cacheFileFor(ARCHIVE, "inner.zip").write(10)
            val before = underTest.cacheFileFor(nested.absolutePath, "notes.txt")

            nested.setLastModified(nested.lastModified() + 60_000L)

            assertThat(underTest.cacheFileFor(nested.absolutePath, "notes.txt")).isEqualTo(before)
        }

    @Test
    fun `test that cacheFileFor keeps a protected entry apart from the same entry without a password`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)

        assertThat(underTest.cacheFileFor(ARCHIVE, "a.txt", isProtected = true))
            .isNotEqualTo(underTest.cacheFileFor(ARCHIVE, "a.txt"))
    }

    @Test
    fun `test that clearProtected removes the protected entries and keeps the others`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val protected = underTest.cacheFileFor(ARCHIVE, "secret.txt", isProtected = true).write(10)
        val plain = underTest.cacheFileFor(ARCHIVE, "plain.txt").write(10)

        underTest.clearProtected()

        assertThat(protected.exists()).isFalse()
        assertThat(plain.exists()).isTrue()
    }

    @Test
    fun `test that clear also removes the protected entries`(@TempDir dir: File) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val protected = underTest.cacheFileFor(ARCHIVE, "secret.txt", isProtected = true).write(10)

        underTest.clear()

        assertThat(protected.exists()).isFalse()
    }

    @Test
    fun `test that prune evicts protected entries under the same cap`(@TempDir dir: File) =
        runTest {
            val underTest = cache(dir, maxBytes = 300)
            val old = underTest.cacheFileFor(ARCHIVE, "old.bin", isProtected = true)
                .write(200)
                .apply { setLastModified(1_000L) }
            val recent = underTest.cacheFileFor(ARCHIVE, "recent.bin").write(200)

            underTest.prune()

            assertThat(old.exists()).isFalse()
            assertThat(recent.exists()).isTrue()
        }

    @Test
    fun `test that clearProtected does not create the cache folder when it is not there`(
        @TempDir dir: File,
    ) = runTest {
        val root = File(dir, "zip_browser")
        val cacheGateway = mock<CacheGateway>().stub {
            onBlocking { getCacheFolder("zip_browser") } doReturn root
            onBlocking { getOrCreateCacheFolder("zip_browser") } doAnswer { root.apply { mkdirs() } }
        }
        val underTest = ZipExtractionCache(
            cacheGateway = cacheGateway,
            fileGateway = mock(),
            maxBytes = CAP,
            remoteZipArchiveStore = mock(),
            ioDispatcher = UnconfinedTestDispatcher(),
        )

        underTest.clearProtected()

        assertThat(root.exists()).isFalse()
    }

    @Test
    fun `test that freeBytes returns the allocatable bytes of the cache folder`(
        @TempDir dir: File,
    ) = runTest {
        val fileGateway = mock<FileGateway> {
            on { allocatableBytes(File(dir, "zip_browser")) } doReturn 4_096L
        }
        val underTest = cache(dir, maxBytes = CAP, fileGateway = fileGateway)

        assertThat(underTest.freeBytes()).isEqualTo(4_096L)
    }

    @Test
    fun `test that newStagingFolder creates a new folder outside the cache for each save`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)

        val first = underTest.newStagingFolder()
        val second = underTest.newStagingFolder()

        assertThat(first.isDirectory).isTrue()
        assertThat(second).isNotEqualTo(first)
        assertThat(first.startsWith(File(dir, "zip_browser"))).isFalse()
    }

    @Test
    fun `test that clearUnusedStaging deletes a folder without files even when its upload is queued`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val folder = underTest.newStagingFolder()
        File(folder, "Photos/2024").mkdirs()

        underTest.clearUnusedStaging(pathsInUse = setOf(File(folder, "Photos").path), minAge = 1.hours)

        assertThat(folder.exists()).isFalse()
    }

    @Test
    fun `test that clearUnusedStaging keeps a folder whose files a queued upload reads`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val folder = underTest.newStagingFolder()
        val file = File(folder, "Photos/a.jpg").write(10)
        folder.setLastModified(OLD)

        underTest.clearUnusedStaging(pathsInUse = setOf(file.path), minAge = 1.hours)

        assertThat(file.exists()).isTrue()
    }

    @Test
    fun `test that clearUnusedStaging deletes an old folder with files that no upload reads`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val folder = underTest.newStagingFolder()
        File(folder, "a.jpg").write(10)
        folder.setLastModified(OLD)

        underTest.clearUnusedStaging(pathsInUse = emptySet(), minAge = 1.hours)

        assertThat(folder.exists()).isFalse()
    }

    @Test
    fun `test that clearUnusedStaging keeps a recent folder with files that no upload reads yet`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val folder = underTest.newStagingFolder()
        val file = File(folder, "a.jpg").write(10)

        underTest.clearUnusedStaging(pathsInUse = emptySet(), minAge = 1.hours)

        assertThat(file.exists()).isTrue()
    }

    @Test
    fun `test that clearUnusedStaging keeps every folder with files when the queue is not known`(
        @TempDir dir: File,
    ) = runTest {
        val underTest = cache(dir, maxBytes = CAP)
        val folder = underTest.newStagingFolder()
        val file = File(folder, "a.jpg").write(10)
        folder.setLastModified(OLD)

        underTest.clearUnusedStaging(pathsInUse = null, minAge = 1.hours)

        assertThat(file.exists()).isTrue()
    }

    private fun cache(
        dir: File,
        maxBytes: Long,
        remoteZipArchiveStore: RemoteZipArchiveStore = mock(),
        fileGateway: FileGateway = mock(),
    ): ZipExtractionCache {
        val root = File(dir, "zip_browser").apply { mkdirs() }
        val staging = File(dir, "zip_browser_save").apply { mkdirs() }
        val cacheGateway = mock<CacheGateway>().stub {
            onBlocking { getOrCreateCacheFolder("zip_browser") } doReturn root
            onBlocking { getCacheFolder("zip_browser") } doReturn root
            onBlocking { getOrCreateCacheFolder("zip_browser_save") } doReturn staging
            onBlocking { getCacheFolder("zip_browser_save") } doReturn staging
        }
        return ZipExtractionCache(
            cacheGateway = cacheGateway,
            fileGateway = fileGateway,
            maxBytes = maxBytes,
            remoteZipArchiveStore = remoteZipArchiveStore,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    private fun File.write(bytes: Int) = apply {
        parentFile?.mkdirs()
        writeBytes(ByteArray(bytes))
    }

    private companion object {
        const val ARCHIVE = "/storage/archive.zip"
        const val CAP = 1024L * 1024
        const val OLD = 1_000_000L
    }
}
