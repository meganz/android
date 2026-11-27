package mega.privacy.android.feature.texteditor.components.markdown.rich

import mega.privacy.android.feature.texteditor.components.markdown.rich.RichDocumentToMarkdownConverter.Companion.SpanOrder
import javax.inject.Inject


/**
 * Serializes a [RichDocument] back to Markdown. Plain text is escaped so it survives a re-parse
 * unchanged (CommonMark backslash escapes for inline specials, plus line-leading block markers);
 * [RichBlock.RawSource] blocks are emitted verbatim — together with the converter's raw-source
 * fallback this keeps unsupported constructs byte-identical across load -> save.
 */
class RichDocumentToMarkdownConverter @Inject constructor() {

    /** Re-parses the output to check that the lighter escaping did not change the meaning. */
    private val verifier by lazy { MarkdownToRichDocumentConverter() }

    /**
     * Serializes [document], escaping only the characters that would otherwise be read back as
     * markup. Text that does need the heavier escaping, such as `[a](b)` typed as plain words,
     * is caught by re-parsing both forms and comparing them.
     */
    fun convert(document: RichDocument): String = convert(document, MarkdownStyle.Default)

    /**
     * Serializes [document] in [style], the spelling the source it came from used. A style that
     * does not survive a re-parse, such as a nested item indented less than its marker is wide,
     * falls back to the default spelling.
     */
    internal fun convert(document: RichDocument, style: MarkdownStyle): String {
        val styled = renderVerified(document, style)
        if (style == MarkdownStyle.Default) return styled
        val default = renderVerified(document, MarkdownStyle.Default)
        return if (verifier.convert(styled) == verifier.convert(default)) styled else default
    }

    private fun renderVerified(document: RichDocument, style: MarkdownStyle): String {
        val minimal = render(document, EscapeMode.Minimal, style)
        val full = render(document, EscapeMode.Full, style)
        if (minimal == full) return minimal
        return if (verifier.convert(minimal) == verifier.convert(full)) minimal else full
    }

    private fun render(document: RichDocument, mode: EscapeMode, style: MarkdownStyle): String {
        val parts = StringBuilder()
        var previous: RichBlock? = null
        var orderedCounters = mutableMapOf<Int, Int>()
        document.blocks.forEach { block ->
            val before = previous
            if (before != null) {
                parts.append(separatorBetween(before, block))
            }
            if (block !is RichBlock.ListItem || before !is RichBlock.ListItem) {
                orderedCounters = mutableMapOf()
            }
            parts.append(serializeBlock(block, orderedCounters, mode, style))
            previous = block
        }
        return parts.toString()
    }

    // Quotes deliberately separate with a blank line like other blocks: a single newline
    // lazy-continues the next quote into the previous paragraph on re-parse, merging blocks.
    private fun separatorBetween(previous: RichBlock, next: RichBlock): String = when {
        previous is RichBlock.ListItem && next is RichBlock.ListItem -> "\n"
        else -> "\n\n"
    }

    private fun serializeBlock(
        block: RichBlock,
        orderedCounters: MutableMap<Int, Int>,
        mode: EscapeMode,
        style: MarkdownStyle,
    ): String =
        when (block) {
            is RichBlock.Paragraph -> serializeInline(block.text, escapeLineStarts = true, mode, style)

            is RichBlock.Heading -> {
                val text = serializeInline(singleLine(block.text), escapeLineStarts = false, mode, style)
                val underline = setextUnderline(block.level, style)
                if (underline != null) text + "\n" + underline.repeat(text.length.coerceAtLeast(1))
                else "#".repeat(block.level.coerceIn(1, 6)) + " " + text
            }

            is RichBlock.ListItem -> {
                val indent = " ".repeat(style.indentWidth * block.indent.coerceAtLeast(0))
                // Deeper indents reset when a shallower item appears; same-level items count up.
                orderedCounters.keys.filter { it > block.indent }.forEach(orderedCounters::remove)
                val marker = if (block.ordered) {
                    // A run head's start number seeds the count. It is deliberately ignored
                    // mid-run (a live counter wins): CommonMark cannot express a restart in
                    // adjacent items anyway — a list not starting at 1 needs other content
                    // before it, which is exactly when the counter has been reset.
                    val runStart = block.startNumber?.minus(1)
                    val number = (orderedCounters[block.indent] ?: runStart ?: 0) + 1
                    orderedCounters[block.indent] = number
                    "$number${style.orderedDelimiter} "
                } else {
                    orderedCounters.remove(block.indent)
                    "${style.bullet} "
                }
                val task = when (block.checked) {
                    null -> ""
                    true -> "[x] "
                    false -> "[ ] "
                }
                indent + marker + task +
                        serializeInline(singleLine(block.text), escapeLineStarts = false, mode, style)
            }

            is RichBlock.Quote -> {
                val prefix = "> ".repeat(block.depth.coerceAtLeast(1))
                serializeInline(block.text, escapeLineStarts = false, mode, style)
                    .split('\n')
                    .joinToString("\n") { prefix + it }
            }

            is RichBlock.CodeBlock -> {
                val fence = style.fence.toString()
                    .repeat(maxOf(3, longestRunOf(block.code, style.fence) + 1))
                fence + block.language.orEmpty() + "\n" + block.code + "\n" + fence
            }

            RichBlock.ThematicBreak -> "---"

            is RichBlock.RawSource -> block.source

            is RichBlock.Table -> serializeTable(block, mode, style)
        }

    private fun serializeTable(
        table: RichBlock.Table,
        mode: EscapeMode,
        style: MarkdownStyle,
    ): String {
        // GFM requires pipes inside cells escaped everywhere, code spans included.
        fun cell(text: RichText): String =
            serializeInline(singleLine(text), escapeLineStarts = false, mode, style).replace("|", "\\|")

        fun line(cells: List<RichText>): String =
            cells.joinToString(" | ", prefix = "| ", postfix = " |") { cell(it) }

        val delimiter = table.alignments.joinToString(" | ", prefix = "| ", postfix = " |") {
            when (it) {
                RichTableAlignment.Left -> ":---"
                RichTableAlignment.Center -> ":---:"
                RichTableAlignment.Right -> "---:"
                null -> "---"
            }
        }
        return buildString {
            append(line(table.header))
            append('\n')
            append(delimiter)
            table.rows.forEach { row ->
                append('\n')
                append(line(row))
            }
        }
    }

    /** Headings and list items are single-line constructs; inner newlines become spaces. */
    private fun singleLine(text: RichText): RichText =
        if ('\n' in text.text) text.copy(text = text.text.replace('\n', ' ')) else text

    // ---- Inline serialization ----

    /**
     * Emits [text] with delimiters at span boundaries. Spans from the converter are properly
     * nested (they mirror the AST); partially overlapping spans from future editing are split
     * at the outer span's end.
     */
    private fun serializeInline(
        text: RichText,
        escapeLineStarts: Boolean,
        mode: EscapeMode,
        style: MarkdownStyle,
    ): String {
        val out = StringBuilder()
        val spans = trimUnderlineNewlines(text.text, text.spans)
            .sortedWith(SpanOrder)
            .toMutableList()
        val escapes = InlineEscapes(mode, text.text)
        serializeRange(text.text, spans, 0, text.text.length, out, escapes, style)
        val result = out.toString()
        return if (escapeLineStarts) escapeBlockMarkers(result, mode) else result
    }

    /**
     * An underline tag alone at a line start re-parses as an HTML BLOCK (CommonMark type 7)
     * and would restructure the paragraph, so spans never open before or close after a
     * newline; the newline itself needs no decoration anyway.
     */
    private fun trimUnderlineNewlines(text: String, spans: List<RichSpan>): List<RichSpan> =
        spans.mapNotNull { span ->
            if (span.style != RichSpanStyle.Underline) return@mapNotNull span
            var start = span.start
            var end = span.end.coerceAtMost(text.length)
            while (start < end && text[start] == '\n') start++
            while (end > start && text[end - 1] == '\n') end--
            if (start < end) RichSpan(start, end, span.style) else null
        }

    /**
     * [spans] must be sorted outer-first ([SpanOrder]): spans with equal ranges nest in list
     * order; a span partially overlapping its outer sibling is clamped to the sibling's end.
     */
    private fun serializeRange(
        text: String,
        spans: MutableList<RichSpan>,
        from: Int,
        until: Int,
        out: StringBuilder,
        escapes: InlineEscapes,
        style: MarkdownStyle,
    ) {
        var cursor = from
        var i = 0
        while (i < spans.size) {
            val span = spans[i]
            if (span.start < cursor || span.start >= until) {
                i++
                continue
            }
            val end = span.end.coerceAtMost(until)
            out.append(escapeInline(text, cursor, span.start, escapes))
            val children = mutableListOf<RichSpan>()
            var j = i + 1
            var firstTail = -1
            while (j < spans.size && spans[j].start < end) {
                val child = spans[j]
                if (child.end <= end) {
                    children += child
                } else {
                    // A span crossing the outer boundary is split: the head nests here and
                    // the tail is re-queued, so its formatting survives past the boundary.
                    children += child.copy(end = end)
                    spans[j] = child.copy(start = end)
                    if (firstTail == -1) firstTail = j
                }
                j++
            }
            when (val spanStyle = span.style) {
                RichSpanStyle.Bold -> wrap(out, style.strong) {
                    serializeRange(text, children, span.start, end, out, escapes, style)
                }

                RichSpanStyle.Italic -> wrap(out, style.emphasis) {
                    serializeRange(text, children, span.start, end, out, escapes, style)
                }

                RichSpanStyle.Underline -> {
                    out.append("<u>")
                    serializeRange(text, children, span.start, end, out, escapes, style)
                    out.append("</u>")
                }

                RichSpanStyle.Strikethrough -> wrap(out, "~~") {
                    serializeRange(text, children, span.start, end, out, escapes, style)
                }

                RichSpanStyle.Code -> out.append(codeSpan(text.substring(span.start, end)))

                is RichSpanStyle.Link -> {
                    out.append('[')
                    serializeRange(text, children, span.start, end, out, escapes, style)
                    out.append("](").append(linkDestination(spanStyle.url)).append(')')
                }
            }
            cursor = end
            // Land on the first re-queued tail; fully consumed spans between it and j are
            // skipped by the start-before-cursor guard above.
            i = if (firstTail != -1) firstTail else j
        }
        out.append(escapeInline(text, cursor, until, escapes))
    }

    private inline fun wrap(out: StringBuilder, delimiter: String, content: () -> Unit) {
        out.append(delimiter)
        content()
        out.append(delimiter)
    }

    private fun codeSpan(content: String): String {
        val ticks = "`".repeat(longestRunOf(content, '`') + 1)
        val needsPadding = content.startsWith("`") || content.endsWith("`") || content.isEmpty()
        return if (needsPadding) "$ticks $content $ticks" else "$ticks$content$ticks"
    }

    /** URLs with spaces or parentheses need the CommonMark `<...>` destination form. */
    private fun linkDestination(url: String): String =
        if (url.any { it == ' ' || it == '(' || it == ')' }) "<$url>" else url

    private fun longestRunOf(text: String, character: Char): Int {
        var longest = 0
        var run = 0
        text.forEach { c ->
            run = if (c == character) run + 1 else 0
            if (run > longest) longest = run
        }
        return longest
    }

    /** The underline character for a setext heading, or null when it must stay an ATX one. */
    private fun setextUnderline(level: Int, style: MarkdownStyle): String? = when {
        !style.setextHeadings -> null
        level == 1 -> "="
        level == 2 -> "-"
        else -> null
    }

    /** Backslash-escapes inline specials so plain text survives a re-parse unchanged. */
    private fun escapeInline(
        text: String,
        from: Int,
        until: Int,
        escapes: InlineEscapes,
    ): String {
        val out = StringBuilder(until - from)
        for (index in from until until) {
            val c = text[index]
            if (escapes.needsEscape(text, index, c)) out.append('\\')
            out.append(c)
        }
        return out.toString()
    }

    /** Escapes characters that would start a block construct at the beginning of a line. */
    private fun escapeBlockMarkers(text: String, mode: EscapeMode): String =
        text.split('\n').mapIndexed { lineIndex, line ->
            val index = line.indexOfFirst { !it.isWhitespace() }
            if (index == -1) return@mapIndexed line
            val at = when (mode) {
                EscapeMode.Full -> fullMarkerEscape(line, index)
                EscapeMode.Minimal -> minimalMarkerEscape(line, index, lineIndex)
            }
            if (at == -1) line else line.substring(0, at) + "\\" + line.substring(at)
        }.joinToString("\n")

    /** Index the backslash goes before, or -1. Escapes every character that can start a block. */
    private fun fullMarkerEscape(line: String, index: Int): Int = when {
        line[index] in LINE_START_SPECIALS -> index
        line[index].isDigit() -> orderedMarkerEnd(line, index).takeIf {
            it != -1 && (line[it] == '.' || line[it] == ')')
        } ?: -1

        else -> -1
    }

    /** Index the backslash goes before, or -1. Escapes only what CommonMark reads as a block. */
    private fun minimalMarkerEscape(line: String, index: Int, lineIndex: Int): Int = when {
        line[index] == '>' -> index
        line[index] == '#' -> index.takeIf { isAtxHeading(line, index) } ?: -1
        line[index] in BULLET_MARKERS -> index.takeIf { isBulletMarker(line, index) } ?: -1
        // An all `=` line underlines the line before it, which turns it into a heading.
        line[index] == '=' && lineIndex > 0 && line.trim().all { it == '=' } -> index
        line[index].isDigit() -> orderedMarkerEnd(line, index).takeIf {
            it != -1 && (line[it] == '.' || line[it] == ')') && endsMarker(line, it + 1)
        } ?: -1

        else -> -1
    }

    /** Up to 6 hashes followed by a space or the line end; `#tag` is not a heading. */
    private fun isAtxHeading(line: String, index: Int): Boolean {
        val hashes = line.drop(index).takeWhile { it == '#' }.length
        return hashes <= 6 && endsMarker(line, index + hashes)
    }

    /** A bullet needs a space after it; a lone marker ends the line, as in an empty item. */
    private fun isBulletMarker(line: String, index: Int): Boolean = endsMarker(line, index + 1)

    /** Index just past the run of digits at [index], or -1 when the run reaches the line end. */
    private fun orderedMarkerEnd(line: String, index: Int): Int =
        (index until line.length).firstOrNull { !line[it].isDigit() } ?: -1

    private fun endsMarker(line: String, index: Int): Boolean =
        index >= line.length || line[index] == ' ' || line[index] == '\t'

    private companion object {
        val LINE_START_SPECIALS = setOf('#', '>', '-', '+', '=')
        val BULLET_MARKERS = setOf('-', '+', '*')

        /** Outer-first ordering: earlier start wins, wider span wins on ties. */
        // The style rank breaks ties between spans covering the exact same range, so their
        // nesting order in the output is deterministic instead of following parse order
        // (which differs between `<u>**x**</u>` and `**<u>x</u>**` and would oscillate).
        val SpanOrder = compareBy<RichSpan>(
            { it.start },
            { -(it.end - it.start) },
            { styleRank(it.style) },
        )

        private fun styleRank(style: RichSpanStyle): Int = when (style) {
            is RichSpanStyle.Link -> 0
            RichSpanStyle.Underline -> 1
            RichSpanStyle.Bold -> 2
            RichSpanStyle.Italic -> 3
            RichSpanStyle.Strikethrough -> 4
            RichSpanStyle.Code -> 5
        }
    }
}

/** How much of the plain text is backslash-escaped on the way out. */
private enum class EscapeMode { Minimal, Full }

/**
 * Which inline specials one block's plain text must escape. The decision is per block, because
 * a character is only markup in company: a bracket needs a destination after the closing one,
 * and an asterisk needs a second asterisk to emphasize anything.
 */
private class InlineEscapes(mode: EscapeMode, text: String) {
    private val escapeAll = mode == EscapeMode.Full
    private val brackets = escapeAll || text.contains("](") || text.contains("][")
    private val asterisks = escapeAll || text.count { it == '*' } > 1
    private val underscores = escapeAll || text.count { it == '_' } > 1

    fun needsEscape(text: String, index: Int, character: Char): Boolean = when (character) {
        '\\', '`', '<', '~' -> true
        '[', ']' -> brackets
        '*' -> asterisks
        // An underscore between two word characters never emphasizes, so snake_case survives.
        '_' -> underscores && (escapeAll || !isIntraWord(text, index))
        else -> false
    }

    private fun isIntraWord(text: String, index: Int): Boolean =
        text.getOrNull(index - 1)?.isLetterOrDigit() == true &&
                text.getOrNull(index + 1)?.isLetterOrDigit() == true
}
