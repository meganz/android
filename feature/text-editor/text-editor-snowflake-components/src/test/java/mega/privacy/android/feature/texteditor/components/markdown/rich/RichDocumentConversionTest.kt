package mega.privacy.android.feature.texteditor.components.markdown.rich

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class RichDocumentConversionTest {

    private val toModel = MarkdownToRichDocumentConverter()
    private val toMarkdown = RichDocumentToMarkdownConverter()

    private fun roundTrip(markdown: String): String =
        toMarkdown.convert(toModel.convert(markdown))

    /** Model equality after a second pass — the core losslessness invariant. */
    private fun assertStable(markdown: String) {
        val first = toModel.convert(markdown)
        val serialized = toMarkdown.convert(first)
        val second = toModel.convert(serialized)
        assertThat(second).isEqualTo(first)
    }

    // ---- Markdown -> model ----

    @Test
    fun `test that convert maps inline formatting to spans over plain text`() {
        val document = toModel.convert("**b** *i* ~~s~~ `c` [t](u)")

        val paragraph = document.blocks.single() as RichBlock.Paragraph
        assertThat(paragraph.text.text).isEqualTo("b i s c t")
        assertThat(paragraph.text.spans).containsExactly(
            RichSpan(0, 1, RichSpanStyle.Bold),
            RichSpan(2, 3, RichSpanStyle.Italic),
            RichSpan(4, 5, RichSpanStyle.Strikethrough),
            RichSpan(6, 7, RichSpanStyle.Code),
            RichSpan(8, 9, RichSpanStyle.Link("u")),
        )
    }

    @Test
    fun `test that convert keeps YAML front matter as raw source`() {
        val document = toModel.convert("---\ntitle: a note\ntags: [x]\n---\n\nbody")

        assertThat(document.blocks.first())
            .isEqualTo(RichBlock.RawSource("---\ntitle: a note\ntags: [x]\n---"))
    }

    @Test
    fun `test that front matter round-trips byte-identically`() {
        val source = "---\ntitle: a note\ntags: [x]\n---\n\nbody"

        assertThat(roundTrip(source)).isEqualTo(source)
    }

    @Test
    fun `test that a thematic break is not read as front matter`() {
        val document = toModel.convert("---\n\nbody\n\n---")

        assertThat(document.blocks.first()).isEqualTo(RichBlock.ThematicBreak)
    }

    @Test
    fun `test that convert maps balanced underline tags to an underline span`() {
        val document = toModel.convert("a <u>under</u> b")

        val paragraph = document.blocks.single() as RichBlock.Paragraph
        assertThat(paragraph.text.text).isEqualTo("a under b")
        assertThat(paragraph.text.spans)
            .containsExactly(RichSpan(2, 7, RichSpanStyle.Underline))
    }

    @Test
    fun `test that underline round-trips through serialization`() {
        assertThat(roundTrip("a <u>under</u> b")).isEqualTo("a <u>under</u> b")
        assertThat(roundTrip("<u>**bold under**</u>")).isEqualTo("<u>**bold under**</u>")
    }

    @Test
    fun `test that an unbalanced underline tag falls back to raw source`() {
        val document = toModel.convert("a <u>under b")

        assertThat(document.blocks.single())
            .isEqualTo(RichBlock.RawSource("a <u>under b"))
    }

    @Test
    fun `test that other inline html still falls back to raw source`() {
        val document = toModel.convert("a <b>bold</b> b")

        assertThat(document.blocks.single())
            .isEqualTo(RichBlock.RawSource("a <b>bold</b> b"))
    }

    @Test
    fun `test that a literal typed angle bracket stays escaped and not an underline`() {
        val markdown = toMarkdown.convert(
            RichDocument(listOf(RichBlock.Paragraph(RichText("a <u> b")))),
        )

        assertThat(markdown).isEqualTo("a \\<u> b")
        val reparsed = toModel.convert(markdown)
        assertThat(reparsed.blocks.single())
            .isEqualTo(RichBlock.Paragraph(RichText("a <u> b")))
    }

    @Test
    fun `test that a span crossing an outer span boundary keeps its tail when serialized`() {
        val markdown = toMarkdown.convert(
            RichDocument(
                listOf(
                    RichBlock.Paragraph(
                        RichText(
                            "abcdefgh",
                            listOf(
                                RichSpan(0, 5, RichSpanStyle.Strikethrough),
                                RichSpan(3, 8, RichSpanStyle.Bold),
                            ),
                        ),
                    ),
                ),
            ),
        )

        assertThat(markdown).isEqualTo("~~abc**de**~~**fgh**")
        val reparsed = toModel.convert(markdown).blocks.single() as RichBlock.Paragraph
        assertThat(reparsed.text.text).isEqualTo("abcdefgh")
        assertThat(reparsed.text.spans).containsExactly(
            RichSpan(0, 5, RichSpanStyle.Strikethrough),
            RichSpan(3, 5, RichSpanStyle.Bold),
            RichSpan(5, 8, RichSpanStyle.Bold),
        )
    }

    @Test
    fun `test that cross boundary underline from a file round-trips without losing its tail`() {
        assertThat(roundTrip("**a<u>b** c</u>")).isEqualTo("**a<u>b</u>**<u> c</u>")
    }

    @Test
    fun `test that underline spans never open or close against a newline`() {
        val markdown = toMarkdown.convert(
            RichDocument(
                listOf(
                    RichBlock.Paragraph(
                        RichText(
                            "one" + "\n" + "two",
                            listOf(RichSpan(3, 7, RichSpanStyle.Underline)),
                        ),
                    ),
                ),
            ),
        )

        assertThat(markdown).isEqualTo("one\n<u>two</u>")
    }

    @Test
    fun `test that convert unescapes markdown specials into plain text`() {
        val document = toModel.convert("""2\*3 and \[brackets\]""")

        val paragraph = document.blocks.single() as RichBlock.Paragraph
        assertThat(paragraph.text.text).isEqualTo("2*3 and [brackets]")
        assertThat(paragraph.text.spans).isEmpty()
    }

    @Test
    fun `test that convert flattens nested lists into indented items`() {
        val document = toModel.convert("- a\n    - b\n- c")

        assertThat(document.blocks).containsExactly(
            RichBlock.ListItem(ordered = false, indent = 0, checked = null, RichText("a")),
            RichBlock.ListItem(ordered = false, indent = 1, checked = null, RichText("b")),
            RichBlock.ListItem(ordered = false, indent = 0, checked = null, RichText("c")),
        ).inOrder()
    }

    @Test
    fun `test that a list item with extra block content falls back to raw source whole`() {
        val markdown = "- item\n\n    second paragraph\n- plain"
        val document = toModel.convert(markdown)

        assertThat(document.blocks).hasSize(1)
        assertThat(document.blocks.single()).isInstanceOf(RichBlock.RawSource::class.java)
        assertThat(roundTrip(markdown)).isEqualTo(markdown)
        assertStable(markdown)
    }

    @Test
    fun `test that convert maps task boxes to checked state`() {
        val document = toModel.convert("- [ ] todo\n- [x] done")

        assertThat(document.blocks).containsExactly(
            RichBlock.ListItem(ordered = false, indent = 0, checked = false, RichText("todo")),
            RichBlock.ListItem(ordered = false, indent = 0, checked = true, RichText("done")),
        ).inOrder()
    }

    @Test
    fun `test that convert maps quotes with depth`() {
        val document = toModel.convert("> outer\n\n> > inner")

        assertThat(document.blocks).containsExactly(
            RichBlock.Quote(1, RichText("outer")),
            RichBlock.Quote(2, RichText("inner")),
        ).inOrder()
    }

    @Test
    fun `test that convert keeps tables as verbatim raw source`() {
        val table = "| a | b |\n|---|---|\n| 1 | 2 |"
        val document = toModel.convert("before\n\n$table\n\nafter")

        assertThat(document.blocks).containsExactly(
            RichBlock.Paragraph(RichText("before")),
            RichBlock.RawSource(table),
            RichBlock.Paragraph(RichText("after")),
        ).inOrder()
    }

    @Test
    fun `test that convert keeps paragraphs with images as raw source`() {
        val document = toModel.convert("![alt](image.png) caption")

        assertThat(document.blocks.single())
            .isEqualTo(RichBlock.RawSource("![alt](image.png) caption"))
    }

    @Test
    fun `test that convert maps code blocks with language`() {
        val document = toModel.convert("```kotlin\nval x = 1\n```")

        assertThat(document.blocks.single())
            .isEqualTo(RichBlock.CodeBlock("kotlin", "val x = 1"))
    }

    @Test
    fun `test that convert returns an empty document for blank input`() {
        assertThat(toModel.convert("")).isEqualTo(RichDocument.Empty)
        assertThat(toModel.convert("   \n  ")).isEqualTo(RichDocument.Empty)
    }

    // ---- Model -> Markdown ----

    @Test
    fun `test that convert serializes inline spans back to markdown`() {
        assertThat(roundTrip("**b** *i* ~~s~~ `c` [t](u)"))
            .isEqualTo("**b** *i* ~~s~~ `c` [t](u)")
    }

    @Test
    fun `test that convert serializes nested and equal-range spans`() {
        assertThat(roundTrip("**a *b* c**")).isEqualTo("**a *b* c**")
        assertStable("***x***")
    }

    @Test
    fun `test that convert escapes markdown specials in plain text`() {
        val document = RichDocument(
            listOf(RichBlock.Paragraph(RichText("2*3 [not a link] `tick`"))),
        )

        val markdown = toMarkdown.convert(document)

        assertThat(markdown).isEqualTo("""2*3 [not a link] \`tick\`""")
        val reparsed = toModel.convert(markdown).blocks.single() as RichBlock.Paragraph
        assertThat(reparsed.text.text).isEqualTo("2*3 [not a link] `tick`")
        assertThat(reparsed.text.spans).isEmpty()
    }

    @Test
    fun `test that convert leaves syntax of other Markdown dialects alone`() {
        listOf(
            "[[a wiki link]]",
            "![[an embed.png]]",
            "See [[Some Note|the alias]] here",
            "==a highlight==",
            "#a-tag and #another/tag",
            "%%a comment%%",
            "snake_case_name stays whole",
            "2*3 is not emphasis",
        ).forEach { line ->
            val document = RichDocument(listOf(RichBlock.Paragraph(RichText(line))))

            assertThat(toMarkdown.convert(document)).isEqualTo(line)
            assertStable(line)
        }
    }

    @Test
    fun `test that convert still escapes brackets when a link could form`() {
        val document = RichDocument(
            listOf(RichBlock.Paragraph(RichText("[a](b) is typed text"))),
        )

        val markdown = toMarkdown.convert(document)

        assertThat(markdown).isEqualTo("""\[a\](b) is typed text""")
        val reparsed = toModel.convert(markdown).blocks.single() as RichBlock.Paragraph
        assertThat(reparsed.text.text).isEqualTo("[a](b) is typed text")
        assertThat(reparsed.text.spans).isEmpty()
    }

    @Test
    fun `test that convert still escapes emphasis, a heading and a bullet`() {
        listOf(
            "*not* emphasis" to """\*not\* emphasis""",
            "_not_ emphasis" to """\_not\_ emphasis""",
            "# not a heading" to """\# not a heading""",
            "- not a list item" to """\- not a list item""",
            "1. not a list item" to """1\. not a list item""",
            "> not a quote" to """\> not a quote""",
        ).forEach { (text, expected) ->
            val document = RichDocument(listOf(RichBlock.Paragraph(RichText(text))))

            assertThat(toMarkdown.convert(document)).isEqualTo(expected)
            val reparsed = toModel.convert(toMarkdown.convert(document))
                .blocks.single() as RichBlock.Paragraph
            assertThat(reparsed.text.text).isEqualTo(text)
            assertThat(reparsed.text.spans).isEmpty()
        }
    }

    @Test
    fun `test that convert escapes block markers at line starts`() {
        val document = RichDocument(
            listOf(RichBlock.Paragraph(RichText("# not a heading"))),
        )

        val markdown = toMarkdown.convert(document)

        val reparsed = toModel.convert(markdown).blocks.single() as RichBlock.Paragraph
        assertThat(reparsed.text.text).isEqualTo("# not a heading")
    }

    @Test
    fun `test that convert numbers consecutive ordered items per indent level`() {
        val document = RichDocument(
            listOf(
                RichBlock.ListItem(ordered = true, indent = 0, checked = null, RichText("a")),
                RichBlock.ListItem(ordered = true, indent = 1, checked = null, RichText("b")),
                RichBlock.ListItem(ordered = true, indent = 1, checked = null, RichText("c")),
                RichBlock.ListItem(ordered = true, indent = 0, checked = null, RichText("d")),
            ),
        )

        assertThat(toMarkdown.convert(document))
            .isEqualTo("1. a\n    1. b\n    2. c\n2. d")
    }

    @Test
    fun `test that an ordered list start number survives the round trip`() {
        val document = toModel.convert("5. five\n6. six")

        val first = document.blocks[0] as RichBlock.ListItem
        val second = document.blocks[1] as RichBlock.ListItem
        assertThat(first.startNumber).isEqualTo(5)
        assertThat(second.startNumber).isNull()
        assertThat(toMarkdown.convert(document)).isEqualTo("5. five\n6. six")
        assertStable("5. five\n6. six")
    }

    @Test
    fun `test that a list starting at one carries no start number`() {
        val document = toModel.convert("1. one\n2. two")

        assertThat((document.blocks[0] as RichBlock.ListItem).startNumber).isNull()
    }

    @Test
    fun `test that a start number after other content survives the round trip`() {
        // CommonMark requires content between two ordered lists (a list can only interrupt a
        // paragraph when it starts at 1); this is the shape a real restarted list takes.
        val markdown = "1. a\n\ntext\n\n5. b"

        assertThat(roundTrip(markdown)).isEqualTo(markdown)
        assertStable(markdown)
    }

    @Test
    fun `test that a blank line between ordered items is one loose list, not a restart`() {
        // "5." here is cosmetic: CommonMark parses one loose list numbered from 1, so the
        // serializer's continued numbering matches what any renderer would show.
        val document = toModel.convert("1. a\n\n5. b")

        assertThat((document.blocks[1] as RichBlock.ListItem).startNumber).isNull()
        assertThat(toMarkdown.convert(document)).isEqualTo("1. a\n2. b")
        assertStable("1. a\n\n5. b")
    }

    @Test
    fun `test that convert emits code fences longer than any backtick run in the code`() {
        val document = RichDocument(
            listOf(RichBlock.CodeBlock(null, "a ``` b")),
        )

        assertThat(toMarkdown.convert(document)).isEqualTo("````\na ``` b\n````")
    }

    @Test
    fun `test that convert escapes angle brackets so plain text is not reparsed as html`() {
        assertStable("use the <tag> placeholder")
        val reparsed = toModel.convert(
            toMarkdown.convert(
                RichDocument(listOf(RichBlock.Paragraph(RichText("a <b> c")))),
            ),
        ).blocks.single() as RichBlock.Paragraph
        assertThat(reparsed.text.text).isEqualTo("a <b> c")
    }

    @Test
    fun `test that convert wraps link urls containing spaces or parens`() {
        val document = RichDocument(
            listOf(
                RichBlock.Paragraph(
                    RichText("t", listOf(RichSpan(0, 1, RichSpanStyle.Link("u r(l)")))),
                ),
            ),
        )

        val markdown = toMarkdown.convert(document)

        assertThat(markdown).isEqualTo("[t](<u r(l)>)")
        val reparsed = toModel.convert(markdown).blocks.single() as RichBlock.Paragraph
        assertThat(reparsed.text.spans.single().style).isEqualTo(RichSpanStyle.Link("u r(l)"))
    }

    @Test
    fun `test that consecutive same-depth quotes stay separate blocks across a round trip`() {
        val document = RichDocument(
            listOf(
                RichBlock.Quote(1, RichText("first")),
                RichBlock.Quote(1, RichText("second")),
            ),
        )

        val reparsed = toModel.convert(toMarkdown.convert(document))

        assertThat(reparsed).isEqualTo(document)
    }

    // ---- Round-trip stability ----

    @Test
    fun `test that conversion is stable for a representative document`() {
        assertStable(
            """
            # Trip notes

            Planning the **spring** trip with *flexible* dates and a [site](https://mega.io).

            - Book flights
            - [x] Reserve hotel
                - [ ] Compare *prices*

            1. First
            2. Second

            > Remember ~~nothing~~ everything.

            ```kotlin
            val budget = 1200
            ```

            ---

            | City | Nights |
            |------|--------|
            | Rome | 3 |
            """.trimIndent(),
        )
    }

    @Test
    fun `test that raw source blocks survive round trips byte-identical`() {
        val table = "| a | b |\n|---|---|\n| **1** | `2` |"
        val serialized = roundTrip("intro\n\n$table")

        assertThat(serialized).contains(table)
        assertStable("intro\n\n$table")
    }
}
