package mega.privacy.android.feature.texteditor.components.markdown.rich

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * The write-back contract: a save rewrites the constructs the user edited and nothing else, so
 * a Markdown file keeps the spelling its author gave it, including syntax the editor does not
 * model. [Corpus] is written in the dialects the editor must not normalize.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MarkdownSourcePatcherTest {

    private val toModel = MarkdownToRichDocumentConverter()
    private val underTest = MarkdownSourcePatcher(RichDocumentToMarkdownConverter())

    @Test
    fun `test that an untouched document is written back byte-identically`() {
        assertThat(patch(Corpus) { }).isEqualTo(Corpus)
    }

    @Test
    fun `test that an edit elsewhere leaves every spelling of every construct alone`() {
        listOf(
            "* one\n* two",
            "+ one\n+ two",
            "A setext heading\n================",
            "___",
            "3. three\n4. four",
            "- a\n  - b",
            "_italic_ and __bold__",
            "~~~js\nconst a = 1;\n~~~",
            "    indented\n    code",
            "line one  \nline two",
            "[[a wiki link]] and ==a highlight==",
            "> [!note] A callout\n> body",
            "| a | b |\n| --- | --- |\n| 1 | 2 |",
        ).forEach { sample ->
            val source = "$sample\n\ntail\n"

            val written = patch(source) { blocks ->
                blocks[blocks.lastIndex] = RichBlock.Paragraph(RichText("tail edited"))
            }

            assertThat(written).isEqualTo("$sample\n\ntail edited\n")
        }
    }

    @Test
    fun `test that editing one paragraph leaves every other byte alone`() {
        val edited = patch(Corpus) { blocks ->
            val index = blocks.indexOfFirst { it.textOrNull()?.contains("wiki link") == true }
            blocks[index] = RichBlock.Paragraph(RichText("Edited text with [[a wiki link]]."))
        }

        assertThat(edited).isEqualTo(
            Corpus.replace(
                "Some text with [[a wiki link]] and #tag, kept as typed.",
                "Edited text with [[a wiki link]].",
            ),
        )
    }

    @Test
    fun `test that editing a list item keeps the markers of the whole list`() {
        val edited = patch(Corpus) { blocks ->
            val index = blocks.indexOfFirst { it.textOrNull() == "two" }
            blocks[index] = (blocks[index] as RichBlock.ListItem).copy(text = RichText("second"))
        }

        assertThat(edited).isEqualTo(Corpus.replace("* two", "* second"))
    }

    @Test
    fun `test that edits far apart leave the blocks between them alone`() {
        val edited = patch(Corpus) { blocks ->
            val first = blocks.indexOfFirst { it.textOrNull() == "A heading" }
            blocks[first] = (blocks[first] as RichBlock.Heading).copy(text = RichText("Changed"))
            val last = blocks.indexOfFirst { it.textOrNull() == "last line" }
            blocks[last] = RichBlock.Paragraph(RichText("last line edited"))
        }

        assertThat(edited).isEqualTo(
            Corpus.replace("# A heading", "# Changed")
                .replace("last line", "last line edited"),
        )
    }

    @Test
    fun `test that an inserted paragraph keeps the blocks around it`() {
        val edited = patch(Corpus) { blocks ->
            val index = blocks.indexOfFirst { it.textOrNull() == "last line" }
            blocks.add(index, RichBlock.Paragraph(RichText("inserted")))
        }

        assertThat(edited).isEqualTo(Corpus.replace("last line", "inserted\n\nlast line"))
    }

    @Test
    fun `test that a paragraph inserted at the start keeps the block after it`() {
        val edited = patch(Corpus) { blocks ->
            blocks.add(0, RichBlock.Paragraph(RichText("inserted")))
        }

        assertThat(edited).isEqualTo("inserted\n\n" + Corpus)
    }

    @Test
    fun `test that an inserted paragraph is separated from a block one newline away`() {
        val source = "# A heading\nbody\n"

        val edited = patch(source) { blocks ->
            blocks.add(1, RichBlock.Paragraph(RichText("inserted")))
        }

        assertThat(edited).isEqualTo("# A heading\n\ninserted\n\nbody\n")
        assertThat(toModel.convert(edited).blocks).hasSize(3)
    }

    @Test
    fun `test that deleting the first block leaves no blank line at the start`() {
        val source = "first\n\nsecond\n"

        val edited = patch(source) { blocks -> blocks.removeAt(0) }

        assertThat(edited).isEqualTo("second\n")
    }

    @Test
    fun `test that a blank document is written back unchanged`() {
        val origin = toModel.convertWithSource("\n")

        assertThat(underTest.patch(origin.document, origin)).isEqualTo("\n")
    }

    @Test
    fun `test that an appended paragraph keeps the trailing newline`() {
        val edited = patch(Corpus) { blocks ->
            blocks.add(RichBlock.Paragraph(RichText("appended")))
        }

        assertThat(edited).isEqualTo(Corpus.replace("last line\n", "last line\n\nappended\n"))
    }

    @Test
    fun `test that a deleted paragraph takes its blank line with it`() {
        val edited = patch(Corpus) { blocks ->
            blocks.removeAt(blocks.indexOfFirst { it.textOrNull() == "last line" })
        }

        assertThat(edited).isEqualTo(Corpus.replace("\n\nlast line", ""))
    }

    @Test
    fun `test that a document typed into an empty file is serialized whole`() {
        val document = RichDocument(listOf(RichBlock.Paragraph(RichText("only"))))

        val written = underTest.patch(document, RichSourcedDocument("", RichDocument.Empty))

        assertThat(written).isEqualTo("only")
    }

    private fun patch(source: String, edit: (MutableList<RichBlock>) -> Unit): String {
        val origin = toModel.convertWithSource(source)
        val blocks = origin.document.blocks.toMutableList()
        edit(blocks)
        return underTest.patch(RichDocument(blocks), origin)
    }

    private fun RichBlock.textOrNull(): String? = when (this) {
        is RichBlock.Paragraph -> text.text
        is RichBlock.Heading -> text.text
        is RichBlock.ListItem -> text.text
        is RichBlock.Quote -> text.text
        else -> null
    }

    private companion object {
        /** Front matter, non-default markers, odd spacing and foreign syntax in one file. */
        val Corpus = listOf(
            "---",
            "title: a note",
            "tags: [notes, markdown]",
            "---",
            "",
            "# A heading",
            "",
            "Some text with [[a wiki link]] and #tag, kept as typed.",
            "",
            "",
            "* one",
            "* two",
            "  * nested",
            "",
            "Setext heading",
            "==============",
            "",
            "~~~js",
            "const a = 1;",
            "~~~",
            "",
            "last line",
            "",
        ).joinToString("\n")
    }
}
