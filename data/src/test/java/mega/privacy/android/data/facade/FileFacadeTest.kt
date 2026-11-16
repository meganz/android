package mega.privacy.android.data.facade

import android.content.ContentProviderClient
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.UriPermission
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.DATA
import android.provider.MediaStore.MediaColumns.DATE_ADDED
import android.provider.MediaStore.MediaColumns.DATE_MODIFIED
import android.provider.MediaStore.MediaColumns.DATE_TAKEN
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.data.extensions.toUri
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.mapper.file.DocumentFileMapper
import mega.privacy.android.data.wrapper.DocumentFileWrapper
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.document.DocumentFolder
import mega.privacy.android.domain.entity.document.DocumentMetadata
import mega.privacy.android.domain.entity.file.FileStorageType
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.entity.uri.UriPath
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.ArgumentMatchers.isNull
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@ExperimentalCoroutinesApi
@OptIn(ExperimentalTime::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class FileFacadeTest {

    private lateinit var underTest: FileFacade
    private val context: Context = mock()
    private val documentFileMapper: DocumentFileMapper = mock()
    private val environmentMock = mockStatic(Environment::class.java)
    private val deviceGateway = mock<DeviceGateway>()
    private val documentFileWrapper = mock<DocumentFileWrapper>()

    @TempDir
    lateinit var temporaryFolder: File

    @BeforeAll
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        underTest = FileFacade(
            context = context,
            documentFileMapper = documentFileMapper,
            deviceGateway = deviceGateway,
            documentFileWrapper = documentFileWrapper,
        )
    }

    @BeforeEach
    fun resetDirectQuerySupportedCache() {
        underTest.resetDirectQuerySupportedCacheForTests()
    }

    @AfterAll
    fun clearMock() {
        environmentMock.close()
    }

    @Test
    fun `test that get external path by uri returns the same as uriString param if it is already a path`() =
        runTest {
            val uriString = "/storage/emulated/0/folder/file.txt"
            val expected = uriString

            assertThat(underTest.getExternalPathByUri(uriString)).isEqualTo(expected)
        }

    @Test
    fun `test that get external path by uri returns the uri string if uriString is a file uri`() =
        runTest {
            mockStatic(Uri::class.java).use { uriMock ->
                val uriString = "file:///storage/emulated/0/folder/file.txt"
                val expected = "/storage/emulated/0/Sync/someFolder"
                val contentUriMock: Uri = mock {
                    on { scheme } doReturn "file"
                    on { path } doReturn expected
                }

                whenever(contentUriMock.toString()).thenReturn(uriString)
                whenever(Uri.parse(uriString)).thenReturn(contentUriMock)
                whenever(documentFileWrapper.getAbsolutePathFromContentUri(contentUriMock)).thenReturn(
                    expected
                )

                assertThat(underTest.getExternalPathByUri(uriString)).isEqualTo(expected)
            }
        }

    @Test
    fun `test that get external path by uri returns the uri string if uriString is a content uri`() =
        runTest {
            mockStatic(Uri::class.java).use { uriMock ->
                val uriString =
                    "content://com.android.externalstorage.documents/tree/primary%3ASync%2FsomeFolder"
                val expected = "/storage/emulated/0/Sync/someFolder"
                val contentUriMock: Uri = mock {
                    on { scheme } doReturn "content"
                }

                whenever(contentUriMock.toString()).thenReturn(uriString)
                whenever(contentUriMock.lastPathSegment).thenReturn("primary:Sync/someFolder")
                whenever(Uri.parse(uriString)).thenReturn(contentUriMock)
                whenever(documentFileWrapper.getAbsolutePathFromContentUri(contentUriMock)).thenReturn(
                    expected
                )

                assertThat(underTest.getExternalPathByUri(uriString)).isEqualTo(expected)
            }
        }

    @Test
    fun `test that buildExternalStorageFile returns correctly`() = runTest {
        val file = mock<File> {
            on { absolutePath } doReturn "/storage/emulated/0"
        }
        whenever(Environment.getExternalStorageDirectory()).thenReturn(file)
        val actual = underTest.buildExternalStorageFile("/Mega.txt")

        assertThat(actual.path).isEqualTo("/storage/emulated/0/Mega.txt")
    }

    @Test
    fun `test that get file by path returns file if file exists`() = runTest {
        val result = underTest.getFileByPath(temporaryFolder.path)

        assertThat(result).isEqualTo(temporaryFolder)
    }

    @Test
    fun `test that get file by path returns null if file does not exist`() = runTest {
        val result = underTest.getFileByPath("non/existent/path")

        assertThat(result).isNull()
    }

    @Test
    fun `test that getTotalSize returns correct file size`() = runTest {
        val expectedSize = 1000L
        val file = mock<File> {
            on { isFile } doReturn true
            on { length() } doReturn expectedSize
        }

        val actualSize = underTest.getTotalSize(file)
        assertEquals(expectedSize, actualSize)
    }

    @Test
    fun `test that getTotalSize returns correct total size if it's a directory`() = runTest {
        val file1 = mock<File> {
            on { isFile } doReturn true
            on { isDirectory } doReturn false
            on { length() } doReturn 1000L
        }
        val file2 = mock<File> {
            on { isFile } doReturn true
            on { isDirectory } doReturn false
            on { length() } doReturn 1500L
        }
        val childDir = mock<File> {
            on { isFile } doReturn false
            on { isDirectory } doReturn true
            on { listFiles() } doReturn arrayOf(file1, file2)
        }
        val dir = mock<File> {
            on { isFile } doReturn false
            on { isDirectory } doReturn true
            on { listFiles() } doReturn arrayOf(file1, file2, childDir)
        }

        val actualSize = underTest.getTotalSize(dir)
        assertThat(actualSize).isEqualTo(5000L)
    }

    @Test
    fun `test that delete file by uri returns correct result`() = runTest {
        val contentUriMock: Uri = mock()
        val contentResolver = mock<ContentResolver>()
        whenever(context.contentResolver).thenReturn(contentResolver)
        whenever(contentResolver.delete(contentUriMock, null, null)).thenReturn(1)
        val result = underTest.deleteFileByUri(contentUriMock)

        assertThat(result).isTrue()
    }

    @Test
    fun `test that getFileNameFromUri returns correct result from DocumentFile file`() = runTest {
        mockStatic(Uri::class.java).use { _ ->
            val expected = "File name"
            val testUri = "file:///example"
            val file = File(temporaryFolder, "file.txt")
            file.createNewFile()
            val uri = mock<Uri> {
                on { this.scheme } doReturn "file"
                on { this.path } doReturn file.path
            }
            val documentFile = mock<DocumentFile> {
                on { name } doReturn expected
            }

            whenever(Uri.parse(testUri)).thenReturn(uri)
            whenever(documentFileWrapper.fromUri(uri)) doReturn documentFile

            assertThat(underTest.getFileNameFromUri(testUri)).isEqualTo(expected)
        }
    }

    @Test
    fun `test that getFileNameFromUri returns correct result from DocumentFile tree uri`() =
        runTest {
            mockStatic(Uri::class.java).use { _ ->
                val expected = "File name"
                val testUri = "file:///example"
                val uri = mock<Uri>()
                val documentFile = mock<DocumentFile> {
                    on { name } doReturn expected
                }

                whenever(Uri.parse(testUri)).thenReturn(uri)
                whenever(documentFileWrapper.fromUri(uri)) doReturn documentFile

                assertThat(underTest.getFileNameFromUri(testUri)).isEqualTo(expected)
            }
        }

    @Test
    fun `test that getFileNameFromUri returns correct result from DocumentFile single uri`() =
        runTest {
            mockStatic(Uri::class.java).use { _ ->
                val expected = "File name"
                val testUri = "file:///example"
                val uri = mock<Uri> {
                    on { this.scheme } doReturn "file"
                    on { this.path } doReturn testUri
                }
                val documentFile = mock<DocumentFile> {
                    on { name } doReturn expected
                }

                whenever(Uri.parse(testUri)).thenReturn(uri)
                whenever(documentFileWrapper.fromUri(uri)) doReturn documentFile

                assertThat(underTest.getFileNameFromUri(testUri)).isEqualTo(expected)
            }
        }


    @Test
    fun `test that getFileNameFromUri returns correct result from content resolver`() = runTest {
        mockStatic(Uri::class.java).use { _ ->
            val expected = "File name"
            val testUri = "uri://example"
            val sizeColumn = 3
            val uri = mock<Uri>()
            val contentResolver = mock<ContentResolver>()
            val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
            val cursor = mock<Cursor>()
            whenever(Uri.parse(testUri)).thenReturn(uri)
            whenever(context.contentResolver) doReturn contentResolver
            whenever(contentResolver.query(uri, projection, null, null, null)) doReturn cursor
            whenever(cursor.moveToFirst()) doReturn true
            whenever(cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)) doReturn sizeColumn
            whenever(cursor.getString(sizeColumn)) doReturn expected

            val actual = underTest.getFileNameFromUri(testUri)

            assertThat(actual).isEqualTo(expected)
        }
    }

    @Test
    fun `test that getFileSizeFromUri returns correct result from content resolver`() = runTest {
        mockStatic(Uri::class.java).use { _ ->
            val expected = 897455L
            val testUri = "uri://example"
            val sizeColumn = 2
            val uri = mock<Uri>()
            val contentResolver = mock<ContentResolver>()
            val projection = arrayOf(OpenableColumns.SIZE)
            val cursor = mock<Cursor>()
            whenever(Uri.parse(testUri)).thenReturn(uri)
            whenever(context.contentResolver) doReturn contentResolver
            whenever(contentResolver.query(uri, projection, null, null, null)) doReturn cursor
            whenever(cursor.moveToFirst()) doReturn true
            whenever(cursor.getColumnIndex(OpenableColumns.SIZE)) doReturn sizeColumn
            whenever(cursor.getLong(sizeColumn)) doReturn expected

            val actual = underTest.getFileSizeFromUri(testUri)

            assertThat(actual).isEqualTo(expected)
        }
    }

    @ParameterizedTest
    @ValueSource(strings = ["../", "/data/data/mega.privacy.android.app/files/Download", "/data/user/0/mega.privacy.android.app", "../data/user/0/mega.privacy.android.app", "../data/data/mega.privacy.android.app"])
    fun `test that isPathInsecure returns true when a path which contains app directory is given`(
        path: String,
    ) =
        runTest {
            val result = underTest.isPathInsecure(path)

            assertThat(result).isTrue()
        }

    @Test
    fun `test that isPathInsecure returns false when a path which does not contain app directory is given`() =
        runTest {
            val path = "/storage/emulated/0/Android/data/mega.privacy.android/files/Download"
            val result = underTest.isPathInsecure(path)

            assertThat(result).isFalse()
        }

    @Test
    fun `test that isMalformedPathFromExternalApp returns false when a path which does not contain app directory is given`() =
        runTest {
            val action = "action"
            val path = "/storage/emulated/0/Android/data/mega.privacy.android/files/Download"
            val result = underTest.isMalformedPathFromExternalApp(action, path)

            assertThat(result).isFalse()
        }

    @Test
    fun `test that isMalformedPathFromExternalApp returns true selected action is ACTION_SEND`() =
        runTest {
            val action = "android.intent.action.SEND"
            val path = "/data/data/mega.privacy.android.app/files/Download"
            val result = underTest.isMalformedPathFromExternalApp(action, path)

            assertThat(result).isTrue()
        }

    @Test
    fun `test that isMalformedPathFromExternalApp returns true selected action is ACTION_SEND_MULTIPLE`() =
        runTest {
            val action = "android.intent.action.SEND_MULTIPLE"
            val path = "/data/data/mega.privacy.android.app/files/Download"
            val result = underTest.isMalformedPathFromExternalApp(action, path)

            assertThat(result).isTrue()
        }

    @Test
    fun `test that isMalformedPathFromExternalApp returns false selected action is not ACTION_SEND or ACTION_SEND_MULTIPLE`() =
        runTest {
            val action = "action"
            val path = "/storage/emulated/0/Android/data/mega.privacy.android/files/Download"
            val result = underTest.isMalformedPathFromExternalApp(action, path)

            assertThat(result).isFalse()
        }

    @Test
    fun `test that isMalformedPathFromExternalApp returns false when path is secure`() =
        runTest {
            val action = "android.intent.action.SEND_MULTIPLE"
            val path = "/storage/emulated/0/Android/data/mega.privacy.android/files/Download"
            val result = underTest.isMalformedPathFromExternalApp(action, path)

            assertThat(result).isFalse()
        }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "file:///data/user/0/mega.privacy.android.%61pp/databases/megapreferences.db",
            "file:///data/data/mega.privacy.android.%61pp/files",
            "file:///storage/emulated/0/..%2f..%2fdata/data/mega.privacy.android.app",
            "file:///data//user/0/mega.privacy.android.app/databases/megapreferences.db",
            "file:///data/user/0/./mega.privacy.android.app/files",
            "file:///data/user/10/mega.privacy.android.app/files/passphrase.bin",
            "file:///data/user_de/0/mega.privacy.android.app/files",
        ]
    )
    fun `test that isMalformedPathFromExternalApp returns true when an encoded or non-canonical path resolves into the app private dir`(
        path: String,
    ) = runTest {
        val result = underTest.isMalformedPathFromExternalApp(Intent.ACTION_SEND, path)

        assertThat(result).isTrue()
    }

    @Test
    fun `test that isMalformedPathFromExternalApp returns false when an encoded filename does not resolve into the app private dir`() =
        runTest {
            val path = "file:///storage/emulated/0/Download/my%20holiday%20photo.jpg"
            val result = underTest.isMalformedPathFromExternalApp(Intent.ACTION_SEND, path)

            assertThat(result).isFalse()
        }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that getFileDescriptor returns correct result from content resolver with correct permissions`(
        writePermission: Boolean,
    ) = runTest {
        mockStatic(Uri::class.java).use { _ ->
            val expected = mock<ParcelFileDescriptor>()
            val testUri = UriPath("uri://example")
            val uri = mock<Uri> {
                on { scheme } doReturn "file"
            }
            val contentResolver = mock<ContentResolver>()
            whenever(Uri.parse(testUri.value)).thenReturn(uri)
            whenever(context.contentResolver) doReturn contentResolver
            whenever(
                contentResolver.openFileDescriptor(
                    testUri.toUri(),
                    if (writePermission) "rw" else "r"
                )
            ) doReturn expected

            val actual = underTest.getFileDescriptorSync(testUri, writePermission)

            assertThat(actual).isEqualTo(expected)
        }
    }

    @Test
    fun `test that saveTextOnContentUri writes the text when the provider accepts the write truncate mode`() =
        runTest {
            val target = File(temporaryFolder, "supported.txt").apply { writeText(STALE_CONTENT) }
            mockStatic(Uri::class.java).use { _ ->
                val uri = stubContentUri(CONTENT_URI)
                val contentResolver = stubContentResolver()
                val descriptor = descriptorFor(target, truncateOnOpen = true)
                whenever(contentResolver.openFileDescriptor(uri, "wt")) doReturn descriptor

                val actual = underTest.saveTextOnContentUri(CONTENT_URI, NEW_CONTENT)

                assertThat(actual).isTrue()
                assertThat(target.readText()).isEqualTo(NEW_CONTENT)
                verify(contentResolver, never()).openFileDescriptor(uri, "w")
            }
        }

    @Test
    fun `test that saveTextOnContentUri leaves no stale tail when the provider rejects the write truncate mode`() =
        runTest {
            val target = File(temporaryFolder, "wt-rejected.txt").apply { writeText(STALE_CONTENT) }
            mockStatic(Uri::class.java).use { _ ->
                val uri = stubContentUri(CONTENT_URI)
                val contentResolver = stubContentResolver()
                val descriptor = descriptorFor(target, truncateOnOpen = false)
                whenever(
                    contentResolver.openFileDescriptor(uri, "wt")
                ) doThrow UnsupportedOperationException("Mode not supported")
                whenever(contentResolver.openFileDescriptor(uri, "w")) doReturn descriptor

                val actual = underTest.saveTextOnContentUri(CONTENT_URI, NEW_CONTENT)

                assertThat(actual).isTrue()
                assertThat(target.readText()).isEqualTo(NEW_CONTENT)
            }
        }

    @Test
    fun `test that saveTextOnContentUri leaves no stale tail when the provider returns a null descriptor for the write truncate mode`() =
        runTest {
            val target = File(temporaryFolder, "wt-null.txt").apply { writeText(STALE_CONTENT) }
            mockStatic(Uri::class.java).use { _ ->
                val uri = stubContentUri(CONTENT_URI)
                val contentResolver = stubContentResolver()
                val descriptor = descriptorFor(target, truncateOnOpen = false)
                whenever(contentResolver.openFileDescriptor(uri, "wt")) doReturn null
                whenever(contentResolver.openFileDescriptor(uri, "w")) doReturn descriptor

                val actual = underTest.saveTextOnContentUri(CONTENT_URI, NEW_CONTENT)

                assertThat(actual).isTrue()
                assertThat(target.readText()).isEqualTo(NEW_CONTENT)
            }
        }

    @Test
    fun `test that saveTextOnContentUri returns false when both modes are rejected`() =
        runTest {
            mockStatic(Uri::class.java).use { _ ->
                val uri = stubContentUri(CONTENT_URI)
                val contentResolver = stubContentResolver()
                whenever(
                    contentResolver.openFileDescriptor(eq(uri), any())
                ) doThrow FileNotFoundException("No such document")

                val actual = underTest.saveTextOnContentUri(CONTENT_URI, NEW_CONTENT)

                assertThat(actual).isFalse()
                verify(contentResolver).openFileDescriptor(uri, "wt")
                verify(contentResolver).openFileDescriptor(uri, "w")
            }
        }

    @Test
    fun `test that saveTextOnContentUri leaves no stale tail when the provider accepts the write truncate mode without honouring it`() =
        runTest {
            val target = File(temporaryFolder, "wt-ignored.txt").apply { writeText(STALE_CONTENT) }
            mockStatic(Uri::class.java).use { _ ->
                val uri = stubContentUri(CONTENT_URI)
                val contentResolver = stubContentResolver()
                val descriptor = descriptorFor(target, truncateOnOpen = false)
                whenever(contentResolver.openFileDescriptor(uri, "wt")) doReturn descriptor

                val actual = underTest.saveTextOnContentUri(CONTENT_URI, NEW_CONTENT)

                assertThat(actual).isTrue()
                assertThat(target.readText()).isEqualTo(NEW_CONTENT)
                verify(contentResolver, never()).openFileDescriptor(uri, "w")
            }
        }

    @Test
    fun `test that saveTextOnContentUri does not reopen in the write mode when the write itself fails`() =
        runTest {
            val target = File(temporaryFolder, "write-fails.txt").apply { writeText(STALE_CONTENT) }
            mockStatic(Uri::class.java).use { _ ->
                val uri = stubContentUri(CONTENT_URI)
                val contentResolver = stubContentResolver()
                val descriptor = readOnlyDescriptorFor(target)
                whenever(contentResolver.openFileDescriptor(uri, "wt")) doReturn descriptor

                val actual = underTest.saveTextOnContentUri(CONTENT_URI, NEW_CONTENT)

                assertThat(actual).isFalse()
                verify(contentResolver, never()).openFileDescriptor(uri, "w")
            }
        }

    @Test
    fun `test that getDocumentEntities returns the mapped entities from a list of content uris`() =
        runTest {
            val uri = mock<Uri> {
                on { this.scheme } doReturn "content"
            }
            val doc = documentFileWithUri()
            val expected = mock<DocumentEntity>()
            whenever(documentFileWrapper.fromUri(uri)) doReturn doc
            whenever(documentFileMapper(doc, 0, 0)) doReturn expected

            val actual = underTest.getDocumentEntities(listOf(uri))

            assertThat(actual).containsExactly(expected)
        }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "/data/user/0/mega.privacy.android.app/databases/megapreferences",
            "/data/data/mega.privacy.android.app/files",
            "/data//user/0/mega.privacy.android.app/databases/megapreferences",
            "/data/user/0/./mega.privacy.android.app/files",
            "/data/user/10/mega.privacy.android.app/files/passphrase.bin",
            "/data/user_de/0/mega.privacy.android.app/files",
        ]
    )
    fun `test that getDocumentEntities filters out a file uri resolving into the app private dir`(
        privatePath: String,
    ) = runTest {
        val privateUri = mock<Uri> {
            on { scheme } doReturn "file"
            on { path } doReturn privatePath
        }
        val safeUri = mock<Uri> {
            on { scheme } doReturn "content"
        }
        val doc = documentFileWithUri()
        val expected = mock<DocumentEntity>()
        whenever(documentFileWrapper.fromUri(privateUri)) doReturn doc
        whenever(documentFileWrapper.fromUri(safeUri)) doReturn doc
        whenever(documentFileMapper(doc, 0, 0)) doReturn expected

        val actual = underTest.getDocumentEntities(listOf(privateUri, safeUri))

        assertThat(actual).containsExactly(expected)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "mega.privacy.android.app.providers.fileprovider|files/passphrase.bin",
            "0@mega.privacy.android.app.providers.fileprovider|files/passphrase.bin",
            "mega.privacy.android.app.providers.fileprovider|cache/thumbnailsMEGA/thumbnail.jpg",
            "mega.privacy.android.app.providers.fileprovider|cache/qrMEGA/../thumbnailsMEGA/thumbnail.jpg",
            "mega.privacy.android.app.providers.fileprovider|cache/qrMEGA",
            "mega.privacy.android.app.providers.fileprovider|cache/mlkit_docscan_ui_client/Scanned_20261015101010.pdf",
            "mega.privacy.android.app.providers.fileprovider|cache/scansMEGA",
            "mega.privacy.android.app.providers.fileprovider|cache/external_content",
            "mega.privacy.android.app.providers.fileprovider|cache/external_content/../thumbnailsMEGA/thumbnail.jpg",
            "mega.privacy.android.app.providers.fileprovider|unknown/file.txt",
            "mega.privacy.android.app.providers.fileprovider|",
        ]
    )
    fun `test that getDocumentEntities filters out a content uri of the app file provider resolving into the app private dir`(
        authorityAndPath: String,
    ) = runTest {
        val privateUri = stubAppFileProviderUri(authorityAndPath)
        val safeUri = mock<Uri> {
            on { scheme } doReturn "content"
        }
        val doc = documentFileWithUri()
        val expected = mock<DocumentEntity>()
        whenever(documentFileWrapper.fromUri(privateUri)) doReturn doc
        whenever(documentFileWrapper.fromUri(safeUri)) doReturn doc
        whenever(documentFileMapper(doc, 0, 0)) doReturn expected

        val actual = underTest.getDocumentEntities(listOf(privateUri, safeUri))

        assertThat(actual).containsExactly(expected)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "mega.privacy.android.app.providers.fileprovider|cache/qrMEGA/qr.jpg",
            "mega.privacy.android.app.providers.fileprovider|cache/scansMEGA/3f2b8c1e-5a7d-4e9b-9c11-2a6f0d4e8b73/Scanned.pdf",
            "mega.privacy.android.app.providers.fileprovider|cache/external_content/3f2b8c1e-5a7d-4e9b-9c11-2a6f0d4e8b73/photo.jpg",
            "mega.privacy.android.app.providers.fileprovider|external/Download/photo.jpg",
        ]
    )
    fun `test that getDocumentEntities returns the entity for a content uri of the app file provider outside the protected private dirs`(
        authorityAndPath: String,
    ) = runTest {
        val uri = stubAppFileProviderUri(authorityAndPath)
        val doc = documentFileWithUri()
        val expected = mock<DocumentEntity>()
        whenever(documentFileWrapper.fromUri(uri)) doReturn doc
        whenever(documentFileMapper(doc, 0, 0)) doReturn expected

        val actual = underTest.getDocumentEntities(listOf(uri))

        assertThat(actual).containsExactly(expected)
    }

    @Test
    fun `test that getDocumentEntities filters out a content uri whose document file resolves into the app private dir`() =
        runTest {
            val miuiRawUri = mock<Uri> {
                on { scheme } doReturn "content"
                on { authority } doReturn "com.miui.gallery.open"
            }
            val resolvedFileUri = mock<Uri> {
                on { scheme } doReturn "file"
                on { path } doReturn "/data/data/mega.privacy.android.app/files/passphrase.bin"
            }
            val privateDoc = mock<DocumentFile> {
                on { uri } doReturn resolvedFileUri
            }
            whenever(documentFileWrapper.fromUri(miuiRawUri)) doReturn privateDoc
            whenever(documentFileMapper(privateDoc, 0, 0)) doReturn mock()

            val actual = underTest.getDocumentEntities(listOf(miuiRawUri))

            assertThat(actual).isEmpty()
        }

    @Test
    fun `test that moveFileToNewFolder moves the file to the new folder with the new name`() =
        runTest {
            val source = File(temporaryFolder, "move_source.pdf").apply { writeText("scan") }
            val destinationFolder = File(temporaryFolder, "move_destination/folder")

            val actual = underTest.moveFileToNewFolder(source, destinationFolder, "Scanned.pdf")

            assertThat(actual).isEqualTo(File(destinationFolder, "Scanned.pdf"))
            assertThat(actual.readText()).isEqualTo("scan")
            assertThat(source.exists()).isFalse()
        }

    @Test
    fun `test that copyFileToNewFolder copies the file to the new folder and keeps the source`() =
        runTest {
            val source = File(temporaryFolder, "copy_source.pdf").apply { writeText("scan") }
            val destinationFolder = File(temporaryFolder, "copy_destination/folder")

            val actual = underTest.copyFileToNewFolder(source, destinationFolder, "Scanned.pdf")

            assertThat(actual).isEqualTo(File(destinationFolder, "Scanned.pdf"))
            assertThat(actual.readText()).isEqualTo("scan")
            assertThat(source.readText()).isEqualTo("scan")
        }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that the file is not placed and the new folder is removed when the source does not exist`(
        isCopy: Boolean,
    ) = runTest {
        val source = File(temporaryFolder, "missing_source.pdf")
        val destinationFolder = File(temporaryFolder, "failed_destination/folder")

        assertThrows<IOException> {
            if (isCopy) {
                underTest.copyFileToNewFolder(source, destinationFolder, "Scanned.pdf")
            } else {
                underTest.moveFileToNewFolder(source, destinationFolder, "Scanned.pdf")
            }
        }
        assertThat(destinationFolder.exists()).isFalse()
    }

    private fun documentFileWithUri() = mock<DocumentFile> {
        on { uri } doReturn mock<Uri>()
    }

    private fun stubAppFileProviderUri(authorityAndPath: String): Uri {
        whenever(context.packageName) doReturn "mega.privacy.android.app"
        whenever(context.cacheDir) doReturn File(temporaryFolder, "cache")
        val (uriAuthority, path) = authorityAndPath.split("|")
        return mock<Uri> {
            on { scheme } doReturn "content"
            on { authority } doReturn uriAuthority
            on { pathSegments } doReturn path.split("/").filter { it.isNotEmpty() }
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "/data/user/0/mega.privacy.android.app/databases/megapreferences",
            "/data/data/mega.privacy.android.app/files",
            "/data/user/0/./mega.privacy.android.app/files",
        ]
    )
    fun `test that isUriInAppPrivateStorage returns true when a file uri resolves into the app private dir`(
        privatePath: String,
    ) {
        val uri = mock<Uri> {
            on { scheme } doReturn "file"
            on { path } doReturn privatePath
        }

        assertThat(underTest.isUriInAppPrivateStorage(uri)).isTrue()
    }

    @Test
    fun `test that isUriInAppPrivateStorage returns false when a file uri is in shared storage`() {
        val uri = mock<Uri> {
            on { scheme } doReturn "file"
            on { path } doReturn "/storage/emulated/0/Download/report.pdf"
        }

        assertThat(underTest.isUriInAppPrivateStorage(uri)).isFalse()
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "mega.privacy.android.app.providers.fileprovider|files/passphrase.bin",
            "0@mega.privacy.android.app.providers.fileprovider|unknown/file.txt",
        ]
    )
    fun `test that isUriInAppPrivateStorage returns true when an own FileProvider uri serves a private file`(
        authorityAndPath: String,
    ) {
        val uri = stubAppFileProviderUri(authorityAndPath)

        assertThat(underTest.isUriInAppPrivateStorage(uri)).isTrue()
    }

    @Test
    fun `test that isUriInAppPrivateStorage returns true when an own FileProvider uri serves a copy of external content`() {
        val uri = stubAppFileProviderUri(
            "mega.privacy.android.app.providers.fileprovider|cache/external_content/3f2b8c1e-5a7d-4e9b-9c11-2a6f0d4e8b73/photo.jpg"
        )

        assertThat(underTest.isUriInAppPrivateStorage(uri)).isTrue()
    }

    @Test
    fun `test that isUriInAppPrivateStorage returns false when an own FileProvider uri serves a scan`() {
        val uri = stubAppFileProviderUri(
            "mega.privacy.android.app.providers.fileprovider|cache/scansMEGA/3f2b8c1e-5a7d-4e9b-9c11-2a6f0d4e8b73/Scanned.pdf"
        )

        assertThat(underTest.isUriInAppPrivateStorage(uri)).isFalse()
    }

    @Test
    fun `test that isUriInAppPrivateStorage returns false when an own FileProvider uri serves an external file`() {
        val uri = stubAppFileProviderUri(
            "mega.privacy.android.app.providers.fileprovider|external/Download/report.pdf"
        )

        assertThat(underTest.isUriInAppPrivateStorage(uri)).isFalse()
    }

    @Test
    fun `test that isUriInAppPrivateStorage returns false when the uri belongs to another provider`() {
        whenever(context.packageName) doReturn "mega.privacy.android.app"
        val uri = mock<Uri> {
            on { scheme } doReturn "content"
            on { authority } doReturn "com.android.providers.downloads.documents"
        }

        assertThat(underTest.isUriInAppPrivateStorage(uri)).isFalse()
    }

    @Test
    fun `test that getDocumentEntities returns the mapped entities from a list of MIUI gallery raw uris`() =
        runTest {
            val contentUri =
                "content://com.miui.gallery.open/raw/%2Fstorage%2Femulated%2F0%2Fscreen-recording-1738156692736.mp4"
            val uri = mock<Uri> {
                on { this.scheme } doReturn "content"
                on { toString() } doReturn contentUri
            }
            val doc = documentFileWithUri()
            val uriPath =
                UriPath("file:///raw/storage/emulated/0/screen-recording-1738156692736.mp4")
            val contentUriPath = UriPath(contentUri)
            val expected = mock<DocumentEntity>()
            val document = mock<DocumentEntity> {
                on { this.uri } doReturn uriPath
                on { copy(uri = contentUriPath) } doReturn expected
            }

            whenever(documentFileWrapper.fromUri(uri)) doReturn doc
            whenever(documentFileMapper(doc, 0, 0)) doReturn document
            whenever(documentFileWrapper.isMIUIGalleryRawUri(uri)) doReturn true

            assertThat(underTest.getDocumentEntities(listOf(uri)))
                .containsExactly(expected)
        }

    @Test
    fun `test that getDocumentEntities returns the mapped entities from a list of Samsung with Android less than 10 gallery uris`() =
        runTest {
            val contentUri = "content://media/external/images/media/5701"
            val uri = mock<Uri> {
                on { this.scheme } doReturn "content"
                on { toString() } doReturn contentUri
            }
            val doc = documentFileWithUri()
            val uriPath =
                UriPath("file:///storage/2386-15F8/Test%20Downloads/picture20231109_162622_.jpg")
            val contentUriPath = UriPath(contentUri)
            val expected = mock<DocumentEntity>()
            val document = mock<DocumentEntity> {
                on { this.uri } doReturn uriPath
                on { copy(uri = contentUriPath) } doReturn expected
            }

            whenever(documentFileWrapper.fromUri(uri)) doReturn doc
            whenever(documentFileMapper(file = doc, numFiles = 0, numFolders = 0)) doReturn document
            whenever(documentFileWrapper.isMIUIGalleryRawUri(uri)) doReturn true

            assertThat(underTest.getDocumentEntities(listOf(uri)))
                .containsExactly(expected)
        }

    @Test
    fun `test that getDocumentEntities returns the entities from a list of uris when DocumentFile is null`() =
        runTest {
            mockStatic(Uri::class.java).use {
                val uri = mock<Uri> {
                    on { this.scheme } doReturn "content"
                }
                val uriString = "content://com.android.externalstorage.documents/document/primary%3ADownload%2Ffile.txt"
                val name = "file.txt"
                val size = 123L
                val lastModified = 0L
                val expected = DocumentEntity(
                    name = name,
                    size = size,
                    lastModified = lastModified,
                    uri = UriPath(uriString),
                )
                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor>()
                val columnIndex = 0
                val client = mock<ContentProviderClient>()

                whenever(documentFileWrapper.fromUri(uri)) doReturn null
                whenever(context.contentResolver) doReturn contentResolver
                whenever(
                    contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )
                ) doReturn cursor
                whenever(cursor.moveToFirst()) doReturn true
                whenever(cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)) doReturn columnIndex
                whenever(cursor.getString(columnIndex)) doReturn name
                whenever(
                    contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.SIZE),
                        null,
                        null,
                        null
                    )
                ) doReturn cursor
                whenever(cursor.getColumnIndex(OpenableColumns.SIZE)) doReturn columnIndex
                whenever(cursor.getLong(columnIndex)) doReturn size
                whenever(contentResolver.acquireContentProviderClient(uri)) doReturn null
                whenever(uri.toString()) doReturn uriString

                val actual = underTest.getDocumentEntities(listOf(uri))

                assertThat(actual).containsExactly(expected)
            }
        }

    @Test
    fun `test that getDocumentMetadata returns the mapped entity from a content uri file`() =
        runTest {
            val uri = mock<Uri> {
                on { this.scheme } doReturn "content"
            }
            val doc = mock<DocumentFile> {
                on { name } doReturn "file.txt"
                on { this.isDirectory } doReturn false
            }
            val expected = DocumentMetadata(doc.name.orEmpty(), doc.isDirectory)
            whenever(documentFileWrapper.fromUri(uri)) doReturn doc

            val actual = underTest.getDocumentMetadataSync(uri)

            assertThat(actual).isEqualTo(expected)
        }

    @Test
    fun `test that getDocumentMetadata returns the correct values from a content uri folder`() =
        runTest {
            val uri = mock<Uri> {
                on { this.scheme } doReturn "content"
            }
            val doc = mock<DocumentFile> {
                on { name } doReturn "folder"
                on { this.isDirectory } doReturn true
            }
            val expected = DocumentMetadata(doc.name.orEmpty(), doc.isDirectory)
            whenever(documentFileWrapper.fromUri(uri)) doReturn doc

            val actual = underTest.getDocumentMetadataSync(uri)

            assertThat(actual).isEqualTo(expected)
        }

    @Test
    fun `test that getDocumentMetadata returns the correct values from a content uri when DocumentFile cannot be get`() =
        runTest {
            val name = "file.txt"
            val uri = mock<Uri> {
                on { this.scheme } doReturn "content"
            }
            val expected = DocumentMetadata(name, false)
            val contentResolver = mock<ContentResolver>()
            val cursor = mock<Cursor>()
            val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
            val columnIndex = 0

            whenever(context.contentResolver) doReturn contentResolver
            whenever(
                contentResolver.query(
                    uri,
                    projection,
                    null,
                    null,
                    null
                )
            ) doReturn cursor
            whenever(documentFileWrapper.fromUri(uri)) doReturn null
            whenever(cursor.moveToFirst()) doReturn true
            whenever(cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)) doReturn columnIndex
            whenever(cursor.getString(columnIndex)) doReturn name

            val actual = underTest.getDocumentMetadataSync(uri)

            assertThat(actual).isEqualTo(expected)
        }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that getDocumentMetadata returns the correct values from a file uri`(
        isDirectory: Boolean,
    ) = runTest {
        val file = File(temporaryFolder, "file.txt")
        file.createNewFile()
        val uri = mock<Uri> {
            on { this.scheme } doReturn "file"
            on { this.path } doReturn file.path
        }
        val doc = mock<DocumentFile> {
            on { name } doReturn "name"
            on { this.isDirectory } doReturn isDirectory
        }
        val expected = DocumentMetadata(doc.name.orEmpty(), doc.isDirectory)
        whenever(documentFileWrapper.fromUri(uri)) doReturn doc

        val actual = underTest.getDocumentMetadataSync(uri)

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that getFolderChildUris returns and empty list if getting DocumentFile throws an exception`() =
        runTest {
            val uri = mock<Uri> {
                on { this.scheme } doReturn "content"
            }

            whenever(documentFileWrapper.fromUri(uri)) doThrow RuntimeException()

            val actual = underTest.getFolderChildUrisSync(uri)

            assertThat(actual).isEmpty()
        }

    @Test
    fun `test that getFolderChildUris returns and empty list if listFiles throws an exception`() =
        runTest {
            val uri = mock<Uri> {
                on { this.scheme } doReturn "content"
            }
            val doc = mock<DocumentFile> {
                on { this.isDirectory } doReturn true
                on { this.listFiles() } doThrow RuntimeException()
            }

            whenever(documentFileWrapper.fromUri(uri)) doReturn doc

            val actual = underTest.getFolderChildUrisSync(uri)

            assertThat(actual).isEmpty()
        }

    @Test
    fun `test that getFolderChildUris returns the correct child uris`() =
        runTest {
            val parentUri = mock<Uri> {
                on { this.scheme } doReturn "file"
            }
            val expected = mock<Uri>()
            val child = mock<DocumentFile> {
                on { this.uri } doReturn expected
                on { this.name } doReturn "child.txt"
                on { this.isDirectory } doReturn false
                on { this.length() } doReturn 0L
                on { this.lastModified() } doReturn 0L
            }
            val doc = mock<DocumentFile> {
                on { this.uri } doReturn parentUri
                on { this.isDirectory } doReturn true
                on { this.listFiles() } doReturn arrayOf(child)
            }
            whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc

            val actual = underTest.getFolderChildUrisSync(parentUri)

            assertThat(actual).containsExactly(expected)
        }

    @ParameterizedTest(name = "pauseTransfers: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that canReadUri returns correctly`(canRead: Boolean) = runTest {
        mockStatic(Uri::class.java).use {
            val uriString = "content://com.android.externalstorage.documents/tree/"
            val uri = mock<Uri>()
            val documentFile = mock<DocumentFile> {
                on { canRead() } doReturn canRead
            }

            whenever(Uri.parse(uriString)).thenReturn(uri)
            whenever(documentFileWrapper.fromUri(uri)) doReturn documentFile

            assertThat(underTest.canReadUri(uriString)).isEqualTo(canRead)
        }
    }

    @ParameterizedTest(name = "canRead: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that canReadUri resolves a bare path through the file scheme`(canRead: Boolean) =
        runTest {
            mockStatic(Uri::class.java).use {
                val path = "/storage/emulated/0/Sync"
                val schemeless = mock<Uri> { on { scheme } doReturn null }
                val fileUri = mock<Uri> { on { scheme } doReturn "file" }
                val documentFile = mock<DocumentFile> { on { canRead() } doReturn canRead }
                whenever(Uri.parse(path)) doReturn schemeless
                whenever(Uri.fromFile(File(path))) doReturn fileUri
                whenever(documentFileWrapper.fromUri(fileUri)) doReturn documentFile

                assertThat(underTest.canReadUri(UriPath(path))).isEqualTo(canRead)
                verify(documentFileWrapper).fromUri(fileUri)
            }
        }

    @Test
    fun `test that canReadUri keeps a content uri as it is`() = runTest {
        mockStatic(Uri::class.java).use {
            val treeUri = "content://com.android.externalstorage.documents/tree/primary%3ASync"
            val uri = mock<Uri> { on { scheme } doReturn "content" }
            val documentFile = mock<DocumentFile> { on { canRead() } doReturn true }
            whenever(Uri.parse(treeUri)) doReturn uri
            whenever(documentFileWrapper.fromUri(uri)) doReturn documentFile

            assertThat(underTest.canReadUri(UriPath(treeUri))).isTrue()
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that childFileExistsSync returns the correct child uris`(
        result: Boolean,
    ) = mockStatic(Uri::class.java).use {
        val childName = "child.txt"
        val childDoc = mock<DocumentFile> {
            on { this.name } doReturn if (result) childName else "another"
            on { this.uri } doReturn mock()
            on { this.isDirectory } doReturn false
            on { this.length() } doReturn 0L
            on { this.lastModified() } doReturn 0L
        }
        val parentUri = mock<Uri> {
            on { this.scheme } doReturn "file"
        }
        val doc = mock<DocumentFile> {
            on { this.name } doReturn "foo"
            on { this.uri } doReturn parentUri
            on { this.isDirectory } doReturn true
            on { this.listFiles() } doReturn arrayOf(childDoc)
        }
        val uriPath = UriPath("file:///foo")
        whenever(Uri.parse(uriPath.value)) doReturn parentUri
        whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc


        val actual = underTest.childFileExistsSync(uriPath, childName)

        assertThat(actual).isEqualTo(result)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test createChildFileSync returns the file created with gateway`(
        asFolder: Boolean,
    ) = mockStatic(Uri::class.java).use {
        mockStatic(MimeTypeMap::class.java).use {

            val doc = mock<DocumentFile> {
                on { this.isDirectory } doReturn true
            }
            val childName = "child"
            val expected = UriPath("child")
            val createdUri = mock<Uri> {
                on { this.toString() } doReturn expected.value
            }
            val childDocument = mock<DocumentFile> {
                on { this.uri } doReturn createdUri
            }
            if (asFolder) {
                whenever(doc.createDirectory(childName)) doReturn childDocument
            } else {
                whenever(MimeTypeMap.getSingleton()) doReturn mock()
                whenever(
                    doc.createFile("application/octet-stream", childName)
                ) doReturn childDocument
            }
            val uri = stubGetDocumentFileFromUri(doc)
            val uriPath = UriPath("content://foo")
            whenever(Uri.parse(uriPath.value)) doReturn uri

            val actual = underTest.createChildFileSync(uriPath, childName, asFolder)
            assertThat(actual).isEqualTo(expected)
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that deleteIfItIsAFileSync deletes the document only if it is a file`(
        isFile: Boolean,
    ) = mockStatic(Uri::class.java).use {
        val doc = mock<DocumentFile> {
            on { this.isFile } doReturn isFile
            on { this.delete() } doReturn true
        }
        val uri = stubGetDocumentFileFromUri(doc)
        val uriPath = UriPath("content://foo")
        whenever(Uri.parse(uriPath.value)) doReturn uri

        val actual = underTest.deleteIfItIsAFileSync(uriPath)

        assertThat(actual).isEqualTo(isFile)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that deleteIfItIsAnEmptyFolder deletes the document only if it is a folder`(
        isFolder: Boolean,
    ) = mockStatic(Uri::class.java).use {
        val parentUri = mock<Uri> {
            on { this.scheme } doReturn "file"
        }
        val doc = mock<DocumentFile> {
            on { this.uri } doReturn parentUri
            on { this.isDirectory } doReturn isFolder
            on { this.listFiles() } doReturn emptyArray()
            on { this.delete() } doReturn true
        }
        val uriPath = UriPath("file:///foo")
        whenever(Uri.parse(uriPath.value)) doReturn parentUri
        whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc

        val actual = underTest.deleteIfItIsAnEmptyFolder(uriPath)

        assertThat(actual).isEqualTo(isFolder)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that deleteIfItIsAnEmptyFolder deletes the document only if the folder is empty`(
        isEmpty: Boolean,
    ) = mockStatic(Uri::class.java).use {
        val childDoc = mock<DocumentFile> {
            on { this.name } doReturn "child"
            on { this.uri } doReturn mock()
            on { this.isDirectory } doReturn false
            on { this.length() } doReturn 0L
            on { this.lastModified() } doReturn 0L
        }
        val files = if (isEmpty) emptyArray() else arrayOf(childDoc)
        val parentUri = mock<Uri> {
            on { this.scheme } doReturn "file"
        }
        val doc = mock<DocumentFile> {
            on { this.uri } doReturn parentUri
            on { this.isDirectory } doReturn true
            on { this.listFiles() } doReturn files
            on { this.delete() } doReturn true
        }
        val uriPath = UriPath("file:///foo")
        whenever(Uri.parse(uriPath.value)) doReturn parentUri
        whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc

        val actual = underTest.deleteIfItIsAnEmptyFolder(uriPath)

        assertThat(actual).isEqualTo(isEmpty)
    }

    @Test
    fun `test that renameFileSync renames the document`(): Unit = mockStatic(Uri::class.java).use {
        val newName = "renamed"
        val doc = mock<DocumentFile>()
        val uri = stubGetDocumentFileFromUri(doc)
        val uriPath = UriPath("content://foo")
        whenever(Uri.parse(uriPath.value)) doReturn uri

        underTest.renameFileSync(uriPath, newName)
        verify(doc).renameTo(newName)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that renameFileOverwriteSync renames the document if file does not exist`(
        overwrite: Boolean,
    ): Unit = mockStatic(Uri::class.java).use {
        val newName = "renamed.txt"
        val uriString = "content://foo"
        val finalUri = mock<Uri> {
            on { this.scheme } doReturn "content"
            on { toString() } doReturn uriString
        }
        val doc = mock<DocumentFile> {
            on { renameTo(newName) } doReturn true
            on { uri } doReturn finalUri
        }
        val parentDoc = mock<DocumentFile> {
            on { findFile(newName) } doReturn null
        }
        val uri = stubGetDocumentFileFromUri(doc)
        val parentUri = stubGetDocumentFileFromUri(parentDoc)
        val uriPath = UriPath(uriString)
        val parentUriPath = UriPath("content://parent")

        whenever(Uri.parse(uriPath.value)) doReturn uri
        whenever(Uri.parse(parentUriPath.value)) doReturn parentUri

        assertThat(
            underTest.renameFileOverwriteSync(uriPath, parentUriPath, newName, overwrite)
        ).isEqualTo(uriPath)

        verify(doc).renameTo(newName)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that renameFileOverwriteSync renames the document if file does exist and overwrite is true`(
        overwrite: Boolean,
    ): Unit = mockStatic(Uri::class.java).use {
        val newName = "renamed.txt"
        val existingFile = mock<DocumentFile> {
            on { delete() } doReturn true
        }
        val parentDoc = mock<DocumentFile> {
            on { findFile(newName) } doReturn existingFile
        }
        val uriString = "content://foo"
        val finalUri = mock<Uri> {
            on { this.scheme } doReturn "content"
            on { toString() } doReturn uriString
        }
        // When overwrite=false the source-side rename short-circuits without listing the
        // parent; SAF (real or mocked) returns failure on name collision, which the impl
        // surfaces as a null result.
        val doc = mock<DocumentFile> {
            on { renameTo(newName) } doReturn overwrite
            on { uri } doReturn finalUri
        }
        val uri = stubGetDocumentFileFromUri(doc)
        val parentUri = stubGetDocumentFileFromUri(parentDoc)
        val uriPath = UriPath(uriString)
        val parentUriPath = UriPath("content://parent")

        whenever(Uri.parse(uriPath.value)) doReturn uri
        whenever(Uri.parse(parentUriPath.value)) doReturn parentUri

        val actual =
            underTest.renameFileOverwriteSync(uriPath, parentUriPath, newName, overwrite)

        if (overwrite) {
            verify(existingFile).delete()
            assertThat(actual).isEqualTo(uriPath)
            verify(doc).renameTo(newName)
        } else {
            assertThat(actual).isNull()
        }
    }

    @Test
    fun `test that renameFileOverwriteSync deletes existing file using parent from parentUriPath when documentFile parentFile is null`(): Unit =
        mockStatic(Uri::class.java).use {
            val newName = "renamed.txt"
            val existingFile = mock<DocumentFile> {
                on { delete() } doReturn true
            }
            val parentDoc = mock<DocumentFile> {
                on { findFile(newName) } doReturn existingFile
            }
            val uriString = "content://foo"
            val finalUri = mock<Uri> {
                on { this.scheme } doReturn "content"
                on { toString() } doReturn uriString
            }
            val doc = mock<DocumentFile> {
                on { renameTo(newName) } doReturn true
                on { uri } doReturn finalUri
            }
            val uri = stubGetDocumentFileFromUri(doc)
            val parentUri = stubGetDocumentFileFromUri(parentDoc)
            val uriPath = UriPath(uriString)
            val parentUriPath = UriPath("content://parent")

            whenever(Uri.parse(uriPath.value)) doReturn uri
            whenever(Uri.parse(parentUriPath.value)) doReturn parentUri

            val actual = underTest.renameFileOverwriteSync(
                uriPath,
                parentUriPath,
                newName,
                overwrite = true
            )

            assertThat(actual).isEqualTo(uriPath)
            verify(existingFile).delete()
            verify(doc).renameTo(newName)
        }

    @Test
    fun `test that renameFileOverwriteSync retries once when the provider uniquifies a case-only rename`(): Unit =
        mockStatic(Uri::class.java).use {
            val newName = "Foo.txt"
            val originalUri = externalStorageDocumentUri("primary:Sync/foo.txt", "content://original")
            val uniquifiedUri =
                externalStorageDocumentUri("primary:Sync/Foo (1).txt", "content://uniquified")
            val finalUri = externalStorageDocumentUri("primary:Sync/Foo.txt", "content://final")
            var currentUri = originalUri
            val doc = mock<DocumentFile>()
            whenever(doc.uri).thenAnswer { currentUri }
            whenever(doc.renameTo(newName)).thenAnswer {
                currentUri = if (currentUri === originalUri) uniquifiedUri else finalUri
                true
            }
            val parentDoc = mock<DocumentFile> {
                on { findFile(newName) } doReturn null
            }
            val uri = stubGetDocumentFileFromUri(doc)
            val parentUri = stubGetDocumentFileFromUri(parentDoc)
            val uriPath = UriPath("content://foo")
            val parentUriPath = UriPath("content://parent")
            whenever(Uri.parse(uriPath.value)) doReturn uri
            whenever(Uri.parse(parentUriPath.value)) doReturn parentUri

            val actual = underTest.renameFileOverwriteSync(
                uriPath = uriPath,
                parentUriPath = parentUriPath,
                newName = newName,
                overwrite = true,
            )

            assertThat(actual).isEqualTo(UriPath("content://final"))
            verify(doc, times(2)).renameTo(newName)
        }

    @Test
    fun `test that renameFileOverwriteSync restores the original name and returns null when a case-variant sibling obstructs the rename`(): Unit =
        mockStatic(Uri::class.java).use {
            val newName = "Foo.txt"
            val originalUri = externalStorageDocumentUri("primary:Sync/foo.txt", "content://original")
            val firstAttemptUri =
                externalStorageDocumentUri("primary:Sync/Foo (1).txt", "content://first")
            val secondAttemptUri =
                externalStorageDocumentUri("primary:Sync/Foo (2).txt", "content://second")
            var currentUri = originalUri
            val doc = mock<DocumentFile>()
            whenever(doc.uri).thenAnswer { currentUri }
            whenever(doc.renameTo(newName)).thenAnswer {
                currentUri = if (currentUri === originalUri) firstAttemptUri else secondAttemptUri
                true
            }
            whenever(doc.renameTo("foo.txt")).thenAnswer {
                currentUri = originalUri
                true
            }
            val uri = stubGetDocumentFileFromUri(doc)
            val uriPath = UriPath("content://foo")
            val parentUriPath = UriPath("content://parent")
            whenever(Uri.parse(uriPath.value)) doReturn uri

            val actual = underTest.renameFileOverwriteSync(
                uriPath = uriPath,
                parentUriPath = parentUriPath,
                newName = newName,
                overwrite = false,
            )

            assertThat(actual).isNull()
            verify(doc, times(2)).renameTo(newName)
            verify(doc).renameTo("foo.txt")
        }

    @Test
    fun `test that renameFileOverwriteSync rolls back without retrying when a non case-only rename is uniquified`(): Unit =
        mockStatic(Uri::class.java).use {
            val newName = "b.txt"
            val originalUri = externalStorageDocumentUri("primary:Sync/a.txt", "content://original")
            val uniquifiedUri =
                externalStorageDocumentUri("primary:Sync/b (1).txt", "content://uniquified")
            var currentUri = originalUri
            val doc = mock<DocumentFile>()
            whenever(doc.uri).thenAnswer { currentUri }
            whenever(doc.renameTo(newName)).thenAnswer {
                currentUri = uniquifiedUri
                true
            }
            whenever(doc.renameTo("a.txt")).thenAnswer {
                currentUri = originalUri
                true
            }
            val uri = stubGetDocumentFileFromUri(doc)
            val uriPath = UriPath("content://foo")
            val parentUriPath = UriPath("content://parent")
            whenever(Uri.parse(uriPath.value)) doReturn uri

            val actual = underTest.renameFileOverwriteSync(
                uriPath = uriPath,
                parentUriPath = parentUriPath,
                newName = newName,
                overwrite = false,
            )

            assertThat(actual).isNull()
            verify(doc, times(1)).renameTo(newName)
            verify(doc).renameTo("a.txt")
        }

    @Test
    fun `test that renameFileOverwriteSync does not retry when the rename applies the exact requested name`(): Unit =
        mockStatic(Uri::class.java).use {
            val newName = "Foo.txt"
            val originalUri = externalStorageDocumentUri("primary:Sync/foo.txt", "content://original")
            val finalUri = externalStorageDocumentUri("primary:Sync/Foo.txt", "content://final")
            var currentUri = originalUri
            val doc = mock<DocumentFile>()
            whenever(doc.uri).thenAnswer { currentUri }
            whenever(doc.renameTo(newName)).thenAnswer {
                currentUri = finalUri
                true
            }
            val uri = stubGetDocumentFileFromUri(doc)
            val uriPath = UriPath("content://foo")
            val parentUriPath = UriPath("content://parent")
            whenever(Uri.parse(uriPath.value)) doReturn uri

            val actual = underTest.renameFileOverwriteSync(
                uriPath = uriPath,
                parentUriPath = parentUriPath,
                newName = newName,
                overwrite = false,
            )

            assertThat(actual).isEqualTo(UriPath("content://final"))
            verify(doc, times(1)).renameTo(newName)
        }

    @Test
    fun `test that renameFileOverwriteSync accepts a provider name transformation that is not a collision counter`(): Unit =
        mockStatic(Uri::class.java).use {
            val newName = "Fo*o.txt"
            val originalUri = externalStorageDocumentUri("primary:Sync/foo.txt", "content://original")
            val mangledUri = externalStorageDocumentUri("primary:Sync/Fo_o.txt", "content://mangled")
            var currentUri = originalUri
            val doc = mock<DocumentFile>()
            whenever(doc.uri).thenAnswer { currentUri }
            whenever(doc.renameTo(newName)).thenAnswer {
                currentUri = mangledUri
                true
            }
            val uri = stubGetDocumentFileFromUri(doc)
            val uriPath = UriPath("content://foo")
            val parentUriPath = UriPath("content://parent")
            whenever(Uri.parse(uriPath.value)) doReturn uri

            val actual = underTest.renameFileOverwriteSync(
                uriPath = uriPath,
                parentUriPath = parentUriPath,
                newName = newName,
                overwrite = false,
            )

            assertThat(actual).isEqualTo(UriPath("content://mangled"))
            verify(doc, times(1)).renameTo(newName)
        }

    @Test
    fun `test that getFileStorageTypeName returns null if file absolute path is null`() = runTest {

        val result = underTest.getFileStorageTypeName(null)

        assertThat(result).isEqualTo(FileStorageType.Unknown)
    }

    @Test
    fun `test that getFileStorageTypeName returns Build model when file is in primary external storage`() =
        runTest {
            val primaryStorage = File("/storage/emulated/0")
            whenever(Environment.getExternalStorageDirectory()).thenReturn(primaryStorage)
            whenever(deviceGateway.getDeviceModel()).thenReturn("SM-8673")
            val testFile = "/storage/emulated/0/test.txt"

            val result = underTest.getFileStorageTypeName(testFile)

            assertThat(result).isEqualTo(FileStorageType.Internal("SM-8673"))
        }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `test that getFileStorageTypeName returns SD Card when file is on SD card (API 30+)`() =
        runTest {
            val primaryStorage = File("/storage/emulated/0")
            whenever(Environment.getExternalStorageDirectory()).thenReturn(primaryStorage)
            whenever(deviceGateway.getSdkVersionInt()).thenReturn(Build.VERSION_CODES.R)
            val storageManager = mock<StorageManager>()
            val directoryFile = mock<File> {
                on { absolutePath } doReturn "/storage/sdcard"
            }
            val storageVolume = mock<StorageVolume> {
                on { isRemovable } doReturn true
                on { directory } doReturn directoryFile
            }
            whenever(storageManager.storageVolumes).thenReturn(listOf(storageVolume))
            whenever(context.getSystemService(StorageManager::class.java)).thenReturn(storageManager)

            val testFile = "/storage/sdcard/test.txt"

            val result = underTest.getFileStorageTypeName(testFile)

            assertThat(result).isEqualTo(FileStorageType.SdCard)
        }

    @Test
    @Config(sdk = [Build.VERSION_CODES.Q])
    fun `test that getFileStorageTypeName returns SD Card via UUID when file is on SD card (pre API 30)`() =
        runTest {
            whenever(Environment.getExternalStorageDirectory()).thenReturn(File("/storage/emulated/0"))
            whenever(deviceGateway.getSdkVersionInt()).thenReturn(Build.VERSION_CODES.Q)

            val storageManager = mock<StorageManager>()
            val storageVolume = mock<StorageVolume> {
                on { isRemovable } doReturn true
                on { uuid } doReturn "1234-5678"
            }
            whenever(storageManager.storageVolumes).thenReturn(listOf(storageVolume))
            whenever(context.getSystemService(StorageManager::class.java)).thenReturn(storageManager)

            val testFile = "/storage/1234-5678/test.txt"

            val result = underTest.getFileStorageTypeName(testFile)

            assertThat(result).isEqualTo(FileStorageType.SdCard)
        }


    @Test
    fun `test that getFileStorageTypeName returns SD Card when file is in fallback SD path`() =
        runTest {
            whenever(Environment.getExternalStorageDirectory()).thenReturn(File("/storage/emulated/0"))

            val storageManager = mock<StorageManager> {
                on { storageVolumes } doReturn emptyList()
            }
            whenever(context.getSystemService(StorageManager::class.java)).thenReturn(storageManager)

            val testFile = "/mnt/extSdCard/test.txt"

            val result = underTest.getFileStorageTypeName(testFile)

            assertThat(result).isEqualTo(FileStorageType.SdCard)
        }

    @Test
    fun `test that getFileStorageTypeName returns null when file is not in primary or SD storage`() =
        runTest {
            whenever(Environment.getExternalStorageDirectory()).thenReturn(File("/storage/emulated/0"))

            val storageManager = mock<StorageManager> {
                on { storageVolumes } doReturn emptyList()
            }
            whenever(context.getSystemService(StorageManager::class.java)).thenReturn(storageManager)

            val testFile = "/some/unknown/path.txt"

            val result = underTest.getFileStorageTypeName(testFile)

            assertThat(result).isEqualTo(FileStorageType.Unknown)
        }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that doesUriPathExist returns value from document file`(expected: Boolean) = runTest {
        mockStatic(Uri::class.java).use {
            val documentFile = mock<DocumentFile> {
                on { this.exists() } doReturn expected
            }
            val uri = stubGetDocumentFileFromUri(documentFile)
            val uriPath = UriPath("content://foo")
            whenever(Uri.parse(uriPath.value)) doReturn uri

            val actual = underTest.doesUriPathExist(uriPath)

            assertThat(actual).isEqualTo(expected)
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that hasPersistedPermission returns value from contentResolver`(expected: Boolean) =
        runTest {
            val uri = mock<Uri>()
            val contentResolver = mock<ContentResolver>()
            val uriPermission = mock<UriPermission> {
                on { this.uri } doReturn uri
                on { this.isReadPermission } doReturn expected
                on { this.isWritePermission } doReturn expected
            }
            whenever(context.contentResolver) doReturn contentResolver
            whenever(contentResolver.persistedUriPermissions) doReturn listOf(uriPermission)

            val actual = underTest.hasPersistedPermission(uri, true)

            assertThat(actual).isEqualTo(expected)
        }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that takePersistedPermission correctly calls contentResolver method`(writePermission: Boolean) =
        runTest {
            val uri = mock<Uri>()
            val contentResolver = mock<ContentResolver>()
            whenever(context.contentResolver) doReturn contentResolver
            underTest.takePersistablePermission(uri, writePermission)

            verify(contentResolver).takePersistableUriPermission(
                uri,
                if (writePermission) Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION else Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

    @Test
    fun `test that child file is returned when the name matches`(@TempDir parentDir: File) {
        val childName = "child.txt"
        val childFile = File(parentDir, childName)
        childFile.createNewFile()

        mockStatic(Uri::class.java).use {
            val expectedChildUri = mock<Uri> {
                on { toString() } doReturn "file://${childFile.absolutePath}"
            }
            val parentUri = mock<Uri> {
                on { scheme } doReturn "file"
                on { path } doReturn parentDir.absolutePath
            }
            val uriPath = UriPath("file:///stub-parent")
            whenever(Uri.parse(uriPath.value)).thenReturn(parentUri)
            whenever(Uri.fromFile(childFile)).thenReturn(expectedChildUri)

            val actual = underTest.getChildByName(uriPath, childName)

            assertThat(actual?.value).isEqualTo(expectedChildUri.toString())
        }
    }

    @Test
    fun `test that removePersistentPermission does not release permission if uri is not a document uri`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use { documentsContractMock ->
                whenever(DocumentsContract.isDocumentUri(any(), any())).doReturn(false)

                val uriPath = UriPath("content://com.example.invalid")
                underTest.removePersistentPermission(uriPath)
                val contentResolver = mock<ContentResolver>()
                whenever(context.contentResolver).thenReturn(contentResolver)

                verify(contentResolver, never()).releasePersistableUriPermission(
                    any(),
                    any()
                )
            }
        }

    @Test
    fun `test that removePersistentPermission releases permission if uri is a document uri`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use { documentsContractMock ->
                mockStatic(Uri::class.java).use { uriMock ->
                    val mockUri = mock<Uri>()
                    val uriPath =
                        UriPath("content://com.android.externalstorage.documents/tree/primary%3ADocuments")
                    whenever(Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments"))
                        .thenReturn(mockUri)

                    whenever(DocumentsContract.isDocumentUri(any(), any())).doReturn(true)
                    whenever(DocumentsContract.isTreeUri(any())).doReturn(true)
                    whenever(DocumentsContract.getTreeDocumentId(any())).doReturn("primary:Documents")
                    val contentResolver = mock<ContentResolver>()
                    whenever(context.contentResolver).thenReturn(contentResolver)

                    underTest.removePersistentPermission(uriPath)

                    verify(context.contentResolver).releasePersistableUriPermission(
                        mockUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
        }

    @Test
    fun `test that getLastModifiedTime returns the last modified time for path from File`() =
        runTest {
            val fileName = "file.txt"
            val uriPath = UriPath("${temporaryFolder.absolutePath}/$fileName")
            val file = File(temporaryFolder, fileName)
            file.createNewFile()
            val expected = Instant.fromEpochMilliseconds(file.lastModified())

            assertThat(underTest.getLastModifiedTime(uriPath)).isEqualTo(expected)
        }

    @Test
    fun `test that getLastModifiedTime returns the last modified time for uri from DocumentFile`() =
        runTest {
            mockStatic(Uri::class.java).use {
                val expectedTime = 123456789L
                val expected = Instant.fromEpochMilliseconds(expectedTime)
                val documentFile = mock<DocumentFile> {
                    on { this.exists() } doReturn true
                    on { lastModified() } doReturn expectedTime
                }
                val uri = stubGetDocumentFileFromUri(documentFile)
                val uriPath = UriPath("content://foo")

                whenever(Uri.parse(uriPath.value)) doReturn uri

                assertThat(underTest.getLastModifiedTimeSync(uriPath)).isEqualTo(expected)
            }
        }

    @Test
    fun `test that getLastModifiedTime returns correct result for uri from content resolver and DATE_MODIFIED`() =
        runTest {
            mockStatic(Uri::class.java).use { _ ->
                val expectedTime = 123456789L
                val expected = Instant.fromEpochMilliseconds(expectedTime * 1000)
                val documentFile = mock<DocumentFile> {
                    on { this.exists() } doReturn true
                    on { lastModified() } doReturn 0
                }
                val uri = stubGetDocumentFileFromUri(documentFile)
                val uriPath = UriPath("content://foo")
                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor>()
                val client = mock<ContentProviderClient>()
                val sizeColumn = 2

                whenever(Uri.parse("content://foo")).thenReturn(uri)
                whenever(context.contentResolver) doReturn contentResolver
                whenever(contentResolver.acquireContentProviderClient(uri)) doReturn client
                whenever(client.query(uri, null, null, null, null)) doReturn cursor
                whenever(cursor.moveToFirst()) doReturn true
                whenever(cursor.getColumnIndex(DATE_MODIFIED)) doReturn sizeColumn
                whenever(cursor.getLong(sizeColumn)) doReturn expectedTime

                assertThat(underTest.getLastModifiedTimeSync(uriPath)).isEqualTo(expected)
            }
        }

    @Test
    fun `test that getLastModifiedTime returns correct result for uri from content resolver and DATE_ADDED`() =
        runTest {
            mockStatic(Uri::class.java).use { _ ->
                val expectedTime = 123456789L
                val expected = Instant.fromEpochMilliseconds(expectedTime * 1000)
                val documentFile = mock<DocumentFile> {
                    on { this.exists() } doReturn true
                    on { lastModified() } doReturn 0
                }
                val uri = stubGetDocumentFileFromUri(documentFile)
                val uriPath = UriPath("content://foo")
                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor>()
                val client = mock<ContentProviderClient>()
                val sizeColumn = 2

                whenever(Uri.parse("content://foo")).thenReturn(uri)
                whenever(context.contentResolver) doReturn contentResolver
                whenever(contentResolver.acquireContentProviderClient(uri)) doReturn client
                whenever(client.query(uri, null, null, null, null)) doReturn cursor
                whenever(cursor.moveToFirst()) doReturn true
                whenever(cursor.getColumnIndex(DATE_MODIFIED)) doReturn -1
                whenever(cursor.getColumnIndex(DATE_ADDED)) doReturn sizeColumn
                whenever(cursor.getLong(sizeColumn)) doReturn expectedTime

                assertThat(underTest.getLastModifiedTimeSync(uriPath)).isEqualTo(expected)
            }
        }

    @Test
    fun `test that getLastModifiedTime returns correct result for uri from content resolver and DATE_TAKEN`() =
        runTest {
            mockStatic(Uri::class.java).use { _ ->
                val expectedTime = 123456789L
                val expected = Instant.fromEpochMilliseconds(expectedTime)
                val documentFile = mock<DocumentFile> {
                    on { this.exists() } doReturn true
                    on { lastModified() } doReturn 0
                }
                val uri = stubGetDocumentFileFromUri(documentFile)
                val uriPath = UriPath("content://foo")
                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor>()
                val client = mock<ContentProviderClient>()
                val sizeColumn = 2

                whenever(Uri.parse("content://foo")).thenReturn(uri)
                whenever(context.contentResolver) doReturn contentResolver
                whenever(contentResolver.acquireContentProviderClient(uri)) doReturn client
                whenever(client.query(uri, null, null, null, null)) doReturn cursor
                whenever(cursor.moveToFirst()) doReturn true
                whenever(cursor.getColumnIndex(DATE_MODIFIED)) doReturn -1
                whenever(cursor.getColumnIndex(DATE_ADDED)) doReturn -1
                whenever(cursor.getColumnIndex(DATE_TAKEN)) doReturn sizeColumn
                whenever(cursor.getLong(sizeColumn)) doReturn expectedTime

                assertThat(underTest.getLastModifiedTimeSync(uriPath)).isEqualTo(expected)
            }
        }

    @Test
    fun `test that getLastModifiedTime returns null for uri`() =
        runTest {
            mockStatic(Uri::class.java).use { _ ->
                val documentFile = mock<DocumentFile> {
                    on { this.exists() } doReturn true
                    on { lastModified() } doReturn 0
                }
                val uri = stubGetDocumentFileFromUri(documentFile)
                val uriPath = UriPath("content://foo")
                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor>()
                val client = mock<ContentProviderClient>()

                whenever(Uri.parse("content://foo")).thenReturn(uri)
                whenever(context.contentResolver) doReturn contentResolver
                whenever(contentResolver.acquireContentProviderClient(uri)) doReturn client
                whenever(client.query(uri, null, null, null, null)) doReturn cursor
                whenever(cursor.moveToFirst()) doReturn true
                whenever(cursor.getColumnIndex(DATE_MODIFIED)) doReturn -1
                whenever(cursor.getColumnIndex(DATE_ADDED)) doReturn -1
                whenever(cursor.getColumnIndex(DATE_TAKEN)) doReturn -1
                assertThat(underTest.getLastModifiedTimeSync(uriPath)).isNull()
            }
        }

    @Test
    fun `test createChildrenFilesSync returns success when creating single file`() {
        mockStatic(Uri::class.java).use {
            mockStatic(MimeTypeMap::class.java).use {
                val parentUri = UriPath("file:///parent")
                val children = listOf("test.txt")
                val expectedUri = UriPath("file:///parent/test.txt")

                val childUri = mock<Uri>()
                whenever(childUri.toString()) doReturn expectedUri.value
                val childDoc = mock<DocumentFile> {
                    on { name } doReturn "test.txt"
                    on { uri } doReturn childUri
                    on { isDirectory } doReturn false
                    on { length() } doReturn 0L
                    on { lastModified() } doReturn 0L
                }

                val parentUriMock = mock<Uri> {
                    on { this.scheme } doReturn "file"
                }
                val parentDoc = mock<DocumentFile> {
                    on { uri } doReturn parentUriMock
                    on { isDirectory } doReturn true
                    on { listFiles() } doReturn arrayOf(childDoc)
                }

                val mimeTypeMap = mock<MimeTypeMap>()
                whenever(MimeTypeMap.getSingleton()) doReturn mimeTypeMap
                whenever(mimeTypeMap.getMimeTypeFromExtension("txt")) doReturn "text/plain"
                whenever(parentDoc.createFile("text/plain", "test.txt")) doReturn childDoc

                whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
                whenever(Uri.fromFile(any())) doReturn parentUriMock
                whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn parentDoc

                val result = underTest.createChildrenFilesSync(
                    parentUri = parentUri,
                    children = children,
                    createIfMissing = true,
                    lastAsFolder = false
                )

                assertThat(result).isEqualTo(expectedUri)
            }
        }
    }

    @Test
    fun `test createChildrenFilesSync returns success when creating multiple files`() {
        mockStatic(Uri::class.java).use {
            mockStatic(MimeTypeMap::class.java).use {
                val parentUri = UriPath("file:///parent")
                val children = listOf("folder1", "file.txt")
                val expectedUri = UriPath("file:///parent/folder1/file.txt")

                val fileUri = mock<Uri>()
                whenever(fileUri.toString()) doReturn expectedUri.value
                val fileDoc = mock<DocumentFile> {
                    on { name } doReturn "file.txt"
                    on { uri } doReturn fileUri
                    on { isDirectory } doReturn false
                    on { length() } doReturn 0L
                    on { lastModified() } doReturn 0L
                }

                val folderUriMock = mock<Uri> {
                    on { this.scheme } doReturn "file"
                }
                val folderDoc = mock<DocumentFile> {
                    on { name } doReturn "folder1"
                    on { uri } doReturn folderUriMock
                    on { isDirectory } doReturn true
                    on { listFiles() } doReturn arrayOf(fileDoc)
                }

                val parentUriMock = mock<Uri> {
                    on { this.scheme } doReturn "file"
                }
                val parentDoc = mock<DocumentFile> {
                    on { uri } doReturn parentUriMock
                    on { isDirectory } doReturn true
                    on { listFiles() } doReturn arrayOf(folderDoc)
                }

                val mimeTypeMap = mock<MimeTypeMap>()
                whenever(MimeTypeMap.getSingleton()) doReturn mimeTypeMap
                whenever(mimeTypeMap.getMimeTypeFromExtension("txt")) doReturn "text/plain"
                whenever(parentDoc.createDirectory("folder1")) doReturn folderDoc
                whenever(folderDoc.createFile("text/plain", "file.txt")) doReturn fileDoc

                whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
                whenever(Uri.fromFile(any())) doReturn parentUriMock
                whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn parentDoc

                val result = underTest.createChildrenFilesSync(
                    parentUri = parentUri,
                    children = children,
                    createIfMissing = true,
                    lastAsFolder = false
                )

                assertThat(result).isEqualTo(expectedUri)
            }
        }
    }

    @Test
    fun `test createChildrenFilesSync returns null when children list is empty`() {
        mockStatic(Uri::class.java).use {
            val parentUri = UriPath("content://parent")
            val children = emptyList<String>()

            val parentDoc = mock<DocumentFile> {
                on { isDirectory } doReturn true
            }

            val parentUriMock = mock<Uri>()
            whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
            whenever(Uri.fromFile(any())) doReturn parentUriMock
            whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn parentDoc

            val result = underTest.createChildrenFilesSync(
                parentUri = parentUri,
                children = children,
                createIfMissing = true,
                lastAsFolder = false
            )

            assertThat(result).isNull()
        }
    }

    @Test
    fun `test createChildrenFilesSync returns null when parent is not a directory`() {
        mockStatic(Uri::class.java).use {
            val parentUri = UriPath("content://parent")
            val children = listOf("test.txt")

            val parentDoc = mock<DocumentFile> {
                on { isDirectory } doReturn false
            }

            val parentUriMock = mock<Uri>()
            whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
            whenever(Uri.fromFile(any())) doReturn parentUriMock
            whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn parentDoc

            val result = underTest.createChildrenFilesSync(
                parentUri = parentUri,
                children = children,
                createIfMissing = true,
                lastAsFolder = false
            )

            assertThat(result).isNull()
        }
    }

    @Test
    fun `test createChildrenFilesSync returns null when child has invalid characters`() {
        mockStatic(Uri::class.java).use {
            val parentUri = UriPath("content://parent")
            val children = listOf("invalid/file.txt")

            val parentDoc = mock<DocumentFile> {
                on { isDirectory } doReturn true
            }

            val parentUriMock = mock<Uri>()
            whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
            whenever(Uri.fromFile(any())) doReturn parentUriMock
            whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn parentDoc

            val result = underTest.createChildrenFilesSync(
                parentUri = parentUri,
                children = children,
                createIfMissing = true,
                lastAsFolder = false
            )

            assertThat(result).isNull()
        }
    }

    @Test
    fun `test createChildrenFilesSync returns null when parent document not found`() {
        mockStatic(Uri::class.java).use {
            val parentUri = UriPath("content://parent")
            val children = listOf("test.txt")

            val parentUriMock = mock<Uri>()
            whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
            whenever(Uri.fromFile(any())) doReturn parentUriMock
            whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn null

            val result = underTest.createChildrenFilesSync(
                parentUri = parentUri,
                children = children,
                createIfMissing = true,
                lastAsFolder = false
            )

            assertThat(result).isNull()
        }
    }

    @Test
    fun `test createChildrenFilesSync returns uri when case-insensitive name conflict exists`() {
        mockStatic(Uri::class.java).use {
            val parentUri = UriPath("file:///parent")
            val children = listOf("Test.txt")

            val existingFileUri = mock<Uri>()
            whenever(existingFileUri.toString()) doReturn "file:///parent/test.txt"
            val existingFile = mock<DocumentFile> {
                on { name } doReturn "test.txt"
                on { uri } doReturn existingFileUri
                on { isDirectory } doReturn false
                on { length() } doReturn 0L
                on { lastModified() } doReturn 0L
            }

            val parentUriMock = mock<Uri> {
                on { this.scheme } doReturn "file"
            }
            val parentDoc = mock<DocumentFile> {
                on { uri } doReturn parentUriMock
                on { isDirectory } doReturn true
                on { listFiles() } doReturn arrayOf(existingFile)
            }

            whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
            whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn parentDoc

            val result = underTest.createChildrenFilesSync(
                parentUri = parentUri,
                children = children,
                createIfMissing = true,
                lastAsFolder = false
            )

            assertThat(result).isNotNull()
        }
    }

    @Test
    fun `test that getTotalSizeRecursive returns correct total size excluding tmp folders`() =
        runTest {
            val rootPath =
                UriPath("content://com.android.externalstorage.documents/tree/primary%3AFolderA")
            val file1Uri =
                UriPath("content://com.android.externalstorage.documents/tree/primary%3AFolderA%2Ffile1.txt")
            val folderBPath =
                UriPath("content://com.android.externalstorage.documents/tree/primary%3AFolderA%2FFolderB")
            val file2Uri =
                UriPath("content://com.android.externalstorage.documents/tree/primary%3AFolderA%2FFolderB%2Ffile2.txt")
            val tmpFolderPath =
                UriPath("content://com.android.externalstorage.documents/tree/primary%3AFolderA%2Ftmp")
            val fileInTmpUri =
                UriPath("content://com.android.externalstorage.documents/tree/primary%3AFolderA%2Ftmp%2Ffile3.txt")

            val file1 = DocumentEntity(
                uri = file1Uri,
                name = "file1.txt",
                size = 1000L,
                lastModified = 0L,
                isFolder = false,
            )
            val file2 = DocumentEntity(
                uri = file2Uri,
                name = "file2.txt",
                size = 1500L,
                lastModified = 0L,
                isFolder = false,
            )
            val fileInTmp = DocumentEntity(
                uri = fileInTmpUri,
                name = "file3.txt",
                size = 500L,
                lastModified = 0L,
                isFolder = false,
            )

            val folderB = DocumentEntity(
                uri = folderBPath,
                name = "FolderB",
                size = 0L,
                lastModified = 0L,
                isFolder = true
            )
            val tmpFolder = DocumentEntity(
                uri = tmpFolderPath,
                name = "tmp",
                size = 0L,
                lastModified = 0L,
                isFolder = true
            )

            val rootDocumentFolder = DocumentFolder(
                files = listOf(file1, folderB, tmpFolder)
            )
            val folderBDocumentFolder = DocumentFolder(
                files = listOf(file2)
            )
            val tmpDocumentFolder = DocumentFolder( // This folder's contents should be ignored
                files = listOf(fileInTmp)
            )

            // Create a spy of the FileFacade to intercept method calls
            val spyUnderTest = spy(underTest)

            // Mock the calls to getFilesInDocumentFolder using the spy
            doReturn(rootDocumentFolder).whenever(spyUnderTest).getFilesInDocumentFolder(rootPath)
            doReturn(folderBDocumentFolder).whenever(spyUnderTest)
                .getFilesInDocumentFolder(folderBPath)
            doReturn(tmpDocumentFolder).whenever(spyUnderTest)
                .getFilesInDocumentFolder(tmpFolderPath)

            val actualSize = spyUnderTest.getTotalSizeRecursive(rootPath)

            // Expected size is file1 (1000L) + file2 (1500L) = 2500L. fileInTmp (500L) should be excluded.
            assertThat(actualSize).isEqualTo(2500L)
        }

    @Test
    fun `test that getChildrenWithMetadataSync returns null when DocumentFile is null`() =
        runTest {
            val uri = mock<Uri>()
            whenever(documentFileWrapper.fromUri(uri)) doReturn null

            val actual = underTest.getChildrenWithMetadataSync(uri)

            // Unresolvable parent is a failure, not an empty directory — null lets the
            // C++ side return SCAN_INACCESSIBLE instead of treating the children as gone.
            assertThat(actual).isNull()
        }

    @Test
    fun `test that getChildrenWithMetadataSync returns children for file scheme URIs`() =
        runTest {
            mockStatic(Uri::class.java).use {
                val childPath = "/storage/emulated/0/child.txt"
                val parentUri = mock<Uri> {
                    on { scheme } doReturn "file"
                    on { path } doReturn "/storage/emulated/0"
                }
                val childUri = mock<Uri> {
                    on { scheme } doReturn "file"
                    on { toString() } doReturn "file:///storage/emulated/0/child.txt"
                    on { path } doReturn childPath
                }
                val childDoc = mock<DocumentFile> {
                    on { name } doReturn "child.txt"
                    on { isDirectory } doReturn false
                    on { length() } doReturn 1024L
                    on { lastModified() } doReturn 5000L
                    on { uri } doReturn childUri
                }
                val doc = mock<DocumentFile> {
                    on { uri } doReturn parentUri
                    on { listFiles() } doReturn arrayOf(childDoc)
                }
                whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc

                val actual = underTest.getChildrenWithMetadataSync(parentUri)

                assertThat(actual).isNotNull()
                assertThat(actual!!).hasSize(1)
                assertThat(actual[0].name).isEqualTo("child.txt")
                assertThat(actual[0].isFolder).isFalse()
                assertThat(actual[0].size).isEqualTo(1024L)
                assertThat(actual[0].lastModified).isEqualTo(5000L)
                assertThat(actual[0].path).isEqualTo(childPath)
            }
        }

    @Test
    fun `test that getChildrenWithMetadataSync returns children from ContentResolver query for content URIs`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use {
                val parentUri = mock<Uri> {
                    on { scheme } doReturn "content"
                    on { authority } doReturn "com.android.externalstorage.documents"
                }
                val childrenUri = mock<Uri>()
                val docUri = mock<Uri> {
                    on { toString() } doReturn "content://child/doc1"
                }
                val doc = mock<DocumentFile> {
                    on { uri } doReturn parentUri
                }
                whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc
                whenever(DocumentsContract.isDocumentUri(context, parentUri)) doReturn true
                whenever(DocumentsContract.getDocumentId(parentUri)) doReturn "primary:Sync"
                whenever(
                    DocumentsContract.buildChildDocumentsUriUsingTree(parentUri, "primary:Sync")
                ) doReturn childrenUri
                whenever(
                    DocumentsContract.buildDocumentUriUsingTree(parentUri, "primary:Sync/file.txt")
                ) doReturn docUri

                whenever(Environment.getExternalStorageDirectory())
                    .thenReturn(File("/storage/emulated/0"))

                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor>()
                whenever(context.contentResolver) doReturn contentResolver
                whenever(
                    contentResolver.query(
                        eq(childrenUri),
                        any<Array<String>>(),
                        isNull(),
                        isNull(),
                        isNull()
                    )
                ) doReturn cursor
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)) doReturn 0
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)) doReturn 1
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)) doReturn 2
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)) doReturn 3
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)) doReturn 4
                whenever(cursor.moveToNext()) doReturn true doReturn false
                whenever(cursor.getString(0)) doReturn "primary:Sync/file.txt"
                whenever(cursor.getString(1)) doReturn "file.txt"
                whenever(cursor.getString(2)) doReturn "text/plain"
                whenever(cursor.getLong(3)) doReturn 2048L
                whenever(cursor.getLong(4)) doReturn 10000L

                val actual = underTest.getChildrenWithMetadataSync(parentUri)

                assertThat(actual).isNotNull()
                assertThat(actual!!).hasSize(1)
                assertThat(actual[0].name).isEqualTo("file.txt")
                assertThat(actual[0].isFolder).isFalse()
                assertThat(actual[0].size).isEqualTo(2048L)
                assertThat(actual[0].lastModified).isEqualTo(10000L)
            }
        }

    @Test
    fun `test that getChildrenWithMetadataSync returns null when ContentResolver query returns null`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use {
                val parentUri = mock<Uri> {
                    on { scheme } doReturn "content"
                }
                val childrenUri = mock<Uri>()
                val doc = mock<DocumentFile> {
                    on { uri } doReturn parentUri
                }
                whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc
                whenever(DocumentsContract.isDocumentUri(context, parentUri)) doReturn true
                whenever(DocumentsContract.getDocumentId(parentUri)) doReturn "primary:Sync"
                whenever(
                    DocumentsContract.buildChildDocumentsUriUsingTree(parentUri, "primary:Sync")
                ) doReturn childrenUri

                val contentResolver = mock<ContentResolver>()
                whenever(context.contentResolver) doReturn contentResolver
                whenever(
                    contentResolver.query(
                        any<Uri>(),
                        any(),
                        any(),
                        any(),
                        any()
                    )
                ) doReturn null

                val actual = underTest.getChildrenWithMetadataSync(parentUri)

                // ContentResolver.query returning null is a transient SAF failure, not an empty
                // directory — must surface as null so the C++ side returns SCAN_INACCESSIBLE
                // and retries instead of deleting cached children.
                assertThat(actual).isNull()
            }
        }

    @Test
    fun `test that getChildrenWithMetadataSync skips rows with null name`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use {
                val parentUri = mock<Uri> {
                    on { scheme } doReturn "content"
                    on { authority } doReturn "com.android.externalstorage.documents"
                }
                val childrenUri = mock<Uri>()
                val docUri = mock<Uri> {
                    on { toString() } doReturn "content://child/doc1"
                }
                val doc = mock<DocumentFile> {
                    on { uri } doReturn parentUri
                }
                whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc
                whenever(DocumentsContract.isDocumentUri(context, parentUri)) doReturn true
                whenever(DocumentsContract.getDocumentId(parentUri)) doReturn "primary:Sync"
                whenever(
                    DocumentsContract.buildChildDocumentsUriUsingTree(parentUri, "primary:Sync")
                ) doReturn childrenUri
                whenever(
                    DocumentsContract.buildDocumentUriUsingTree(parentUri, "primary:Sync/file.txt")
                ) doReturn docUri

                whenever(Environment.getExternalStorageDirectory())
                    .thenReturn(File("/storage/emulated/0"))

                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor>()
                whenever(context.contentResolver) doReturn contentResolver
                whenever(
                    contentResolver.query(
                        eq(childrenUri),
                        any<Array<String>>(),
                        isNull(),
                        isNull(),
                        isNull()
                    )
                ) doReturn cursor
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)) doReturn 0
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)) doReturn 1
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)) doReturn 2
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)) doReturn 3
                whenever(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)) doReturn 4
                // First row: null name → should be skipped
                // Second row: valid → should be included
                whenever(cursor.moveToNext()) doReturn true doReturn true doReturn false
                whenever(cursor.getString(0)) doReturn "primary:Sync/file.txt"
                whenever(cursor.getString(1)) doReturn null doReturn "file.txt"
                whenever(cursor.getString(2)) doReturn "text/plain"
                whenever(cursor.getLong(3)) doReturn 100L
                whenever(cursor.getLong(4)) doReturn 200L

                val actual = underTest.getChildrenWithMetadataSync(parentUri)

                assertThat(actual).isNotNull()
                assertThat(actual!!).hasSize(1)
                assertThat(actual[0].name).isEqualTo("file.txt")
            }
        }

    @Test
    fun `test that getChildrenWithMetadataSync returns null when the content folder cannot be listed on disk`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use {
                val parentUri = stubEmptyContentFolder(relativePath = "unlistable")

                val actual = underTest.getChildrenWithMetadataSync(parentUri)

                assertThat(actual).isNull()
            }
        }

    @Test
    fun `test that getChildrenWithMetadataSync returns an empty list when the content folder is empty on disk`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use {
                File(temporaryFolder, "reallyEmpty").mkdir()
                val parentUri = stubEmptyContentFolder(relativePath = "reallyEmpty")

                val actual = underTest.getChildrenWithMetadataSync(parentUri)

                assertThat(actual).isEmpty()
            }
        }

    @Test
    fun `test that getChildrenWithMetadataSync returns an empty list when neither the content folder nor its parent can be listed on disk`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use {
                val parentUri = stubEmptyContentFolder(relativePath = "noAccess/unlistable")

                val actual = underTest.getChildrenWithMetadataSync(parentUri)

                assertThat(actual).isEmpty()
            }
        }

    @Test
    fun `test that getChildrenWithMetadataSync returns an empty list when the content uri is not a directory`() =
        runTest {
            mockStatic(DocumentsContract::class.java).use {
                val parentUri =
                    stubEmptyContentFolder(relativePath = "unlistable", isDirectory = false)

                val actual = underTest.getChildrenWithMetadataSync(parentUri)

                assertThat(actual).isEmpty()
            }
        }

    private fun stubEmptyContentFolder(relativePath: String, isDirectory: Boolean = true): Uri {
        val docId = "primary:$relativePath"
        val parentUri = mock<Uri> {
            on { scheme } doReturn "content"
            on { authority } doReturn "com.android.externalstorage.documents"
        }
        val childrenUri = mock<Uri>()
        val doc = mock<DocumentFile> {
            on { uri } doReturn parentUri
            on { this.isDirectory } doReturn isDirectory
            on { canWrite() } doReturn true
        }
        whenever(Environment.getExternalStorageDirectory()) doReturn temporaryFolder
        whenever(documentFileWrapper.fromUri(parentUri)) doReturn doc
        whenever(DocumentsContract.isDocumentUri(context, parentUri)) doReturn true
        whenever(DocumentsContract.getDocumentId(parentUri)) doReturn docId
        whenever(
            DocumentsContract.buildChildDocumentsUriUsingTree(parentUri, docId)
        ) doReturn childrenUri
        val contentResolver = mock<ContentResolver>()
        val cursor = mock<Cursor> {
            on { moveToNext() } doReturn false
        }
        whenever(context.contentResolver) doReturn contentResolver
        whenever(
            contentResolver.query(eq(childrenUri), any<Array<String>>(), isNull(), isNull(), isNull())
        ) doReturn cursor
        return parentUri
    }

    @Test
    fun `test that moveDocumentSync returns moved UriPath when DocumentsContract moveDocument succeeds`() =
        runTest {
            mockStatic(Uri::class.java).use {
                mockStatic(DocumentsContract::class.java).use {
                    val sourceUriString =
                        "content://com.android.externalstorage.documents/tree/primary%3ASync/document/primary%3ASync%2Ffile.txt"
                    val sourceParentUriString =
                        "content://com.android.externalstorage.documents/tree/primary%3ASync/document/primary%3ASync"
                    val targetParentUriString =
                        "content://com.android.externalstorage.documents/tree/primary%3ASync/document/primary%3ASync%2Fdest"
                    val movedUriString =
                        "content://com.android.externalstorage.documents/tree/primary%3ASync/document/primary%3ASync%2Fdest%2Ffile.txt"

                    val sourceUri = mock<Uri> { on { scheme } doReturn "content" }
                    val sourceParentUri = mock<Uri> { on { scheme } doReturn "content" }
                    val targetParentUri = mock<Uri> { on { scheme } doReturn "content" }
                    val movedUri = mock<Uri> { on { toString() } doReturn movedUriString }

                    whenever(Uri.parse(sourceUriString)) doReturn sourceUri
                    whenever(Uri.parse(sourceParentUriString)) doReturn sourceParentUri
                    whenever(Uri.parse(targetParentUriString)) doReturn targetParentUri

                    val contentResolver = mock<ContentResolver>()
                    whenever(context.contentResolver) doReturn contentResolver
                    whenever(
                        DocumentsContract.moveDocument(
                            contentResolver,
                            sourceUri,
                            sourceParentUri,
                            targetParentUri,
                        )
                    ) doReturn movedUri

                    val actual = underTest.moveDocumentSync(
                        uriPath = UriPath(sourceUriString),
                        sourceParentUriPath = UriPath(sourceParentUriString),
                        targetParentUriPath = UriPath(targetParentUriString),
                    )

                    assertThat(actual).isEqualTo(UriPath(movedUriString))
                }
            }
        }

    @Test
    fun `test that moveDocumentSync returns null when DocumentsContract moveDocument returns null`() =
        runTest {
            mockStatic(Uri::class.java).use {
                mockStatic(DocumentsContract::class.java).use {
                    val sourceUriString = "content://provider/document/file"
                    val sourceParentUriString = "content://provider/document/src"
                    val targetParentUriString = "content://provider/document/dst"

                    val sourceUri = mock<Uri> { on { scheme } doReturn "content" }
                    val sourceParentUri = mock<Uri> { on { scheme } doReturn "content" }
                    val targetParentUri = mock<Uri> { on { scheme } doReturn "content" }

                    whenever(Uri.parse(sourceUriString)) doReturn sourceUri
                    whenever(Uri.parse(sourceParentUriString)) doReturn sourceParentUri
                    whenever(Uri.parse(targetParentUriString)) doReturn targetParentUri

                    val contentResolver = mock<ContentResolver>()
                    whenever(context.contentResolver) doReturn contentResolver
                    whenever(
                        DocumentsContract.moveDocument(
                            contentResolver,
                            sourceUri,
                            sourceParentUri,
                            targetParentUri,
                        )
                    ) doReturn null

                    val actual = underTest.moveDocumentSync(
                        uriPath = UriPath(sourceUriString),
                        sourceParentUriPath = UriPath(sourceParentUriString),
                        targetParentUriPath = UriPath(targetParentUriString),
                    )

                    assertThat(actual).isNull()
                }
            }
        }

    @Test
    fun `test that moveDocumentSync returns null when DocumentsContract moveDocument throws`() =
        runTest {
            // Providers without FLAG_SUPPORTS_MOVE throw UnsupportedOperationException from
            // DocumentsContract.moveDocument. The method must swallow it and surface null so the
            // C++ caller (AndroidFileSystemAccess::renamelocal) falls back to copy+delete.
            mockStatic(Uri::class.java).use {
                mockStatic(DocumentsContract::class.java).use {
                    val sourceUriString = "content://provider/document/file"
                    val sourceParentUriString = "content://provider/document/src"
                    val targetParentUriString = "content://provider/document/dst"

                    val sourceUri = mock<Uri> { on { scheme } doReturn "content" }
                    val sourceParentUri = mock<Uri> { on { scheme } doReturn "content" }
                    val targetParentUri = mock<Uri> { on { scheme } doReturn "content" }

                    whenever(Uri.parse(sourceUriString)) doReturn sourceUri
                    whenever(Uri.parse(sourceParentUriString)) doReturn sourceParentUri
                    whenever(Uri.parse(targetParentUriString)) doReturn targetParentUri

                    val contentResolver = mock<ContentResolver>()
                    whenever(context.contentResolver) doReturn contentResolver
                    whenever(
                        DocumentsContract.moveDocument(
                            contentResolver,
                            sourceUri,
                            sourceParentUri,
                            targetParentUri,
                        )
                    ) doThrow UnsupportedOperationException("FLAG_SUPPORTS_MOVE not set")

                    val actual = underTest.moveDocumentSync(
                        uriPath = UriPath(sourceUriString),
                        sourceParentUriPath = UriPath(sourceParentUriString),
                        targetParentUriPath = UriPath(targetParentUriString),
                    )

                    assertThat(actual).isNull()
                }
            }
        }

    @Test
    fun `test that setLastModifiedSync calls updateDocumentFileMTime for content URI`() =
        runTest {
            // ContentResolver.update() is final and can't be mocked with standard Mockito.
            // Verify that for content URIs, the method doesn't crash and goes through the
            // ContentResolver path (not File.setLastModified which always fails for content URIs).
            // The delegation is already tested via FileWrapperFactoryTest.
            val uriPath =
                UriPath("content://com.android.externalstorage.documents/document/primary%3Afile.txt")

            // Will return false since ContentResolver.update() returns 0 on mock context,
            // but the important thing is it doesn't try File.setLastModified() on a content URI.
            val actual = underTest.setLastModifiedSync(uriPath, 123456789000L)

            // The method should not throw, and returns the result from updateDocumentFileMTime.
            // With a mock context, contentResolver.update() returns 0, so the result is false.
            assertThat(actual).isFalse()
        }

    @Test
    fun `test that setLastModifiedSync calls updateFileMTime for path URI`() =
        runTest {
            val file = File(temporaryFolder, "test.txt")
            file.createNewFile()
            val uriPath = UriPath(file.absolutePath)
            val newTime = 123456789000L

            val actual = underTest.setLastModifiedSync(uriPath, newTime)

            assertThat(actual).isTrue()
        }

    @Test
    fun `test that getChildByName resolves child name with spaces via direct SAF query`() {
        mockStatic(Uri::class.java).use {
            mockStatic(DocumentsContract::class.java).use {
                val parentUriString =
                    "content://com.android.externalstorage.documents/tree/primary%3ASync"
                val childName = "my file.txt"
                val childUriString =
                    "content://com.android.externalstorage.documents/tree/primary%3ASync/document/primary%3ASync%2Fmy%20file.txt"
                val parentUri = mock<Uri> {
                    on { scheme } doReturn "content"
                    on { authority } doReturn "com.android.externalstorage.documents"
                }
                val childUri = mock<Uri> {
                    on { toString() } doReturn childUriString
                }
                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor> {
                    on { count } doReturn 1
                }

                whenever(Uri.parse(parentUriString)) doReturn parentUri
                whenever(DocumentsContract.isDocumentUri(context, parentUri)) doReturn false
                whenever(DocumentsContract.getTreeDocumentId(parentUri)) doReturn "primary:Sync"
                whenever(
                    DocumentsContract.buildDocumentUriUsingTree(
                        parentUri,
                        "primary:Sync/$childName",
                    )
                ) doReturn childUri
                whenever(context.contentResolver) doReturn contentResolver
                whenever(
                    contentResolver.query(
                        eq(childUri),
                        any(),
                        isNull(),
                        isNull(),
                        isNull(),
                    )
                ) doReturn cursor

                val actual = underTest.getChildByName(UriPath(parentUriString), childName)

                assertThat(actual).isEqualTo(UriPath(childUriString))
                assertThat(underTest.isDirectQuerySupportedForTests()).isTrue()
            }
        }
    }

    @Test
    fun `test that childFileExistsSync returns true for child name with spaces via direct SAF query`() {
        mockStatic(Uri::class.java).use {
            mockStatic(DocumentsContract::class.java).use {
                val parentUriString =
                    "content://com.android.externalstorage.documents/tree/primary%3ASync"
                val childName = "my file.txt"
                val parentUri = mock<Uri> {
                    on { scheme } doReturn "content"
                    on { authority } doReturn "com.android.externalstorage.documents"
                }
                val childUri = mock<Uri>()
                val contentResolver = mock<ContentResolver>()
                val cursor = mock<Cursor> {
                    on { count } doReturn 1
                }

                whenever(Uri.parse(parentUriString)) doReturn parentUri
                whenever(DocumentsContract.isDocumentUri(context, parentUri)) doReturn false
                whenever(DocumentsContract.getTreeDocumentId(parentUri)) doReturn "primary:Sync"
                whenever(
                    DocumentsContract.buildDocumentUriUsingTree(
                        parentUri,
                        "primary:Sync/$childName",
                    )
                ) doReturn childUri
                whenever(context.contentResolver) doReturn contentResolver
                whenever(
                    contentResolver.query(
                        eq(childUri),
                        any(),
                        isNull(),
                        isNull(),
                        isNull(),
                    )
                ) doReturn cursor

                val actual = underTest.childFileExistsSync(UriPath(parentUriString), childName)

                assertThat(actual).isTrue()
            }
        }
    }

    @Test
    fun `test that createChildrenFilesSync skips case insensitive fallback when direct query cache is warm`() {
        mockStatic(Uri::class.java).use {
            mockStatic(DocumentsContract::class.java).use {
                val parentUriString =
                    "content://com.android.externalstorage.documents/tree/primary%3ASync"
                val existingChildName = "file.txt"
                val lookupName = "FILE.TXT"
                val existingChildUriString =
                    "content://com.android.externalstorage.documents/tree/primary%3ASync/document/primary%3ASync%2Ffile.txt"
                val parentUri = mock<Uri> {
                    on { scheme } doReturn "content"
                    on { authority } doReturn "com.android.externalstorage.documents"
                }
                val parentDoc = mock<DocumentFile> {
                    on { uri } doReturn parentUri
                    on { isDirectory } doReturn true
                }
                val existingChildUri = mock<Uri> {
                    on { toString() } doReturn existingChildUriString
                }
                val missedDirectUri = mock<Uri>()
                val childrenUri = mock<Uri>()
                val contentResolver = mock<ContentResolver>()
                val existsCursor = mock<Cursor> {
                    on { count } doReturn 1
                }
                val missCursor = mock<Cursor> {
                    on { count } doReturn 0
                }

                whenever(Uri.parse(parentUriString)) doReturn parentUri
                whenever(documentFileWrapper.fromUri(parentUri)) doReturn parentDoc
                whenever(DocumentsContract.isDocumentUri(context, parentUri)) doReturn false
                whenever(DocumentsContract.getTreeDocumentId(parentUri)) doReturn "primary:Sync"
                whenever(
                    DocumentsContract.buildDocumentUriUsingTree(
                        parentUri,
                        "primary:Sync/$existingChildName",
                    )
                ) doReturn existingChildUri
                whenever(
                    DocumentsContract.buildDocumentUriUsingTree(
                        parentUri,
                        "primary:Sync/$lookupName",
                    )
                ) doReturn missedDirectUri
                whenever(
                    DocumentsContract.buildChildDocumentsUriUsingTree(
                        parentUri,
                        "primary:Sync",
                    )
                ) doReturn childrenUri
                whenever(context.contentResolver) doReturn contentResolver
                whenever(
                    contentResolver.query(
                        eq(existingChildUri),
                        any(),
                        isNull(),
                        isNull(),
                        isNull(),
                    )
                ) doReturn existsCursor
                whenever(
                    contentResolver.query(
                        eq(missedDirectUri),
                        any(),
                        isNull(),
                        isNull(),
                        isNull(),
                    )
                ) doReturn missCursor

                underTest.getChildByName(UriPath(parentUriString), existingChildName)

                val result = underTest.createChildrenFilesSync(
                    parentUri = UriPath(parentUriString),
                    children = listOf(lookupName),
                    createIfMissing = false,
                    lastAsFolder = false,
                )

                assertThat(result).isNull()
                verify(contentResolver, never()).query(
                    eq(childrenUri),
                    any<Array<String>>(),
                    isNull(),
                    isNull(),
                    isNull(),
                )
            }
        }
    }

    @Test
    fun `test createChildrenFilesSync returns uri when createIfMissing is false and existing child is file but lastAsFolder is true`() {
        mockStatic(Uri::class.java).use {
            val parentUri = UriPath("file:///parent")
            val children = listOf("existing.txt")
            val expectedUri = UriPath("file:///parent/existing.txt")

            val existingUri = mock<Uri> {
                on { toString() } doReturn expectedUri.value
            }
            val existingDoc = mock<DocumentFile> {
                on { name } doReturn "existing.txt"
                on { uri } doReturn existingUri
                on { isDirectory } doReturn false
                on { length() } doReturn 0L
                on { lastModified() } doReturn 0L
            }
            val parentUriMock = mock<Uri> {
                on { scheme } doReturn "file"
            }
            val parentDoc = mock<DocumentFile> {
                on { uri } doReturn parentUriMock
                on { isDirectory } doReturn true
                on { listFiles() } doReturn arrayOf(existingDoc)
            }

            whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
            whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn parentDoc

            val result = underTest.createChildrenFilesSync(
                parentUri = parentUri,
                children = children,
                createIfMissing = false,
                lastAsFolder = true,
            )

            assertThat(result).isEqualTo(expectedUri)
        }
    }

    @Test
    fun `test createChildrenFilesSync returns uri when createIfMissing is false and intermediate component is a file`() {
        mockStatic(Uri::class.java).use {
            val parentUri = UriPath("file:///parent")
            val children = listOf("not-a-folder", "nested.txt")
            val expectedUri = UriPath("file:///parent/not-a-folder/nested.txt")

            val nestedUri = mock<Uri> {
                on { toString() } doReturn expectedUri.value
            }
            val nestedDoc = mock<DocumentFile> {
                on { name } doReturn "nested.txt"
                on { uri } doReturn nestedUri
                on { isDirectory } doReturn false
                on { length() } doReturn 0L
                on { lastModified() } doReturn 0L
            }
            val intermediateUri = mock<Uri> {
                on { scheme } doReturn "file"
                on { path } doReturn "/parent/not-a-folder"
            }
            val intermediateDoc = mock<DocumentFile> {
                on { name } doReturn "not-a-folder"
                on { uri } doReturn intermediateUri
                on { isDirectory } doReturn false
                on { listFiles() } doReturn arrayOf(nestedDoc)
            }
            val parentUriMock = mock<Uri> {
                on { scheme } doReturn "file"
                on { path } doReturn "/parent"
            }
            val parentDoc = mock<DocumentFile> {
                on { uri } doReturn parentUriMock
                on { isDirectory } doReturn true
                on { listFiles() } doReturn arrayOf(intermediateDoc)
            }

            whenever(Uri.parse(parentUri.value)) doReturn parentUriMock
            whenever(documentFileWrapper.fromUri(parentUriMock)) doReturn parentDoc
            whenever(documentFileWrapper.fromUri(intermediateUri)) doReturn intermediateDoc

            val result = underTest.createChildrenFilesSync(
                parentUri = parentUri,
                children = children,
                createIfMissing = false,
                lastAsFolder = false,
            )

            assertThat(result).isEqualTo(expectedUri)
        }
    }

    @Test
    fun `test that getLocalFiles returns every existing row and closes the cursor of each volume`() =
        runTest {
            val first = File(temporaryFolder, "first.mkv").apply { writeText("content") }
            val second = File(temporaryFolder, "second.mkv").apply { writeText("content") }
            withMediaStoreCursor { cursor ->
                whenever(cursor.moveToNext()).doReturn(true, true, false, false)
                whenever(cursor.getColumnIndex(DATA)) doReturn 0
                whenever(cursor.getString(0)).doReturn(first.absolutePath, second.absolutePath)

                val actual = underTest.getLocalFiles("video.mkv", 1024L, 1234567890L)

                assertThat(actual).containsExactly(first, second).inOrder()
                verify(cursor, times(2)).close()
            }
        }

    @Test
    fun `test that getLocalFiles skips rows whose path is null or does not exist`() = runTest {
        withMediaStoreCursor { cursor ->
            whenever(cursor.moveToNext()).doReturn(true, true, false, false)
            whenever(cursor.getColumnIndex(DATA)) doReturn 0
            whenever(cursor.getString(0))
                .doReturn(null, File(temporaryFolder, "missing.mkv").absolutePath)

            val actual = underTest.getLocalFiles("video.mkv", 1024L, 1234567890L)

            assertThat(actual).isEmpty()
            verify(cursor, times(2)).close()
        }
    }

    @Test
    fun `test that getLocalFiles closes the cursor when the path column is missing`() = runTest {
        withMediaStoreCursor { cursor ->
            whenever(cursor.moveToNext()) doReturn true
            whenever(cursor.getColumnIndex(DATA)) doReturn -1

            val actual = underTest.getLocalFiles("video.mkv", 1024L, 1234567890L)

            assertThat(actual).isEmpty()
            verify(cursor, times(2)).close()
        }
    }

    @Test
    fun `test that getLocalFiles closes the cursor when no row matches`() = runTest {
        withMediaStoreCursor { cursor ->
            whenever(cursor.moveToNext()) doReturn false

            val actual = underTest.getLocalFiles("video.mkv", 1024L, 1234567890L)

            assertThat(actual).isEmpty()
            verify(cursor, times(2)).close()
        }
    }

    private fun externalStorageDocumentUri(docId: String, uriString: String): Uri = mock {
        on { this.scheme } doReturn "content"
        on { this.authority } doReturn "com.android.externalstorage.documents"
        on { this.lastPathSegment } doReturn docId
        on { toString() } doReturn uriString
    }

    private fun stubGetDocumentFileFromUri(documentFile: DocumentFile): Uri {
        val uri = mock<Uri> {
            on { this.scheme } doReturn "content"
        }
        whenever(documentFileWrapper.fromUri(uri)) doReturn documentFile
        whenever(documentFileWrapper.fromUri(uri, true)) doReturn documentFile
        whenever(documentFileWrapper.fromUri(uri, false)) doReturn documentFile
        return uri
    }

    private fun stubContentResolver(): ContentResolver = mock<ContentResolver>().also {
        whenever(context.contentResolver) doReturn it
    }

    private fun stubContentUri(uriString: String): Uri = mock<Uri> {
        on { this.scheme } doReturn "content"
    }.also { whenever(Uri.parse(uriString)) doReturn it }

    /**
     * Emulates what a DocumentsProvider hands back for each write mode: "wt" arrives already
     * truncated, "w" arrives positioned at 0 over the previous content.
     */
    private fun descriptorFor(file: File, truncateOnOpen: Boolean): ParcelFileDescriptor {
        val access = RandomAccessFile(file, "rw")
        if (truncateOnOpen) access.setLength(0)
        return mock<ParcelFileDescriptor> { on { fileDescriptor } doReturn access.fd }
    }

    private fun readOnlyDescriptorFor(file: File): ParcelFileDescriptor {
        val access = RandomAccessFile(file, "r")
        return mock<ParcelFileDescriptor> { on { fileDescriptor } doReturn access.fd }
    }

    /**
     * Runs [block] with both MediaStore volumes answering from the same cursor mock, so a lookup
     * that finds nothing usable queries twice and the mock records two closes.
     */
    private suspend fun withMediaStoreCursor(block: suspend (Cursor) -> Unit) {
        mockStatic(MediaStore.Files::class.java).use { _ ->
            val uri = mock<Uri>()
            val cursor = mock<Cursor>()
            val contentResolver = mock<ContentResolver>()
            whenever(MediaStore.Files.getContentUri(any())) doReturn uri
            whenever(context.contentResolver) doReturn contentResolver
            whenever(
                contentResolver.query(eq(uri), any(), any(), any(), anyOrNull())
            ) doReturn cursor
            block(cursor)
        }
    }

    @Test
    fun `test that readLinesFromPathInChunks decodes a file with the given encoding`() = runTest {
        val file = File(temporaryFolder, "gbk.txt").apply {
            writeBytes("你好\n世界".toByteArray(charset("GBK")))
        }

        val lines = underTest
            .readLinesFromPathInChunks(file.absolutePath, 500, TextEncoding("GB18030"))
            .toList()
            .flatten()

        assertThat(lines).containsExactly("你好", "世界").inOrder()
    }

    @Test
    fun `test that readLinesFromPathInChunks skips the byte order mark`() = runTest {
        val file = File(temporaryFolder, "bom.txt").apply {
            writeBytes(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "abc".toByteArray())
        }

        val lines = underTest
            .readLinesFromPathInChunks(file.absolutePath, 500, TextEncoding("UTF-8", 3))
            .toList()
            .flatten()

        assertThat(lines).containsExactly("abc")
    }

    @Test
    fun `test that writeTextToPath writes the byte order mark of the encoding`() = runTest {
        val file = File(temporaryFolder, "utf16.csv")

        underTest.writeTextToPath(file.absolutePath, "a,b", TextEncoding("UTF-16LE", 2))

        assertThat(file.readBytes()).isEqualTo(
            byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "a,b".toByteArray(Charsets.UTF_16LE)
        )
    }

    @Test
    fun `test that writeTextToPath writes no byte order mark when the encoding has none`() =
        runTest {
            val file = File(temporaryFolder, "gbk.txt")

            underTest.writeTextToPath(file.absolutePath, "你好", TextEncoding("GB18030"))

            assertThat(file.readBytes()).isEqualTo("你好".toByteArray(charset("GB18030")))
        }

    @Test
    fun `test that writeTextToPath writes a UTF-8 file with a byte order mark back with the same bytes`() =
        runTest {
            val utf8Bom = TextEncoding("UTF-8", 3)
            val original = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
                "Name,City\nJosé,Málaga".toByteArray(Charsets.UTF_8)
            val source = File(temporaryFolder, "excel.csv").apply { writeBytes(original) }
            val target = File(temporaryFolder, "saved.csv")

            val lines = underTest
                .readLinesFromPathInChunks(source.absolutePath, 500, utf8Bom)
                .toList()
                .flatten()
            underTest.writeTextToPath(target.absolutePath, lines.joinToString("\n"), utf8Bom)

            assertThat(target.readBytes()).isEqualTo(original)
        }

    private companion object {
        const val CONTENT_URI =
            "content://com.android.externalstorage.documents/document/primary%3ASync%2F.megaignore"
        const val STALE_CONTENT = "a considerably longer previous content"
        const val NEW_CONTENT = "-:*.tmp"
    }
}
