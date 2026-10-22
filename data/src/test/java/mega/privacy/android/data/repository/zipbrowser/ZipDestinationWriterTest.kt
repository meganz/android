package mega.privacy.android.data.repository.zipbrowser

import androidx.documentfile.provider.DocumentFile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.ZipDestinationGateway
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipDestinationWriterTest {

    private val zipDestinationGateway = mock<ZipDestinationGateway>()

    private lateinit var underTest: ZipDestinationWriter

    private lateinit var tree: DocumentFile

    @BeforeEach
    fun setUp() {
        reset(zipDestinationGateway)
        // A new writer per test, because it remembers the folders of the destination it wrote to.
        underTest = ZipDestinationWriter(
            zipDestinationGateway = zipDestinationGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
        tree = document(TREE_NAME)
        zipDestinationGateway.stub {
            on { getDocumentTree(TREE) } doReturn tree
            on { listChildNames(any()) } doReturn emptyList()
            on { getMimeTypeFromExtension("jpg") } doReturn "image/jpeg"
        }
    }

    @Test
    fun `test that copyFile creates the missing folders inside a plain folder`(
        @TempDir dir: File,
    ) = runTest {
        val destination = File(dir, "out").apply { mkdirs() }

        val written = underTest.copyFile(source(dir), destination.path, "photos/2024/cat.jpg")

        assertThat(written).isEqualTo("photos/2024/cat.jpg")
        assertThat(File(destination, "photos/2024/cat.jpg").readText()).isEqualTo(CONTENT)
    }

    @Test
    fun `test that copyFile keeps an existing file and writes the copy under the next free name`(
        @TempDir dir: File,
    ) = runTest {
        val destination = File(dir, "out").apply { mkdirs() }
        File(destination, "cat.jpg").writeText("existing")

        val written = underTest.copyFile(source(dir), destination.path, "cat.jpg")

        assertThat(written).isEqualTo("cat (1).jpg")
        assertThat(File(destination, "cat.jpg").readText()).isEqualTo("existing")
        assertThat(File(destination, "cat (1).jpg").readText()).isEqualTo(CONTENT)
    }

    @Test
    fun `test that copyFile refuses a path that leaves the destination`(
        @TempDir dir: File,
    ) = runTest {
        assertThrows<IllegalArgumentException> {
            underTest.copyFile(source(dir), dir.path, "../cat.jpg")
        }
    }

    @Test
    fun `test that freeChildName adds the number after the whole name in a plain folder`(
        @TempDir dir: File,
    ) = runTest {
        File(dir, "photos.zip").mkdirs()

        assertThat(underTest.freeChildName(dir.path, "photos.zip")).isEqualTo("photos.zip (1)")
    }

    @Test
    fun `test that copyFile writes into a document tree under the next free name`(
        @TempDir dir: File,
    ) = runTest {
        val source = source(dir)
        val created = document("cat (1).jpg")
        zipDestinationGateway.stub {
            on { listChildNames(tree) } doReturn listOf("cat.jpg")
            on { createDocument(tree, "image/jpeg", "cat (1).jpg") } doReturn created
        }

        val written = underTest.copyFile(source, TREE, "cat.jpg")

        assertThat(written).isEqualTo("cat (1).jpg")
        verify(zipDestinationGateway).write(source, created)
    }

    @Test
    fun `test that copyFile looks a document folder up once for the files of a batch`(
        @TempDir dir: File,
    ) = runTest {
        val folder = document("photos")
        val first = document("a.jpg")
        val second = document("b.jpg")
        zipDestinationGateway.stub {
            on { findFolder(tree, "photos") } doReturn folder
            on { createDocument(any(), any(), any()) } doReturn first doReturn second
        }

        underTest.copyFile(source(dir), TREE, "photos/a.jpg")
        underTest.copyFile(source(dir), TREE, "photos/b.jpg")

        verify(zipDestinationGateway, times(1)).findFolder(tree, "photos")
    }

    @Test
    fun `test that copyFile creates a document folder that is not there yet`(
        @TempDir dir: File,
    ) = runTest {
        val folder = document("photos")
        val created = document("a.jpg")
        zipDestinationGateway.stub {
            on { createFolder(tree, "photos") } doReturn folder
            on { createDocument(folder, "image/jpeg", "a.jpg") } doReturn created
        }

        val written = underTest.copyFile(source(dir), TREE, "photos/a.jpg")

        assertThat(written).isEqualTo("photos/a.jpg")
    }

    @Test
    fun `test that copyFile renames a document the provider named differently`(
        @TempDir dir: File,
    ) = runTest {
        val created = document("cat.jpg.bin")
        zipDestinationGateway.stub {
            on { createDocument(any(), any(), any()) } doReturn created
        }

        underTest.copyFile(source(dir), TREE, "cat.jpg")

        verify(zipDestinationGateway).rename(created, "cat.jpg")
    }

    @Test
    fun `test that freeChildName makes the next batch look the document folders up again`(
        @TempDir dir: File,
    ) = runTest {
        val folder = document("photos")
        val created = document("a.jpg")
        zipDestinationGateway.stub {
            on { findFolder(tree, "photos") } doReturn folder
            on { createDocument(any(), any(), any()) } doReturn created
        }
        underTest.copyFile(source(dir), TREE, "photos/a.jpg")

        underTest.freeChildName(TREE, "photos")
        underTest.copyFile(source(dir), TREE, "photos/a.jpg")

        verify(zipDestinationGateway, times(2)).findFolder(tree, "photos")
    }

    @Test
    fun `test that copyFile returns the name the provider gave a new document folder`(
        @TempDir dir: File,
    ) = runTest {
        val folder = document("photos (1)")
        val created = document("a.jpg")
        zipDestinationGateway.stub {
            on { createFolder(tree, "photos") } doReturn folder
            on { createDocument(folder, "image/jpeg", "a.jpg") } doReturn created
        }

        val written = underTest.copyFile(source(dir), TREE, "photos/a.jpg")

        assertThat(written).isEqualTo("photos (1)/a.jpg")
    }

    @Test
    fun `test that copyFile takes the next free name when a name differs only in case`(
        @TempDir dir: File,
    ) = runTest {
        val created = document("cat (1).jpg")
        zipDestinationGateway.stub {
            on { listChildNames(tree) } doReturn listOf("Cat.jpg")
            on { createDocument(tree, "image/jpeg", "cat (1).jpg") } doReturn created
        }

        val written = underTest.copyFile(source(dir), TREE, "cat.jpg")

        assertThat(written).isEqualTo("cat (1).jpg")
    }

    @Test
    fun `test that copyFile throws IOException when the provider refuses to create the document`(
        @TempDir dir: File,
    ) = runTest {
        assertThrows<IOException> {
            underTest.copyFile(source(dir), TREE, "cat.jpg")
        }
    }

    @Test
    fun `test that freeChildName adds the number after the whole name in a document tree`() =
        runTest {
            whenever(zipDestinationGateway.listChildNames(tree)).thenReturn(listOf("docs.zip"))

            assertThat(underTest.freeChildName(TREE, "docs.zip")).isEqualTo("docs.zip (1)")
        }

    @Test
    fun `test that copyFile throws FileNotFoundException when the document tree is gone`(
        @TempDir dir: File,
    ) = runTest {
        whenever(zipDestinationGateway.getDocumentTree(TREE)).thenReturn(null)

        assertThrows<FileNotFoundException> {
            underTest.copyFile(source(dir), TREE, "cat.jpg")
        }
    }

    private fun source(dir: File) = File(dir, "source.bin").apply { writeText(CONTENT) }

    private fun document(name: String) = mock<DocumentFile> { on { this.name } doReturn name }

    private companion object {
        const val TREE = "content://com.android.externalstorage.documents/tree/primary%3ADownload"
        const val TREE_NAME = "Download"
        const val CONTENT = "entry bytes"
    }
}
