package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.mapper.zipbrowser.ZipTreeNodeMapper
import mega.privacy.android.domain.entity.zipbrowser.ZipEntryType
import mega.privacy.android.domain.entity.zipbrowser.ZipTreeNode
import mega.privacy.android.domain.repository.ZipBrowserRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files
import java.util.Enumeration
import java.util.zip.ZipEntry
import java.util.zip.ZipFile


@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipBrowserRepositoryImplTest {
    @TempDir
    lateinit var temporaryFolder: File

    private lateinit var underTest: ZipBrowserRepository

    private val zipTreeNodeMapper = mock<ZipTreeNodeMapper>()

    @BeforeAll
    fun setUp() {
        initUnderTest()
    }

    private fun initUnderTest() {
        underTest = ZipBrowserRepositoryImpl(
            zipTreeNodeMapper = zipTreeNodeMapper,
            ioDispatcher = UnconfinedTestDispatcher()
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(zipTreeNodeMapper)
    }

    @Test
    fun `test that the ZipNodeTree returns empty`() = runTest {
        val mockEnumeration = mock<Enumeration<out ZipEntry>>()
        val testZipFile = mock<ZipFile> {
            on { entries() }.thenReturn(mockEnumeration)
        }
        whenever(mockEnumeration.hasMoreElements()).thenReturn(false)
        val actual = underTest.getZipNodeTree(testZipFile)
        assertThat(actual).isEmpty()
    }

    @Test
    fun `test that the ZipNodeTree is returned`() = runTest {
        val testEnumeration = mock<Enumeration<out ZipEntry>>()
        val testZipFile = mock<ZipFile> {
            on { entries() }.thenReturn(testEnumeration)
        }

        val testPath1 = "zipFolder/"
        val testPath2 = "zipFolder/zipSubFolder/"
        val testPath3 = "zipFolder/zipSubFolder/zipFile.zip"
        val testPath4 = "zipFolder/zipSubFolder/file.txt"


        val testEntry1 = initZipEntry(testPath1, true)
        val testEntry2 = initZipEntry(testPath2, true)
        val testEntry3 = initZipEntry(testPath3, false)
        val testEntry4 = initZipEntry(testPath4, false)

        whenever(testEnumeration.hasMoreElements()).thenReturn(true, true, true, true, false)
        whenever(testEnumeration.nextElement()).thenReturn(
            testEntry1,
            testEntry2,
            testEntry3,
            testEntry4,
        )

        val actual = underTest.getZipNodeTree(testZipFile)
        assertThat(actual).isNotEmpty()
        assertThat(actual.keys.size).isEqualTo(4)
    }

    private fun initZipEntry(
        expectedName: String,
        expectedIsDirectory: Boolean,
    ) = mock<ZipEntry> {
        on { name }.thenReturn(expectedName)
        on { size }.thenReturn(100L)
        on { isDirectory }.thenReturn(expectedIsDirectory)
    }

    @Test
    fun `test that the ZipNodeTree is returned correctly when zip entry is the file`() =
        runTest {
            val testEnumeration = mock<Enumeration<out ZipEntry>>()
            val testZipFile = mock<ZipFile> {
                on { entries() }.thenReturn(testEnumeration)
            }

            val testPath = "file.txt"
            val testEntry = initZipEntry(testPath, false)
            val testZipTreeNode = initZipTreeNode(testPath, testPath, ZipEntryType.File)

            whenever(testEnumeration.hasMoreElements()).thenReturn(true, false)
            whenever(testEnumeration.nextElement()).thenReturn(testEntry)
            whenever(
                zipTreeNodeMapper(
                    testEntry,
                    testPath,
                    testPath,
                    null,
                    ZipEntryType.File
                )
            ).thenReturn(
                testZipTreeNode
            )

            val actual = underTest.getZipNodeTree(testZipFile)
            assertThat(actual).isNotEmpty()
            assertThat(actual.keys.size).isEqualTo(1)
            assertThat(actual[testPath]).isEqualTo(testZipTreeNode)
        }

    private fun initZipTreeNode(
        expectedName: String,
        expectedPath: String,
        expectedZipEntryType: ZipEntryType,
    ) = mock<ZipTreeNode> {
        on { name }.thenReturn(expectedName)
        on { size }.thenReturn(100L)
        on { path }.thenReturn(expectedPath)
        on { parentPath }.thenReturn(null)
        on { zipEntryType }.thenReturn(expectedZipEntryType)
    }

    @Test
    fun `test that the ZipNodeTree is returned correctly when zip entry is the folder`() =
        runTest {
            val testEnumeration = mock<Enumeration<out ZipEntry>>()
            val testZipFile = mock<ZipFile> {
                on { entries() }.thenReturn(testEnumeration)
            }

            val testPath = "zipFolder/"
            val testName = testPath.removeSuffix("/")
            val testEntry = initZipEntry(testPath, true)
            val testZipTreeNode = initZipTreeNode(testPath, testPath, ZipEntryType.Folder)

            whenever(testEnumeration.hasMoreElements()).thenReturn(true, false)
            whenever(testEnumeration.nextElement()).thenReturn(testEntry)
            whenever(
                zipTreeNodeMapper(
                    testEntry,
                    testName,
                    testName,
                    null,
                    ZipEntryType.Folder
                )
            ).thenReturn(
                testZipTreeNode
            )

            val actual = underTest.getZipNodeTree(testZipFile)
            assertThat(actual).isNotEmpty()
            assertThat(actual.keys.size).isEqualTo(1)
            assertThat(actual[testName]).isEqualTo(testZipTreeNode)
        }

    @Test
    fun `test that the unzipFile function returns false when a zip entry escapes the unzip root`() =
        runTest {
            val testEnumeration = mock<Enumeration<out ZipEntry>>()
            val testZipFile = mock<ZipFile> {
                on { entries() }.thenReturn(testEnumeration)
            }

            val testEntry = initZipEntry("../escaped/", true)

            whenever(testEnumeration.hasMoreElements()).thenReturn(true, false)
            whenever(testEnumeration.nextElement()).thenReturn(testEntry)

            val unzipRootPath = File(temporaryFolder, "zipFile").absolutePath + File.separator
            val actual = underTest.unzipFile(testZipFile, unzipRootPath)

            assertThat(actual).isFalse()
            assertThat(File(temporaryFolder, "escaped").exists()).isFalse()
        }

    @Test
    fun `test that the unzipFile function returns true when the unzip root path is reached through a symbolic link`() =
        runTest {
            val testEnumeration = mock<Enumeration<out ZipEntry>>()
            val testZipFile = mock<ZipFile> {
                on { entries() }.thenReturn(testEnumeration)
            }

            val testEntry = initZipEntry("zipFolder/", true)

            whenever(testEnumeration.hasMoreElements()).thenReturn(true, false)
            whenever(testEnumeration.nextElement()).thenReturn(testEntry)

            val realRoot = File(temporaryFolder, "real").apply { mkdirs() }
            val linkedRoot = File(temporaryFolder, "linked")
            Files.createSymbolicLink(linkedRoot.toPath(), realRoot.toPath())

            val unzipRootPath = File(linkedRoot, "zipFile").absolutePath + File.separator
            val actual = underTest.unzipFile(testZipFile, unzipRootPath)

            assertThat(actual).isTrue()
            assertThat(File(realRoot, "zipFile${File.separator}zipFolder").exists()).isTrue()
        }

    @Test
    fun `test that the unzipFile function returns true`() =
        runTest {
            val testEnumeration = mock<Enumeration<out ZipEntry>>()
            val testName = "zipFile/"
            val testPath = File(temporaryFolder, testName)
            val testZipFile = mock<ZipFile> {
                on { entries() }.thenReturn(testEnumeration)
            }

            val testEntry = initZipEntry(testName, true)

            whenever(testEnumeration.hasMoreElements()).thenReturn(true, false)
            whenever(testEnumeration.nextElement()).thenReturn(testEntry)

            val actual = underTest.unzipFile(testZipFile, testPath.canonicalPath)
            assertThat(actual).isTrue()
        }

    @Test
    fun `test that the unzipFile function returns false when an Exception is raised`() =
        runTest {
            val testEnumeration = mock<Enumeration<out ZipEntry>>()
            val testName = "zipFile/"
            val testPath = File(temporaryFolder, testName).absolutePath
            val testZipFile = mock<ZipFile> {
                on { entries() }.thenReturn(testEnumeration)
            }

            val testEntry = initZipEntry(testName, false)

            whenever(testEnumeration.hasMoreElements()).thenReturn(true, false)
            whenever(testEnumeration.nextElement()).thenReturn(testEntry)
            whenever(testZipFile.getInputStream(anyOrNull())).thenThrow(NullPointerException())

            val actual = underTest.unzipFile(testZipFile, testPath)
            assertThat(actual).isFalse()
        }

    @Test
    fun `test that getUnzipRootPath returns a folder next to the zip file named after it`() =
        runTest {
            val zipFile = File(temporaryFolder, "report.zip").apply { writeText("archive") }

            val actual = File(underTest.getUnzipRootPath(zipFile.path))

            assertThat(actual.parentFile).isEqualTo(temporaryFolder)
            assertThat(actual.name).matches("report_[0-9a-f]{16}")
        }

    @Test
    fun `test that getUnzipRootPath returns a path that ends with the separator`() = runTest {
        val zipFile = File(temporaryFolder, "report.zip").apply { writeText("archive") }

        assertThat(underTest.getUnzipRootPath(zipFile.path)).endsWith(File.separator)
    }

    @Test
    fun `test that getUnzipRootPath returns the same folder when the zip file is not changed`() =
        runTest {
            val zipFile = File(temporaryFolder, "report.zip").apply { writeText("archive") }

            assertThat(underTest.getUnzipRootPath(zipFile.path))
                .isEqualTo(underTest.getUnzipRootPath(zipFile.path))
        }

    @Test
    fun `test that getUnzipRootPath returns a different folder when another zip file replaces the zip file`() =
        runTest {
            val zipFile = File(temporaryFolder, "report.zip").apply {
                writeText("private archive")
                setLastModified(1_000_000L)
            }
            val earlierRootPath = underTest.getUnzipRootPath(zipFile.path)

            zipFile.writeText("other archive with another size")
            zipFile.setLastModified(1_000_000L)

            assertThat(underTest.getUnzipRootPath(zipFile.path)).isNotEqualTo(earlierRootPath)
        }

    @Test
    fun `test that getUnzipRootPath returns a different folder when only the last modified time changes`() =
        runTest {
            val zipFile = File(temporaryFolder, "report.zip").apply {
                writeText("archive")
                setLastModified(1_000_000L)
            }
            val earlierRootPath = underTest.getUnzipRootPath(zipFile.path)

            zipFile.setLastModified(2_000_000L)

            assertThat(underTest.getUnzipRootPath(zipFile.path)).isNotEqualTo(earlierRootPath)
        }

    @Test
    fun `test that isZipEntryExtracted returns true when the entry file is inside the unzip root`() =
        runTest {
            val root = File(temporaryFolder, "report_root").apply { mkdirs() }
            File(root, "folder").mkdirs()
            File(root, "folder/document.csv").writeText("content")

            val actual = underTest.isZipEntryExtracted(
                unzipRootPath = root.path + File.separator,
                entryPath = "folder/document.csv"
            )

            assertThat(actual).isTrue()
        }

    @Test
    fun `test that isZipEntryExtracted returns false when the entry file does not exist`() =
        runTest {
            val root = File(temporaryFolder, "report_root").apply { mkdirs() }

            val actual = underTest.isZipEntryExtracted(
                unzipRootPath = root.path + File.separator,
                entryPath = "document.csv"
            )

            assertThat(actual).isFalse()
        }

    @Test
    fun `test that isZipEntryExtracted returns false when the entry is a folder`() = runTest {
        val root = File(temporaryFolder, "report_root").apply { mkdirs() }
        File(root, "folder").mkdirs()

        val actual = underTest.isZipEntryExtracted(
            unzipRootPath = root.path + File.separator,
            entryPath = "folder"
        )

        assertThat(actual).isFalse()
    }

    @Test
    fun `test that isZipEntryExtracted returns false when the entry path leaves the unzip root`() =
        runTest {
            val root = File(temporaryFolder, "report_new").apply { mkdirs() }
            File(temporaryFolder, "report_old").mkdirs()
            File(temporaryFolder, "report_old/document.csv").writeText("private content")

            val actual = underTest.isZipEntryExtracted(
                unzipRootPath = root.path + File.separator,
                entryPath = "../report_old/document.csv"
            )

            assertThat(actual).isFalse()
        }

    @Test
    fun `test that isZipEntryExtracted returns false when the entry path is a sibling folder with the same prefix`() =
        runTest {
            val root = File(temporaryFolder, "report").apply { mkdirs() }
            File(temporaryFolder, "report2").mkdirs()
            File(temporaryFolder, "report2/document.csv").writeText("private content")

            val actual = underTest.isZipEntryExtracted(
                unzipRootPath = root.path + File.separator,
                entryPath = "../report2/document.csv"
            )

            assertThat(actual).isFalse()
        }
}