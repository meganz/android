package mega.privacy.android.feature.pdfviewer.navigation

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.transfers.GetFileNameFromStringUriUseCase
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PdfExternalContentHandlerTest {

    private lateinit var underTest: PdfExternalContentHandler

    private val getFileNameFromStringUriUseCase = mock<GetFileNameFromStringUriUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = PdfExternalContentHandler(getFileNameFromStringUriUseCase)
    }

    @BeforeEach
    fun resetMocks() {
        reset(getFileNameFromStringUriUseCase)
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "application/pdf, true",
        "application/x-pdf, true",
        "image/png, false",
        "application/octet-stream, false",
    )
    fun `test that canHandle returns true only for PDF MIME types`(
        mimeType: String,
        expected: Boolean,
    ) {
        assertThat(underTest.canHandle(mimeType)).isEqualTo(expected)
    }

    @Test
    fun `test that getNavKeys returns a local PdfViewerNavKey for a content uri`() = runTest {
        val uriString = "content://com.android.providers.downloads.documents/document/1234"
        val uri = mockUri(scheme = "content", uriString = uriString, lastPathSegment = "1234")
        whenever(getFileNameFromStringUriUseCase(uriString)).thenReturn("report.pdf")

        val result = underTest.getNavKeys(uri, "application/pdf")

        assertThat(result).containsExactly(
            PdfViewerNavKey(
                contentUri = uriString,
                isLocalContent = true,
                isExternalFile = true,
                title = "report.pdf",
            )
        )
    }

    @Test
    fun `test that getNavKeys returns a remote PdfViewerNavKey for an https uri`() = runTest {
        val uriString = "https://www.w3.org/sample.pdf"
        val uri = mockUri(scheme = "https", uriString = uriString, lastPathSegment = "sample.pdf")

        val result = underTest.getNavKeys(uri, "application/pdf")

        assertThat(result).containsExactly(
            PdfViewerNavKey(
                contentUri = uriString,
                isLocalContent = false,
                isExternalFile = true,
                title = "sample.pdf",
            )
        )
    }

    @Test
    fun `test that getNavKeys adds the PDF extension to the title when the file name has none`() =
        runTest {
            val uriString = "content://com.example/document/1234"
            val uri = mockUri(scheme = "content", uriString = uriString, lastPathSegment = "1234")
            whenever(getFileNameFromStringUriUseCase(uriString)).thenReturn("report")

            val result = underTest.getNavKeys(uri, "application/pdf")

            assertThat((result.single() as PdfViewerNavKey).title).isEqualTo("report.pdf")
        }

    @Test
    fun `test that getNavKeys uses the last path segment as title when the file name is unknown`() =
        runTest {
            val uriString = "file:///storage/emulated/0/Download/manual.pdf"
            val uri = mockUri(scheme = "file", uriString = uriString, lastPathSegment = "manual.pdf")
            whenever(getFileNameFromStringUriUseCase(uriString)).thenReturn(null)

            val result = underTest.getNavKeys(uri, "application/pdf")

            assertThat((result.single() as PdfViewerNavKey).title).isEqualTo("manual.pdf")
        }

    private fun mockUri(scheme: String, uriString: String, lastPathSegment: String) = mock<Uri> {
        on { this.scheme } doReturn scheme
        on { toString() } doReturn uriString
        on { this.lastPathSegment } doReturn lastPathSegment
    }
}
