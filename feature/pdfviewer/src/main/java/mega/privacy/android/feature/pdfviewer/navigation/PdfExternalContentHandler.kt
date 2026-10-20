package mega.privacy.android.feature.pdfviewer.navigation

import android.net.Uri
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.domain.usecase.transfers.GetFileNameFromStringUriUseCase
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import javax.inject.Inject

/**
 * Opens a PDF that another app sends to MEGA in the PDF viewer.
 */
internal class PdfExternalContentHandler @Inject constructor(
    private val getFileNameFromStringUriUseCase: GetFileNameFromStringUriUseCase,
) : ExternalContentHandler {

    override fun canHandle(mimeType: String): Boolean = mimeType in PDF_MIME_TYPES

    override suspend fun getNavKeys(uri: Uri, mimeType: String): List<NavKey> {
        val title = (getFileNameFromStringUriUseCase(uri.toString()) ?: uri.lastPathSegment)
            ?.let { if (it.endsWith(PDF_EXTENSION)) it else "$it$PDF_EXTENSION" }
        return listOf(
            PdfViewerNavKey(
                contentUri = uri.toString(),
                isLocalContent = uri.scheme != "http" && uri.scheme != "https",
                isExternalFile = true,
                title = title,
            )
        )
    }

    private companion object {
        val PDF_MIME_TYPES = setOf("application/pdf", "application/x-pdf")
        const val PDF_EXTENSION = ".pdf"
    }
}
