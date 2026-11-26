package mega.privacy.android.shared.original.core.ui.controls.chat.messages

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.LocalContentColor
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.SnackbarHostState
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.core.R
import mega.privacy.android.shared.original.core.ui.controls.chat.messages.format.Format
import mega.privacy.android.shared.original.core.ui.controls.chat.messages.format.FormatTag
import mega.privacy.android.shared.original.core.ui.controls.chat.messages.format.FormatType
import mega.privacy.android.shared.original.core.ui.controls.layouts.LocalSnackBarHostStateOriginal
import mega.privacy.android.shared.original.core.ui.controls.text.megaSpanStyle
import mega.privacy.android.shared.original.core.ui.theme.extensions.conditional
import mega.privacy.android.shared.original.core.ui.theme.robotoMono
import mega.privacy.android.shared.original.core.ui.theme.textColor
import mega.privacy.android.shared.original.core.ui.utils.showAutoDurationSnackbar


/**
 * Message text view.
 * Display the message text with the correct format.
 * If the message is edited, it will display a text indicating that the message was edited.
 */
@Composable
fun MessageText(
    message: String,
    isEdited: Boolean,
    links: List<String>,
    interactionEnabled: Boolean,
    onLinkClicked: (String) -> String?,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: TextColor? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    MessageTextView(
        message = message,
        isEdited = isEdited,
        links = links,
        interactionEnabled = interactionEnabled,
        onLinkClicked = onLinkClicked,
        onLongClick = onLongClick,
        modifier = modifier,
        style = style,
        color = color,
    )
}

/**
 * Message text view.
 * Display the message text with the correct format.
 */
@Composable
fun MessageText(
    message: String,
    overflow: TextOverflow,
    maxLines: Int,
    color: TextColor?,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    MessageTextView(
        message = message,
        overflow = overflow,
        maxLines = maxLines,
        modifier = modifier,
        style = style,
        color = color,
    )
}

/**
 * Message text view.
 * Display the message text with the correct format.
 * If the message is edited, it will display a text indicating that the message was edited.
 */
@Composable
private fun MessageTextView(
    message: String,
    color: TextColor?,
    modifier: Modifier = Modifier,
    isEdited: Boolean = false,
    links: List<String> = emptyList(),
    interactionEnabled: Boolean = false,
    onLinkClicked: (String) -> String? = { null },
    onLongClick: () -> Unit = { },
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    style: TextStyle = LocalTextStyle.current,
) {
    val uriHandler = LocalUriHandler.current
    val snackbarHostState = LocalSnackBarHostStateOriginal.current
    val failureMessage = stringResource(id = R.string.chat_click_link_in_message_intent_not_available)
    val coroutineScope = rememberCoroutineScope()

    with(message.getMessageText(isEdited = isEdited, links = links)) {
        val onClick: (Int) -> Unit = {
            getStringAnnotations(URL_TAG, it, it).firstOrNull()
                ?.let { annotation -> onLinkClicked(annotation.item) }
                ?.let { link ->
                    coroutineScope.launch {
                        openMessageLink(
                            link = link,
                            uriHandler = uriHandler,
                            snackbarHostState = snackbarHostState,
                            failureMessage = failureMessage,
                        )
                    }
                }
        }
        val layoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }
        val pressIndicator = Modifier.pointerInput(onClick) {
            detectTapGestures(
                onLongPress = { onLongClick() },
            ) { pos ->
                layoutResult.value?.let { layoutResult ->
                    onClick(layoutResult.getOffsetForPosition(pos))
                }
            }
        }
        CompositionLocalProvider(
            LocalContentColor provides if (color == null) {
                LocalContentColor.current
            } else {
                DSTokens.textColor(textColor = color)
            }
        ) {
            Text(
                text = this,
                modifier = modifier.conditional(interactionEnabled) {
                    then(pressIndicator)
                },
                style = style,
                maxLines = maxLines,
                overflow = overflow,
                onTextLayout = { layoutResult.value = it }
            )
        }
    }
}

/**
 * Get message text
 *
 * @param isEdited
 */
@Composable
fun String.getMessageText(
    isEdited: Boolean,
) = buildAnnotatedString {
    append(this@getMessageText)
    getEditedIndicator(isEdited = isEdited)?.let { append(it) }
}


/**
 * Get message text
 *
 * @param isEdited
 */
@Composable
fun String.getMessageText(
    isEdited: Boolean,
    links: List<String> = emptyList(),
): AnnotatedString {
    // The format parse is expensive, so do it again only when the message or its links change.
    val formattedText = remember(this, links) {
        runCatching { toFormattedText(links) }.getOrElse { AnnotatedString(this) }
    }
    return buildAnnotatedString {
        append(formattedText)
        getEditedIndicator(isEdited = isEdited)?.let { append(it) }
    }
}

@Composable
private fun getEditedIndicator(isEdited: Boolean): AnnotatedString? =
    if (isEdited) {
        buildAnnotatedString {
            append(" ")
            withStyle(
                style = megaSpanStyle(
                    fontStyle = FontStyle.Italic,
                    fontSize = 8.sp,
                )
            ) {
                append(stringResource(id = R.string.edited_message_text))
            }
        }
    } else {
        null
    }

/**
 * Apply the correct format to the text. A tag character inside a link is part of the link, so it
 * is not a tag.
 *
 * @param links Links found in the text, with one entry for each occurrence in the text.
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
                isMultiQuote -> 3
                isOnlyLink -> 0
                else -> format.type.size - (if (format.type.contains(FormatType.Link)) 1 else 0)
            })
            val isStartOfNextFormat = index < formatList.size - 1
                    && format.formatEnd == formatList[index + 1].formatStart

            if (!isEndOfText && !isStartOfNextFormat) {
                // Append the text between the current format and the next one
                val startIndex = format.formatEnd + when {
                    isMultiQuote -> 3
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
 * Removes the first pair of formats where the second format starts directly after the opening
 * tag of the first one, because [compactInnerFormats] cannot merge such a pair.
 * A link that a tag wraps also starts directly after the tag, but it is valid, so pairs with a
 * link are kept.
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
        FormatType.MultiQuote -> FormatTag.Quote.tag.toString().repeat(3)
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

        val indexAfterFormat = index + formatTypeList.size + if (isMultiQuote) 2 else 0
        val indexBeforeFormat = endIndex - formatTypeList.size

        if (isMultiQuote || (this[indexAfterFormat] != '\n' && this[indexBeforeFormat] != '\n')) {
            Format(
                formatStart = index,
                formatEnd = endIndex,
                type = formatTypeList,
                sentenceStart = if (isMultiQuote) index + 3 else index + formatTypeList.size,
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
    val formatCharsSize = if (isMultiQuote) 3 else 1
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

    // No final format char found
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
    find { format ->
        with(format) {
            when {
                type.first() == FormatType.MultiQuote -> index in formatStart + 1 until formatEnd + 3
                type.size > 1 -> index in formatStart + 1 until formatStart + type.size
                        || index in formatEnd - (type.size - 1) until formatEnd + 1

                else -> formatEnd == index
            }
        }
    }?.let { true } ?: false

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
        // An empty link matches at index 0 and has no text to annotate.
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

    while (first <= last && FormatTag.entries.any { it.tag == this[first] }) {
        first += 1
    }

    while (first <= last && FormatTag.entries.any { it.tag == this[last] }) {
        last -= 1
    }

    return if (first <= last) substring(first, last + 1) else ""
}

/**
 * Tries to open a link with the [uriHandler].
 * If the link cannot be opened, it shows [failureMessage] in a snackbar.
 *
 * This function suspends until the snackbar is dismissed, thus call it from a coroutine that
 * does not depend on composition state, for example a scope from rememberCoroutineScope.
 */
suspend fun openMessageLink(
    link: String,
    uriHandler: UriHandler,
    snackbarHostState: SnackbarHostState?,
    failureMessage: String,
) {
    runCatching {
        uriHandler.openUri(link.completeURLProtocol())
    }.onFailure {
        snackbarHostState?.showAutoDurationSnackbar(failureMessage)
    }
}

/**
 * Adds URL protocol if required
 */
private fun String.completeURLProtocol() =
    if (this.toUri().scheme.isNullOrBlank()) "http://$this"
    else this

private fun String.applyFormat(
    format: Format,
) = buildAnnotatedString {
    with(format) {
        val isLink = type.contains(FormatType.Link)
        if (isLink) {
            pushStringAnnotation(
                tag = URL_TAG,
                annotation = substring(sentenceStart, sentenceEnd)
            )
        }
        withStyle(
            style = SpanStyle(
                fontWeight = FontWeight.Bold.takeIf { type.contains(FormatType.Bold) },
                fontStyle = FontStyle.Italic.takeIf { type.contains(FormatType.Italic) },
                textDecoration = TextDecoration.LineThrough.takeIf { type.contains(FormatType.Strikethrough) }
                    ?: TextDecoration.Underline.takeIf { isLink },
                fontFamily = robotoMono.takeIf {
                    type.contains(FormatType.Quote) || type.contains(FormatType.MultiQuote)
                }
            )
        ) {
            val sentence = substring(sentenceStart, sentenceEnd)
            append(sentence)
        }
        if (isLink) {
            pop()
        }
    }
}

private const val URL_TAG = "URL"