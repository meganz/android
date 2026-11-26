package mega.privacy.android.feature.chat.components.message.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import mega.privacy.android.feature.chat.components.R
import mega.privacy.android.feature.chat.components.message.text.format.Format
import mega.privacy.android.feature.chat.components.message.text.format.FormatTag
import mega.privacy.android.feature.chat.components.message.text.format.FormatType

/**
 * Annotation tag that holds the link of a [FormatType.Link] span in the formatted text.
 */
const val MESSAGE_TEXT_URL_TAG = "URL"

/**
 * Number of quote tags that start or end a multi-line quote.
 */
private const val MULTI_QUOTE_TAG_LENGTH = 3

/**
 * Roboto Mono, used for quotes and multi-line quotes. New core-ui has no monospace font family.
 */
internal val messageMonospaceFontFamily = FontFamily(
    Font(R.font.chat_message_roboto_mono, weight = FontWeight.Normal)
)

/**
 * Applies the chat message format to the text and removes the format tags.
 *
 * Supported tags are `*bold*`, `_italic_`, `~strikethrough~`, `` `quote` `` and
 * ```` ```multi-line quote``` ````. Tags can be nested. Text inside a multi-line quote is not
 * formatted. A single-line tag that contains a line break is shown as plain text. A tag
 * character inside a link is part of the link, so it is not a tag.
 *
 * @param links Links found in the text, for example URLs, emails or phone numbers, with one
 * entry for each occurrence in the text. Each link is underlined and annotated with
 * [MESSAGE_TEXT_URL_TAG].
 * @return The formatted text.
 */
fun String.toFormattedText(
    links: List<String> = emptyList(),
): AnnotatedString {
    val text = this
    val linkFormats = getFormatsFromLinks(links)
    val linkRanges = linkFormats.map { it.formatStart until it.formatEnd }
    val formatList = buildList {
        text.forEachIndexed { index, char ->
            if (linkRanges.any { index in it }) return@forEachIndexed
            when (char) {
                FormatTag.Quote.tag -> {
                    if (text.getOrNull(index + 1) == FormatTag.Quote.tag
                        && text.getOrNull(index + 2) == FormatTag.Quote.tag
                    ) {
                        FormatType.MultiQuote
                    } else {
                        FormatType.Quote
                    }.let { formatType ->
                        text.getFormat(this, index, formatType, linkRanges)
                            ?.let { add(it) }
                    }
                }

                FormatTag.Bold.tag -> text.getFormat(this, index, FormatType.Bold, linkRanges)
                    ?.let { add(it) }

                FormatTag.Italic.tag -> text.getFormat(this, index, FormatType.Italic, linkRanges)
                    ?.let { add(it) }

                FormatTag.Strikethrough.tag ->
                    text.getFormat(this, index, FormatType.Strikethrough, linkRanges)
                        ?.let { add(it) }
            }
        }
        addAll(linkFormats)
    }.sortedBy { it.formatStart }.filterInvalidFormats().compactInnerFormats()

    return buildAnnotatedString {
        if (formatList.isEmpty()) {
            append(text)
            return@buildAnnotatedString
        }

        if (formatList.first().formatStart != 0) {
            append(text.substring(0, formatList.first().formatStart))
        }

        formatList.forEachIndexed { index, format ->
            append(text.applyFormat(format = format))

            val isMultiQuote = format.type.first() == FormatType.MultiQuote
            val isOnlyLink = format.type.size == 1 && format.type.first() == FormatType.Link
            val isEndOfText = format.formatEnd == text.length - (when {
                isMultiQuote -> MULTI_QUOTE_TAG_LENGTH
                isOnlyLink -> 0
                else -> format.type.size - (if (format.type.contains(FormatType.Link)) 1 else 0)
            })
            val isStartOfNextFormat = index < formatList.size - 1
                    && format.formatEnd == formatList[index + 1].formatStart

            if (!isEndOfText && !isStartOfNextFormat) {
                val startIndex = format.formatEnd + when {
                    isMultiQuote -> MULTI_QUOTE_TAG_LENGTH
                    isOnlyLink -> 0
                    else -> 1
                }
                val endIndex =
                    if (index == formatList.size - 1) text.length
                    else formatList[index + 1].formatStart
                append(text.substring(startIndex, endIndex))
            }
        }
    }
}

/**
 * Removes the first pair of tags that are not nested correctly, for example `_~text_~`, where the
 * second tag starts directly after the first tag opens. A link also starts directly after a tag
 * that wraps it, so a pair that contains a link is valid.
 */
private fun List<Format>.filterInvalidFormats(): List<Format> {
    val (currentFormat, nextFormat) = zipWithNext().firstOrNull { (current, next) ->
        current.sentenceStart == next.formatStart
                && FormatType.Link !in current.type
                && FormatType.Link !in next.type
    } ?: return this

    return filter { it != currentFormat && it != nextFormat }
}

/**
 * Merges each inner format into its parent format, and removes each inner format that ends after
 * its parent sentence.
 *
 * The search does not start again at the first format after a change. A format before the changed
 * position has no parent, and a change cannot give it one: a removal only removes candidates, and
 * a merge only adds formats inside the parent sentence. If each change started the search again,
 * a message with many formats would block the main thread for seconds.
 */
private fun List<Format>.compactInnerFormats(): List<Format> {
    val formats = toMutableList()
    var startIndex = 0

    // A merge can add a format, so the merge count is limited to the format count. The limit
    // prevents an endless loop on the main thread.
    repeat(size) {
        startIndex = formats.mergeFirstInnerFormat(startIndex) ?: return formats
    }

    return formats
}

/**
 * Searches from [startIndex] for the first inner format that is fully in its parent sentence,
 * merges it into the parent, and removes the inner formats before it that are not fully in their
 * parent sentence.
 *
 * @return The index where the next search must start, or null when no inner format is left.
 */
private fun MutableList<Format>.mergeFirstInnerFormat(startIndex: Int): Int? {
    var index = startIndex
    while (index < size) {
        val innerFormat = this[index]
        // A link starts at its own sentence start. If it can be its own parent, a link at the
        // start of the list stops the compaction of all the formats after it.
        val parentFormat = firstOrNull {
            it != innerFormat
                    && innerFormat.formatStart >= it.sentenceStart
                    && innerFormat.formatStart < it.sentenceEnd
        }
        when {
            parentFormat == null -> index++
            innerFormat.formatStart >= parentFormat.sentenceStart && innerFormat.formatEnd <= parentFormat.sentenceEnd -> {
                val parentIndex = indexOf(parentFormat)
                val mergedFormats = compactFormats(toList(), innerFormat, parentFormat)
                clear()
                addAll(mergedFormats)
                return minOf(parentIndex, index)
            }

            else -> removeAt(index)
        }
    }

    return null
}

private fun compactFormats(
    initialList: List<Format>,
    innerFormat: Format,
    parentFormat: Format,
): List<Format> {
    if (innerFormat == parentFormat) return initialList

    val isOnlyLink = innerFormat.type.size == 1 && innerFormat.type.first() == FormatType.Link
    if (isOnlyLink) return compactLinkFormat(initialList, innerFormat, parentFormat)

    with(initialList.toMutableList()) {
        remove(innerFormat)
        remove(parentFormat)
        if (innerFormat.formatStart > parentFormat.sentenceStart) {
            add(
                Format(
                    formatStart = parentFormat.formatStart,
                    formatEnd = innerFormat.formatStart,
                    type = parentFormat.type,
                    sentenceStart = parentFormat.sentenceStart,
                    sentenceEnd = innerFormat.formatStart,
                )
            )
        }
        add(
            Format(
                formatStart = innerFormat.formatStart,
                formatEnd = innerFormat.formatEnd,
                type = parentFormat.type.toMutableList().apply { addAll(innerFormat.type) },
                sentenceStart = innerFormat.formatStart + innerFormat.type.size,
                sentenceEnd = innerFormat.formatEnd - (innerFormat.type.size - 1),
            )
        )
        if (innerFormat.formatEnd < parentFormat.sentenceEnd) {
            add(
                Format(
                    formatStart = innerFormat.formatEnd,
                    formatEnd = parentFormat.formatEnd,
                    type = parentFormat.type,
                    sentenceStart = innerFormat.formatEnd + 1,
                    sentenceEnd = parentFormat.sentenceEnd
                ),
            )
        }

        return sortedBy { it.formatStart }
    }
}

/**
 * Merges a link into the format that contains it.
 *
 * A link has no tags, so its sentence is the same as its format range. The link can fill all of
 * the parent sentence or only a part of it. The parts of the parent sentence before and after the
 * link keep the parent format. The format at each outer edge of the parent sentence keeps the
 * parent tag position, so the text after the parent tags starts at the correct index.
 */
private fun compactLinkFormat(
    initialList: List<Format>,
    linkFormat: Format,
    parentFormat: Format,
): List<Format> {
    val linkStartsParentSentence = linkFormat.formatStart == parentFormat.sentenceStart
    val linkEndsParentSentence = linkFormat.formatEnd == parentFormat.sentenceEnd

    with(initialList.toMutableList()) {
        remove(linkFormat)
        remove(parentFormat)
        if (!linkStartsParentSentence) {
            add(
                Format(
                    formatStart = parentFormat.formatStart,
                    formatEnd = linkFormat.formatStart,
                    type = parentFormat.type,
                    sentenceStart = parentFormat.sentenceStart,
                    sentenceEnd = linkFormat.formatStart,
                )
            )
        }
        add(
            Format(
                formatStart = if (linkStartsParentSentence) parentFormat.formatStart else linkFormat.formatStart,
                formatEnd = if (linkEndsParentSentence) parentFormat.formatEnd else linkFormat.formatEnd,
                type = parentFormat.type + linkFormat.type,
                sentenceStart = linkFormat.formatStart,
                sentenceEnd = linkFormat.formatEnd,
            )
        )
        if (!linkEndsParentSentence) {
            add(
                Format(
                    formatStart = linkFormat.formatEnd,
                    formatEnd = parentFormat.formatEnd,
                    type = parentFormat.type,
                    sentenceStart = linkFormat.formatEnd,
                    sentenceEnd = parentFormat.sentenceEnd,
                )
            )
        }

        return sortedBy { it.formatStart }
    }
}

private fun String.getFormat(
    formatList: List<Format>,
    index: Int,
    formatType: FormatType,
    linkRanges: List<IntRange>,
) =
    when (formatType) {
        FormatType.Bold -> FormatTag.Bold.tag.toString()
        FormatType.Italic -> FormatTag.Italic.tag.toString()
        FormatType.Strikethrough -> FormatTag.Strikethrough.tag.toString()
        FormatType.Quote -> FormatTag.Quote.tag.toString()
        FormatType.MultiQuote -> FormatTag.Quote.tag.toString().repeat(MULTI_QUOTE_TAG_LENGTH)
        FormatType.Link -> null
    }?.let { tag ->
        if (formatList.isAlreadyPartOfAFormat(index)) {
            return@let null
        }

        val isMultiQuote = formatType == FormatType.MultiQuote
        val endIndex = getEndFormatIndex(tag, isMultiQuote, index, linkRanges) ?: return@let null

        val formatTypeList = buildList {
            add(formatType)

            if (!isMultiQuote) {
                var newStartIndex = index + 1
                var newEndIndex = endIndex - 1
                var newFormat = findExtraFormatTypes(this@getFormat, newStartIndex, newEndIndex)

                while (newFormat != null) {
                    add(newFormat)
                    newStartIndex += 1
                    newEndIndex -= 1
                    newFormat = findExtraFormatTypes(this@getFormat, newStartIndex, newEndIndex)
                }
            }
        }

        val indexAfterFormat = index + formatTypeList.size + if (isMultiQuote) MULTI_QUOTE_TAG_LENGTH - 1 else 0
        val indexBeforeFormat = endIndex - formatTypeList.size

        if (isMultiQuote || (this[indexAfterFormat] != '\n' && this[indexBeforeFormat] != '\n')) {
            Format(
                formatStart = index,
                formatEnd = endIndex,
                type = formatTypeList,
                sentenceStart = if (isMultiQuote) index + MULTI_QUOTE_TAG_LENGTH else index + formatTypeList.size,
                sentenceEnd = if (isMultiQuote) endIndex else endIndex - (formatTypeList.size - 1),
            )
        } else {
            null
        }
    }

private fun String.getEndFormatIndex(
    tag: String,
    isMultiQuote: Boolean,
    startIndex: Int,
    linkRanges: List<IntRange>,
): Int? {
    val formatCharsSize = if (isMultiQuote) MULTI_QUOTE_TAG_LENGTH else 1
    var endIndex = indexOf(tag, startIndex + formatCharsSize)
    while (endIndex != -1 && linkRanges.any { endIndex in it }) {
        endIndex = indexOf(tag, endIndex + 1)
    }
    val existsStringInFormat = startIndex != endIndex - 1

    if (endIndex != -1 && existsStringInFormat) {
        val breaksSimpleFormat = !isMultiQuote && substring(startIndex, endIndex).contains('\n')

        if (!breaksSimpleFormat) {
            return endIndex
        }
    }

    return null
}

private fun findExtraFormatTypes(
    text: String,
    startIndex: Int,
    endIndex: Int,
): FormatType? {
    if (startIndex >= endIndex || startIndex !in text.indices || endIndex !in text.indices) {
        return null
    }

    val nextStartChar = text[startIndex]
    val previousEndChar = text[endIndex]

    return if (nextStartChar == previousEndChar
        && FormatTag.entries.any { it.tag == nextStartChar }
        && FormatTag.entries.any { it.tag == previousEndChar }
    ) {
        FormatTag.entries.find { it.tag == nextStartChar }?.type
    } else {
        null
    }
}

private fun List<Format>.isAlreadyPartOfAFormat(index: Int) =
    any { format ->
        with(format) {
            when {
                type.first() == FormatType.MultiQuote -> index in formatStart + 1 until formatEnd + MULTI_QUOTE_TAG_LENGTH
                type.size > 1 -> index in formatStart + 1 until formatStart + type.size
                        || index in formatEnd - (type.size - 1) until formatEnd + 1

                else -> formatEnd == index
            }
        }
    }

/**
 * Finds the [Format] of each link. A link that occurs more than once has one entry in [links]
 * for each occurrence, so the search for an entry starts at the end of the previous match of
 * the same link. A match that overlaps a link that was already found is ignored, because
 * overlapping formats cannot be applied.
 */
private fun String.getFormatsFromLinks(links: List<String>): List<Format> = buildList {
    val searchStartByLink = mutableMapOf<String, Int>()
    links.forEach {
        val link = it.getLinkWithoutFormatTags()
        if (link.isEmpty()) return@forEach
        val startIndex =
            this@getFormatsFromLinks.indexOf(link, searchStartByLink[link] ?: 0)
        if (startIndex < 0) return@forEach
        val endIndex = startIndex + link.length
        searchStartByLink[link] = endIndex
        if (any { startIndex < it.formatEnd && it.formatStart < endIndex }) return@forEach
        add(
            Format(
                formatStart = startIndex,
                formatEnd = endIndex,
                type = listOf(FormatType.Link),
                sentenceStart = startIndex,
                sentenceEnd = endIndex,
            )
        )
    }
}

private fun String.getLinkWithoutFormatTags(): String {
    var first = 0
    var last = length - 1

    while (first <= last && this[first].isFormatTag()) {
        first += 1
    }

    while (first <= last && this[last].isFormatTag()) {
        last -= 1
    }

    return if (first <= last) substring(first, last + 1) else ""
}

private fun Char.isFormatTag() = FormatTag.entries.any { it.tag == this }

private fun String.applyFormat(
    format: Format,
) = buildAnnotatedString {
    with(format) {
        val isLink = type.contains(FormatType.Link)
        if (isLink) {
            pushStringAnnotation(
                tag = MESSAGE_TEXT_URL_TAG,
                annotation = substring(sentenceStart, sentenceEnd)
            )
        }
        withStyle(
            style = SpanStyle(
                fontWeight = FontWeight.Bold.takeIf { type.contains(FormatType.Bold) },
                fontStyle = FontStyle.Italic.takeIf { type.contains(FormatType.Italic) },
                textDecoration = TextDecoration.LineThrough.takeIf { type.contains(FormatType.Strikethrough) }
                    ?: TextDecoration.Underline.takeIf { isLink },
                fontFamily = messageMonospaceFontFamily.takeIf {
                    type.contains(FormatType.Quote) || type.contains(FormatType.MultiQuote)
                }
            )
        ) {
            append(substring(sentenceStart, sentenceEnd))
        }
        if (isLink) {
            pop()
        }
    }
}
