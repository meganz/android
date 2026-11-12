package mega.privacy.android.app.appstate.incoming

import android.content.Intent
import android.net.Uri
import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.GetExternalContentMimeTypeUseCase
import mega.privacy.android.domain.usecase.file.IsUriInAppPrivateStorageUseCase
import mega.privacy.android.domain.usecase.link.GetDecodedUrlRegexPatternTypeUseCase
import mega.privacy.android.navigation.ACTION_PENDING_DEEP_LINK
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler
import mega.privacy.android.navigation.contract.navOptions
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.MockedStatic
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncomingRequestRouterTest {

    private lateinit var underTest: IncomingRequestRouter

    private val firstHandler = mock<ExternalContentHandler>()
    private val secondHandler = mock<ExternalContentHandler>()
    private val getDecodedUrlRegexPatternTypeUseCase = mock<GetDecodedUrlRegexPatternTypeUseCase>()
    private val getExternalContentMimeTypeUseCase = mock<GetExternalContentMimeTypeUseCase>()
    private val isUriInAppPrivateStorageUseCase = mock<IsUriInAppPrivateStorageUseCase>()

    private lateinit var uriStatic: MockedStatic<Uri>

    private val contentUriString = "content://com.android.providers.downloads.documents/document/1234"
    private val contentUri = mock<Uri> {
        on { scheme } doReturn "content"
        on { toString() } doReturn contentUriString
    }

    @BeforeAll
    fun setUp() {
        uriStatic = mockStatic(Uri::class.java)
        underTest = IncomingRequestRouter(
            externalContentHandlers = listOf(firstHandler, secondHandler),
            getDecodedUrlRegexPatternTypeUseCase = getDecodedUrlRegexPatternTypeUseCase,
            getExternalContentMimeTypeUseCase = getExternalContentMimeTypeUseCase,
            isUriInAppPrivateStorageUseCase = isUriInAppPrivateStorageUseCase,
        )
    }

    @AfterAll
    fun tearDown() {
        uriStatic.close()
    }

    @BeforeEach
    fun resetMocks() = runTest {
        reset(
            firstHandler,
            secondHandler,
            getDecodedUrlRegexPatternTypeUseCase,
            getExternalContentMimeTypeUseCase,
            isUriInAppPrivateStorageUseCase,
        )
        uriStatic.`when`<Uri> { Uri.parse(contentUriString) }.thenReturn(contentUri)
        whenever(isUriInAppPrivateStorageUseCase(UriPath(contentUriString))).thenReturn(false)
    }

    @Test
    fun `test that fromIntent returns MegaLink when action is ACTION_DEEP_LINKS`() {
        val url = "https://mega.nz/file/abc#key"
        val intent = mockIntent(MegaActivity.ACTION_DEEP_LINKS, httpsUri(url))

        assertThat(underTest.fromIntent(intent)).isEqualTo(IncomingRequest.MegaLink(url))
    }

    @Test
    fun `test that fromIntent returns null when action is ACTION_VIEW without data`() {
        val intent = mockIntent(Intent.ACTION_VIEW, data = null)

        assertThat(underTest.fromIntent(intent)).isNull()
    }

    @Test
    fun `test that fromIntent returns MegaLink when pending intent has a whitelisted https uri and no type`() {
        val url = "https://help.mega.io/some-article"
        whenever(getDecodedUrlRegexPatternTypeUseCase(url))
            .thenReturn(RegexPatternType.WHITELISTED_URL)
        val intent = mockIntent(ACTION_PENDING_DEEP_LINK, httpsUri(url))

        assertThat(underTest.fromIntent(intent)).isEqualTo(IncomingRequest.MegaLink(url))
    }

    @Test
    fun `test that fromIntent returns null when action is not an incoming request action`() {
        val intent = mockIntent(Intent.ACTION_SEND, contentUri, type = "application/pdf")

        assertThat(underTest.fromIntent(intent)).isNull()
    }

    @Test
    fun `test that fromIntent returns MegaLink when pending intent has an https uri and no type`() {
        val url = "https://mega.nz/chat/abc#key"
        whenever(getDecodedUrlRegexPatternTypeUseCase(url)).thenReturn(RegexPatternType.CHAT_LINK)
        val intent = mockIntent(ACTION_PENDING_DEEP_LINK, httpsUri(url))

        assertThat(underTest.fromIntent(intent)).isEqualTo(IncomingRequest.MegaLink(url))
    }

    @Test
    fun `test that fromIntent returns ExternalContent when pending intent has a type`() {
        val intent = mockIntent(ACTION_PENDING_DEEP_LINK, contentUri, type = "application/pdf")

        assertThat(underTest.fromIntent(intent))
            .isEqualTo(IncomingRequest.ExternalContent(contentUriString, "application/pdf"))
    }

    @Test
    fun `test that fromIntent returns ExternalContent when pending intent has a content uri and no type`() {
        val intent = mockIntent(ACTION_PENDING_DEEP_LINK, contentUri)

        assertThat(underTest.fromIntent(intent))
            .isEqualTo(IncomingRequest.ExternalContent(contentUriString, null))
    }

    @Test
    fun `test that fromIntent returns ExternalContent when action is ACTION_VIEW with a content uri`() {
        val intent = mockIntent(Intent.ACTION_VIEW, contentUri, type = "application/pdf")

        assertThat(underTest.fromIntent(intent))
            .isEqualTo(IncomingRequest.ExternalContent(contentUriString, "application/pdf"))
        verify(getDecodedUrlRegexPatternTypeUseCase, never()).invoke(any())
    }

    @Test
    fun `test that fromIntent returns MegaLink when action is ACTION_VIEW with a MEGA link`() {
        val url = "https://mega.nz/file/abc#key"
        whenever(getDecodedUrlRegexPatternTypeUseCase(url)).thenReturn(RegexPatternType.FILE_LINK)
        val intent = mockIntent(Intent.ACTION_VIEW, httpsUri(url))

        assertThat(underTest.fromIntent(intent)).isEqualTo(IncomingRequest.MegaLink(url))
    }

    @Test
    fun `test that fromIntent returns ExternalContent when action is ACTION_VIEW with a non MEGA https uri`() {
        val url = "https://www.w3.org/sample.pdf"
        whenever(getDecodedUrlRegexPatternTypeUseCase(url)).thenReturn(RegexPatternType.RESTRICTED)
        val intent = mockIntent(Intent.ACTION_VIEW, httpsUri(url))

        assertThat(underTest.fromIntent(intent))
            .isEqualTo(IncomingRequest.ExternalContent(url, null))
    }

    @Test
    fun `test that resolve returns MegaLink when request is a MEGA link`() = runTest {
        val url = "https://mega.nz/file/abc#key"

        assertThat(underTest.resolve(IncomingRequest.MegaLink(url)))
            .isEqualTo(IncomingRequestResult.MegaLink(url))
    }

    @Test
    fun `test that resolve rejects content that resolves into app private storage`() = runTest {
        whenever(isUriInAppPrivateStorageUseCase(UriPath(contentUriString))).thenReturn(true)

        val result = underTest.resolve(IncomingRequest.ExternalContent(contentUriString, "application/pdf"))

        assertThat(result).isEqualTo(IncomingRequestResult.Rejected(RejectReason.PrivateStorage))
        verify(firstHandler, never()).canHandle(any())
    }

    @Test
    fun `test that resolve rejects content when the MIME type is unknown`() = runTest {
        whenever(getExternalContentMimeTypeUseCase(UriPath(contentUriString), null)).thenReturn(null)

        val result = underTest.resolve(IncomingRequest.ExternalContent(contentUriString, null))

        assertThat(result).isEqualTo(IncomingRequestResult.Rejected(RejectReason.UnsupportedType))
    }

    @Test
    fun `test that resolve rejects content when no handler can show the MIME type`() = runTest {
        stubMimeType("image/png")

        val result = underTest.resolve(IncomingRequest.ExternalContent(contentUriString, "image/png"))

        assertThat(result).isEqualTo(IncomingRequestResult.Rejected(RejectReason.UnsupportedType))
    }

    @Test
    fun `test that resolve returns the nav keys of the first handler that can open the content`() =
        runTest {
            val navKeys = listOf(mock<NavKey>())
            stubMimeType("application/pdf")
            whenever(firstHandler.canHandle("application/pdf")).thenReturn(true)
            whenever(firstHandler.getNavKeys(contentUri, "application/pdf")).thenReturn(null)
            whenever(secondHandler.canHandle("application/pdf")).thenReturn(true)
            whenever(secondHandler.getNavKeys(contentUri, "application/pdf")).thenReturn(navKeys)

            val result = underTest.resolve(
                IncomingRequest.ExternalContent(contentUriString, "application/pdf")
            )

            assertThat(result).isEqualTo(IncomingRequestResult.ExternalContent(navKeys))
        }

    @Test
    fun `test that resolve returns the nav options of the handler that opens the content`() =
        runTest {
            val navKeys = listOf(mock<NavKey>())
            val navOptions = navOptions { launchSingleTop = true }
            stubMimeType("application/pdf")
            whenever(firstHandler.canHandle("application/pdf")).thenReturn(true)
            whenever(firstHandler.getNavKeys(contentUri, "application/pdf")).thenReturn(navKeys)
            whenever(firstHandler.navOptions).thenReturn(navOptions)

            val result = underTest.resolve(
                IncomingRequest.ExternalContent(contentUriString, "application/pdf")
            )

            assertThat(result)
                .isEqualTo(IncomingRequestResult.ExternalContent(navKeys, navOptions))
        }

    @Test
    fun `test that resolve uses the resolved MIME type when the declared MIME type is generic`() =
        runTest {
            val navKeys = listOf(mock<NavKey>())
            whenever(
                getExternalContentMimeTypeUseCase(UriPath(contentUriString), "application/octet-stream")
            ).thenReturn("application/pdf")
            whenever(firstHandler.canHandle("application/pdf")).thenReturn(true)
            whenever(firstHandler.getNavKeys(contentUri, "application/pdf")).thenReturn(navKeys)

            val result = underTest.resolve(
                IncomingRequest.ExternalContent(contentUriString, "application/octet-stream")
            )

            assertThat(result).isEqualTo(IncomingRequestResult.ExternalContent(navKeys))
        }

    @Test
    fun `test that resolve rejects content when the provider denies access`() = runTest {
        whenever(getExternalContentMimeTypeUseCase(UriPath(contentUriString), null))
            .thenThrow(SecurityException("Permission denial"))

        val result = underTest.resolve(IncomingRequest.ExternalContent(contentUriString, null))

        assertThat(result).isEqualTo(IncomingRequestResult.Rejected(RejectReason.AccessDenied))
    }

    @Test
    fun `test that pending remote PDF remains external content without a declared type`() {
        val url = "https://example.com/report.pdf"
        whenever(getDecodedUrlRegexPatternTypeUseCase(url)).thenReturn(RegexPatternType.RESTRICTED)

        assertThat(underTest.fromIntent(mockIntent(ACTION_PENDING_DEEP_LINK, httpsUri(url))))
            .isEqualTo(IncomingRequest.ExternalContent(url, null))
    }

    @Test
    fun `test that unsupported schemes are rejected before accessing content`() = runTest {
        val url = "android.resource://mega.privacy.android.app/raw/private"
        val uri = mock<Uri> { on { scheme } doReturn "android.resource" }
        uriStatic.`when`<Uri> { Uri.parse(url) }.thenReturn(uri)

        assertThat(underTest.resolve(IncomingRequest.ExternalContent(url, "application/pdf")))
            .isEqualTo(IncomingRequestResult.Rejected(RejectReason.InvalidUri))
        verify(isUriInAppPrivateStorageUseCase, never()).invoke(any())
    }

    @Test
    fun `test that resolve rejects content when the provider fails with another exception`() =
        runTest {
            whenever(getExternalContentMimeTypeUseCase(UriPath(contentUriString), null))
                .thenThrow(IllegalArgumentException("Unknown URI"))

            val result = underTest.resolve(IncomingRequest.ExternalContent(contentUriString, null))

            assertThat(result)
                .isEqualTo(IncomingRequestResult.Rejected(RejectReason.UnsupportedType))
        }

    private suspend fun stubMimeType(mimeType: String) {
        whenever(getExternalContentMimeTypeUseCase(UriPath(contentUriString), mimeType))
            .thenReturn(mimeType)
    }

    private fun httpsUri(url: String) = mock<Uri> {
        on { scheme } doReturn "https"
        on { toString() } doReturn url
    }

    private fun mockIntent(action: String, data: Uri?, type: String? = null) = mock<Intent> {
        on { this.action } doReturn action
        on { this.data } doReturn data
        on { this.type } doReturn type
    }
}
