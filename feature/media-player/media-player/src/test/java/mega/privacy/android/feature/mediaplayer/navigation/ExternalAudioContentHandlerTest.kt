package mega.privacy.android.feature.mediaplayer.navigation

import android.net.Uri
import android.webkit.MimeTypeMap
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.CopyExternalContentToCacheUseCase
import mega.privacy.android.domain.usecase.transfers.GetFileNameFromStringUriUseCase
import mega.privacy.android.navigation.destination.ExternalAudioPlayerNavKey
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.MockedStatic
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import java.io.IOException

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalAudioContentHandlerTest {

    private val getFileNameFromStringUriUseCase = mock<GetFileNameFromStringUriUseCase>()
    private val copyExternalContentToCacheUseCase = mock<CopyExternalContentToCacheUseCase>()
    private val mimeTypeMap = mock<MimeTypeMap>()
    private lateinit var mimeTypeMapStatic: MockedStatic<MimeTypeMap>

    private val underTest = ExternalAudioContentHandler(
        getFileNameFromStringUriUseCase = getFileNameFromStringUriUseCase,
        copyExternalContentToCacheUseCase = copyExternalContentToCacheUseCase,
    )

    @BeforeEach
    fun setUp() {
        reset(getFileNameFromStringUriUseCase, copyExternalContentToCacheUseCase, mimeTypeMap)
        mimeTypeMapStatic = Mockito.mockStatic(MimeTypeMap::class.java)
        mimeTypeMapStatic.`when`<MimeTypeMap> { MimeTypeMap.getSingleton() }.thenReturn(mimeTypeMap)
        whenever(mimeTypeMap.getMimeTypeFromExtension("mp3")).thenReturn("audio/mpeg")
        whenever(mimeTypeMap.getMimeTypeFromExtension("txt")).thenReturn("text/plain")
    }

    @AfterEach
    fun tearDown() {
        mimeTypeMapStatic.close()
    }

    private fun uri(
        scheme: String = "content",
        lastPathSegment: String? = "42",
    ) = mock<Uri> {
        on { this.scheme }.thenReturn(scheme)
        on { toString() }.thenReturn(CONTENT_URI)
        on { this.lastPathSegment }.thenReturn(lastPathSegment)
    }

    private suspend fun stubCopy(fileName: String) {
        whenever(copyExternalContentToCacheUseCase(UriPath(CONTENT_URI), fileName))
            .thenReturn(File("$COPY_FOLDER/$fileName"))
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "audio/mpeg",
            "audio/mp3",
            "audio/mpeg3",
            "audio/mpg",
            "audio/x-mp3",
            "audio/x-mpeg",
            "audio/x-mpeg-3",
            "audio/x-mpg",
        ]
    )
    fun `test that canHandle returns true when the MIME type is an MP3 type`(mimeType: String) {
        assertThat(underTest.canHandle(mimeType)).isTrue()
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["audio/flac", "audio/aac", "audio/ogg", "audio/wav", "video/mp4"])
    fun `test that canHandle returns false when the MIME type is not an MP3 type`(
        mimeType: String,
    ) {
        assertThat(underTest.canHandle(mimeType)).isFalse()
    }

    @Test
    fun `test that navOptions removes an earlier audio player and everything above it`() {
        val popUpTo = underTest.navOptions.popUpTo

        assertThat(popUpTo?.routeClass).isEqualTo(ExternalAudioPlayerNavKey::class)
        assertThat(popUpTo?.inclusive).isTrue()
        assertThat(popUpTo?.firstOccurrence).isTrue()
    }

    @Test
    fun `test that getNavKeys returns the player of the copy when the copy succeeds`() = runTest {
        whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn("song.mp3")
        stubCopy("song.mp3")

        val navKeys = underTest.getNavKeys(uri(), "audio/mpeg")

        assertThat(navKeys).containsExactly(
            ExternalAudioPlayerNavKey(
                localFilePath = "$COPY_FOLDER/song.mp3",
                fileName = "song.mp3",
                mimeType = "audio/mpeg",
            )
        )
    }

    @Test
    fun `test that getNavKeys adds the mp3 extension when the name has no audio extension`() =
        runTest {
            whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn("notes.txt")
            stubCopy("notes.txt.mp3")

            underTest.getNavKeys(uri(), "audio/x-mpeg")

            verify(copyExternalContentToCacheUseCase)(UriPath(CONTENT_URI), "notes.txt.mp3")
        }

    @Test
    fun `test that getNavKeys names the file from the uri when the provider gives no name`() =
        runTest {
            whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn(null)
            stubCopy("42.mp3")

            underTest.getNavKeys(uri(lastPathSegment = "42"), "audio/mpeg")

            verify(copyExternalContentToCacheUseCase)(UriPath(CONTENT_URI), "42.mp3")
        }

    @Test
    fun `test that getNavKeys returns null when the copy fails`() = runTest {
        whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn("song.mp3")
        whenever(copyExternalContentToCacheUseCase(any(), any())).thenAnswer {
            throw IOException("read failed")
        }

        assertThat(underTest.getNavKeys(uri(), "audio/mpeg")).isNull()
    }

    @Test
    fun `test that getNavKeys returns null when no copy is created`() = runTest {
        whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn("song.mp3")
        whenever(copyExternalContentToCacheUseCase(any(), any())).thenReturn(null)

        assertThat(underTest.getNavKeys(uri(), "audio/mpeg")).isNull()
    }

    @Test
    fun `test that getNavKeys returns null when the uri is not a content uri`() = runTest {
        assertThat(underTest.getNavKeys(uri(scheme = "file"), "audio/mpeg")).isNull()
        verifyNoInteractions(copyExternalContentToCacheUseCase)
    }

    private companion object {
        const val CONTENT_URI = "content://com.example.provider/audio/42"
        const val COPY_FOLDER = "/cache/external_content/abc"
    }
}
