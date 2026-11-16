package mega.privacy.android.feature.pdfviewer.presentation.components

import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import android.view.ViewGroup
import android.widget.RelativeLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.viewinterop.AndroidView
import com.github.barteksc.pdfviewer.PDFView
import mega.android.core.ui.theme.notificationsColor
import mega.android.core.ui.theme.supportColor
import mega.android.core.ui.theme.values.NotificationsColor
import mega.android.core.ui.theme.values.SupportColor
import mega.privacy.android.feature.pdfviewer.components.PdfPageTextSelectionColors
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelectionCallbacks
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerError
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerSource
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionDragAnchor
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import mega.privacy.android.feature.pdfviewer.presentation.model.lineMiddleAt
import timber.log.Timber
import java.io.File

/**
 * Composable that renders a PDF document using AndroidView wrapping PDFView.
 *
 * @param pdfUri The URI of the PDF to load (for local/streaming)
 * @param pdfBytes The PDF bytes (for in-memory PDFs like encrypted or linked files)
 * @param currentPage The current page to display (1-indexed)
 * @param password The password for protected PDFs
 * @param highlightPageIndex The page index to highlight (0-indexed)
 * @param highlightPdfRects Pre-calculated screen-coordinate RectFs for highlighting the current selected search match
 * @param allMatchRectsByPage PDF-coordinate RectFs for all matches keyed by 0-based page index;
 *        drawn in a lighter colour so every result is visible at a glance
 * @param scrubProgress 0f..1f drag position; null when not actively dragging
 *                      (still null while merely pressed — see [isScrubPressed]).
 * @param isScrubPressed True while the thumb is pressed or dragged; used to stop an in-flight
 *                       fling on press (mirrors legacy DefaultScrollHandle ACTION_DOWN).
 * @param textSelection The selected text, highlighted on every displayed page it covers
 * @param isTextSelectionMovePending Whether a handle move is still being applied to [textSelection]
 * @param textSelectionCallbacks Actions on the text selection
 * @param onPageChanged Callback when page changes (page: 1-indexed, totalPages)
 * @param onLoadComplete Callback when PDF finishes loading
 * @param onError Callback when an error occurs
 * @param onTap Callback when the PDF is tapped (for toggling toolbar)
 * @param onChromeVisibilityChange Toggles the chrome based on scroll position (shown at the top,
 *        hidden by a fling away from it, see [PdfScrollToHideBehavior]); suppressed during
 *        scrub/zoom.
 * @param modifier Modifier for the composable
 * @param contentPadding The parts of the view that the app bars cover
 * @param toolbarPadding The parts of the view that the text toolbar must not cover: the app bars
 *        and the search bars
 * @param documentInsets The parts of the view that the bars cover. The document starts below the
 *        top inset and ends above the bottom inset, and scrolls under the bars between.
 */
@Composable
internal fun PdfViewerContent(
    pdfUri: Uri?,
    pdfBytes: ByteArray?,
    currentPage: Int,
    password: String?,
    highlightPageIndex: Int?,
    highlightPdfRects: List<RectF>?,
    allMatchRectsByPage: Map<Int, List<RectF>>,
    scrubProgress: Float?,
    isScrubPressed: Boolean,
    textSelection: PdfTextSelection?,
    isTextSelectionMovePending: Boolean,
    textSelectionCallbacks: PdfTextSelectionCallbacks,
    onPageChanged: (Int, Int) -> Unit,
    onLoadComplete: (Int) -> Unit,
    onError: (PdfViewerError) -> Unit,
    onTap: () -> Unit,
    onChromeVisibilityChange: (visible: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    toolbarPadding: PaddingValues = contentPadding,
    documentInsets: PaddingValues = PaddingValues(),
) {
    val density = LocalDensity.current
    // Keep reference to prevent recreation
    val pdfViewRef: MutableState<PDFView?> = remember { mutableStateOf(null) }

    // Mutable refs so the onDrawAll closure (set once at load time) always reads
    // the latest highlight data without needing to re-register the callback.
    val highlightPageIndexRef = remember { mutableIntStateOf(highlightPageIndex ?: -1) }
    val highlightRectsRef: MutableState<List<RectF>?> =
        remember { mutableStateOf(highlightPdfRects) }
    val allMatchRectsByPageRef: MutableState<Map<Int, List<RectF>>> =
        remember { mutableStateOf(allMatchRectsByPage) }

    val highLightColor = supportColor(SupportColor.Warning)
    val allMatchColor = notificationsColor(NotificationsColor.NotificationWarning)

    // Track highlight identity to trigger redraws without using the generic View.tag
    val lastHighlightIdentity = remember { mutableStateOf<Any?>(null) }
    val lastAllMatchIdentity = remember { mutableStateOf<Any?>(null) }

    // Track source identity to detect document changes requiring full reload
    val lastSourceSignature = remember { mutableStateOf<String?>(null) }
    val pageRequests = remember { PageRequestTracker(lastRequestedPage = currentPage - 1) }

    // Refs let the load-time onPageScroll closure read the latest callback / scrub state.
    val scrollToHideBehavior = rememberPdfScrollToHideBehavior()
    val onChromeVisibilityRef = remember { mutableStateOf(onChromeVisibilityChange) }
    val scrubbingRef = remember { mutableStateOf(false) }
    // Previous scrub state, so we can detect when a scrub ends and re-evaluate the chrome.
    val wasScrubbingRef = remember { mutableStateOf(false) }
    // Swallows the library's initial jumpTo(defaultPage) scroll so opening on a restored page
    // doesn't hide the chrome before any user scroll. Re-armed on every (re)load.
    val awaitingInitialPositionRef = remember { mutableStateOf(true) }

    // Paint for the currently-selected match (brighter) and all other matches (lighter).
    // Keyed on their respective colors so they update on theme changes.
    val highlightPaint = remember(highLightColor) {
        Paint().apply {
            color = highLightColor.toArgb()
            style = Paint.Style.FILL
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
    }
    val allMatchPaint = remember(allMatchColor) {
        Paint().apply {
            color = allMatchColor.toArgb()
            style = Paint.Style.FILL
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
    }

    // Read through state, because the PDF view listeners are registered once at load time.
    val currentOnTap by rememberUpdatedState(onTap)
    val currentTextSelectionCallbacks by rememberUpdatedState(textSelectionCallbacks)
    val pendingHandleMove = remember {
        PendingHandleMove<HandleMoveRequest> { move ->
            // A point between or beside pages moves to the nearest page, so the handle does not
            // freeze; in the spacing the end takes the later page and the start the earlier one,
            // so that each goes to the near end of a page.
            val point = pdfViewRef.value?.mapViewToNearestPage(
                move.position.x,
                move.position.y,
                move.handle == SelectionHandle.End,
            ) ?: return@PendingHandleMove false
            currentTextSelectionCallbacks.onSelectionHandleMoved(
                move.handle, move.anchor, point.page, point.x, point.y
            )
            true
        }
    }
    val textSelectionRef = rememberUpdatedState(textSelection)
    val selectionPageBoundsRef = rememberUpdatedState(
        remember(textSelection) { textSelection?.pageRects?.let(::pdfPageBounds).orEmpty() }
    )
    val lastSelectionIdentity = remember { mutableStateOf<Any?>(null) }
    val selectionPaint = remember {
        Paint().apply {
            color = PdfPageTextSelectionColors.backgroundColor.toArgb()
            style = Paint.Style.FILL
        }
    }
    // Pages drawn in the current draw pass, and in the last complete one.
    val pagesInDrawPass = remember { mutableSetOf<Int>() }
    val displayedPagesRef = remember { mutableStateOf(emptySet<Int>()) }
    // Written at the end of every draw pass and read only in the overlay's layout phase, so that
    // scrolling does not recompose this screen.
    val selectionGeometry = remember { mutableStateOf<PdfSelectionGeometry?>(null) }
    val scrollTicks = remember { mutableIntStateOf(0) }

    val hapticFeedback = LocalHapticFeedback.current
    val hasTextSelection = textSelection != null
    val hadTextSelection = remember { mutableStateOf(hasTextSelection) }
    LaunchedEffect(hasTextSelection) {
        // Only a long-press creates a selection where there was none.
        if (hasTextSelection && !hadTextSelection.value) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (!hasTextSelection) pendingHandleMove.clear()
        hadTextSelection.value = hasTextSelection
    }

    // Padding to add around small highlight rects (in pixels)
    val highlightPadding = 4f

    val selectionAutoScroller = remember {
        object : SelectionAutoScroller {
            override fun onStart() {
                pdfViewRef.value?.stopFling()
            }

            override fun scrollBy(dy: Float): Float =
                // The strip offset decreases when the document moves towards its end.
                pdfViewRef.value?.let { -it.scrollStripBy(0f, -dy) } ?: 0f

            override fun onStop() {
                // While it scrolls, the strip loads pages only after each quarter of the view
                // height, so the current page must also be updated when the scroll stops.
                pdfViewRef.value?.loadPageByOffset()
            }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                PDFView(context, null).apply {
                    // Set LayoutParams to ensure proper measurement
                    layoutParams = ViewGroup.LayoutParams(
                        RelativeLayout.LayoutParams.MATCH_PARENT,
                        RelativeLayout.LayoutParams.MATCH_PARENT
                    )
                    // Black in both themes, as in other document and media viewers, so that the
                    // white pages stand out from the margins and the gaps between them.
                    setBackgroundColor(Color.BLACK)
                    pdfViewRef.value = this
                }
            },
            update = { pdfView ->
                // Always update the mutable refs so the onDrawAll closure sees fresh data
                highlightPageIndexRef.intValue = highlightPageIndex ?: -1
                highlightRectsRef.value = highlightPdfRects
                allMatchRectsByPageRef.value = allMatchRectsByPage

                with(density) {
                    pdfView.setDocumentInsets(
                        documentInsets.calculateTopPadding().roundToPx(),
                        documentInsets.calculateBottomPadding().roundToPx(),
                    )
                }

                onChromeVisibilityRef.value = onChromeVisibilityChange
                val scrubbingNow = isScrubPressed || scrubProgress != null
                // Scrub-driven onPageScroll is suppressed, and scrubbing to the top fires no user
                // scroll — so when a scrub ends, re-evaluate the chrome from the final position.
                // Without this, returning to the top via the scrubber never reveals the toolbars.
                if (wasScrubbingRef.value && !scrubbingNow && pdfView.pageCount > 0) {
                    onChromeVisibilityChange(!pdfView.canScrollVertically(-1))
                }
                wasScrubbingRef.value = scrubbingNow
                scrubbingRef.value = scrubbingNow

                // Trigger redraw when current-match highlights change
                if (highlightPdfRects !== lastHighlightIdentity.value) {
                    lastHighlightIdentity.value = highlightPdfRects
                    pdfView.invalidate()
                }

                // Trigger redraw when the all-matches cache gains new pages
                if (allMatchRectsByPage !== lastAllMatchIdentity.value) {
                    lastAllMatchIdentity.value = allMatchRectsByPage
                    pdfView.invalidate()
                }

                // Redraw the highlight, and publish the handle positions, when the selection changes
                if (textSelection !== lastSelectionIdentity.value) {
                    lastSelectionIdentity.value = textSelection
                    pdfView.invalidate()
                }

                // Detect source changes to avoid showing a stale document
                val currentSignature = pdfBytes?.let { "bytes:${it.size}" } ?: pdfUri?.toString()

                // If PDF is already loaded, just handle page navigation or reload on source change
                if (pdfView.pageCount > 0) {
                    if (currentSignature == lastSourceSignature.value) {
                        // Press stops fling without committing a position
                        if (isScrubPressed) {
                            pdfView.stopFling()
                        }
                        val pageToShow = pageRequests.pageToShow(
                            requestedPage = currentPage - 1,
                            viewPage = pdfView.currentPage,
                        )
                        if (scrubProgress != null) {
                            // User is dragging the page indicator - scrub continuously.
                            pdfView.setPositionOffset(scrubProgress.coerceIn(0f, 1f), false)
                        } else if (!isScrubPressed && pageToShow != null) {
                            // Page changed programmatically (e.g. prev/next button). Animate.
                            // !isScrubPressed prevents jumpTo from bouncing back to a stale page when Compose currentPage lags PDFView on press.
                            pdfView.jumpTo(pageToShow, true)
                        }
                        return@AndroidView
                    }
                    // Source changed — recycle and reload below
                    Timber.d("PDF source changed, reloading")
                } else if (currentSignature == lastSourceSignature.value) {
                    // PDF is still loading asynchronously for this source — avoid a second load() call
                    return@AndroidView
                }
                lastSourceSignature.value = currentSignature
                // Re-arm the initial-scroll swallow for the upcoming load.
                awaitingInitialPositionRef.value = true

                // Determine source - bytes take precedence (for encrypted/linked files)
                val config = when {
                    pdfBytes != null -> pdfView.fromBytes(pdfBytes)
                    pdfUri != null -> pdfView.fromUri(pdfUri)
                    else -> {
                        Timber.w("No PDF source available")
                        return@AndroidView
                    }
                }

                config
                    .defaultPage((currentPage - 1).coerceAtLeast(0))
                    .onPageChange { page, pageCount ->
                        // page is 0-indexed from library, convert to 1-indexed
                        onPageChanged(page + 1, pageCount)
                    }
                    .onPageScroll { _, _ ->
                        scrollTicks.intValue++
                        if (awaitingInitialPositionRef.value) {
                            awaitingInitialPositionRef.value = false
                            return@onPageScroll
                        }
                        val atTop = !pdfView.canScrollVertically(-1)
                        val suppressed = scrubbingRef.value || pdfView.isZooming
                        scrollToHideBehavior.onScroll(
                            atTop = atTop,
                            flingSpeed = pdfView.flingSpeed,
                            suppressed = suppressed,
                        )
                            ?.let { visible -> onChromeVisibilityRef.value(visible) }
                    }
                    .onLoad { pageCount ->
                        Timber.d("PDF loaded with $pageCount pages")
                        onLoadComplete(pageCount)
                    }
                    .onError { error ->
                        Timber.e(error, "PDF load error")
                        val pdfError = when {
                            error.message?.contains("password", ignoreCase = true) == true ->
                                PdfViewerError.PasswordProtected

                            else -> PdfViewerError.LoadError(error.message ?: "Unknown error")
                        }
                        onError(pdfError)
                    }
                    .onPageError { page, error ->
                        Timber.e(error, "Cannot load page $page")
                        onError(PdfViewerError.Generic(error))
                    }
                    .onTap {
                        currentOnTap()
                        true // consume the tap
                    }
                    .onLongPress { event ->
                        // A move of the old selection must not change the new one.
                        pendingHandleMove.clear()
                        pdfView.mapViewToPage(event.x, event.y)?.let { point ->
                            currentTextSelectionCallbacks.onTextLongPress(point.page, point.x, point.y)
                        }
                    }
                    .onDrawAll { canvas, pageWidth, pageHeight, displayedPage ->
                        val currentHighlightPage = highlightPageIndexRef.intValue
                        val currentHighlightRects = highlightRectsRef.value

                        // Draw all match rects, skipping the current match so it is drawn
                        // exactly once below with brighter paint.
                        val allRects = allMatchRectsByPageRef.value[displayedPage]
                        if (!allRects.isNullOrEmpty()) {
                            allRects.forEach { pdfRect ->
                                // RectF.equals() uses float ==, safe here because both lists share
                                // coordinates from the same source with no intermediate calculation.
                                if (displayedPage == currentHighlightPage &&
                                    currentHighlightRects?.contains(pdfRect) == true
                                ) return@forEach
                                val canvasRect = pdfView.mapRectToCanvas(
                                    displayedPage, pdfRect, pageWidth, pageHeight
                                )
                                canvasRect.left -= highlightPadding
                                canvasRect.top -= highlightPadding
                                canvasRect.right += highlightPadding
                                canvasRect.bottom += highlightPadding
                                canvas.drawRect(canvasRect, allMatchPaint)
                            }
                        }

                        // Draw the currently-selected match on top with brighter paint.
                        if (displayedPage == currentHighlightPage && !currentHighlightRects.isNullOrEmpty()) {
                            currentHighlightRects.forEach { pdfRect ->
                                val canvasRect = pdfView.mapRectToCanvas(
                                    displayedPage, pdfRect, pageWidth, pageHeight
                                )
                                canvasRect.left -= highlightPadding
                                canvasRect.top -= highlightPadding
                                canvasRect.right += highlightPadding
                                canvasRect.bottom += highlightPadding
                                canvas.drawRect(canvasRect, highlightPaint)
                            }
                        }

                        textSelectionRef.value?.pageRects?.get(displayedPage)?.forEach { pdfRect ->
                            val canvasRect = pdfView.mapRectToCanvas(
                                displayedPage, pdfRect, pageWidth, pageHeight
                            )
                            canvas.drawRect(canvasRect, selectionPaint)
                        }
                        pagesInDrawPass.add(displayedPage)
                    }
                    // Runs after the onDrawAll calls of a pass, so it sees every displayed page.
                    .onDraw { _, _, _, _ ->
                        val displayedPages = pagesInDrawPass.toSet()
                        pagesInDrawPass.clear()
                        displayedPagesRef.value = displayedPages
                        selectionGeometry.value = textSelectionRef.value?.let { selection ->
                            pdfView.selectionGeometry(selection, displayedPages)
                        }
                        // The page of a kept handle move opens on the render thread, which draws
                        // again when it renders, so the move is tried after each draw pass.
                        pendingHandleMove.retry()
                    }
                    .enableAnnotationRendering(true)
                    .password(password)
                    // Compose owns the page indicator; do not attach the legacy Java DefaultScrollHandle.
                    .scrollHandle(null)
                    // In dp: the library converts it to px.
                    .spacing(10)
                    .load()
            },
            onReset = { pdfView ->
                pdfView.recycle()
                pdfViewRef.value = null
            }
        )

        if (textSelection != null) {
            PdfTextSelectionOverlay(
                selection = textSelection,
                geometry = { selectionGeometry.value },
                toolbarBounds = {
                    pdfViewRef.value?.selectionBoundsInView(
                        pageBounds = selectionPageBoundsRef.value,
                        displayedPages = displayedPagesRef.value,
                    )
                },
                scrollTicks = { scrollTicks.intValue },
                onHandleMoved = { handle, anchor, position ->
                    pendingHandleMove.offer(HandleMoveRequest(handle, anchor, position))
                },
                onCopyRequested = { currentTextSelectionCallbacks.onCopyRequested() },
                onSelectAllRequested = { currentTextSelectionCallbacks.onSelectAllRequested() },
                autoScroller = selectionAutoScroller,
                modifier = Modifier.matchParentSize(),
                isMovePending = isTextSelectionMovePending || pendingHandleMove.isPending,
                contentPadding = contentPadding,
                toolbarPadding = toolbarPadding,
            )
        }
    }

    // Cleanup on disposal
    DisposableEffect(Unit) {
        onDispose {
            pdfViewRef.value?.recycle()
            pdfViewRef.value = null
        }
    }
}

/** A handle move in view coordinates, before it is mapped to a page. */
private data class HandleMoveRequest(
    val handle: SelectionHandle,
    val anchor: SelectionDragAnchor?,
    val position: Offset,
)

/**
 * The view position of each selection anchor that is inside the view. Drawn pages include pages
 * kept in the render cache off screen, so the position is checked against the view bounds too.
 */
private fun PDFView.selectionGeometry(
    selection: PdfTextSelection,
    displayedPages: Set<Int>,
): PdfSelectionGeometry {
    val viewBounds = Rect(0f, 0f, width.toFloat(), height.toFloat())
    fun anchorInView(pageIndex: Int, anchor: PointF): Offset? {
        if (pageIndex !in displayedPages) return null
        val point = RectF(anchor.x, anchor.y, anchor.x, anchor.y)
        return mapPageRectToView(pageIndex, point)
            ?.let { Offset(it.centerX(), it.centerY()) }
            ?.takeIf { viewBounds.contains(it) }
    }
    // A drag hits the middle of the line that the handle hangs from, the same for both handles.
    fun hitInView(pageIndex: Int, anchor: Offset?): Offset? {
        anchor ?: return null
        val lines = selection.pageRects[pageIndex].orEmpty()
            .mapNotNull { mapPageRectToView(pageIndex, it) }
        return lineMiddleAt(lines, anchor.x, anchor.y)?.let { (x, y) -> Offset(x, y) }
    }
    val start = anchorInView(selection.start.pageIndex, selection.startAnchor)
    val end = anchorInView(selection.end.pageIndex, selection.endAnchor)
    return PdfSelectionGeometry(
        start = start,
        end = end,
        startHit = hitInView(selection.start.pageIndex, start),
        endHit = hitInView(selection.end.pageIndex, end),
    )
}

/**
 * The union of the selection bounds of the displayed pages, clipped to the view, in view
 * coordinates. Null when no selected text is in view.
 */
private fun PDFView.selectionBoundsInView(
    pageBounds: Map<Int, RectF>,
    displayedPages: Set<Int>,
): Rect? = pageBounds
    .filterKeys { it in displayedPages }
    .mapNotNull { (pageIndex, bounds) -> mapPageRectToView(pageIndex, bounds) }
    .map {
        Rect(
            left = minOf(it.left, it.right),
            top = minOf(it.top, it.bottom),
            right = maxOf(it.left, it.right),
            bottom = maxOf(it.top, it.bottom),
        )
    }
    .reduceOrNull { a, b ->
        Rect(
            left = minOf(a.left, b.left),
            top = minOf(a.top, b.top),
            right = maxOf(a.right, b.right),
            bottom = maxOf(a.bottom, b.bottom),
        )
    }
    ?.intersect(Rect(0f, 0f, width.toFloat(), height.toFloat()))
    ?.takeUnless { it.isEmpty }

/**
 * The bounds of the selection rects of each page, in PDF points with the top above the bottom.
 * The map is computed once per selection, so that a draw pass maps one rect per page.
 */
private fun pdfPageBounds(pageRects: Map<Int, List<RectF>>): Map<Int, RectF> =
    pageRects.filterValues { it.isNotEmpty() }.mapValues { (_, rects) ->
        RectF(
            rects.minOf { minOf(it.left, it.right) },
            rects.maxOf { maxOf(it.top, it.bottom) },
            rects.maxOf { maxOf(it.left, it.right) },
            rects.minOf { minOf(it.top, it.bottom) },
        )
    }

/**
 * Resolves a display [Uri] from [PdfViewerSource] for [PdfViewerContent].
 *
 * In-memory PDF bytes (e.g. after downloading a remote URL) are provided via UI state, not here.
 */
internal fun getPdfUri(source: PdfViewerSource?): Uri? {
    if (source == null) return null

    return when (source) {
        is PdfViewerSource.CloudNode -> {
            val uri = source.contentUri.toUri(source.isLocalContent)
            Timber.d(
                "CloudNode PDF URI resolved (sourceType=${source.nodeSourceType}, " +
                        "isLocal=${source.isLocalContent})"
            )
            uri
        }

        is PdfViewerSource.Offline ->
            Uri.fromFile(File(source.localPath))

        is PdfViewerSource.ChatAttachment -> {
            val uri = source.contentUri.toUri(source.isLocalContent)
            Timber.d("Chat PDF URI resolved (isLocal=${source.isLocalContent})")
            uri
        }

        is PdfViewerSource.FileLink ->
            source.contentUri.toUri(source.isLocalContent)

        is PdfViewerSource.FolderLink -> {
            val uri = source.contentUri.toUri(source.isLocalContent)
            Timber.d("FolderLink PDF URI resolved (isLocal=${source.isLocalContent})")
            uri
        }

        is PdfViewerSource.ZipFile ->
            Uri.parse(source.contentUri)

        is PdfViewerSource.ExternalFile ->
            Uri.parse(source.contentUri)
    }
}

/**
 * Convert content URI string to Android Uri.
 *
 * @param isLocalContent True if the content is a local file path
 */
private fun String.toUri(isLocalContent: Boolean): Uri {
    return if (isLocalContent) {
        Uri.fromFile(File(this))
    } else {
        Uri.parse(this)
    }
}
