package mega.privacy.android.feature.texteditor.components.rtf

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mega.privacy.android.feature.texteditor.components.MAX_TEXT_MEASURE_CHARS
import mega.privacy.android.feature.texteditor.components.MarkdownColors

/** Draws one block of an [RtfDocument]. */
@Composable
internal fun RtfBlockView(
    block: RtfBlock,
    colors: MarkdownColors,
    imagePlaceholder: String,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (block) {
        is RtfBlock.Paragraph -> RtfParagraphView(block, colors, onLinkClick, modifier)
        is RtfBlock.Table -> RtfTableView(block, colors, imagePlaceholder, onLinkClick, modifier)
        is RtfBlock.Image -> RtfImageView(block, colors, imagePlaceholder, modifier)
        is RtfBlock.PageBreak -> HorizontalDivider(
            color = colors.divider,
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = PageBreakSpacing)
                .testTag(RTF_PAGE_BREAK_TAG),
        )
    }
}

/**
 * A paragraph with the indents, spacing and alignment of the file. A list item shows the marker
 * that the file stores for it in a column before the text, so that wrapped lines align with the
 * first line.
 */
@Composable
private fun RtfParagraphView(
    paragraph: RtfBlock.Paragraph,
    colors: MarkdownColors,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val props = paragraph.props
    val body = MaterialTheme.typography.bodyMedium
    val currentOnLinkClick = rememberUpdatedState(onLinkClick)
    val text = remember(paragraph, colors, body.fontSize) {
        paragraph.toAnnotatedString(colors, body.fontSize) { currentOnLinkClick.value(it) }
    }
    val marker = paragraph.listMarker
    val hanging = twipsToDp(-props.firstLineTwips).coerceAtLeast(0.dp)
    val style = body.copy(
        // The line height of the theme fits the body size only. A paragraph with another size
        // takes the line height of its font.
        lineHeight = if (paragraph.hasDefaultSizeOnly()) body.lineHeight else TextUnit.Unspecified,
        textAlign = props.textAlign(),
        textDirection = if (props.rightToLeft) TextDirection.Rtl else TextDirection.Content,
        textIndent = if (marker == null && props.firstLineTwips > 0) {
            TextIndent(firstLine = twipsToDp(props.firstLineTwips).coerceAtMost(MaxIndent).value.sp)
        } else {
            null
        },
    )
    val start = twipsToDp(props.leftIndentTwips).coerceIn(0.dp, MaxIndent)
    val frame = modifier
        .fillMaxWidth()
        .padding(
            // The marker of a list item sits in the hanging indent, before the left indent.
            start = if (marker == null) start else (start - hanging).coerceAtLeast(0.dp),
            end = twipsToDp(props.rightIndentTwips).coerceIn(0.dp, MaxIndent),
            top = twipsToDp(props.spaceBeforeTwips).coerceIn(0.dp, MaxSpacing),
            bottom = twipsToDp(props.spaceAfterTwips).coerceIn(0.dp, MaxSpacing),
        )
    if (marker == null) {
        RtfText(text, style, colors.text, frame)
    } else {
        Row(modifier = frame) {
            Text(
                text = marker,
                style = body,
                color = colors.text,
                modifier = Modifier.widthIn(min = maxOf(hanging, MinMarkerWidth)),
            )
            RtfText(text, style, colors.text, Modifier.weight(1f))
        }
    }
}

/**
 * Splits [text] into several [Text]s when it is longer than [MAX_TEXT_MEASURE_CHARS], so that
 * no single text measurement blocks the main thread.
 */
@Composable
private fun RtfText(text: AnnotatedString, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    if (text.length <= MAX_TEXT_MEASURE_CHARS) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }
    Column(modifier = modifier) {
        var start = 0
        while (start < text.length) {
            val end = (start + MAX_TEXT_MEASURE_CHARS).coerceAtMost(text.length)
            Text(text = text.subSequence(start, end), style = style, color = color)
            start = end
        }
    }
}

private fun RtfBlock.Paragraph.hasDefaultSizeOnly(): Boolean =
    runs.all { it.style.sizeHalfPoints == RtfCharProps.DEFAULT_SIZE_HALF_POINTS }

private fun RtfParagraphProps.textAlign(): TextAlign = when (alignment) {
    // `Left` is also the value of a paragraph that sets no alignment. Without `rightToLeft`, the
    // text direction comes from the content, so `TextAlign.Start` is used because it starts
    // right-to-left content at the right edge.
    RtfAlignment.Left -> if (rightToLeft) TextAlign.Left else TextAlign.Start
    RtfAlignment.Center -> TextAlign.Center
    RtfAlignment.Right -> TextAlign.Right
    RtfAlignment.Justify -> TextAlign.Justify
}

private fun RtfBlock.Paragraph.toAnnotatedString(
    colors: MarkdownColors,
    bodySize: TextUnit,
    onLinkClick: (String) -> Unit,
): AnnotatedString = buildAnnotatedString {
    for (run in runs) {
        val span = run.style.toSpanStyle(colors, bodySize)
        val link = run.style.link
        if (link == null) {
            withStyle(span) { append(run.text) }
        } else {
            withLink(
                LinkAnnotation.Url(
                    url = link,
                    styles = TextLinkStyles(span),
                    linkInteractionListener = { onLinkClick(link) },
                ),
            ) { append(run.text) }
        }
    }
}

/**
 * Maps the formatting of a run to a [SpanStyle]. A property with its default value stays
 * unspecified, so that the run takes it from the paragraph style.
 *
 * Pure black and pure white text take the text colour of the theme, because word processors
 * write black for ordinary text and black is not readable on a dark background, as white is not
 * on a light background. A white highlight is left out, because white is the page colour of a
 * word processor and would show as a white box in the dark theme. A link without a colour of
 * its own takes the link colour of the theme,
 * and highlighted text without a colour of its own is black or white, whichever contrasts with
 * the highlight.
 */
private fun RtfCharProps.toSpanStyle(colors: MarkdownColors, bodySize: TextUnit): SpanStyle {
    val isShifted = baseline != RtfBaseline.Normal
    val scale = sizeHalfPoints.toFloat() / RtfCharProps.DEFAULT_SIZE_HALF_POINTS *
            if (isShifted) ShiftedSizeScale else 1f
    val textColor = color?.takeUnless { it == BLACK || it == WHITE }
    val background = highlight?.takeUnless { it == WHITE }?.let { Color(it) }
    return SpanStyle(
        color = when {
            textColor != null -> Color(textColor)
            link != null -> colors.link
            // The text colour of the theme can be unreadable on the highlight of the file, such
            // as white text on yellow in the dark theme.
            background != null -> if (background.luminance() > 0.5f) Color.Black else Color.White
            else -> Color.Unspecified
        },
        background = background ?: Color.Unspecified,
        fontSize = if (scale == 1f) {
            TextUnit.Unspecified
        } else {
            (bodySize.value * scale).coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP).sp
        },
        fontWeight = if (bold) FontWeight.Bold else null,
        fontStyle = if (italic) FontStyle.Italic else null,
        fontFamily = when (family) {
            RtfFontFamily.Sans -> null
            RtfFontFamily.Serif -> FontFamily.Serif
            RtfFontFamily.Mono -> FontFamily.Monospace
        },
        baselineShift = when (baseline) {
            RtfBaseline.Normal -> null
            RtfBaseline.Super -> BaselineShift.Superscript
            RtfBaseline.Sub -> BaselineShift.Subscript
        },
        textDecoration = when {
            underline && strikethrough ->
                TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))

            underline -> TextDecoration.Underline
            strikethrough -> TextDecoration.LineThrough
            else -> null
        },
    )
}

/**
 * Converts a length that the file gives in twips to dp. A twip is a paper unit (1440 twips per
 * inch, so 9 twips per dp at true size). The preview shows lengths at 60% of the true size,
 * which is the same scale that shows 12 pt text at the body size.
 */
internal fun twipsToDp(twips: Int): Dp = (twips / TWIPS_PER_DP).dp

internal const val RTF_PAGE_BREAK_TAG = "rtf_preview:page_break"

private const val TWIPS_PER_DP = 15f
private const val MIN_FONT_SIZE_SP = 10f
private const val MAX_FONT_SIZE_SP = 40f
private const val ShiftedSizeScale = 0.7f
private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private val MaxIndent = 120.dp
private val MaxSpacing = 48.dp
private val MinMarkerWidth = 24.dp
private val PageBreakSpacing = 12.dp
