package mega.privacy.android.feature.texteditor.components.rtf

import mega.privacy.android.feature.texteditor.components.MAX_TEXT_MEASURE_CHARS
import java.nio.charset.Charset

/**
 * Reads RTF text line by line into an [RtfDocument], so that the text editor can feed the
 * parser each chunk of lines while the file streams in, and does not parse the whole file
 * in one step after the load.
 *
 * The parser never fails. An unknown control word is ignored and an unknown destination is
 * skipped, as the RTF specification requires. Text after the group that holds the document
 * is ignored. Input that ends inside a group gives the blocks read so far and a
 * [RtfDiagnostic.Truncated]. Input that does not start with `{\rtf` is not parsed:
 * [isNotRtf] becomes true and the result has no blocks.
 *
 * A table inside a table cell is not kept as a table: its text is part of the outer cell. A
 * picture that is not PNG or JPEG gives a block without data. An embedded object gives the
 * content of its `\result`, or a picture block without data when it has none. A drawing shape
 * gives its picture and the text of its text box; a shape that has neither is left out.
 *
 * The preview lays out a block in one step, so the parser limits the size of a block. A
 * paragraph longer than [MAX_PARAGRAPH_CHARS] continues in a new paragraph, and a table with
 * more than [MAX_TABLE_ROWS] rows is split into consecutive blocks (see [RtfTablePart]).
 *
 * Not thread-safe: feed from one coroutine at a time.
 */
class RtfParser {
    private val lexer = RtfLexer()
    private val sink = Sink()
    private val blocks = ArrayList<RtfBlock>()
    private val diagnostics = LinkedHashSet<RtfDiagnostic>()

    private val groups = ArrayList<GroupState>()

    /** Groups opened past [MAX_GROUP_DEPTH]. They share the state of the deepest kept group. */
    private var overflowDepth = 0
    private var header = Header.ExpectGroup
    private var closed = false
    private var finished = false
    private var line = -1

    private var documentCharset: Charset = RtfCharsets.Default
    private var defaultFontIndex = -1
    private val fonts = HashMap<Int, RtfFont>()
    private val colors = ArrayList<Int?>()

    private var entryFontIndex = -1
    private var entryFontFamily: RtfFontFamily? = null
    private var entryFontCharset: Charset? = null
    private val entryFontName = StringBuilder()
    private var entryRed = -1
    private var entryGreen = -1
    private var entryBlue = -1
    private var pictureFormat: String? = null
    private var pictureBytes = ByteArray(0)
    private var pictureByteCount = 0

    /** The first hex digit of a byte whose second digit has not arrived yet; -1 when none. */
    private var pictureHighNibble = -1
    private var pictureUnreadable = false
    private var pictureWidthTwips = 0
    private var pictureHeightTwips = 0
    private var pictureScaleX = 100
    private var pictureScaleY = 100
    private var pictureLine = 0
    private var objectHasContent = false

    /** Right edges of the columns of the row in progress, in twips, from `\cellxN`. */
    private val cellEdges = ArrayList<Int>()
    private val tableRows = ArrayList<RtfTableRow>()

    /** The line where each row of [tableRows] starts. */
    private val tableRowLines = ArrayList<Int>()
    private val rowCells = ArrayList<RtfTableCell>()
    private val cellBlocks = ArrayList<RtfBlock>()

    /** The line where the row in progress starts; -1 when the row has no content yet. */
    private var rowLine = -1

    /** True when a picture was added since the last paragraph ended. */
    private var pictureInParagraph = false

    /**
     * Bytes from `\'hh` escapes that are not decoded yet. They are decoded together, so that
     * a character of a multi-byte code page that is written as two escapes is one character.
     */
    private var pendingBytes = ByteArray(64)
    private var pendingByteCount = 0

    /** Characters still to drop after a `\uN` escape: its fallback for readers without Unicode. */
    private var pendingSkip = 0
    private var ignorablePending = false
    private val singleChar = StringBuilder(1)

    private val runs = ArrayList<RtfRun>()
    private val runText = StringBuilder()
    private var runStyle: RtfCharProps? = null
    private var paragraphChars = 0
    private var paragraphLine = -1
    private var listMarker: String? = null
    private val markerText = StringBuilder()

    /** True once the first fed line with content shows that the text is not RTF. */
    val isNotRtf: Boolean get() = header == Header.NotRtf

    /**
     * Reads the next [lines] of the file, in order, each without its terminator (a trailing
     * `\r` is ignored).
     */
    fun feed(lines: List<String>) {
        check(!finished) { "feed after finish" }
        for (text in lines) {
            line++
            if (isReading) lexer.lex(text, sink)
        }
    }

    /** Completes the paragraph in progress, if any, and returns the document. */
    fun finish(): RtfParseResult {
        check(!finished) { "finish called twice" }
        finished = true
        if (header != Header.Done) {
            return RtfParseResult(RtfDocument(emptyList(), listOf(RtfDiagnostic.NotRtf)), false)
        }
        if (!closed) {
            flushBytes()
            if (hasParagraphContent) endParagraph(state)
            diagnostics += RtfDiagnostic.Truncated
        }
        endTable()
        return RtfParseResult(RtfDocument(blocks.toList(), diagnostics.toList()), true)
    }

    private val isReading get() = header != Header.NotRtf && !closed

    private val state get() = groups[groups.lastIndex]

    private val hasParagraphContent
        get() = runs.isNotEmpty() || runText.isNotEmpty() || listMarker != null

    /**
     * Returns true when the header is complete and the document group is still open. Marks
     * the text as not RTF when a token arrives before the header is complete.
     */
    private fun isInDocument(): Boolean {
        if (!isReading) return false
        if (header != Header.Done) {
            markNotRtf()
            return false
        }
        return true
    }

    private fun markNotRtf() {
        header = Header.NotRtf
        groups.clear()
    }

    private inner class Sink : RtfTokenSink {

        override fun groupStart() {
            if (!isReading) return
            when (header) {
                Header.ExpectGroup -> {
                    header = Header.ExpectWord
                    groups.add(GroupState())
                    return
                }

                Header.ExpectWord -> {
                    markNotRtf()
                    return
                }

                else -> Unit
            }
            flushBytes()
            pendingSkip = 0
            ignorablePending = false
            if (groups.size >= MAX_GROUP_DEPTH) overflowDepth++ else groups.add(state.copy())
        }

        override fun groupEnd() {
            if (!isInDocument()) return
            flushBytes()
            pendingSkip = 0
            ignorablePending = false
            if (overflowDepth > 0) {
                overflowDepth--
                return
            }
            val ended = groups.removeAt(groups.lastIndex)
            if (groups.isEmpty()) {
                if (hasParagraphContent) endParagraph(ended)
                closed = true
                return
            }
            if (ended.destination != state.destination) endDestination(ended.destination)
        }

        override fun controlWord(name: String, parameter: Int, hasParameter: Boolean) {
            if (!isReading) return
            if (header == Header.ExpectWord && name == HEADER_WORD) {
                header = Header.Done
                return
            }
            if (!isInDocument()) return
            flushBytes()
            val ignorable = ignorablePending
            ignorablePending = false
            val state = state
            val handled = when (state.destination) {
                Destination.Skip -> return
                Destination.Unicode -> {
                    if (name == "ud") state.destination = state.outerDestination
                    return
                }

                Destination.Picture -> {
                    if (!pictureWord(name, parameter) && ignorable) state.destination = Destination.Skip
                    return
                }

                Destination.FontTable -> unicodeWord(state, name, parameter, hasParameter) ||
                        fontTableWord(name, parameter)

                Destination.ColorTable -> colorTableWord(name, parameter)
                Destination.Object -> objectWord(state, name)
                Destination.Shape -> shapeWord(state, name)
                else -> unicodeWord(state, name, parameter, hasParameter) ||
                        bodyWord(state, name, parameter, hasParameter)
            }
            if (!handled && ignorable) state.destination = Destination.Skip
        }

        override fun controlSymbol(symbol: Char) {
            if (!isInDocument()) return
            flushBytes()
            if (symbol == '*') {
                ignorablePending = true
                return
            }
            ignorablePending = false
            when (symbol) {
                '~' -> emitChar('\u00A0')
                '_' -> emitChar('\u2011')
                '\\', '{', '}' -> if (pendingSkip > 0) pendingSkip-- else emitChar(symbol)
            }
        }

        override fun hexByte(value: Int) {
            if (!isInDocument()) return
            ignorablePending = false
            if (pendingSkip > 0) {
                pendingSkip--
                return
            }
            if (!state.destination.takesText) return
            if (pendingByteCount == pendingBytes.size) pendingBytes = pendingBytes.copyOf(pendingByteCount * 2)
            pendingBytes[pendingByteCount++] = value.toByte()
        }

        override fun text(source: String, start: Int, end: Int) {
            if (!isReading) return
            if (header != Header.Done) {
                if (!isHeaderPadding(source, start, end)) markNotRtf()
                return
            }
            ignorablePending = false
            var from = start
            if (pendingSkip > 0) {
                val skipped = minOf(pendingSkip, end - from)
                from += skipped
                pendingSkip -= skipped
            }
            if (from == end || !state.destination.takesText) return
            if (pendingByteCount > 0) {
                if (completesPendingBytes(source[from])) from++
                flushBytes()
            }
            if (from < end) emit(source, from, end)
        }

        override fun binary() {
            if (!isInDocument()) return
            flushBytes()
            ignorablePending = false
            if (state.destination == Destination.Picture) pictureUnreadable = true
            diagnostics += RtfDiagnostic.BinaryData
        }
    }

    private fun endDestination(destination: Destination) {
        when (destination) {
            Destination.ListMarker -> {
                val marker = markerText.trim()
                if (listMarker == null && marker.isNotEmpty()) {
                    listMarker = marker.toString()
                    if (paragraphLine < 0) paragraphLine = line
                }
                markerText.setLength(0)
            }

            Destination.Picture -> endPicture()
            Destination.Object -> if (!objectHasContent) addPicture(data = null, widthTwips = 0, heightTwips = 0, line)

            Destination.FontTable -> {
                commitFont()
                for (group in groups) {
                    if (group.font == null) selectFont(group, defaultFontIndex)
                }
            }

            else -> Unit
        }
    }

    /** `\uN` and `\ucN`. Returns false for any other word. */
    private fun unicodeWord(state: GroupState, name: String, parameter: Int, hasParameter: Boolean): Boolean {
        when (name) {
            "u" -> if (hasParameter) {
                val unit = (if (parameter < 0) parameter + 0x10000 else parameter) and 0xFFFF
                // LibreOffice writes a bullet in this form with a text font. No font has a glyph
                // for these code points, so a text font takes the glyph table of Symbol.
                val glyph = if (unit in SYMBOL_FONT_UNITS) {
                    (state.font?.glyphs ?: RtfCharsets.symbolGlyphs(SYMBOL_FONT_NAME))?.get(unit and 0xFF)
                } else {
                    null
                }
                emitChar(glyph ?: unit.toChar())
                pendingSkip = state.unicodeSkip
            }

            "uc" -> state.unicodeSkip = maxOf(0, parameter)
            else -> return false
        }
        return true
    }

    private fun fontTableWord(name: String, parameter: Int): Boolean {
        when (name) {
            "f" -> {
                commitFont()
                entryFontIndex = parameter
            }

            "froman" -> entryFontFamily = RtfFontFamily.Serif
            "fswiss" -> entryFontFamily = RtfFontFamily.Sans
            "fmodern" -> entryFontFamily = RtfFontFamily.Mono
            "fcharset" -> entryFontCharset = RtfCharsets.forFontCharset(parameter)
            "cpg" -> entryFontCharset = RtfCharsets.forCodePage(parameter) ?: entryFontCharset
            else -> return false
        }
        return true
    }

    private fun commitFont() {
        if (entryFontIndex >= 0) {
            val name = entryFontName.trim().toString()
            fonts[entryFontIndex] = RtfFont(
                family = entryFontFamily ?: fontFamilyOf(name),
                charset = entryFontCharset,
                glyphs = RtfCharsets.symbolGlyphs(name),
            )
        }
        entryFontIndex = -1
        entryFontFamily = null
        entryFontCharset = null
        entryFontName.setLength(0)
    }

    private fun colorTableWord(name: String, parameter: Int): Boolean {
        when (name) {
            "red" -> entryRed = parameter
            "green" -> entryGreen = parameter
            "blue" -> entryBlue = parameter
            else -> return false
        }
        return true
    }

    private fun commitColor() {
        val isAutomatic = entryRed < 0 && entryGreen < 0 && entryBlue < 0
        colors += if (isAutomatic) {
            null
        } else {
            OPAQUE or (channel(entryRed) shl 16) or (channel(entryGreen) shl 8) or channel(entryBlue)
        }
        entryRed = -1
        entryGreen = -1
        entryBlue = -1
    }

    private fun channel(value: Int) = value.coerceIn(0, 255)

    /** Applies a control word of the document text. Returns false when the word is not known. */
    private fun bodyWord(state: GroupState, name: String, parameter: Int, hasParameter: Boolean): Boolean {
        val isOn = !hasParameter || parameter != 0
        val chars = state.chars
        val paragraph = state.paragraph
        val isBody = state.destination == Destination.Body
        when (name) {
            "par", "sect" -> if (isBody) {
                // A paragraph that holds only a picture is the picture block, not a blank line.
                if (hasParagraphContent || !pictureInParagraph) endParagraph(state)
                pictureInParagraph = false
            }

            "trowd" -> cellEdges.clear()
            "cellx" -> cellEdges += parameter
            "intbl" -> state.inTable = isOn
            "cell" -> if (isBody) endCell(state)
            "row" -> if (isBody) endRow(state)
            // A table inside a cell is not kept: its paragraphs go into the outer cell.
            "nestcell", "nestrow" -> if (isBody && hasParagraphContent) {
                state.inTable = true
                endParagraph(state)
            }

            "page" -> if (isBody) {
                if (hasParagraphContent) endParagraph(state)
                addBlock(RtfBlock.PageBreak(line), inTable = false)
            }

            "line" -> emitChar('\n')
            "tab" -> emitChar('\t')
            "emdash" -> emitChar('\u2014')
            "endash" -> emitChar('\u2013')
            "lquote" -> emitChar('\u2018')
            "rquote" -> emitChar('\u2019')
            "ldblquote" -> emitChar('\u201C')
            "rdblquote" -> emitChar('\u201D')
            "bullet" -> emitChar('\u2022')
            "emspace" -> emitChar('\u2003')
            "enspace" -> emitChar('\u2002')
            "qmspace" -> emitChar('\u2005')

            "plain" -> {
                state.chars = RtfCharProps(link = chars.link)
                state.font = null
                state.hidden = false
                state.deleted = false
                state.caps = false
                selectFont(state, defaultFontIndex)
            }

            "b" -> state.chars = chars.copy(bold = isOn)
            "i" -> state.chars = chars.copy(italic = isOn)
            "strike", "striked" -> state.chars = chars.copy(strikethrough = isOn)
            "ulnone" -> state.chars = chars.copy(underline = false)
            "super" -> state.chars = chars.copy(baseline = RtfBaseline.Super)
            "sub" -> state.chars = chars.copy(baseline = RtfBaseline.Sub)
            "nosupersub" -> state.chars = chars.copy(baseline = RtfBaseline.Normal)
            "fs" -> if (parameter > 0) state.chars = chars.copy(sizeHalfPoints = parameter)
            "cf" -> state.chars = chars.copy(color = colors.getOrNull(parameter))
            "cb", "chcbpat", "highlight" -> state.chars = chars.copy(highlight = colors.getOrNull(parameter))
            "f" -> selectFont(state, parameter)
            "v" -> state.hidden = isOn
            "deleted" -> state.deleted = isOn
            "caps" -> state.caps = isOn

            "pard" -> {
                state.paragraph = DEFAULT_PARAGRAPH
                state.inTable = false
            }
            "ql" -> state.paragraph = paragraph.copy(alignment = RtfAlignment.Left)
            "qc" -> state.paragraph = paragraph.copy(alignment = RtfAlignment.Center)
            "qr" -> state.paragraph = paragraph.copy(alignment = RtfAlignment.Right)
            "qj" -> state.paragraph = paragraph.copy(alignment = RtfAlignment.Justify)
            "li" -> state.paragraph = paragraph.copy(leftIndentTwips = parameter)
            "ri" -> state.paragraph = paragraph.copy(rightIndentTwips = parameter)
            "fi" -> state.paragraph = paragraph.copy(firstLineTwips = parameter)
            "sb" -> state.paragraph = paragraph.copy(spaceBeforeTwips = parameter)
            "sa" -> state.paragraph = paragraph.copy(spaceAfterTwips = parameter)
            "ilvl" -> state.paragraph = paragraph.copy(listLevel = maxOf(0, parameter))
            "ls" -> if (paragraph.listLevel == null) state.paragraph = paragraph.copy(listLevel = 0)
            "rtlpar" -> state.paragraph = paragraph.copy(rightToLeft = true)
            "ltrpar" -> state.paragraph = paragraph.copy(rightToLeft = false)

            "ansi" -> documentCharset = RtfCharsets.Default
            "mac" -> documentCharset = RtfCharsets.forCodePage(CODE_PAGE_MAC_ROMAN) ?: documentCharset
            "pc" -> documentCharset = RtfCharsets.forCodePage(CODE_PAGE_PC) ?: documentCharset
            "pca" -> documentCharset = RtfCharsets.forCodePage(CODE_PAGE_PCA) ?: documentCharset
            "ansicpg" -> documentCharset = RtfCharsets.forCodePage(parameter) ?: documentCharset
            "deff" -> defaultFontIndex = parameter

            "fonttbl" -> state.destination = Destination.FontTable
            "colortbl" -> {
                colors.clear()
                state.destination = Destination.ColorTable
            }

            "pntext", "listtext" -> {
                markerText.setLength(0)
                state.destination = Destination.ListMarker
            }

            "field" -> state.field = StringBuilder()
            "fldinst" ->
                state.destination = if (state.field == null) Destination.Skip else Destination.FieldInstruction

            "fldrslt" -> state.chars = chars.copy(link = hyperlinkUrl(state.field))
            "pict" -> startPicture(state)
            "object" -> {
                objectHasContent = false
                state.destination = Destination.Object
            }

            "shp", "shpgrp" -> state.destination = Destination.Shape
            "do" -> state.destination = Destination.Skip

            "upr" -> {
                state.outerDestination = state.destination
                state.destination = Destination.Unicode
            }

            "shppict", "ud" -> Unit
            else -> when {
                isUnderline(name) -> state.chars = chars.copy(underline = isOn)
                name in SKIPPED_DESTINATIONS -> state.destination = Destination.Skip
                else -> return false
            }
        }
        return true
    }

    private fun startPicture(state: GroupState) {
        pictureFormat = null
        pictureByteCount = 0
        pictureHighNibble = -1
        pictureUnreadable = false
        pictureWidthTwips = 0
        pictureHeightTwips = 0
        pictureScaleX = 100
        pictureScaleY = 100
        pictureLine = line
        state.destination = Destination.Picture
    }

    /** An embedded object shows its `\result`, which is what the writer drew in its place. */
    private fun objectWord(state: GroupState, name: String): Boolean {
        if (name == "result") state.destination = Destination.Body
        return name == "result"
    }

    /**
     * A drawing shape shows its picture (the `pib` property) and the text of its text box.
     * `\shprslt` repeats the shape for a reader that does not know shapes, so it is skipped.
     */
    private fun shapeWord(state: GroupState, name: String): Boolean {
        when (name) {
            "shpinst" -> Unit
            "pict" -> startPicture(state)
            "shptxt" -> state.destination = Destination.Body
            "shprslt" -> state.destination = Destination.Skip
            else -> return false
        }
        return true
    }

    /** `\ul` and its style variants (`\uld`, `\uldb`, `\ulw` ...). `\ulcN` is the underline colour. */
    private fun isUnderline(name: String) = name.startsWith("ul") && name != "ulc"

    private fun selectFont(state: GroupState, index: Int) {
        val font = fonts[index] ?: fonts[defaultFontIndex]
        state.font = font
        val family = font?.family ?: RtfFontFamily.Sans
        if (state.chars.family != family) state.chars = state.chars.copy(family = family)
    }

    private fun currentCharset(): Charset =
        state.font?.charset ?: fonts[defaultFontIndex]?.charset ?: documentCharset

    /**
     * Some writers store the lead byte of a two-byte character as `\'hh` and its trail byte as
     * a plain character. When the pending bytes end with a lead byte that [next] completes,
     * [next] is added to them. Returns true when [next] was taken.
     */
    private fun completesPendingBytes(next: Char): Boolean {
        if (next.code >= 0x80 || state.font?.glyphs != null) return false
        val charset = currentCharset()
        if (!RtfCharsets.isMultiByte(charset)) return false
        val decoded = String(pendingBytes, 0, pendingByteCount, charset)
        if (!decoded.endsWith(REPLACEMENT)) return false
        if (pendingByteCount == pendingBytes.size) pendingBytes = pendingBytes.copyOf(pendingByteCount * 2)
        pendingBytes[pendingByteCount] = next.code.toByte()
        val completed = String(pendingBytes, 0, pendingByteCount + 1, charset)
        if (completed.length != decoded.length || completed.endsWith(REPLACEMENT)) return false
        pendingByteCount++
        return true
    }

    private fun flushBytes() {
        val count = pendingByteCount
        if (count == 0) return
        pendingByteCount = 0
        val glyphs = state.font?.glyphs
        val text = if (glyphs == null) {
            String(pendingBytes, 0, count, currentCharset())
        } else {
            buildString(count) {
                for (index in 0 until count) {
                    val glyph = glyphs[pendingBytes[index].toInt() and 0xFF]
                    if (glyph != null) append(glyph) else append(String(pendingBytes, index, 1, RtfCharsets.Default))
                }
            }
        }
        emit(text, 0, text.length)
    }

    private fun emitChar(char: Char) {
        singleChar.setLength(0)
        singleChar.append(char)
        emit(singleChar, 0, 1)
    }

    /** Sends decoded text to the destination of the current group. */
    private fun emit(source: CharSequence, start: Int, end: Int) {
        val state = state
        when (state.destination) {
            Destination.Body -> appendToParagraph(state, source, start, end)
            Destination.ListMarker -> markerText.append(source, start, end)
            Destination.FieldInstruction -> state.field?.append(source, start, end)
            Destination.FontTable -> for (index in start until end) {
                if (source[index] == ';') commitFont() else entryFontName.append(source[index])
            }

            Destination.ColorTable -> for (index in start until end) {
                if (source[index] == ';') commitColor()
            }

            Destination.Picture -> appendPictureHex(source, start, end)

            else -> Unit
        }
    }

    private fun appendToParagraph(state: GroupState, source: CharSequence, start: Int, end: Int) {
        if (state.hidden || state.deleted) return
        objectHasContent = true
        var from = start
        while (from < end) {
            // A surrogate pair must stay in one paragraph, or both halves show as unknown
            // characters.
            val insidePair = runText.isNotEmpty() && runText.last().isHighSurrogate() &&
                    source[from].isLowSurrogate()
            if (paragraphChars >= MAX_PARAGRAPH_CHARS && !insidePair) endParagraph(state)
            if (runStyle != state.chars) {
                flushRun()
                runStyle = state.chars
            }
            if (paragraphLine < 0) paragraphLine = line
            var to = minOf(end, from + maxOf(1, MAX_PARAGRAPH_CHARS - paragraphChars))
            if (to < end && source[to - 1].isHighSurrogate() && source[to].isLowSurrogate()) to++
            if (state.caps) {
                for (index in from until to) runText.append(source[index].uppercaseChar())
            } else {
                runText.append(source, from, to)
            }
            paragraphChars += to - from
            from = to
        }
    }

    private fun flushRun() {
        val style = runStyle
        if (runText.isNotEmpty() && style != null) runs += RtfRun(runText.toString(), style)
        runText.setLength(0)
    }

    private fun endParagraph(state: GroupState) {
        flushRun()
        val paragraph = RtfBlock.Paragraph(
            runs = runs.toList(),
            props = state.paragraph,
            listMarker = listMarker,
            sourceLine = if (paragraphLine >= 0) paragraphLine else line,
        )
        runs.clear()
        runStyle = null
        paragraphChars = 0
        listMarker = null
        paragraphLine = -1
        pictureInParagraph = false
        addBlock(paragraph, state.inTable)
    }

    /** Adds [block] to the cell in progress when [inTable] is true, otherwise to the document. */
    private fun addBlock(block: RtfBlock, inTable: Boolean) {
        if (inTable) {
            if (rowLine < 0) rowLine = block.sourceLine
            cellBlocks += block
        } else {
            endTable()
            blocks += block
        }
    }

    private fun endCell(state: GroupState) {
        state.inTable = true
        if (hasParagraphContent) endParagraph(state)
        if (rowLine < 0) rowLine = line
        // The width is set at the end of the row, because `\cellxN` can follow the cells.
        rowCells += RtfTableCell(cellBlocks.toList(), widthTwips = 0)
        cellBlocks.clear()
        pictureInParagraph = false
    }

    private fun endRow(state: GroupState) {
        if (hasParagraphContent || cellBlocks.isNotEmpty()) endCell(state)
        if (rowCells.isEmpty()) return
        val cells = rowCells.mapIndexed { index, cell ->
            val right = cellEdges.getOrNull(index) ?: return@mapIndexed cell
            val left = if (index == 0) 0 else cellEdges[index - 1]
            cell.copy(widthTwips = maxOf(0, right - left))
        }
        addRow(cells)
    }

    private fun addRow(cells: List<RtfTableCell>) {
        tableRows += RtfTableRow(cells)
        tableRowLines += maxOf(0, rowLine)
        rowCells.clear()
        rowLine = -1
    }

    /** Adds the rows read so far to the document, in blocks of at most [MAX_TABLE_ROWS] rows. */
    private fun endTable() {
        if (cellBlocks.isNotEmpty()) {
            rowCells += RtfTableCell(cellBlocks.toList(), widthTwips = 0)
            cellBlocks.clear()
        }
        if (rowCells.isNotEmpty()) addRow(rowCells.toList())
        val rowCount = tableRows.size
        for (start in 0 until rowCount step MAX_TABLE_ROWS) {
            val end = minOf(start + MAX_TABLE_ROWS, rowCount)
            val part = when {
                rowCount <= MAX_TABLE_ROWS -> RtfTablePart.Whole
                start == 0 -> RtfTablePart.First
                end == rowCount -> RtfTablePart.Last
                else -> RtfTablePart.Middle
            }
            blocks += RtfBlock.Table(tableRows.subList(start, end).toList(), tableRowLines[start], part)
        }
        tableRows.clear()
        tableRowLines.clear()
        rowLine = -1
    }

    /** A control word inside `\pict`. Returns false when the word is not a picture property. */
    private fun pictureWord(name: String, parameter: Int): Boolean {
        val format = PICTURE_FORMATS[name]
        when {
            format != null -> if (pictureFormat == null) pictureFormat = format
            name == "picwgoal" -> pictureWidthTwips = parameter
            name == "pichgoal" -> pictureHeightTwips = parameter
            name == "picscalex" -> pictureScaleX = parameter
            name == "picscaley" -> pictureScaleY = parameter
            else -> return false
        }
        return true
    }

    /** Reads the hex digits of a PNG or JPEG picture into [pictureBytes]. */
    private fun appendPictureHex(source: CharSequence, start: Int, end: Int) {
        if (pictureUnreadable || pictureFormat !in SHOWN_PICTURE_FORMATS) return
        for (index in start until end) {
            val digit = Character.digit(source[index], 16)
            if (digit < 0) continue
            if (pictureHighNibble < 0) {
                pictureHighNibble = digit
                continue
            }
            if (pictureByteCount == MAX_PICTURE_BYTES) {
                pictureUnreadable = true
                return
            }
            if (pictureByteCount == pictureBytes.size) {
                pictureBytes = pictureBytes.copyOf(maxOf(INITIAL_PICTURE_BYTES, pictureByteCount * 2))
            }
            pictureBytes[pictureByteCount++] = (pictureHighNibble * 16 + digit).toByte()
            pictureHighNibble = -1
        }
    }

    private fun endPicture() {
        val format = pictureFormat ?: UNKNOWN_PICTURE_FORMAT
        val isShown = format in SHOWN_PICTURE_FORMATS && !pictureUnreadable && pictureByteCount > 0
        if (!isShown) diagnostics += RtfDiagnostic.UnsupportedImage(format)
        addPicture(
            data = if (isShown) RtfImageData(pictureBytes.copyOf(pictureByteCount)) else null,
            widthTwips = scaled(pictureWidthTwips, pictureScaleX),
            heightTwips = scaled(pictureHeightTwips, pictureScaleY),
            sourceLine = pictureLine,
        )
        pictureByteCount = 0
    }

    /** Adds a picture to the group that holds it, when that group shows its content. */
    private fun addPicture(data: RtfImageData?, widthTwips: Int, heightTwips: Int, sourceLine: Int) {
        val state = state
        if (state.destination != Destination.Body && state.destination != Destination.Shape) return
        if (hasParagraphContent) endParagraph(state)
        objectHasContent = true
        pictureInParagraph = true
        addBlock(RtfBlock.Image(data, widthTwips, heightTwips, sourceLine), state.inTable)
    }

    private fun scaled(twips: Int, percent: Int): Int =
        if (twips <= 0 || percent <= 0) 0 else (twips.toLong() * percent / 100).coerceAtMost(MAX_PICTURE_TWIPS).toInt()

    /** Whitespace and a byte order mark may come before the header. */
    private fun isHeaderPadding(source: String, start: Int, end: Int): Boolean {
        for (index in start until end) {
            val char = source[index]
            if (!char.isWhitespace() && char != BYTE_ORDER_MARK) return false
        }
        return true
    }

    /**
     * The URL of a `HYPERLINK` field instruction, or null when the field is not a hyperlink or
     * points to a bookmark inside the document (`HYPERLINK \l "name"`).
     */
    private fun hyperlinkUrl(instruction: CharSequence?): String? {
        val text = instruction?.trim() ?: return null
        if (!text.startsWith(HYPERLINK, ignoreCase = true)) return null
        val arguments = text.substring(HYPERLINK.length).trim()
        if (arguments.startsWith('\\')) return null
        val url = if (arguments.startsWith('"')) {
            arguments.substring(1).substringBefore('"')
        } else {
            arguments.substringBefore(' ')
        }
        return url.takeIf { it.isNotBlank() }
    }

    /** The family of a font that the font table does not classify, from its name. */
    private fun fontFamilyOf(name: String): RtfFontFamily {
        val lowercase = name.lowercase()
        return when {
            MONO_FONT_NAMES.any { it in lowercase } -> RtfFontFamily.Mono
            "sans" in lowercase -> RtfFontFamily.Sans
            SERIF_FONT_NAMES.any { it in lowercase } -> RtfFontFamily.Serif
            else -> RtfFontFamily.Sans
        }
    }

    private enum class Header { ExpectGroup, ExpectWord, Done, NotRtf }

    private enum class Destination(val takesText: Boolean) {
        Body(true),
        ListMarker(true),
        FieldInstruction(true),
        FontTable(true),
        ColorTable(true),
        Picture(true),

        /** Inside `\upr`: everything is skipped up to `\ud`, which holds the Unicode version. */
        Unicode(false),

        /** Inside `\object`: only its `\result` is read. */
        Object(false),

        /** Inside `\shp`: only its picture and the text of its text box are read. */
        Shape(false),
        Skip(false),
    }

    private class RtfFont(
        val family: RtfFontFamily,
        val charset: Charset?,
        val glyphs: Map<Int, Char>?,
    )

    /**
     * The properties that a group saves and restores.
     *
     * @property unicodeSkip the `\ucN` value: how many fallback characters follow each `\uN`
     * @property field the instruction text of the field the group is in, when it is in one
     * @property outerDestination the destination to go back to at `\ud`
     */
    private class GroupState(
        var chars: RtfCharProps = RtfCharProps(),
        var paragraph: RtfParagraphProps = DEFAULT_PARAGRAPH,
        var destination: Destination = Destination.Body,
        var outerDestination: Destination = Destination.Body,
        var unicodeSkip: Int = 1,
        var font: RtfFont? = null,
        var hidden: Boolean = false,
        var deleted: Boolean = false,
        var caps: Boolean = false,
        var inTable: Boolean = false,
        var field: StringBuilder? = null,
    ) {
        fun copy() = GroupState(
            chars, paragraph, destination, outerDestination, unicodeSkip, font, hidden, deleted, caps,
            inTable, field,
        )
    }

    private companion object {
        const val HEADER_WORD = "rtf"
        const val HYPERLINK = "HYPERLINK"
        const val UNKNOWN_PICTURE_FORMAT = "unknown"
        const val MAX_GROUP_DEPTH = 1000
        const val CODE_PAGE_MAC_ROMAN = 10000
        const val CODE_PAGE_PC = 437
        const val CODE_PAGE_PCA = 850
        const val OPAQUE = 0xFF shl 24
        const val REPLACEMENT = '\uFFFD'
        const val BYTE_ORDER_MARK = '\uFEFF'

        /** Word writes a character of a symbol font as U+F000 plus the glyph index. */
        val SYMBOL_FONT_UNITS = 0xF000..0xF0FF
        const val SYMBOL_FONT_NAME = "Symbol"
        val DEFAULT_PARAGRAPH = RtfParagraphProps()

        /**
         * The maximum number of characters in one paragraph. It is equal to the chunk size of
         * the plain text view, because the layout of a longer text in one step can block the
         * main thread for seconds.
         */
        const val MAX_PARAGRAPH_CHARS = MAX_TEXT_MEASURE_CHARS
        const val MAX_TABLE_ROWS = 50

        const val MAX_PICTURE_BYTES = 5 * 1024 * 1024
        const val INITIAL_PICTURE_BYTES = 4096

        /** 22 inches, the largest page of Word. A larger size is an error of the file. */
        const val MAX_PICTURE_TWIPS = 31_680L

        /** The picture formats that the preview decodes. */
        val SHOWN_PICTURE_FORMATS = setOf("png", "jpeg")
        val PICTURE_FORMATS = mapOf(
            "pngblip" to "png",
            "jpegblip" to "jpeg",
            "emfblip" to "emf",
            "wmetafile" to "wmf",
            "dibitmap" to "dib",
            "wbitmap" to "dib",
            "macpict" to "pict",
        )

        val MONO_FONT_NAMES = listOf("courier", "consolas", "menlo", "monaco", " mono")
        val SERIF_FONT_NAMES = listOf(
            "times", "georgia", "garamond", "cambria", "palatino", "baskerville", "serif", "mincho",
        )

        /** Destinations whose content is not part of the document text. */
        val SKIPPED_DESTINATIONS = hashSetOf(
            "stylesheet", "info", "listtable", "listoverridetable", "listpicture",
            "header", "headerl", "headerr", "headerf", "footer", "footerl", "footerr", "footerf",
            "footnote", "annotation", "atnid", "atnauthor", "atndate", "atnref", "atrfstart", "atrfend",
            "ftnsep", "ftnsepc", "ftncn", "aftnsep", "aftnsepc", "aftncn",
            "bkmkstart", "bkmkend", "xe", "tc", "rxe", "pn", "pntxtb", "pntxta",
            "nonshppict", "nonesttables", "filetbl", "revtbl", "rsidtbl", "pgdsctbl", "generator",
            "template", "private", "themedata", "colorschememapping", "datastore", "latentstyles",
            "xmlnstbl",
        )
    }
}
