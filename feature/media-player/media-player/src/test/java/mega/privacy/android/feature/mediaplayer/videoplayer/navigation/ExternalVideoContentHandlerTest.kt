package mega.privacy.android.feature.mediaplayer.videoplayer.navigation

import android.net.Uri
import android.webkit.MimeTypeMap
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.transfers.GetFileNameFromStringUriUseCase
import mega.privacy.android.navigation.destination.ExternalVideoPlayerNavKey
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.MockedStatic
import org.mockito.Mockito
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalVideoContentHandlerTest {

    private val getFileNameFromStringUriUseCase = mock<GetFileNameFromStringUriUseCase>()
    private val mimeTypeMap = mock<MimeTypeMap>()
    private lateinit var mimeTypeMapStatic: MockedStatic<MimeTypeMap>

    private val underTest = ExternalVideoContentHandler(
        getFileNameFromStringUriUseCase = getFileNameFromStringUriUseCase,
    )

    @BeforeEach
    fun setUp() {
        reset(getFileNameFromStringUriUseCase, mimeTypeMap)
        mimeTypeMapStatic = Mockito.mockStatic(MimeTypeMap::class.java)
        mimeTypeMapStatic.`when`<MimeTypeMap> { MimeTypeMap.getSingleton() }.thenReturn(mimeTypeMap)
        whenever(mimeTypeMap.getMimeTypeFromExtension("mp4")).thenReturn("video/mp4")
        whenever(mimeTypeMap.getMimeTypeFromExtension("mov")).thenReturn("video/quicktime")
        whenever(mimeTypeMap.getExtensionFromMimeType("video/mp4")).thenReturn("mp4")
        whenever(mimeTypeMap.getExtensionFromMimeType("video/quicktime")).thenReturn("mov")
    }

    @AfterEach
    fun tearDown() {
        mimeTypeMapStatic.close()
    }

    private fun uri(
        scheme: String = "content",
        value: String = CONTENT_URI,
        lastPathSegment: String? = "42",
    ) = mock<Uri> {
        on { this.scheme }.thenReturn(scheme)
        on { toString() }.thenReturn(value)
        on { this.lastPathSegment }.thenReturn(lastPathSegment)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "video/mp4",
            "video/quicktime",
            "video/x-matroska",
            "video/webm",
            "video/3gpp",
            "video/avi",
            "video/x-msvideo",
        ]
    )
    fun `test that canHandle returns true when the MIME type is a registered video type`(
        mimeType: String,
    ) {
        assertThat(underTest.canHandle(mimeType)).isTrue()
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["video/mp2t", "video/x-flv", "image/jpeg", "application/pdf"])
    fun `test that canHandle returns false when the MIME type is not a registered video type`(
        mimeType: String,
    ) {
        assertThat(underTest.canHandle(mimeType)).isFalse()
    }

    @Test
    fun `test that navOptions removes an earlier video player and everything above it`() {
        val popUpTo = underTest.navOptions.popUpTo

        assertThat(popUpTo?.routeClass).isEqualTo(ExternalVideoPlayerNavKey::class)
        assertThat(popUpTo?.inclusive).isTrue()
        assertThat(popUpTo?.firstOccurrence).isTrue()
    }

    @Test
    fun `test that getNavKeys returns the player for the uri that the other app sent`() = runTest {
        whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn("clip.mp4")

        val result = underTest.getNavKeys(uri(), "video/mp4")

        assertThat(result).containsExactly(
            ExternalVideoPlayerNavKey(
                contentUri = CONTENT_URI,
                fileName = "clip.mp4",
                mimeType = "video/mp4",
            )
        )
    }

    @Test
    fun `test that getNavKeys adds the extension of the MIME type when the name has none`() =
        runTest {
            whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn("VID_001")

            val result = underTest.getNavKeys(uri(), "video/quicktime")

            assertThat((result?.single() as ExternalVideoPlayerNavKey).fileName)
                .isEqualTo("VID_001.mov")
        }

    @Test
    fun `test that getNavKeys keeps the name when it already has a video extension`() = runTest {
        whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn("clip.MOV")

        val result = underTest.getNavKeys(uri(), "video/mp4")

        assertThat((result?.single() as ExternalVideoPlayerNavKey).fileName).isEqualTo("clip.MOV")
    }

    @Test
    fun `test that getNavKeys uses the last path segment when the provider has no name`() =
        runTest {
            whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn(null)

            val result = underTest.getNavKeys(uri(lastPathSegment = "42"), "video/mp4")

            assertThat((result?.single() as ExternalVideoPlayerNavKey).fileName)
                .isEqualTo("42.mp4")
        }

    @Test
    fun `test that getNavKeys uses a default name when the uri has no name`() = runTest {
        whenever(getFileNameFromStringUriUseCase(CONTENT_URI)).thenReturn(null)

        val result = underTest.getNavKeys(uri(lastPathSegment = null), "video/mp4")

        assertThat((result?.single() as ExternalVideoPlayerNavKey).fileName)
            .isEqualTo("video.mp4")
    }

    @Test
    fun `test that getNavKeys returns null when the uri is not a content uri`() = runTest {
        val result = underTest.getNavKeys(
            uri(scheme = "file", value = "file:///sdcard/clip.mp4"),
            "video/mp4",
        )

        assertThat(result).isNull()
        verifyNoInteractions(getFileNameFromStringUriUseCase)
    }

    private companion object {
        const val CONTENT_URI = "content://com.example.files/document/42"
    }
}
