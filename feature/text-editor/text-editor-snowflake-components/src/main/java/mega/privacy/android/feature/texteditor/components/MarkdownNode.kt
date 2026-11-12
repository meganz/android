package mega.privacy.android.feature.texteditor.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import mega.android.core.ui.tokens.theme.DSTokens
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.task.list.items.TaskListItemMarker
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

/**
 * Max characters rendered in a single [Text]. Long paragraphs / code lines are split into
 * multiple Texts so no single native text measurement (MeasuredText) blocks the main thread
 * (AND-23707). Mirrors the chunked editor's per-chunk char cap.
 */
internal const val MAX_TEXT_MEASURE_CHARS = 50_000

/**
 * Horizontal scroll positions for code blocks and tables, keyed by their source node and owned
 * above the per-block [androidx.compose.foundation.text.selection.SelectionContainer]. Clearing a
 * selection recreates those containers, which would otherwise scroll every code block back to its
 * start. Null (no provider) falls back to local state.
 *
 * Node-identity keys are deliberate: every parse yields fresh [Node] instances and the provider
 * scopes the map to one parsed document, so entries can never outlive their nodes. A plain map
 * rather than snapshot state is also deliberate — this is an idempotent getOrPut cache that no
 * composition observes, so mutating it during composition is safe and snapshot tracking would only
 * add invalidation overhead.
 */
internal val LocalMarkdownScrollStates =
    staticCompositionLocalOf<MutableMap<Node, ScrollState>?> { null }

@Composable
private fun rememberBlockScrollState(node: Node): ScrollState {
    val local = rememberScrollState()
    return LocalMarkdownScrollStates.current?.getOrPut(node) { local } ?: local
}

/** Resolved colors for Markdown rendering, mapped from design tokens. */
internal data class MarkdownColors(
    val text: Color,
    val link: Color,
    val codeText: Color,
    val codeBackground: Color,
    val codeBorder: Color,
    val divider: Color,
    val quoteBar: Color,
)

@Composable
internal fun rememberMarkdownColors(): MarkdownColors = MarkdownColors(
    text = DSTokens.colors.text.primary,
    link = DSTokens.colors.link.primary,
    codeText = DSTokens.colors.text.brand,
    codeBackground = DSTokens.colors.background.surface1,
    codeBorder = DSTokens.colors.border.strong,
    divider = DSTokens.colors.border.subtle,
    quoteBar = DSTokens.colors.border.strong,
)

/**
 * Vertical spacing for a block. Headings get more space above (to separate sections) and little
 * below (to hug their following text); other blocks get a comfortable bottom gap. Nested blocks
 * (inside list items / quotes) use a tighter, uniform gap.
 */
private fun blockSpacing(node: Node, nested: Boolean): Modifier {
    if (nested) {
        // The nested gap separates SIBLINGS inside a list item or quote; the LAST child adds
        // none, so a single-paragraph row measures exactly like the rich editor's flattened
        // row and switching View <-> Edit does not change list heights.
        return if (node.next != null) Modifier.padding(MarkdownBlockSpacing.nested) else Modifier
    }
    return when (node) {
        is Heading -> Modifier.padding(MarkdownBlockSpacing.heading(node.level))
        is ThematicBreak -> Modifier.padding(MarkdownBlockSpacing.thematicBreak)
        else -> Modifier.padding(MarkdownBlockSpacing.block)
    }
}

/** Renders a single Markdown block node. [nested] tightens spacing for list/quote children. */
@Composable
internal fun MarkdownBlock(
    node: Node,
    colors: MarkdownColors,
    modifier: Modifier = Modifier,
    nested: Boolean = false,
) {
    val m = modifier
        .fillMaxWidth()
        .then(blockSpacing(node, nested))
    when (node) {
        is Heading -> MarkdownInlineText(
            text = rememberInline(node, colors),
            style = markdownHeadingStyle(node.level),
            color = colors.text,
            colors = colors,
            modifier = m,
        )

        is Paragraph -> ChunkedText(
            text = rememberInline(node, colors),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
            colors = colors,
            modifier = m,
        )

        is BulletList -> MarkdownList(node, ordered = false, colors = colors, modifier = m)
        is OrderedList -> MarkdownList(node, ordered = true, colors = colors, modifier = m)
        is FencedCodeBlock -> CodeBlock(node, node.literal.trimEnd('\n'), colors, m)
        is IndentedCodeBlock -> CodeBlock(node, node.literal.trimEnd('\n'), colors, m)
        is BlockQuote -> BlockQuoteBlock(node, colors, m)
        is ThematicBreak -> HorizontalDivider(color = colors.divider, modifier = m)
        is TableBlock -> MarkdownTable(node, colors, m)
        else -> Unit
    }
}

/**
 * Heading text style per level (H1..H6). Single source of truth shared by the read-only
 * preview and the WYSIWYG editor styles so both modes always agree on the heading scale.
 */
@Composable
internal fun markdownHeadingStyle(level: Int): TextStyle {
    val t = MaterialTheme.typography
    val base = when (level) {
        1 -> t.headlineSmall
        2 -> t.titleLarge
        3 -> t.titleMedium
        4 -> t.titleSmall
        5 -> t.bodyLarge
        else -> t.bodyMedium
    }
    return base.copy(fontWeight = FontWeight.Bold)
}

/**
 * Inline Markdown span styles. Single source of truth shared by the read-only preview
 * ([appendInline]) and the rich editor's span visuals
 * ([mega.privacy.android.feature.texteditor.components.markdown.rich.rememberRichSpanVisualStyles]).
 */
internal object MarkdownInlineStyles {
    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    val italic = SpanStyle(fontStyle = FontStyle.Italic)
    val strikethrough = SpanStyle(textDecoration = TextDecoration.LineThrough)
    val underline = SpanStyle(textDecoration = TextDecoration.Underline)

    // Overlapping decorations REPLACE each other when spans merge; intersections are
    // repainted with this combined style so both lines render.
    val underlineStrikethrough = SpanStyle(
        textDecoration = TextDecoration.combine(
            listOf(TextDecoration.Underline, TextDecoration.LineThrough),
        ),
    )

    // No background: the chip's fill, border and corners are painted behind the text by
    // drawInlineCodeChips, which needs the run to stay transparent.
    fun code(colors: MarkdownColors): SpanStyle = SpanStyle(
        fontFamily = FontFamily.Monospace,
        color = colors.codeText,
    )

    fun link(colors: MarkdownColors): SpanStyle = SpanStyle(
        color = colors.link,
        textDecoration = TextDecoration.Underline,
    )
}

@Composable
private fun MarkdownList(
    list: Node,
    ordered: Boolean,
    colors: MarkdownColors,
    modifier: Modifier = Modifier,
) {
    val start = (list as? OrderedList)?.markerStartNumber ?: 1
    Column(modifier = modifier.fillMaxWidth()) {
        var item = list.firstChild
        var index = start
        while (item != null) {
            // Held in a val because the content lambda below can run after this loop has
            // advanced: a paused precomposition resumes it on a later frame, and a captured
            // var would by then point at the next item or at null.
            val listItem = item
            if (listItem is ListItem) {
                // A task item carries a TaskListItemMarker child; render it as a checkbox —
                // disabled, because toggling from the read-only preview must not edit the file.
                val taskMarker = listItem.firstChildOfType<TaskListItemMarker>()
                MarkdownListItemFrame(
                    marker = when {
                        taskMarker != null -> MarkdownListMarker.TaskCheckbox(
                            checked = taskMarker.isChecked,
                            enabled = false,
                        )

                        ordered -> MarkdownListMarker.Number(index)
                        else -> MarkdownListMarker.Bullet
                    },
                    colors = colors,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        var child = listItem.firstChild
                        while (child != null) {
                            if (child !is TaskListItemMarker) {
                                MarkdownBlock(child, colors, nested = true)
                            }
                            child = child.next
                        }
                    }
                }
                index++
            }
            item = listItem.next
        }
    }
}

private inline fun <reified T : Node> Node.firstChildOfType(): T? {
    var child = firstChild
    while (child != null) {
        if (child is T) return child
        child = child.next
    }
    return null
}

@Composable
private fun CodeBlock(
    node: Node,
    code: String,
    colors: MarkdownColors,
    modifier: Modifier = Modifier,
) {
    val codeStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
    MarkdownCodeFrame(
        colors = colors,
        modifier = modifier,
        scrollState = rememberBlockScrollState(node),
    ) {
        // Split very long code into multiple Texts so a single line can't ANR text measurement.
        var start = 0
        while (start < code.length || start == 0) {
            val end = (start + MAX_TEXT_MEASURE_CHARS).coerceAtMost(code.length)
            Text(text = code.substring(start, end), style = codeStyle, color = colors.text)
            if (end >= code.length) break
            start = end
        }
    }
}

/**
 * Renders [text] as a single [MarkdownInlineText], or splits it into multiple stacked ones when
 * it exceeds [MAX_TEXT_MEASURE_CHARS] so no one native measurement blocks the main thread.
 * [subSequence] preserves inline styling within each chunk.
 */
@Composable
private fun ChunkedText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    colors: MarkdownColors,
    modifier: Modifier = Modifier,
) {
    if (text.length <= MAX_TEXT_MEASURE_CHARS) {
        MarkdownInlineText(text, style, color, colors, modifier)
        return
    }
    Column(modifier = modifier) {
        var start = 0
        while (start < text.length) {
            val end = (start + MAX_TEXT_MEASURE_CHARS).coerceAtMost(text.length)
            // Each chunk lays out on its own, so the chips are drawn per chunk against its
            // rebased offsets.
            MarkdownInlineText(text.subSequence(start, end), style, color, colors)
            start = end
        }
    }
}

/**
 * A [Text] that paints the inline-code chips behind its content. Capturing the layout result
 * here is safe because it is read ONLY from the draw lambda: that invalidates drawing, never
 * layout, so there is no measure loop.
 */
@Composable
private fun MarkdownInlineText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    colors: MarkdownColors,
    modifier: Modifier = Modifier,
) {
    val codeStyle = MarkdownInlineStyles.code(colors)
    val codeRanges = remember(text, codeStyle) { text.inlineCodeRanges(codeStyle) }
    if (codeRanges.isEmpty()) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        style = style,
        color = color,
        onTextLayout = { layout = it },
        modifier = modifier.drawBehind {
            layout?.let {
                drawInlineCodeChips(it, codeRanges, colors.codeBackground, colors.codeBorder)
            }
        },
    )
}

@Composable
private fun BlockQuoteBlock(
    quote: Node,
    colors: MarkdownColors,
    modifier: Modifier = Modifier,
) {
    MarkdownQuoteFrame(depth = 1, colors = colors, modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            var child = quote.firstChild
            while (child != null) {
                MarkdownBlock(child, colors, nested = true)
                child = child.next
            }
        }
    }
}

/** Fixed per-column width; the whole table scrolls horizontally so wide tables aren't squeezed. */
private val TableCellWidth = 140.dp

@Composable
private fun MarkdownTable(
    table: Node,
    colors: MarkdownColors,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .horizontalScroll(rememberBlockScrollState(table))
            .border(1.dp, colors.divider, RoundedCornerShape(4.dp)),
    ) {
        var section = table.firstChild
        while (section != null) {
            when (section) {
                is TableHead, is TableBody -> {
                    var row = section.firstChild
                    while (row != null) {
                        if (row is TableRow) {
                            TableRowView(row, header = section is TableHead, colors = colors)
                            HorizontalDivider(color = colors.divider)
                        }
                        row = row.next
                    }
                }
            }
            section = section.next
        }
    }
}

@Composable
private fun TableRowView(
    row: TableRow,
    header: Boolean,
    colors: MarkdownColors,
) {
    Row {
        var cell = row.firstChild
        while (cell != null) {
            if (cell is TableCell) {
                MarkdownInlineText(
                    text = rememberInline(cell, colors),
                    style = MaterialTheme.typography.bodyMedium.let {
                        if (header) it.copy(fontWeight = FontWeight.Bold) else it
                    },
                    color = colors.text,
                    colors = colors,
                    modifier = Modifier
                        .width(TableCellWidth)
                        .padding(8.dp),
                )
            }
            cell = cell.next
        }
    }
}

// ---- Inline rendering ----

@Composable
internal fun rememberInline(parent: Node, colors: MarkdownColors): AnnotatedString =
    remember(parent, colors) {
        buildAnnotatedString { appendInlineChildren(parent, colors) }
            .combineOverlappingDecorations()
    }

/**
 * Repaints every underline/strikethrough overlap with the combined decoration: merged span
 * styles keep only the last [SpanStyle.textDecoration], so the intersection segments must be
 * re-added (last wins) for both lines to show.
 */
internal fun AnnotatedString.combineOverlappingDecorations(): AnnotatedString {
    val underlines = spanStyles.filter { it.item.textDecoration == TextDecoration.Underline }
    if (underlines.isEmpty()) return this
    val strikes = spanStyles.filter { it.item.textDecoration == TextDecoration.LineThrough }
    if (strikes.isEmpty()) return this
    val builder = AnnotatedString.Builder(this)
    var added = false
    underlines.forEach { underline ->
        strikes.forEach { strike ->
            val start = maxOf(underline.start, strike.start)
            val end = minOf(underline.end, strike.end)
            if (start < end) {
                builder.addStyle(MarkdownInlineStyles.underlineStrikethrough, start, end)
                added = true
            }
        }
    }
    return if (added) builder.toAnnotatedString() else this
}

private fun AnnotatedString.Builder.appendInlineChildren(parent: Node, colors: MarkdownColors) {
    var child = parent.firstChild
    while (child != null) {
        appendInline(child, colors)
        child = child.next
    }
}

private fun AnnotatedString.Builder.appendInline(node: Node, colors: MarkdownColors) {
    when (node) {
        is CmText -> append(node.literal)
        is StrongEmphasis -> withStyle(MarkdownInlineStyles.bold) {
            appendInlineChildren(node, colors)
        }

        is Emphasis -> withStyle(MarkdownInlineStyles.italic) {
            appendInlineChildren(node, colors)
        }

        is Strikethrough -> withStyle(MarkdownInlineStyles.strikethrough) {
            appendInlineChildren(node, colors)
        }

        is Code -> withStyle(MarkdownInlineStyles.code(colors)) { append(node.literal) }

        is Link -> withLink(
            LinkAnnotation.Url(
                url = node.destination,
                styles = TextLinkStyles(MarkdownInlineStyles.link(colors)),
            ),
        ) { appendInlineChildren(node, colors) }

        is Image -> appendInlineChildren(node, colors) // v1: render alt text only, no remote load
        // Underline tags arrive as SIBLING nodes, not parents, so the style is pushed and
        // popped manually; runCatching keeps a stray close tag from popping an empty stack.
        is HtmlInline -> when (node.literal.trim().lowercase()) {
            "<u>" -> pushStyle(MarkdownInlineStyles.underline)
            "</u>" -> runCatching { pop() }
            else -> Unit
        }

        // Soft breaks render as real line breaks (not the web-style space join): matches the
        // raw source, the rich editor, and Obsidian-style apps, so View <-> Edit never reflows.
        is SoftLineBreak, is HardLineBreak -> append("\n")
        else -> appendInlineChildren(node, colors)
    }
}
