package mega.privacy.android.feature.pdfviewer.presentation.model

/**
 * The end of the selection that a handle drag does not hold, as the drag started. The drag keeps
 * the caret at its outer side still: before [position] when it [isStart], else after it.
 */
internal data class SelectionDragAnchor(val position: PdfTextPosition, val isStart: Boolean)
