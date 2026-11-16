package mega.privacy.android.feature.pdfviewer.presentation.model

/**
 * The text selection actions of the PDF viewer, in one value so that the screen signature stays
 * short. Positions are in PDF points of the page; page indexes are 0-based.
 */
internal data class PdfTextSelectionCallbacks(
    val onTextLongPress: (pageIndex: Int, pdfX: Float, pdfY: Float) -> Unit = { _, _, _ -> },
    val onSelectionHandleMoved: (
        handle: SelectionHandle,
        anchor: SelectionDragAnchor?,
        pageIndex: Int,
        pdfX: Float,
        pdfY: Float,
    ) -> Unit = { _, _, _, _, _ -> },
    val onSelectionCleared: () -> Unit = {},
    val onCopyRequested: () -> Unit = {},
    val onSelectAllRequested: () -> Unit = {},
    val onCopyTextEventConsumed: () -> Unit = {},
    val onTextCopied: () -> Unit = {},
    val onCopyTextFailedEventConsumed: () -> Unit = {},
)
