package mega.privacy.android.feature.texteditor.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.Node
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser

/**
 * In-house read-only Markdown preview: parses with CommonMark (+ GFM tables) on a background
 * dispatcher (so multi-MB documents don't ANR), then renders each top-level block with our own
 * Compose composables ([MarkdownBlock]). No third-party UI dependency, no size cap.
 *
 * [lazyListState] is hoisted by the caller so the scroll position survives leaving and
 * re-entering the preview (e.g. Preview -> Edit -> Preview).
 *
 * [DocumentPreviewScaffold] owns the text selection, the scrolling and the mapping between the
 * scroll position and a source line.
 */
@Composable
fun MarkdownPreview(
    content: String,
    lazyListState: LazyListState,
    modifier: Modifier = Modifier,
    restoreLine: Int? = null,
    onRestoreConsumed: () -> Unit = {},
    onTopLine: (Int) -> Unit = {},
) {
    val colors = rememberMarkdownColors()
    // A plain map on purpose: an idempotent cache, never observed for recomposition; see
    // LocalMarkdownScrollStates.
    val blockScrollStates = remember(content) { mutableMapOf<Node, ScrollState>() }
    val blocks by produceState<List<Node>?>(initialValue = null, content) {
        value = withContext(Dispatchers.Default) { parseTopLevelBlocks(content) }
    }
    CompositionLocalProvider(LocalMarkdownScrollStates provides blockScrollStates) {
        DocumentPreviewScaffold(
            blocks = blocks,
            charCount = content.length,
            startLine = { it.startLine() },
            lazyListState = lazyListState,
            textColor = colors.text,
            modifier = modifier,
            restoreLine = restoreLine,
            onRestoreConsumed = onRestoreConsumed,
            onTopLine = onTopLine,
        ) { node, blockModifier ->
            MarkdownBlock(node = node, colors = colors, modifier = blockModifier)
        }
    }
}

private val markdownParser: Parser by lazy {
    Parser.builder()
        .extensions(
            listOf(
                TablesExtension.create(),
                StrikethroughExtension.create(),
                TaskListItemsExtension.create(),
            ),
        )
        .includeSourceSpans(IncludeSourceSpans.BLOCKS)
        .build()
}

/** 0-based source line index of a block's first source span (0 if unavailable). */
private fun Node.startLine(): Int = sourceSpans.firstOrNull()?.lineIndex ?: 0

/** Parses [content] and returns its top-level block nodes (document children). */
internal fun parseTopLevelBlocks(content: String): List<Node> {
    val document = markdownParser.parse(content)
    return buildList {
        var node = document.firstChild
        while (node != null) {
            add(node)
            node = node.next
        }
    }
}
