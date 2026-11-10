package mega.privacy.android.feature.texteditor.presentation.model

import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichDocumentState

/**
 * What the text editor shows for the current file beyond plain text, chosen from the file name
 * and the feature flags. The screen selects its content from the subtype, and the session of
 * the format writes its state into that subtype.
 */
sealed interface FormatState {

    /** Plain text: the chunked editor only. */
    data object Plain : FormatState

    /**
     * A Markdown file: a rendered preview in View mode, rich text or plain text editing in
     * Edit mode.
     *
     * @property isWysiwygEnabled the WYSIWYG editing flag; rich text editing also needs the
     *   document to fit in one edit chunk, see [TextEditorComposeUiState.isWysiwygCapable]
     * @property editMode the active Markdown editing mode
     * @property richDocument the rich editing state; non-null only while rich mode is active
     * @property linkDialog non-null while the insert/edit link dialog is showing
     */
    data class Markdown(
        val isWysiwygEnabled: Boolean,
        val editMode: MarkdownEditMode = MarkdownEditMode.RichText,
        val richDocument: RichDocumentState? = null,
        val linkDialog: MarkdownLinkDialogUiState? = null,
    ) : FormatState

    /**
     * A CSV file: a table in View mode, an editable table or plain text in Edit mode.
     *
     * @property document the table state; non-null once the first chunk is parsed
     * @property editMode how Edit mode shows the file
     * @property isTooLargeToEdit true when the parsed table has more cells than the table edits;
     *   Edit mode then shows the plain text whatever [editMode] is
     * @property search the search in the table
     */
    data class Csv(
        val document: CsvDocumentState? = null,
        val editMode: CsvEditMode = CsvEditMode.Table,
        val isTooLargeToEdit: Boolean = false,
        val search: CsvSearchUiState = CsvSearchUiState(),
    ) : FormatState
}
