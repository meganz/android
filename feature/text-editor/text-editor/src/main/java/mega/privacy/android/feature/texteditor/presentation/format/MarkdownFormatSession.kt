package mega.privacy.android.feature.texteditor.presentation.format

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import mega.privacy.android.feature.texteditor.components.markdown.MarkdownFormatAction
import mega.privacy.android.feature.texteditor.components.markdown.rich.MarkdownToRichDocumentConverter
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichDocumentState
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichDocumentToMarkdownConverter
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichSpanStyle
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichTextBlockEditState
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichTextBlockState
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.MarkdownEditMode
import mega.privacy.android.feature.texteditor.presentation.model.MarkdownLinkDialogUiState

/**
 * The Markdown rich text editor: the block model built from the source chunk, the formatting
 * toolbar actions, the link dialog and the Markdown / RichText mode switch. Everything the
 * screen shows is published through [state].
 *
 * @param canEditRichText whether rich text editing applies right now; the editor decides, because
 *   it also depends on the document fitting in one edit chunk
 * @param sourceChunk the edit-mode text field the rich document is built from and folded back
 *   into; rich mode is limited to single-chunk documents, so it is always chunk 0
 */
internal class MarkdownFormatSession(
    private val state: FormatStateHandle<FormatState.Markdown>,
    private val canEditRichText: () -> Boolean,
    private val sourceChunk: () -> TextFieldState,
    private val toModel: MarkdownToRichDocumentConverter,
    private val toMarkdown: RichDocumentToMarkdownConverter,
) : DocumentFormatSession {

    /** Canonical serialization captured when rich mode opened; dirty = export differs from it. */
    private var baselineMarkdown: String? = null

    private val richDocument: RichDocumentState?
        get() = state.current?.richDocument

    private val isRichTextMode: Boolean
        get() = canEditRichText() && state.current?.editMode == MarkdownEditMode.RichText

    /**
     * Applies a formatting-toolbar action to the rich editor's focused block.
     * [MarkdownFormatAction.Link] opens the link dialog instead of editing directly. The
     * toolbar only shows in rich text mode, so actions arriving outside it are dropped.
     */
    fun applyFormatAction(action: MarkdownFormatAction) {
        if (!isRichTextMode) return
        val rich = richDocument ?: return
        when (action) {
            MarkdownFormatAction.Bold -> toggleFocusedStyle(rich, RichSpanStyle.Bold)
            MarkdownFormatAction.Italic -> toggleFocusedStyle(rich, RichSpanStyle.Italic)
            MarkdownFormatAction.Underline -> toggleFocusedStyle(rich, RichSpanStyle.Underline)
            MarkdownFormatAction.Strikethrough ->
                toggleFocusedStyle(rich, RichSpanStyle.Strikethrough)

            MarkdownFormatAction.InlineCode -> toggleFocusedStyle(rich, RichSpanStyle.Code)

            MarkdownFormatAction.BulletList -> rich.toggleFocusedListItem(ordered = false)
            MarkdownFormatAction.OrderedList -> rich.toggleFocusedListItem(ordered = true)
            MarkdownFormatAction.TaskList -> rich.toggleFocusedTaskItem()
            MarkdownFormatAction.Quote -> rich.toggleFocusedQuote()
            MarkdownFormatAction.CodeBlock ->
                if (!rich.toggleSelectionCodeBlock()) rich.toggleFocusedCodeBlock()
            MarkdownFormatAction.Link -> requestLinkDialog(rich)
        }
    }

    fun toggleEditMode() {
        setEditMode(
            when (state.current?.editMode) {
                MarkdownEditMode.Markdown -> MarkdownEditMode.RichText
                MarkdownEditMode.RichText, null -> MarkdownEditMode.Markdown
            },
        )
    }

    /** Picks an edit mode directly, as the top bar's plain/rich menu does. */
    fun setRichTextMode(isRichText: Boolean) {
        setEditMode(if (isRichText) MarkdownEditMode.RichText else MarkdownEditMode.Markdown)
    }

    private fun setEditMode(mode: MarkdownEditMode) {
        if (state.current?.editMode == mode) return
        if (mode == MarkdownEditMode.Markdown) {
            // Leaving rich text: fold the rich edits back into the raw source.
            flush()
            onEditEnded()
        }
        state.update { it.copy(editMode = mode) }
    }

    /**
     * Builds the rich editing state from the raw source if it does not exist yet. Idempotent;
     * called from an effect when rich text mode composes (never from composition itself).
     * Cleared on mode switches and edit-session teardown.
     */
    fun ensureRichDocumentState() {
        if (richDocument != null) return
        val source = sourceChunk().text.toString()
        val document = toModel.convert(source)
        baselineMarkdown = toMarkdown.convert(document)
        state.update { it.copy(richDocument = RichDocumentState(document)) }
    }

    /**
     * Dirty is export-vs-export: an untouched document serializes back to the baseline, so
     * merely opening rich text mode never rewrites the user's file formatting.
     */
    override fun hasChanges(): Boolean {
        val rich = richDocument ?: return false
        return toMarkdown.convert(rich.toDocument()) != baselineMarkdown
    }

    /** Serializes rich edits into the raw source (chunk 0) only when something changed. */
    override fun flush() {
        val rich = richDocument ?: return
        if (!hasChanges()) return
        val serialized = toMarkdown.convert(rich.toDocument())
        sourceChunk().edit {
            replace(0, length, serialized)
        }
        baselineMarkdown = serialized
    }

    override fun onEditEnded() {
        state.update { it.copy(richDocument = null) }
        baselineMarkdown = null
    }

    override fun reset() = onEditEnded()

    /** Text style menu selection in rich text mode: null retypes the block back to body. */
    fun setTextStyle(level: Int?) {
        richDocument?.setFocusedHeading(level)
    }

    private fun toggleFocusedStyle(rich: RichDocumentState, style: RichSpanStyle) {
        // A cross-block selection collapses the field selection when it takes over, so
        // format actions target the document selection while one is active.
        if (rich.toggleStyleOverDocumentSelection(style)) return
        val target = rich.focusedInlineText ?: return
        rich.recordUndo()
        target.toggleStyle(style)
    }

    private fun requestLinkDialog(rich: RichDocumentState) {
        // A single-block document selection converts back into a field selection so the
        // dialog prefills and applies to the selected words; a multi-block one has no valid
        // link target. The selection's own block becomes the focused target — the drag can
        // have started in a different block, where focus still sits.
        rich.documentSelection?.let { selection ->
            if (selection.start.blockIndex != selection.end.blockIndex) return
            val index = selection.start.blockIndex
            val text = (rich.blocks.getOrNull(index) as? RichTextBlockEditState)?.text
                ?: return
            val range = rich.documentSelectionIn(index) ?: return
            rich.focusedIndex = index
            rich.focusedCell = null
            text.textFieldState.edit {
                this.selection = TextRange(range.min, range.max)
            }
            rich.documentSelection = null
        }
        val target = rich.focusedInlineText ?: return
        val selection = target.textFieldState.selection
        val existing = target.linkAt(selection)
        val text = target.textFieldState.text.toString()
        state.update {
            it.copy(
                linkDialog = MarkdownLinkDialogUiState(
                    text = existing?.let { span -> text.substring(span.start, span.end) }
                        ?: text.substring(selection.min, selection.max),
                    url = (existing?.style as? RichSpanStyle.Link)?.url.orEmpty(),
                    isExistingLink = existing != null,
                ),
            )
        }
    }

    /** The focused rich text (block or table cell) when the link dialog is confirmed. */
    private fun richTextForLink(): RichTextBlockState? {
        if (!isRichTextMode) return null
        return richDocument?.focusedInlineText
    }

    fun confirmLink(linkText: String, url: String) {
        richTextForLink()?.let { target ->
            richDocument?.recordUndo()
            target.applyLink(linkText, url)
        }
        dismissLinkDialog()
    }

    fun removeLink() {
        richTextForLink()?.let { target ->
            richDocument?.recordUndo()
            target.removeLink()
        }
        dismissLinkDialog()
    }

    fun dismissLinkDialog() {
        state.update { it.copy(linkDialog = null) }
    }
}
