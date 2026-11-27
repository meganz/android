package mega.privacy.android.feature.texteditor.presentation.format

import androidx.compose.foundation.text.input.TextFieldState
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.feature.texteditor.components.markdown.rich.MarkdownSourcePatcher
import mega.privacy.android.feature.texteditor.components.markdown.rich.MarkdownToRichDocumentConverter
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichDocumentToMarkdownConverter
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichTextBlockEditState
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.MarkdownEditMode
import mega.privacy.android.feature.texteditor.presentation.model.MarkdownLinkDialogUiState
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorComposeUiState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MarkdownFormatSessionTest {

    private val uiState = MutableStateFlow(TextEditorComposeUiState())
    private val chunk = TextFieldState()
    private lateinit var underTest: MarkdownFormatSession

    @BeforeEach
    fun setUp() {
        uiState.value = TextEditorComposeUiState(
            fileName = "notes.md",
            mode = TextEditorMode.Edit,
            formatState = FormatState.Markdown(isWysiwygEnabled = true),
        )
        chunk.edit { replace(0, length, SOURCE) }
        underTest = MarkdownFormatSession(
            state = uiState.formatStateHandle(),
            canEditRichText = { uiState.value.isWysiwygCapable },
            sourceChunk = { chunk },
            toModel = MarkdownToRichDocumentConverter(),
            patcher = MarkdownSourcePatcher(RichDocumentToMarkdownConverter()),
        )
    }

    private val markdown: FormatState.Markdown
        get() = uiState.value.formatState as FormatState.Markdown

    private fun appendToFirstBlock(text: String) {
        val block = markdown.richDocument?.blocks?.first() as RichTextBlockEditState
        block.text.textFieldState.edit { append(text) }
    }

    @Test
    fun `test that ensureRichDocumentState builds the document once`() {
        underTest.ensureRichDocumentState()
        val first = markdown.richDocument

        underTest.ensureRichDocumentState()

        assertThat(first).isNotNull()
        assertThat(markdown.richDocument).isSameInstanceAs(first)
    }

    @Test
    fun `test that hasChanges is false and flush keeps the text for an untouched document`() {
        underTest.ensureRichDocumentState()

        underTest.flush()

        assertThat(underTest.hasChanges()).isFalse()
        assertThat(chunk.text.toString()).isEqualTo(SOURCE)
    }

    @Test
    fun `test that flush writes the rich edits into the first chunk when a block changed`() {
        underTest.ensureRichDocumentState()
        appendToFirstBlock(" more")

        assertThat(underTest.hasChanges()).isTrue()
        underTest.flush()

        assertThat(chunk.text.toString()).isEqualTo("# Title more\n\nbody")
        assertThat(underTest.hasChanges()).isFalse()
    }

    @Test
    fun `test that flush rewrites only the edited block of a file in another dialect`() {
        chunk.edit { replace(0, length, OBSIDIAN_SOURCE) }
        underTest.ensureRichDocumentState()
        val blocks = markdown.richDocument!!.blocks
        val target = blocks[blocks.lastIndex] as RichTextBlockEditState
        target.text.textFieldState.edit { append(" and more") }

        underTest.flush()

        assertThat(chunk.text.toString())
            .isEqualTo(OBSIDIAN_SOURCE.replace("last line", "last line and more"))
    }

    @Test
    fun `test that setRichTextMode folds the edits into the text and drops the rich state when leaving rich text`() {
        underTest.ensureRichDocumentState()
        appendToFirstBlock("!")

        underTest.setRichTextMode(isRichText = false)

        assertThat(markdown.editMode).isEqualTo(MarkdownEditMode.Markdown)
        assertThat(markdown.richDocument).isNull()
        assertThat(chunk.text.toString()).isEqualTo("# Title!\n\nbody")
    }

    @Test
    fun `test that toggleEditMode switches between the two modes`() {
        underTest.toggleEditMode()
        assertThat(markdown.editMode).isEqualTo(MarkdownEditMode.Markdown)

        underTest.toggleEditMode()
        assertThat(markdown.editMode).isEqualTo(MarkdownEditMode.RichText)
    }

    @Test
    fun `test that onEditEnded drops the rich state`() {
        underTest.ensureRichDocumentState()

        underTest.onEditEnded()

        assertThat(markdown.richDocument).isNull()
        assertThat(underTest.hasChanges()).isFalse()
    }

    @Test
    fun `test that dismissLinkDialog clears the dialog`() {
        uiState.value = uiState.value.copy(
            formatState = markdown.copy(
                linkDialog = MarkdownLinkDialogUiState(text = "t", url = "u", isExistingLink = false),
            ),
        )

        underTest.dismissLinkDialog()

        assertThat(markdown.linkDialog).isNull()
    }

    private companion object {
        const val SOURCE = "# Title\n\nbody"

        /** Front matter, wiki links and non-default markers: none of it may be rewritten. */
        val OBSIDIAN_SOURCE = listOf(
            "---",
            "title: a note",
            "---",
            "",
            "Text with [[a wiki link]] and #tag.",
            "",
            "* one",
            "* two",
            "",
            "last line",
            "",
        ).joinToString("\n")
    }
}
