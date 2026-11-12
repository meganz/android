package mega.privacy.android.feature.texteditor.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import mega.android.core.ui.components.indicators.LargeInfiniteSpinnerIndicator
import mega.android.core.ui.extensions.delayedTrue
import kotlin.math.roundToInt

/**
 * Read-only view of a document that is a list of blocks, shared by the formatted previews of the
 * text editor. It owns the text selection, the scrolling, the scrollbar and the mapping between
 * the scroll position and a line of the source text. The caller parses the document and draws
 * each block with [block].
 *
 * Text selection has two paths. A document within [FULL_SELECTION_MAX_CHARS] and
 * [FULL_SELECTION_MAX_BLOCKS] renders in a plain [Column] under a single [SelectionContainer]
 * ([FullSelectionPreview]), so a selection can span blocks and Select All covers the whole
 * document. A larger document renders in a virtualized [LazyColumn] where each item hosts its
 * own container, which limits a selection to one block. A single container around a
 * [LazyColumn] crashes because selectables in recycled items cannot be resolved
 * (JetBrains/compose-multiplatform#1280), which is why the chunked source view
 * (TextEditorContent) uses the same per-item structure.
 *
 * @param blocks the blocks of the document, or null while the caller still parses the document;
 *   a spinner shows while `blocks` is null, after a delay of [TextEditorLoadingUiDelay]
 * @param charCount the number of characters of the document, to choose the selection path
 * @param startLine the 0-based line of the source text where a block starts
 * @param lazyListState hoisted by the caller so that the scroll position survives leaving and
 *   re-entering the preview (for example Preview, Edit, Preview)
 * @param textColor the colour of the body text; the selection colours derive from it
 * @param restoreLine a source line to scroll to once the blocks are laid out, or null
 * @param onRestoreConsumed called after the scroll to [restoreLine]
 * @param onTopLine reports the source line at the top of the viewport while the user scrolls
 * @param block draws one block; it must apply the given [Modifier] to its root
 */
@Composable
internal fun <T> DocumentPreviewScaffold(
    blocks: List<T>?,
    charCount: Int,
    startLine: (T) -> Int,
    lazyListState: LazyListState,
    textColor: Color,
    modifier: Modifier = Modifier,
    restoreLine: Int? = null,
    onRestoreConsumed: () -> Unit = {},
    onTopLine: (Int) -> Unit = {},
    block: @Composable (T, Modifier) -> Unit,
) {
    val selectionColors = remember(textColor) {
        TextSelectionColors(
            handleColor = textColor,
            backgroundColor = textColor.copy(alpha = 0.3f),
        )
    }
    // A SelectionContainer only clears its selection on a tap within its own bounds, and has no
    // programmatic clear, so a tap on the empty space around the text never drops it. Bumping this
    // key recreates the containers, which does.
    var selectionResetKey by remember { mutableIntStateOf(0) }
    val fullSelection = blocks != null && blocks.isNotEmpty() &&
            charCount <= FULL_SELECTION_MAX_CHARS && blocks.size <= FULL_SELECTION_MAX_BLOCKS

    if (!fullSelection) {
        // Report the top visible source line (absolute) so the chunked view can land on the same
        // line when switching to Edit: one shared, precise position metric. The first visible
        // block is usually partially scrolled off the top, so interpolate within it by how far it
        // is scrolled.
        LaunchedEffect(lazyListState, blocks) {
            val items = blocks ?: return@LaunchedEffect
            if (items.isEmpty()) return@LaunchedEffect
            snapshotFlow {
                val first = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull()
                Triple(first?.index ?: 0, (-(first?.offset ?: 0)).coerceAtLeast(0), first?.size ?: 0)
            }.collect { (index, scrolledOffPx, sizePx) ->
                val firstLine = items.getOrNull(index)?.let(startLine) ?: 0
                val nextFirstLine = items.getOrNull(index + 1)?.let(startLine) ?: (firstLine + 1)
                val fraction =
                    if (sizePx > 0) (scrolledOffPx.toFloat() / sizePx).coerceIn(0f, 1f) else 0f
                onTopLine(firstLine + (fraction * (nextFirstLine - firstLine)).toInt())
            }
        }

        // Restore to a saved line (from Edit or Continue-Where-Left-Off): scroll to the block that
        // CONTAINS the target line, which is the last block starting at or before it. Using the
        // first block at/after the line would overshoot when the line falls inside a multi-line
        // block.
        LaunchedEffect(blocks, restoreLine) {
            val items = blocks ?: return@LaunchedEffect
            val targetLine = restoreLine ?: return@LaunchedEffect
            if (items.isNotEmpty()) {
                val index = items.indexOfLast { startLine(it) <= targetLine }.coerceAtLeast(0)
                lazyListState.scrollToItem(index)
            }
            onRestoreConsumed()
        }
    }
    CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        // Non-consuming: only a clean tap (one not claimed by text selection, a
                        // link, the scrollbar, or list scrolling) clears the selection, and the
                        // event stays available to the screen's tap-to-reveal-bars handler.
                        if (waitForUpOrCancellation() != null) selectionResetKey++
                    }
                },
        ) {
            when {
                blocks == null -> {
                    // Delayed so the near-instant parse of typical documents does not flash
                    // the spinner for a single frame.
                    val showSpinner by delayedTrue(TextEditorLoadingUiDelay)
                    if (showSpinner) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            LargeInfiniteSpinnerIndicator()
                        }
                    }
                }

                fullSelection -> FullSelectionPreview(
                    blocks = blocks,
                    startLine = startLine,
                    selectionResetKey = selectionResetKey,
                    restoreLine = restoreLine,
                    onRestoreConsumed = onRestoreConsumed,
                    onTopLine = onTopLine,
                    block = block,
                )

                else -> {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        // No top padding: aligns with the collapsing top bar and with the
                        // editors, so switching View <-> Edit does not shift the content.
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 16.dp + WindowInsets.navigationBars
                                .asPaddingValues().calculateBottomPadding(),
                        ),
                    ) {
                        items(blocks.size) { index ->
                            key(selectionResetKey) {
                                SelectionContainer {
                                    block(blocks[index], Modifier)
                                }
                            }
                        }
                    }
                    MarkdownScrollbar(
                        state = lazyListState,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }
        }
    }
}

/**
 * Small-document render path: every block composed eagerly in one scrollable [Column] inside a
 * single [SelectionContainer], so a selection spans blocks and Select All covers the document.
 * Block top offsets are measured into `blockTops` to map the scroll offset to a source line (and
 * back for [restoreLine]), the same line metric the [LazyColumn] path derives from item geometry.
 */
@Composable
private fun <T> FullSelectionPreview(
    blocks: List<T>,
    startLine: (T) -> Int,
    selectionResetKey: Int,
    restoreLine: Int?,
    onRestoreConsumed: () -> Unit,
    onTopLine: (Int) -> Unit,
    modifier: Modifier = Modifier,
    block: @Composable (T, Modifier) -> Unit,
) {
    // Both hoisted above key() below so clearing a selection keeps the scroll position. blockTops
    // is snapshot state because the restore effect below awaits its population through
    // snapshotFlow.
    val scrollState = rememberScrollState()
    val blockTops = remember(blocks) { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(scrollState, blocks) {
        snapshotFlow { scrollState.value }.collect { value ->
            val index = blocks.indices.lastOrNull { (blockTops[it] ?: Int.MAX_VALUE) <= value } ?: 0
            val top = blockTops[index] ?: 0
            val nextTop = blockTops[index + 1]
            val firstLine = startLine(blocks[index])
            val nextFirstLine = blocks.getOrNull(index + 1)?.let(startLine) ?: (firstLine + 1)
            val fraction = if (nextTop != null && nextTop > top) {
                ((value - top).toFloat() / (nextTop - top)).coerceIn(0f, 1f)
            } else {
                0f
            }
            onTopLine(firstLine + (fraction * (nextFirstLine - firstLine)).toInt())
        }
    }

    LaunchedEffect(blocks, restoreLine) {
        val targetLine = restoreLine ?: return@LaunchedEffect
        val index = blocks.indexOfLast { startLine(it) <= targetLine }.coerceAtLeast(0)
        val top = snapshotFlow { blockTops[index] }.filterNotNull().first()
        scrollState.scrollTo(top)
        onRestoreConsumed()
    }

    Box(modifier = modifier.fillMaxSize()) {
        key(selectionResetKey) {
            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        // No top padding: same alignment rule as the LazyColumn path.
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 16.dp + WindowInsets.navigationBars
                                .asPaddingValues().calculateBottomPadding(),
                        ),
                ) {
                    blocks.forEachIndexed { index, item ->
                        block(
                            item,
                            Modifier.onGloballyPositioned {
                                blockTops[index] = it.positionInParent().y.roundToInt()
                            },
                        )
                    }
                }
            }
        }
        MarkdownColumnScrollbar(
            state = scrollState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .navigationBarsPadding(),
        )
    }
}

/**
 * Cross-block text selection requires one [SelectionContainer] around the whole document, which is
 * only safe without item recycling, so it is limited to documents at most this many characters
 * (composed eagerly in a plain [Column]). Sized to the chunked editor's per-chunk cap: eagerly
 * composing one chunk's worth of text is known to be safe (AND-23707). Both caps verified on a
 * Pixel 7; the feature is flag-gated, so lower these first if low-end devices report jank.
 */
private const val FULL_SELECTION_MAX_CHARS = 50_000

/**
 * Companion guard to [FULL_SELECTION_MAX_CHARS] for pathological many-block files (thousands of
 * one-word lines stay under the char cap but would still compose thousands of nodes eagerly).
 */
private const val FULL_SELECTION_MAX_BLOCKS = 500
