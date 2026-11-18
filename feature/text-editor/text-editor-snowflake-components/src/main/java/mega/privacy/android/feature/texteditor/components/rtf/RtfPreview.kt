package mega.privacy.android.feature.texteditor.components.rtf

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.texteditor.components.DocumentPreviewScaffold
import mega.privacy.android.feature.texteditor.components.rememberMarkdownColors

/**
 * Read-only view of an RTF document that [RtfParser] parsed: paragraphs with their formatting,
 * list markers, links, tables, pictures and page breaks. Text selection, scrolling and the mapping between the
 * scroll position and a source line work as in the Markdown preview, because both use
 * [DocumentPreviewScaffold].
 *
 * @param lazyListState hoisted by the caller so that the scroll position survives leaving and
 *   re-entering the preview
 * @param restoreLine a line of the RTF source to scroll to, or null
 * @param onTopLine reports the line of the RTF source at the top of the viewport
 * @param onLinkClick called with the URL of a link that the user taps
 * @param imagePlaceholder the text to show in place of a picture that cannot be shown
 */
@Composable
fun RtfPreview(
    document: RtfDocument,
    lazyListState: LazyListState,
    onLinkClick: (String) -> Unit,
    imagePlaceholder: String,
    modifier: Modifier = Modifier,
    restoreLine: Int? = null,
    onRestoreConsumed: () -> Unit = {},
    onTopLine: (Int) -> Unit = {},
) {
    val colors = rememberMarkdownColors()
    val charCount = remember(document) { document.charCount() }
    val tableLayouts = rememberSaveable(
        document,
        saver = listSaver(
            save = { layouts -> document.blocks.mapNotNull { layouts[it] }.distinct().map { it.scrollState.value } },
            restore = { scrollPositions -> document.blocks.tableLayouts(scrollPositions) },
        ),
    ) { document.blocks.tableLayouts() }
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
            imagePlaceholder = imagePlaceholder,
            onLinkClick = onLinkClick,
            modifier = blockModifier,
            tableLayout = tableLayouts[block],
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
        RtfPreview(
            document = document,
            lazyListState = rememberLazyListState(),
            onLinkClick = {},
            imagePlaceholder = "Image not supported",
        )
    }
}

private fun RtfDocument.charCount(): Int = blocks.sumOf { it.charCount() }

private fun RtfBlock.charCount(): Int = when (this) {
    is RtfBlock.Paragraph -> runs.sumOf { it.text.length }
    // A cell counts as at least CELL_MIN_CHAR_COUNT characters, so that a table with many
    // short cells exceeds the limit of the full selection path too.
    is RtfBlock.Table -> rows.sumOf { row ->
        row.cells.sumOf { cell -> maxOf(CELL_MIN_CHAR_COUNT, cell.blocks.sumOf { it.charCount() }) }
    }
    // A picture counts as PICTURE_CHAR_COUNT characters, so that a document with many pictures
    // exceeds the limit of the full selection path and shows in the virtualized list, which
    // decodes only the pictures on screen.
    is RtfBlock.Image -> PICTURE_CHAR_COUNT
    is RtfBlock.PageBreak -> 0
}

private const val PICTURE_CHAR_COUNT = 5_000
private const val CELL_MIN_CHAR_COUNT = 100
