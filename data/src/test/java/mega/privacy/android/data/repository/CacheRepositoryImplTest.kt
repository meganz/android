package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.constant.CacheFolderConstant
import mega.privacy.android.data.gateway.CacheFolderGateway
import mega.privacy.android.data.gateway.CacheGateway
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CacheRepositoryImplTest {
    private val ioDispatcher = UnconfinedTestDispatcher()
    private val cacheFolderGateway: CacheFolderGateway = mock()
    private val cacheGateway: CacheGateway = mock()
    private val underTest = CacheRepositoryImpl(cacheFolderGateway, cacheGateway, ioDispatcher)

    @BeforeEach
    fun resetMocks() {
        reset(cacheFolderGateway, cacheGateway)
    }

    @Test
    fun `test that cache size is same as expected and actual`() = runTest {
        val expected = 1234L
        whenever(cacheFolderGateway.getCacheSize()).thenReturn(expected)
        val actual = underTest.getCacheSize()
        verify(cacheFolderGateway).getCacheSize()
        assertEquals(expected, actual)
    }

    @Test
    fun `test that gateway method is invoked when clear cache is invoked`() = runTest {
        underTest.clearCache()
        verify(cacheFolderGateway).clearCache()
    }

    @Test
    fun `test that path cache is cleared when clear cache is invoked`() = runTest {
        underTest.clearCache()
        verify(cacheGateway).clearPathCache()
    }

    @Test
    fun `test that cache file is same as expected and actual`() {
        val folderName = "folder"
        val fileName = "file"
        val expected = mock<File>()
        whenever(cacheFolderGateway.getCacheFile(folderName, fileName)).thenReturn(expected)
        val actual = underTest.getCacheFile(folderName, fileName)
        verify(cacheFolderGateway).getCacheFile(folderName, fileName)
        assertEquals(expected, actual)
    }

    @Test
    fun `test that getVoiceClipCacheFile returns the file in the voice clip folder`() {
        val fileName = "note_voice.m4a"
        val expected = File(CacheFolderConstant.VOICE_CLIP_FOLDER, fileName)
        whenever(
            cacheFolderGateway.getCacheFile(CacheFolderConstant.VOICE_CLIP_FOLDER, fileName)
        ).thenReturn(expected)

        assertThat(underTest.getVoiceClipCacheFile(fileName)).isEqualTo(expected)
    }

    @Test
    fun `test that getVoiceClipCacheFile returns null when the voice clip folder is not available`() {
        val fileName = "note_voice.m4a"
        whenever(
            cacheFolderGateway.getCacheFile(CacheFolderConstant.VOICE_CLIP_FOLDER, fileName)
        ).thenReturn(null)

        assertThat(underTest.getVoiceClipCacheFile(fileName)).isNull()
    }

    @Test
    fun `test that file preview path is same as expected and actual`() = runTest {
        val nodeHandle = 1234L
        val fileName = "file"
        val fileSize = 1024L
        val lastModifiedDate = 1_700_000_000L
        val expected = File("path")
        whenever(
            cacheFolderGateway.getPreviewFile(nodeHandle, fileName, fileSize, lastModifiedDate)
        ).thenReturn(expected)
        val actual = underTest.getPreviewFile(nodeHandle, fileName, fileSize, lastModifiedDate)
        verify(cacheFolderGateway).getPreviewFile(nodeHandle, fileName, fileSize, lastModifiedDate)
        assertEquals(expected, actual)
    }

    @Test
    fun `test that preview download path for node is same as expected and actual`() = runTest {
        val expected = "path"
        whenever(cacheFolderGateway.getPreviewDownloadPathForNode()).thenReturn(expected)
        val actual = underTest.getPreviewDownloadPathForNode()
        verify(cacheFolderGateway).getPreviewDownloadPathForNode()
        assertEquals(expected, actual)
    }

    @Test
    fun `test that preview download path for a node version is returned from gateway`() =
        runTest {
            val expected = "path/1234_1700000000/"
            whenever(cacheFolderGateway.getPreviewDownloadPathForNode(1234L, 1_700_000_000L))
                .thenReturn(expected)

            val actual = underTest.getPreviewDownloadPathForNode(1234L, 1_700_000_000L)

            assertEquals(expected, actual)
        }

    @Test
    fun `test that cache folder is returned from gateway`() = runTest {
        val expected = mock<File>()
        val folderName = "folderName"
        whenever(cacheFolderGateway.getCacheFolderAsync(folderName)) doReturn expected

        val actual = underTest.getCacheFolder((folderName))

        assertThat(actual).isEqualTo(expected)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that is returned from gateway`(expected: Boolean) = runTest {
        val file = mock<File>()
        whenever(cacheFolderGateway.isFileInCacheDirectory(file)) doReturn expected
        val actual = underTest.isFileInCacheDirectory(file)

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that correct name is returned for cache folder for uploads`() = runTest {
        val actual = underTest.getCacheFolderNameForTransfer(false)
        assertThat(actual).isEqualTo(CacheFolderConstant.TEMPORARY_FOLDER)
    }

    @Test
    fun `test that correct name is returned for cache folder for chat uploads`() = runTest {
        val actual = underTest.getCacheFolderNameForTransfer(true)
        assertThat(actual).isEqualTo(CacheFolderConstant.CHAT_TEMPORARY_FOLDER)
    }
}