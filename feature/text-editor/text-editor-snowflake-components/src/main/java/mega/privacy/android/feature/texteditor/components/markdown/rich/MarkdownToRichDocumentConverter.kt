package mega.privacy.android.feature.texteditor.components.markdown.rich

import mega.privacy.android.feature.texteditor.components.markdown.frontMatterLength
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text as CmText
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser
import javax.inject.Inject

/**
 * Converts Markdown source into the rich editor's [RichDocument]. Supported constructs become
 * typed blocks with plain text + spans; anything the editor does not model — tables, HTML,
 * reference definitions, and any block containing images or inline HTML — becomes a
 * [RichBlock.RawSource] carrying its verbatim source slice, so it survives save byte-identical.
 */
class MarkdownToRichDocumentConverter @Inject constructor() {

    private val parser: Parser = Parser.builder()
        .extensions(
            listOf(
                TablesExtension.create(),
                StrikethroughExtension.create(),
                TaskListItemsExtension.create(),
            ),
        )
        .includeSourceSpans(IncludeSourceSpans.BLOCKS)
        .build()

    fun convert(markdown: String): RichDocument = convertWithSource(markdown).document

    /**
     * Converts [markdown] and records which source each top-level construct came from, so the
     * editor can write back only the constructs the user changed.
     */
    fun convertWithSource(markdown: String): RichSourcedDocument {
        if (markdown.isBlank()) return RichSourcedDocument(markdown, RichDocument.Empty)
        val frontMatter = frontMatterLength(markdown)
        val body = markdown.substring(frontMatter)
        val document = parser.parse(body)
        val blocks = mutableListOf<RichBlock>()
        val groups = mutableListOf<RichSourceGroup>()
        if (frontMatter > 0) {
            blocks += RichBlock.RawSource(markdown.substring(0, frontMatter))
            groups += RichSourceGroup(blocks.toList(), start = 0, end = frontMatter)
        }
        var node = document.firstChild
        while (node != null) {
            val from = blocks.size
            convertBlock(node, body, quoteDepth = 0, listIndent = 0, out = blocks)
            val span = node.sourceRange()
            if (blocks.size > from && span != null) {
                groups += RichSourceGroup(
                    blocks = blocks.subList(from, blocks.size).toList(),
                    start = frontMatter + span.first,
                    end = frontMatter + span.second,
                )
            }
            node = node.next
        }
        return RichSourcedDocument(
            source = markdown,
            document = if (blocks.isEmpty()) RichDocument.Empty else RichDocument(blocks),
            groups = groups,
        )
    }

    /** First to last source offset of a parsed block, or null when it records no span. */
    private fun Node.sourceRange(): Pair<Int, Int>? {
        val first = sourceSpans.firstOrNull() ?: return null
        val last = sourceSpans.last()
        return first.inputIndex to last.inputIndex + last.length
    }

    private fun convertBlock(
        node: Node,
        source: String,
        quoteDepth: Int,
        listIndent: Int,
        out: MutableList<RichBlock>,
    ) {
        when (node) {
            is Heading -> out += convertSupportedOrRaw(node, source) {
                RichBlock.Heading(node.level, inlineText(node))
            }

            is Paragraph -> out += convertSupportedOrRaw(node, source) {
                if (quoteDepth > 0) {
                    RichBlock.Quote(quoteDepth, inlineText(node))
                } else {
                    RichBlock.Paragraph(inlineText(node))
                }
            }

            is BulletList -> convertList(node, source, ordered = false, quoteDepth, listIndent, out)
            is OrderedList -> convertList(node, source, ordered = true, quoteDepth, listIndent, out)

            is BlockQuote -> {
                // Only paragraph / nested-quote children are modeled; a quote containing
                // anything else (lists, code...) falls back whole to raw source.
                var probe = node.firstChild
                while (probe != null) {
                    if (probe !is Paragraph && probe !is BlockQuote) {
                        out += rawSource(node, source)
                        return
                    }
                    probe = probe.next
                }
                var child = node.firstChild
                while (child != null) {
                    convertBlock(child, source, quoteDepth + 1, listIndent, out)
                    child = child.next
                }
            }

            is FencedCodeBlock -> out += RichBlock.CodeBlock(
                language = node.info?.takeWhile { !it.isWhitespace() }?.ifBlank { null },
                code = node.literal.orEmpty().trimEnd('\n'),
            )

            is IndentedCodeBlock -> out += RichBlock.CodeBlock(
                language = null,
                code = node.literal.orEmpty().trimEnd('\n'),
            )

            is ThematicBreak -> out += RichBlock.ThematicBreak

            else -> out += rawSource(node, source)
        }
    }

    private fun convertList(
        list: Node,
        source: String,
        ordered: Boolean,
        quoteDepth: Int,
        listIndent: Int,
        out: MutableList<RichBlock>,
    ) {
        // An item carrying block content the flat model cannot indent (a second paragraph,
        // code, a quote...) makes the WHOLE list raw source: rendered through the preview
        // components (parity) and re-emitted verbatim (fidelity), instead of flattening the
        // extra content to top level without its indentation.
        if (hasUnsupportedItemContent(list)) {
            out += rawSource(list, source)
            return
        }
        // Only a run starting away from 1 needs its start recorded (on its first item).
        var startNumber = (list as? OrderedList)?.markerStartNumber?.takeIf { it != 1 }
        var item = list.firstChild
        while (item != null) {
            if (item is ListItem) {
                var checked: Boolean? = null
                var itemText = RichText.Empty
                var textTaken = false
                val remaining = mutableListOf<Node>()
                var child = item.firstChild
                while (child != null) {
                    when {
                        child is TaskListItemMarker -> checked =
                            (child as TaskListItemMarker).isChecked

                        child is Paragraph && !textTaken -> {
                            if (hasUnsupportedInline(child)) {
                                out += rawSource(list, source)
                                return
                            }
                            itemText = inlineText(child)
                            textTaken = true
                        }

                        else -> remaining += child
                    }
                    child = child.next
                }
                out += RichBlock.ListItem(ordered, listIndent, checked, itemText, startNumber)
                startNumber = null
                remaining.forEach { extra ->
                    when (extra) {
                        is BulletList ->
                            convertList(extra, source, false, quoteDepth, listIndent + 1, out)

                        is OrderedList ->
                            convertList(extra, source, true, quoteDepth, listIndent + 1, out)

                        else -> convertBlock(extra, source, quoteDepth, listIndent, out)
                    }
                }
            }
            item = item.next
        }
    }

    /** True when any item (recursively) holds block content beyond its text and sublists. */
    /**
     * Parses [source] as a single GFM table with inline-only cells, for in-place table
     * editing. Null when it is not exactly one table, or a cell holds content the inline
     * model cannot represent (image, HTML) — those stay verbatim raw source.
     */
    fun parseTable(source: String): RichBlock.Table? {
        val document = parser.parse(source)
        val table = document.firstChild as? TableBlock ?: return null
        if (table.next != null || hasUnsupportedInline(table)) return null
        val headerCells = mutableListOf<RichText>()
        val alignments = mutableListOf<RichTableAlignment?>()
        val rows = mutableListOf<List<RichText>>()
        var section = table.firstChild
        while (section != null) {
            var row = section.firstChild
            while (row != null) {
                if (row is TableRow) {
                    val cells = mutableListOf<RichText>()
                    var cell = row.firstChild
                    while (cell != null) {
                        if (cell is TableCell) {
                            cells += inlineText(cell)
                            if (headerCells.isEmpty()) {
                                alignments += when (cell.alignment) {
                                    TableCell.Alignment.LEFT -> RichTableAlignment.Left
                                    TableCell.Alignment.CENTER -> RichTableAlignment.Center
                                    TableCell.Alignment.RIGHT -> RichTableAlignment.Right
                                    else -> null
                                }
                            }
                        }
                        cell = cell.next
                    }
                    if (headerCells.isEmpty()) {
                        headerCells += cells
                    } else {
                        rows += List(headerCells.size) { cells.getOrElse(it) { RichText("") } }
                    }
                }
                row = row.next
            }
            section = section.next
        }
        if (headerCells.isEmpty()) return null
        return RichBlock.Table(alignments, headerCells, rows)
    }

    private fun hasUnsupportedItemContent(list: Node): Boolean {
        var item = list.firstChild
        while (item != null) {
            if (item is ListItem) {
                var textTaken = false
                var child = item.firstChild
                while (child != null) {
                    when {
                        child is TaskListItemMarker -> Unit
                        child is Paragraph && !textTaken -> textTaken = true
                        child is BulletList || child is OrderedList ->
                            if (hasUnsupportedItemContent(child)) return true

                        else -> return true
                    }
                    child = child.next
                }
            }
            item = item.next
        }
        return false
    }

    private inline fun convertSupportedOrRaw(
        node: Node,
        source: String,
        supported: () -> RichBlock,
    ): RichBlock = if (hasUnsupportedInline(node)) rawSource(node, source) else supported()

    /**
     * Images and inline HTML have no inline model, so the whole block falls back to raw
     * source — except balanced `<u>`/`</u>` pairs, which map to [RichSpanStyle.Underline].
     */
    private fun hasUnsupportedInline(parent: Node): Boolean {
        var underlineDepth = 0
        fun walk(node: Node): Boolean {
            var child = node.firstChild
            while (child != null) {
                when {
                    child is Image -> return true
                    child is HtmlInline -> when (child.literal.trim().lowercase()) {
                        UNDERLINE_OPEN -> underlineDepth++
                        UNDERLINE_CLOSE -> if (--underlineDepth < 0) return true
                        else -> return true
                    }

                    else -> if (walk(child)) return true
                }
                child = child.next
            }
            return false
        }
        return walk(parent) || underlineDepth != 0
    }

    private fun rawSource(node: Node, source: String): RichBlock.RawSource {
        val spans = node.sourceSpans
        if (spans.isEmpty()) return RichBlock.RawSource("")
        val last = spans.last()
        return RichBlock.RawSource(
            source.substring(
                spans.first().inputIndex,
                last.inputIndex + last.length
            )
        )
    }

    private fun inlineText(parent: Node): RichText {
        val builder = StringBuilder()
        val spans = mutableListOf<RichSpan>()
        val underlineStarts = ArrayDeque<Int>()

        fun walk(node: Node) {
            when (node) {
                is CmText -> builder.append(node.literal)

                is Code -> appendStyled(builder, spans, RichSpanStyle.Code) {
                    builder.append(node.literal)
                }

                is SoftLineBreak, is HardLineBreak -> builder.append('\n')

                is HtmlInline -> when (node.literal.trim().lowercase()) {
                    UNDERLINE_OPEN -> underlineStarts.addLast(builder.length)
                    UNDERLINE_CLOSE -> underlineStarts.removeLastOrNull()?.let { start ->
                        if (start < builder.length) {
                            spans += RichSpan(start, builder.length, RichSpanStyle.Underline)
                        }
                    }

                    else -> Unit
                }

                else -> {
                    val walkChildren = {
                        var child = node.firstChild
                        while (child != null) {
                            walk(child)
                            child = child.next
                        }
                    }
                    when (val style = spanStyleOf(node)) {
                        null -> walkChildren()
                        else -> appendStyled(builder, spans, style) { walkChildren() }
                    }
                }
            }
        }

        var child = parent.firstChild
        while (child != null) {
            walk(child)
            child = child.next
        }
        return RichText(builder.toString(), spans)
    }

    /** The span style an inline container node maps to, or null for transparent containers. */
    private fun spanStyleOf(node: Node): RichSpanStyle? = when (node) {
        is StrongEmphasis -> RichSpanStyle.Bold
        is Emphasis -> RichSpanStyle.Italic
        is Strikethrough -> RichSpanStyle.Strikethrough
        is Link -> RichSpanStyle.Link(node.destination.orEmpty())
        else -> null
    }

    private inline fun appendStyled(
        builder: StringBuilder,
        spans: MutableList<RichSpan>,
        style: RichSpanStyle,
        content: () -> Unit,
    ) {
        val start = builder.length
        content()
        if (builder.length > start) spans += RichSpan(start, builder.length, style)
    }
}

private const val UNDERLINE_OPEN = "<u>"
private const val UNDERLINE_CLOSE = "</u>"
