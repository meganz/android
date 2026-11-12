package mega.privacy.android.feature.texteditor.components.rtf

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.texteditor.components.DocumentPreviewScaffold
import mega.privacy.android.feature.texteditor.components.rememberMarkdownColors

/**
 * Read-only view of an RTF document that [RtfParser] parsed: paragraphs with their formatting,
 * list markers, links and page breaks. Text selection, scrolling and the mapping between the
 * scroll position and a source line work as in the Markdown preview, because both use
 * [DocumentPreviewScaffold].
 *
 * @param lazyListState hoisted by the caller so that the scroll position survives leaving and
 *   re-entering the preview
 * @param restoreLine a line of the RTF source to scroll to, or null
 * @param onTopLine reports the line of the RTF source at the top of the viewport
 * @param onLinkClick called with the URL of a link that the user taps
 */
@Composable
fun RtfPreview(
    document: RtfDocument,
    lazyListState: LazyListState,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    restoreLine: Int? = null,
    onRestoreConsumed: () -> Unit = {},
    onTopLine: (Int) -> Unit = {},
) {
    val colors = rememberMarkdownColors()
    val charCount = remember(document) { document.charCount() }
    DocumentPreviewScaffold(
        blocks = document.blocks,
        charCount = charCount,
        startLine = { it.sourceLine },
        lazyListState = lazyListState,
        textColor = colors.text,
        modifier = modifier,
        restoreLine = restoreLine,
        onRestoreConsumed = onRestoreConsumed,
        onTopLine = onTopLine,
    ) { block, blockModifier ->
        RtfBlockView(
            block = block,
            colors = colors,
            onLinkClick = onLinkClick,
            modifier = blockModifier,
        )
    }
}

@CombinedThemePreviews
@Composable
private fun RtfPreviewPreview() {
    AndroidThemeForPreviews {
        val document = remember {
            RtfParser().apply {
                feed(
                    listOf(
                        "{\\rtf1\\ansi\\pard\\qc\\b\\fs36 Quarterly report\\par",
                        "\\pard\\plain Plain, {\\b bold}, {\\i italic} and {\\ul underlined} text.\\par",
                        "{\\listtext 1.\\tab}\\pard\\fi-360\\li720 First item\\par",
                        "{\\listtext 2.\\tab}\\pard\\fi-360\\li720 Second item\\par}",
                    ),
                )
            }.finish().document
        }
        RtfPreview(document = document, lazyListState = rememberLazyListState(), onLinkClick = {})
    }
}

private fun RtfDocument.charCount(): Int = blocks.sumOf { block ->
    if (block is RtfBlock.Paragraph) block.runs.sumOf { it.text.length } else 0
}
