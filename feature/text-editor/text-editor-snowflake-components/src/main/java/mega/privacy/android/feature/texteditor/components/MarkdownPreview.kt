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
import mega.privacy.android.feature.texteditor.components.markdown.frontMatterLength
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
    // The body is parsed on its own, so its line numbers start again at the front matter.
    val firstBodyLine = remember(content) { frontMatterLineCount(content) }
    CompositionLocalProvider(LocalMarkdownScrollStates provides blockScrollStates) {
        DocumentPreviewScaffold(
            blocks = blocks,
            charCount = content.length,
            startLine = { it.startLine() + firstBodyLine },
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

/**
 * Parses [content] and returns its top-level block nodes (document children).
 *
 * Front matter is file metadata, not content, so only the body is parsed. Filtering the nodes
 * of the whole document instead would drop real content, because CommonMark can read the
 * metadata and the text under it as one block.
 */
internal fun parseTopLevelBlocks(content: String): List<Node> {
    val document = markdownParser.parse(content.substring(frontMatterLength(content)))
    return buildList {
        var node = document.firstChild
        while (node != null) {
            add(node)
            node = node.next
        }
    }
}

/** Lines of front matter that [parseTopLevelBlocks] left out, which source lines count again. */
internal fun frontMatterLineCount(content: String): Int {
    val length = frontMatterLength(content)
    if (length == 0) return 0
    return content.substring(0, length).count { it == '\n' } + 1
}
