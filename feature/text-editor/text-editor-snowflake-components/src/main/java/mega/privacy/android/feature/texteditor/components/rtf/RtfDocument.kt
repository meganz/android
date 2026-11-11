package mega.privacy.android.feature.texteditor.components.rtf

import androidx.compose.runtime.Immutable

/**
 * An RTF file read into the blocks the text editor shows.
 *
 * @property blocks the paragraphs and page breaks, in file order
 * @property diagnostics what [RtfParser] could not show, each kind once
 */
@Immutable
data class RtfDocument(
    val blocks: List<RtfBlock>,
    val diagnostics: List<RtfDiagnostic>,
)

/** What [RtfParser.finish] returns. */
data class RtfParseResult(
    val document: RtfDocument,
    /** False when the text does not start with an RTF header; [document] then has no blocks. */
    val isRtf: Boolean,
)

@Immutable
sealed interface RtfBlock {

    /** 0-based line of the fed text where the first character of the block was read. */
    val sourceLine: Int

    /**
     * @property runs the text of the paragraph; empty for a blank line
     * @property listMarker the marker the writer stored for a list item, such as a bullet or
     *   `1.`, without the tab that follows it; null when the paragraph is not a list item
     */
    data class Paragraph(
        val runs: List<RtfRun>,
        val props: RtfParagraphProps,
        val listMarker: String?,
        override val sourceLine: Int,
    ) : RtfBlock

    data class PageBreak(override val sourceLine: Int) : RtfBlock
}

/**
 * A stretch of text with one formatting.
 *
 * @property text a line break inside the paragraph (`\line`) is `\n` and a tab is `\t`
 */
@Immutable
data class RtfRun(val text: String, val style: RtfCharProps)

/**
 * @property sizeHalfPoints the font size in half points, so 24 is 12 pt
 * @property color ARGB from the colour table of the file; null is the automatic colour
 * @property highlight ARGB background of the run; null is none
 * @property link the URL of the hyperlink the run belongs to; null when it is not a link
 */
@Immutable
data class RtfCharProps(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val baseline: RtfBaseline = RtfBaseline.Normal,
    val sizeHalfPoints: Int = DEFAULT_SIZE_HALF_POINTS,
    val color: Int? = null,
    val highlight: Int? = null,
    val family: RtfFontFamily = RtfFontFamily.Sans,
    val link: String? = null,
) {
    companion object {
        const val DEFAULT_SIZE_HALF_POINTS = 24
    }
}

/**
 * Lengths are in twips (1/1440 inch), as the file stores them.
 *
 * @property firstLineTwips offset of the first line from [leftIndentTwips]; negative for a
 *   hanging indent
 * @property listLevel 0-based nesting level of a list item; null when the paragraph is not in
 *   a list
 */
@Immutable
data class RtfParagraphProps(
    val alignment: RtfAlignment = RtfAlignment.Left,
    val leftIndentTwips: Int = 0,
    val rightIndentTwips: Int = 0,
    val firstLineTwips: Int = 0,
    val spaceBeforeTwips: Int = 0,
    val spaceAfterTwips: Int = 0,
    val listLevel: Int? = null,
    val rightToLeft: Boolean = false,
)

enum class RtfBaseline { Normal, Super, Sub }

enum class RtfFontFamily { Sans, Serif, Mono }

enum class RtfAlignment { Left, Center, Right, Justify }

sealed interface RtfDiagnostic {

    /** The text does not start with an RTF header. */
    data object NotRtf : RtfDiagnostic

    /** A picture was left out. [format] is `png`, `jpeg`, `emf`, `wmf`, `dib`, `pict` or `unknown`. */
    data class UnsupportedImage(val format: String) : RtfDiagnostic

    /** An embedded object or a drawing shape was left out. */
    data object SkippedObject : RtfDiagnostic

    /** The text ended inside a group, so the end of the document is missing. */
    data object Truncated : RtfDiagnostic

    /** The file holds raw binary data (`\bin`), which cannot be read exactly from decoded text. */
    data object BinaryData : RtfDiagnostic
}
