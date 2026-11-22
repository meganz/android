package mega.privacy.android.feature.pdfviewer.presentation

import android.content.ClipData
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.indicators.InfiniteProgressBarIndicator
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.selectionmode.SelectionModeBottomBar
import mega.privacy.android.core.sharedcomponents.button.rememberDebouncedCallback
import mega.privacy.android.feature.pdfviewer.presentation.components.PdfPageIndicator
import mega.privacy.android.feature.pdfviewer.presentation.components.PdfViewerContent
import mega.privacy.android.feature.pdfviewer.presentation.components.PdfViewerErrorContent
import mega.privacy.android.feature.pdfviewer.presentation.components.PdfViewerPasswordDialog
import mega.privacy.android.feature.pdfviewer.presentation.components.PdfViewerTopBar
import mega.privacy.android.feature.pdfviewer.presentation.components.getPdfUri
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelectionCallbacks
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerError
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.search.presentation.component.SearchResultsBar
import mega.privacy.android.shared.search.presentation.component.SearchTopAppBar
import timber.log.Timber

/**
 * Stateless PDF Viewer screen.
 *
 * @param uiState The current UI state
 * @param onBack Callback for back navigation
 * @param onMoreClicked Callback when more options is clicked
 * @param onPageChanged Callback when page changes with (currentPage, totalPages)
 * @param onLoadComplete Callback when PDF load completes with total pages
 * @param onError Callback when an error occurs
 * @param onSubmitPassword Callback to submit password for encrypted PDF
 * @param onDismissPasswordDialog Callback to dismiss the password dialog
 * @param onPasswordInputChanged Callback when the user edits the password input field
 * @param onRetry Callback to retry loading
 * @param onUploadToCloudDrive Callback to upload an externally-opened file to Cloud Drive. Shown as
 *  the Save to MEGA action in the top bar for external files only.
 * @param onActivateSearch Callback to activate search mode
 * @param onDeactivateSearch Callback to deactivate search mode
 * @param onSearchQueryChanged Callback when search query changes
 * @param onNavigateToNextMatch Callback to navigate to next search match
 * @param onNavigateToPreviousMatch Callback to navigate to previous search match
 * @param bottomBarActions Actions to render in the floating toolbar. Sourced from
 *  [NodeOptionsActionViewModel] in the destination — pass an empty list to hide the toolbar.
 * @param singleNodeActionHandler Dispatcher for floating-toolbar actions on the current node
 * @param onShare Callback to share the PDF. Null hides the Share action. Shares the public link
 *  for file links and the file itself for externally-opened PDFs (decided by the caller).
 * @param textSelectionCallbacks Actions on the text selection of the document
 * @param modifier Modifier for the composable
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PdfViewerScreen(
    uiState: PdfViewerState,
    onBack: () -> Unit,
    onMoreClicked: () -> Unit,
    onPageChanged: (Int, Int) -> Unit,
    onLoadComplete: (Int) -> Unit,
    onError: (PdfViewerError) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onDismissPasswordDialog: () -> Unit,
    onPasswordInputChanged: () -> Unit,
    onRetry: () -> Unit,
    onUploadToCloudDrive: () -> Unit,
    onActivateSearch: () -> Unit,
    onDeactivateSearch: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onNavigateToNextMatch: () -> Unit,
    onNavigateToPreviousMatch: () -> Unit,
    bottomBarActions: List<MenuActionWithIcon>,
    singleNodeActionHandler: SingleNodeActionHandler,
    modifier: Modifier = Modifier,
    onShare: (() -> Unit)? = null,
    textSelectionCallbacks: PdfTextSelectionCallbacks = PdfTextSelectionCallbacks(),
) {
    val searchState = uiState.searchState

    // Keep the share action disabled until the viewer resumes after the chooser/activity closes.
    // This is tied to the presentation lifecycle rather than an arbitrary debounce duration.
    var isShareLaunchPending by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isShareLaunchPending = false
    }
    val guardedShare = onShare?.let { share ->
        {
            if (!isShareLaunchPending) {
                isShareLaunchPending = true
                share()
            }
        }
    }

    // Same for the toolbar actions, whose sheets and choosers are equally slow to take over the
    // input. Keyed by action type so a different action is never swallowed.
    val debouncedNodeAction = rememberDebouncedCallback(
        key = { action: MenuActionWithIcon -> action::class },
    ) { action ->
        uiState.currentNode?.let { node -> singleNodeActionHandler(action, node) }
    }

    var showPasswordOverlay by rememberSaveable { mutableStateOf(false) }
    // Enable isAutoShowKeyboard after rotate screen
    var passwordDialogAutoKeyboard by remember { mutableStateOf(true) }

    LaunchedEffect(uiState.isPasswordError, uiState.error) {
        if (!uiState.isPasswordError) {
            showPasswordOverlay = false
        } else if (uiState.error is PdfViewerError.InvalidPassword) {
            //  Second time showing the dialog (InvalidPassword)
            //  Delay re-showing the dialog after a wrong password attempt to avoid keyboard flicker.
            delay(PASSWORD_DIALOG_DELAY_MS)
            passwordDialogAutoKeyboard = false
            showPasswordOverlay = true
        } else if (!showPasswordOverlay) {
            // First time showing the dialog (PasswordProtected): enable auto keyboard.
            passwordDialogAutoKeyboard = true
            showPasswordOverlay = true
        }
    }

    BackHandler(searchState.isSearchActive) {
        onDeactivateSearch()
    }

    // External opens: route hardware back through onBack so the activity finishes instead of revealing the underlying stack.
    BackHandler(enabled = uiState.isExternalFile && !searchState.isSearchActive) {
        onBack()
    }

    // Declared last so that it wins: back clears the selection before it closes search
    // or the viewer.
    BackHandler(enabled = uiState.textSelection != null) {
        textSelectionCallbacks.onSelectionCleared()
    }

    val pdfUri = remember(uiState.source) { getPdfUri(uiState.source) }
    val bytes = uiState.pdfBytes?.bytes
    val currentPage = uiState.currentPage

    // Null when not actively dragging; 0f..1f while the user drags the page indicator's thumb.
    var scrubProgress by remember { mutableStateOf<Float?>(null) }

    // True from the moment the thumb is pressed until the press or drag ends.
    // Lets the PDF view stop an in-flight fling on press without committing a new scroll position.
    var isScrubPressed by remember { mutableStateOf(false) }

    var indicatorVisible by remember { mutableStateOf(false) }

    LaunchedEffect(currentPage, uiState.totalPages, scrubProgress, isScrubPressed) {
        if (uiState.totalPages > 1) {
            indicatorVisible = true
            if (scrubProgress == null && !isScrubPressed) {
                delay(PAGE_INDICATOR_AUTO_HIDE_MS)
                indicatorVisible = false
            }
        } else {
            indicatorVisible = false
        }
    }

    // The `currentPage`, `source` and `pdfBytes` check is true while the data to render has not
    // arrived. That check stays true when the load fails, so only `uiState.isLoading` stops the
    // spinner and lets the error state below show.
    val showLoading = uiState.isLoading && (
            currentPage == null ||
                    uiState.source == null ||
                    (uiState.source.isRemote && uiState.pdfBytes == null)
            )

    val isDocumentReady = !uiState.isLoading && uiState.error == null

    val isSearchResultsBarShown = searchState.isSearchActive && searchState.hasResults
    val density = LocalDensity.current
    var measuredResultsBarHeight by remember { mutableStateOf(0.dp) }
    val searchResultsBarHeight = if (isSearchResultsBarShown) measuredResultsBarHeight else 0.dp

    val showFloatingToolbar = isDocumentReady
            && !uiState.isExternalFile
            && !uiState.isFromZip
            && !searchState.isSearchActive
            && !uiState.isPasswordError
            && bottomBarActions.isNotEmpty()
            && uiState.currentNode != null

    // Changed by tapping the document and by scrolling while reading. Starts visible.
    var chrome by rememberSaveable(stateSaver = PdfChromeVisibilitySaver) {
        mutableStateOf(PdfChromeVisibility.Shown)
    }
    val chromeVisible = chrome.areAppBarsVisible
    // As in Google's PDF viewer, the page indicator stays while the bars are hidden, so that the
    // user can still see the page number.
    val isPageIndicatorPinned = !chromeVisible && !searchState.isSearchActive

    // Hide system bars with the chrome; swipe restores them transiently.
    val view = LocalView.current
    val activity = LocalActivity.current
    val initialLightStatusBars = remember(activity, view) {
        activity?.window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars }
    }
    LaunchedEffect(chrome) {
        if (chrome.isSystemBarsHidePending) {
            delay(SYSTEM_BARS_HIDE_DELAY_MS)
            chrome = chrome.afterSystemBarsDelay()
        }
    }
    LaunchedEffect(chrome, activity, view) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (chrome.areSystemBarsVisible) {
                show(WindowInsetsCompat.Type.systemBars())
            } else {
                hide(WindowInsetsCompat.Type.systemBars())
            }
            // Without the top bar, the status bar is over the black document background until it
            // hides.
            if (initialLightStatusBars != null) {
                isAppearanceLightStatusBars = initialLightStatusBars && chrome.areAppBarsVisible
            }
        }
    }
    // Restore system bars on exit so the next screen isn't left immersive.
    DisposableEffect(activity, view) {
        onDispose {
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    show(WindowInsetsCompat.Type.systemBars())
                    initialLightStatusBars?.let { isAppearanceLightStatusBars = it }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        MegaScaffoldWithTopAppBarScrollBehavior(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                if (searchState.isSearchActive) {
                    SearchTopAppBar(
                        searchText = searchState.query,
                        placeholderText = stringResource(sharedR.string.pdf_viewer_search_placeholder),
                        onSearchTextChanged = onSearchQueryChanged,
                        onBack = onDeactivateSearch,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    AnimatedVisibility(
                        visible = chromeVisible,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                    ) {
                        PdfViewerTopBar(
                            title = uiState.title,
                            onBack = onBack,
                            onSearch = onActivateSearch,
                            onOpenNodeOptions = onMoreClicked,
                            showMoreAction = !uiState.isExternalFile && !uiState.isFromZip,
                            showActions = isDocumentReady,
                            onSaveToMega = onUploadToCloudDrive.takeIf { uiState.isExternalFile },
                            onShare = guardedShare,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = chromeVisible,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    SelectionModeBottomBar(
                        visible = showFloatingToolbar,
                        actions = bottomBarActions,
                        onActionPressed = debouncedNodeAction,
                    )
                }
            },
            // The viewer is immersive, so it must not show the top banner (for example, the
            // return-to-call banner) that a host provides through `LocalMegaScaffoldTopBanner`.
            showTopBanner = false,
            content = { innerPadding ->
                // Inside the scaffold content, because the scaffold provides the snackbar host.
                CopyTextEventEffect(
                    event = uiState.copyTextEvent,
                    failedEvent = uiState.copyTextFailedEvent,
                    onConsumed = textSelectionCallbacks.onCopyTextEventConsumed,
                    onFailedConsumed = textSelectionCallbacks.onCopyTextFailedEventConsumed,
                    onCopied = textSelectionCallbacks.onTextCopied,
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    // Reserve the toolbar-occupied insets for the scrubber and the document as a
                    // CONSTANT band:
                    //  • using the live innerPadding makes the thumb and the pages jump when the
                    //    toolbars toggle (the track height changes), and
                    //  • spanning the full height lets the toolbars cover the thumb at the extremes.
                    // So we keep the largest top/bottom inset seen — captured while the toolbars are
                    // visible (they are on open) — so the track stays constant AND in the gap
                    // between the bars. maxOf never shrinks, so toggling the toolbars is a no-op.
                    var reservedTopInset by remember { mutableStateOf(0.dp) }
                    var reservedBottomInset by remember { mutableStateOf(0.dp) }
                    reservedTopInset = maxOf(reservedTopInset, innerPadding.calculateTopPadding())
                    // The navigation bar is included, because without the bottom bar it is not in
                    // innerPadding, and the end of the last page must not be under it.
                    reservedBottomInset = maxOf(
                        reservedBottomInset,
                        innerPadding.calculateBottomPadding(),
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    )

                    // The PDF view fills the screen, so the pages scroll under the bars, and it takes
                    // the reserved insets as document insets, so the first page starts below the
                    // top bar and the last page ends above the bottom bar.
                    when {
                        showLoading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Image(
                                    modifier = Modifier.size(96.dp),
                                    painter = painterResource(IconPackR.drawable.ic_pdf_medium_solid),
                                    contentDescription = stringResource(sharedR.string.transfers_fake_preview_text),
                                )
                                Spacer(modifier = Modifier.height(30.dp))
                                InfiniteProgressBarIndicator(
                                    modifier = Modifier
                                        .widthIn(min = 100.dp)
                                        .padding(horizontal = 44.dp),
                                )
                            }
                        }

                        uiState.error != null && !uiState.isPasswordError -> {
                            // Only the file not found dialog shows, because "Try again"
                            // cannot find a folder link file.
                            if (uiState.error !is PdfViewerError.FolderLinkFileNotFound) {
                                val verticalInset = maxOf(
                                    innerPadding.calculateTopPadding(),
                                    innerPadding.calculateBottomPadding(),
                                )
                                PdfViewerErrorContent(
                                    onRetry = onRetry,
                                    // The larger inset keeps the content centred and clear of both bars.
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = verticalInset),
                                )
                            }
                        }

                        // Note: when isPasswordError=true, no branch matches intentionally.
                        // The password dialog is rendered as a full-screen overlay below (outside the scaffold).

                        !uiState.isPasswordError && uiState.source != null && currentPage != null -> {
                            PdfViewerContent(
                                pdfUri = pdfUri,
                                pdfBytes = bytes,
                                currentPage = currentPage,
                                password = uiState.currentPassword,
                                highlightPageIndex = searchState.currentMatchPageIndex,
                                highlightPdfRects = searchState.currentMatchPdfRects,
                                allMatchRectsByPage = searchState.allMatchRectsByPage,
                                scrubProgress = scrubProgress,
                                isScrubPressed = isScrubPressed,
                                textSelection = uiState.textSelection,
                                isTextSelectionMovePending = uiState.isTextSelectionMovePending,
                                textSelectionCallbacks = textSelectionCallbacks,
                                onPageChanged = onPageChanged,
                                onLoadComplete = onLoadComplete,
                                onError = onError,
                                onTap = {
                                    onDocumentTap(
                                        hasTextSelection = uiState.textSelection != null,
                                        isSearchActive = searchState.isSearchActive,
                                        onSelectionCleared = textSelectionCallbacks.onSelectionCleared,
                                        onToggleChrome = { chrome = chrome.afterTap() },
                                    )
                                },
                                // Suppressed during search so the search bar stays put.
                                onChromeVisibilityChange = { visible ->
                                    if (!searchState.isSearchActive) {
                                        chrome = chrome.afterScroll(visible)
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = innerPadding,
                                toolbarPadding = PaddingValues(
                                    top = innerPadding.calculateTopPadding(),
                                    bottom = innerPadding.calculateBottomPadding() +
                                            searchResultsBarHeight,
                                ),
                                documentInsets = PaddingValues(
                                    top = reservedTopInset,
                                    bottom = reservedBottomInset,
                                ),
                            )
                        }
                    }

                    // Fast-scroll page indicator — draggable thumb on the right edge that also
                    // reflects the current scroll position.
                    if (currentPage != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = reservedTopInset, bottom = reservedBottomInset)
                        ) {
                            PdfPageIndicator(
                                currentPage = currentPage,
                                totalPages = uiState.totalPages,
                                // scrubProgress != null / isScrubPressed guard the race window where the
                                // auto-hide timer fires (e.g. jump to next search result) before
                                // LaunchedEffect re-runs when a press or drag begins.
                                isVisible = indicatorVisible || scrubProgress != null ||
                                        isScrubPressed || isPageIndicatorPinned,
                                onScrub = { scrubProgress = it },
                                onScrubPressed = { isPressed ->
                                    isScrubPressed = isPressed
                                    if (isPressed && uiState.textSelection != null) {
                                        textSelectionCallbacks.onSelectionCleared()
                                    }
                                },
                            )
                        }
                    }

                    // Floating search results bar (bottom-center)
                    if (isSearchResultsBarShown) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            SearchResultsBar(
                                label = uiState.searchState.label,
                                onPrev = onNavigateToPreviousMatch,
                                onNext = onNavigateToNextMatch,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .onSizeChanged {
                                        measuredResultsBarHeight = with(density) { it.height.toDp() }
                                    },
                            )
                        }
                    }
                }
            }
        )

        if (showPasswordOverlay) {
            // Pre-fills with the last attempted password so the user can review and correct it.
            var localPassword by rememberSaveable { mutableStateOf(uiState.currentPassword ?: "") }
            val errorText =
                if (uiState.error is PdfViewerError.InvalidPassword) {
                    stringResource(sharedR.string.pdf_viewer_dialog_error_incorrect_password)
                } else {
                    null
                }

            PdfViewerPasswordDialog(
                password = localPassword,
                errorText = errorText,
                onPasswordChange = {
                    localPassword = it
                    onPasswordInputChanged()
                },
                onConfirm = { onSubmitPassword(localPassword) },
                onDismiss = onDismissPasswordDialog,
                isAutoShowKeyboard = passwordDialogAutoKeyboard,
            )
        }

        if (uiState.error is PdfViewerError.FolderLinkFileNotFound) {
            BasicDialog(
                modifier = Modifier.testTag(PDF_VIEWER_FILE_NOT_FOUND_DIALOG_TAG),
                title = stringResource(sharedR.string.file_preview_error_title),
                description = stringResource(sharedR.string.error_fail_to_play_video_message),
                positiveButtonText = stringResource(sharedR.string.error_dialog_confirm_button),
                onPositiveButtonClicked = onBack,
                onDismiss = onBack,
                dismissOnClickOutside = false,
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun PdfViewerScreenErrorPreview() {
    AndroidThemeForPreviews {
        PdfViewerScreen(
            uiState = PdfViewerState(
                isLoading = false,
                title = "Document.pdf",
                error = PdfViewerError.FileNotFound,
            ),
            onBack = {},
            onMoreClicked = {},
            onPageChanged = { _, _ -> },
            onLoadComplete = {},
            onError = {},
            onSubmitPassword = {},
            onDismissPasswordDialog = {},
            onPasswordInputChanged = {},
            onRetry = {},
            onUploadToCloudDrive = {},
            onActivateSearch = {},
            onDeactivateSearch = {},
            onSearchQueryChanged = {},
            onNavigateToNextMatch = {},
            onNavigateToPreviousMatch = {},
            bottomBarActions = emptyList(),
            singleNodeActionHandler = SingleNodeActionHandler { _, _ -> },
        )
    }
}

@CombinedThemePreviews
@Composable
private fun PdfViewerScreenFolderLinkFileNotFoundPreview() {
    AndroidThemeForPreviews {
        PdfViewerScreen(
            uiState = PdfViewerState(
                isLoading = false,
                title = "Document.pdf",
                error = PdfViewerError.FolderLinkFileNotFound,
            ),
            onBack = {},
            onMoreClicked = {},
            onPageChanged = { _, _ -> },
            onLoadComplete = {},
            onError = {},
            onSubmitPassword = {},
            onDismissPasswordDialog = {},
            onPasswordInputChanged = {},
            onRetry = {},
            onUploadToCloudDrive = {},
            onActivateSearch = {},
            onDeactivateSearch = {},
            onSearchQueryChanged = {},
            onNavigateToNextMatch = {},
            onNavigateToPreviousMatch = {},
            bottomBarActions = emptyList(),
            singleNodeActionHandler = SingleNodeActionHandler { _, _ -> },
        )
    }
}

/**
 * Writes the copied text to the clipboard and reports it with [onCopied]. Android 13 and later
 * confirm a copy with their own clipboard preview, so the snackbar shows only on older versions.
 * A failed write, or [failedEvent], shows an error, and the selection stays.
 */
@Composable
private fun CopyTextEventEffect(
    event: StateEventWithContent<String>,
    failedEvent: StateEvent,
    onConsumed: () -> Unit,
    onFailedConsumed: () -> Unit,
    onCopied: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val copiedMessage = stringResource(sharedR.string.pdf_viewer_text_copied_snackbar)
    val errorMessage = stringResource(sharedR.string.general_text_error)
    // Its own scope, so that consuming the event does not cancel the snackbar.
    val showSnackbar = { message: String ->
        coroutineScope.launch { snackbarHostState?.showSnackbar(message) }
    }
    EventEffect(event = event, onConsumed = onConsumed) { text ->
        // A very large selection can exceed the Binder transaction limit of the clipboard.
        val isCopied = runCatching {
            clipboard.setClipEntry(ClipData.newPlainText(null, text).toClipEntry())
        }.onFailure {
            if (it is CancellationException) throw it
            Timber.e(it, "Failed to copy the selected PDF text")
        }.isSuccess
        when {
            !isCopied -> showSnackbar(errorMessage)
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 -> showSnackbar(copiedMessage)
        }
        if (isCopied) onCopied()
    }
    EventEffect(event = failedEvent, onConsumed = onFailedConsumed) {
        showSnackbar(errorMessage)
    }
}

/**
 * A tap on the document clears the text selection when there is one. Otherwise it toggles the
 * chrome, except during search, so that the search bar stays.
 */
internal fun onDocumentTap(
    hasTextSelection: Boolean,
    isSearchActive: Boolean,
    onSelectionCleared: () -> Unit,
    onToggleChrome: () -> Unit,
) {
    when {
        hasTextSelection -> onSelectionCleared()
        !isSearchActive -> onToggleChrome()
    }
}

internal const val PDF_VIEWER_FILE_NOT_FOUND_DIALOG_TAG = "pdf_viewer:file_not_found_dialog"
private const val PASSWORD_DIALOG_DELAY_MS = 500L
private const val SYSTEM_BARS_HIDE_DELAY_MS = 1500L
private const val PAGE_INDICATOR_AUTO_HIDE_MS = 2000L
