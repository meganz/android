package mega.privacy.android.feature.texteditor.presentation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.banner.TopWarningBanner
import mega.android.core.ui.components.button.SecondaryFilledButton
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.InfiniteProgressBarIndicator
import mega.android.core.ui.components.indicators.LargeInfiniteSpinnerIndicator
import mega.android.core.ui.components.snackbar.MegaSnackbar
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.text.SpannableText
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaFloatingToolbar
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.extensions.LaunchedOnceEffect
import mega.android.core.ui.extensions.delayedTrue
import mega.android.core.ui.modifiers.ScrollToHideBehavior
import mega.android.core.ui.modifiers.applyScrollToHideBehavior
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.modifiers.applyScrollToHideBottomBarBehavior
import mega.android.core.ui.modifiers.rememberScrollToHideBehavior
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.texteditor.components.EditHistory
import mega.privacy.android.feature.texteditor.components.MarkdownPreview
import mega.privacy.android.feature.texteditor.components.TextEditorContent
import mega.privacy.android.feature.texteditor.components.TextEditorEditModeMenu
import mega.privacy.android.feature.texteditor.components.TextEditorFastScrollbar
import mega.privacy.android.feature.texteditor.components.TextEditorLoadingUiDelay
import mega.privacy.android.feature.texteditor.components.markdown.MarkdownEditInputTransformation
import mega.privacy.android.feature.texteditor.components.markdown.MarkdownFormatAction
import mega.privacy.android.feature.texteditor.components.markdown.MarkdownFormattingToolbar
import mega.privacy.android.feature.texteditor.components.markdown.MarkdownLinkDialog
import mega.privacy.android.feature.texteditor.components.markdown.MarkdownSelectionFormats
import mega.privacy.android.feature.texteditor.components.markdown.rich.CodeBlockEditState
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichBlockKind
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichDocumentEditor
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichDocumentState
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichSpan
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichSpanAdjuster
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichSpanStyle
import mega.privacy.android.feature.texteditor.components.rtf.RtfPreview
import mega.privacy.android.feature.texteditor.presentation.model.CsvEditMode
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.MarkdownEditMode
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorBottomBarAction
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorNodeEffect
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorTopBarAction
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.navigation.extensions.rememberMegaResultContract
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.search.presentation.component.SearchResultsBar
import mega.privacy.android.shared.search.presentation.component.SearchTopAppBar
import mega.privacy.mobile.analytics.core.event.identifier.MenuItemEventIdentifier
import mega.privacy.mobile.analytics.event.TextEditorPlainTextModeMenuItemEvent
import mega.privacy.mobile.analytics.event.TextEditorRichTextModeMenuItemEvent
import mega.privacy.mobile.analytics.event.TextEditorRtfPreviewScreenEvent
import kotlin.math.abs
import timber.log.Timber

/** Epsilon in px for float comparison when deciding if top bar is fully hidden. */
private const val BARS_HIDDEN_EPSILON_PX = 1f

private const val ENTRANCE_ANIMATION_MS = 300
private const val FLING_SNAP_ANIMATION_MS = 150
private val BottomBarSlideDistance = 100.dp

/** Docked formatting toolbar height (40dp slot plus 4dp padding): the editor viewport ends above it. */
private val RichToolbarStripHeight = 48.dp
/**
 * 64dp floating toolbar + 16dp toolbar bottom margin + 8dp gap = 88dp. The Snackbar adds its own
 * 12dp padding, so the visible space between the toolbar and the snackbar is 20dp.
 */
private val SnackbarBottomBarClearance = 88.dp
/** Same values as the MegaSnackbar default padding. */
private val SnackbarBottomPadding = 12.dp
private val SnackbarHorizontalPadding = 8.dp

/**
 * Compose screen for viewing and editing text files.
 */
@Composable
fun TextEditorScreen(
    viewModel: TextEditorComposeViewModel,
    onBack: () -> Unit,
    onOpenNodeOptions: (() -> Unit)? = null,
    onTransfer: (TransferTriggerEvent) -> Unit = {},
    onShare: (localPath: String?, fileName: String?) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lazyListState = rememberLazyListState()
    val context = LocalContext.current
    val megaNavigator = rememberMegaNavigator()
    val megaResultContract = rememberMegaResultContract()
    val shareChooserTitle = stringResource(sharedR.string.general_share)

    val sendToChatLauncher = rememberLauncherForActivityResult(
        contract = megaResultContract.sendToChatActivityResultContract,
    ) { result ->
        result?.let { viewModel.attachNodesToChat(it) }
    }

    // Get link, share and send to chat hand over to another Activity, so the guard against a
    // repeated tap is released here rather than when the event is consumed (AND-24231).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onScreenResumed()
    }

    EventEffect(
        event = uiState.transferEvent,
        onConsumed = viewModel::consumeTransferEvent,
    ) { event ->
        onTransfer(event)
    }

    EventEffect(
        event = uiState.nodeEffectEvent,
        onConsumed = viewModel::consumeNodeEffectEvent,
    ) { effect ->
        when (effect) {
            is TextEditorNodeEffect.ManageLink ->
                megaNavigator.openGetLinkActivity(context, effect.nodeHandle)

            is TextEditorNodeEffect.SendToChat ->
                sendToChatLauncher.launch(longArrayOf(effect.nodeHandle))

            is TextEditorNodeEffect.Share -> {
                val publicLink = effect.resolvedPublicLink
                if (!publicLink.isNullOrBlank()) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, effect.fileName.orEmpty())
                        putExtra(Intent.EXTRA_TEXT, publicLink)
                    }
                    context.startActivity(
                        Intent.createChooser(intent, shareChooserTitle)
                    )
                } else {
                    onShare(effect.localPath, effect.fileName)
                }
            }
        }
    }
    val isEditable = uiState.mode == TextEditorMode.Edit || uiState.mode == TextEditorMode.Create
    val markdownFormat = uiState.formatState as? FormatState.Markdown
    val csvFormat = uiState.formatState as? FormatState.Csv
    val rtfFormat = uiState.formatState as? FormatState.Rtf
    var markdownWarningDismissed by rememberSaveable { mutableStateOf(false) }
    var csvTooManyColumnsDismissed by rememberSaveable { mutableStateOf(false) }
    var rtfNotValidDismissed by rememberSaveable { mutableStateOf(false) }
    var csvTooLargeToEditDismissed by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val scrollToHideBehavior =
        rememberScrollToHideBehavior(snapAnimationSpec = tween(FLING_SNAP_ANIMATION_MS))
    LaunchedEffect(uiState.mode) { scrollToHideBehavior.reset() }
    val barsHidden by remember(scrollToHideBehavior) {
        derivedStateOf {
            isBarsHidden(
                topBarHeightPx = -scrollToHideBehavior.heightOffsetLimit,
                topBarOffsetPx = scrollToHideBehavior.offset,
            )
        }
    }
    val density = LocalDensity.current
    val bottomBarSlideDistancePx =
        remember(density) { with(density) { BottomBarSlideDistance.toPx() } }
    val bottomBarEntranceOffset = remember(density) { Animatable(bottomBarSlideDistancePx) }

    val chunkCount = remember(uiState.totalLineCount, uiState.contentVersion) {
        viewModel.getChunkCount()
    }
    val chunkTextProvider = remember(viewModel, uiState.contentVersion) {
        { idx: Int -> viewModel.getChunkText(idx) }
    }
    val chunkStateProvider: ((Int) -> TextFieldState)? =
        if (isEditable) {
            remember(viewModel, uiState.contentVersion) {
                { idx: Int -> viewModel.getOrCreateChunkState(idx) }
            }
        } else {
            null
        }
    val chunkStartLineProvider = remember(viewModel, uiState.contentVersion) {
        { idx: Int -> viewModel.getChunkStartLine(idx) }
    }
    val onChunkDisposed: ((Int) -> Unit)? = if (isEditable) {
        remember(viewModel) { { idx: Int -> viewModel.disposeChunkState(idx) } }
    } else {
        null
    }
    val focusedChunk = uiState.focusedEditChunk
    val isChunkReadOnly: (Int) -> Boolean = if (isEditable && !uiState.isSaving) {
        remember(focusedChunk) { { idx: Int -> abs(idx - focusedChunk) > 1 } }
    } else {
        remember { { _: Int -> true } }
    }
    val onChunkFocused: ((Int) -> Unit)? = if (isEditable) {
        remember(viewModel) { { idx: Int -> viewModel.setFocusedEditChunk(idx) } }
    } else {
        null
    }

    // Markdown files render as a read-only preview in View mode; Edit shows the raw source.
    val showMarkdownPreview = uiState.isMarkdown && !isEditable
    // Gated on isFullyLoaded: nothing re-keys this remember while chunks stream in, so an
    // earlier read would cache a partial (or empty) snapshot of the document.
    val markdownContent = remember(
        showMarkdownPreview,
        uiState.isFullyLoaded,
        uiState.contentVersion,
    ) {
        if (showMarkdownPreview && uiState.isFullyLoaded) {
            viewModel.getMarkdownPreviewContent()
        } else {
            null
        }
    }
    // Hoisted so the preview scroll position survives leaving/re-entering (Preview -> Edit -> Preview).
    val markdownListState = rememberLazyListState()

    // An RTF file renders as a read-only document in View mode. A file whose content is not RTF
    // shows as plain text.
    val showRtfPreview = uiState.isRtfRendered && !isEditable
    val rtfListState = rememberLazyListState()

    val csvDocumentState = csvFormat?.document
    val csvListState = rememberLazyListState()
    val csvDisplay = csvDisplay(csvFormat, isEditable)
    val showCsvGrid = csvDisplay.showGrid
    val csvSearch = csvFormat?.search
    val isCsvSearchActive = showCsvGrid && csvSearch?.isSearchActive == true
    // Search acts on the table only, so it ends when the table makes way for the plain text.
    LaunchedEffect(showCsvGrid) {
        if (!showCsvGrid) viewModel.deactivateCsvSearch()
    }

    // snapshotFlow re-emits automatically when layoutInfo.totalItemsCount changes as
    // new chunks are loaded, so chunkCount is intentionally excluded from the key to
    // avoid cancelling/relaunching the collector on every chunk load. Because this effect
    // never restarts, the closure must only read live values: lazyListState and uiState are
    // snapshot state, totalItems is the live chunk count (the list's only items are chunks,
    // so it must be used instead of the captured chunkCount local, which is stale here), and
    // chunkStartLineProvider reads current data from the ViewModel.
    LaunchedEffect(lazyListState) {
        snapshotFlow {
            val info = lazyListState.layoutInfo
            val totalItems = info.totalItemsCount
            // Anchor scroll restoration on the first visible chunk (chunk-index fraction for CWLO).
            val scrollFraction = if (totalItems <= 1) 0f
            else lazyListState.firstVisibleItemIndex.toFloat() / (totalItems - 1).toFloat()
            // Read-through is measured in LINES at the bottom of the viewport; see
            // computeReadThroughFraction. This stays accurate even when the whole file is a
            // single chunk (the common case for short files).
            val lastItem = info.visibleItemsInfo.lastOrNull()
            val readThroughFraction = if (lastItem == null) 0f else computeReadThroughFraction(
                chunkStartLine = chunkStartLineProvider(lastItem.index),
                nextChunkStartLine = if (lastItem.index + 1 < totalItems)
                    chunkStartLineProvider(lastItem.index + 1)
                else uiState.totalLineCount + 1,
                chunkSizePx = lastItem.size,
                chunkOffsetPx = lastItem.offset,
                viewportEndOffsetPx = info.viewportEndOffset,
                totalLines = uiState.totalLineCount,
            )
            Triple(scrollFraction, lazyListState.firstVisibleItemScrollOffset, readThroughFraction)
        }.collect { (scrollFraction, offset, readThroughFraction) ->
            viewModel.updateScrollPosition(
                fraction = scrollFraction.coerceIn(0f, 1f),
                scrollOffset = offset,
                readThroughFraction = readThroughFraction.coerceIn(0f, 1f),
            )
        }
    }

    BackHandler {
        when {
            isCsvSearchActive -> viewModel.deactivateCsvSearch()
            barsHidden -> scope.launch { scrollToHideBehavior.expand() }
            uiState.showDiscardDialog -> viewModel.dismissDiscardDialog()
            else -> viewModel.handleClose()
        }
    }

    if (uiState.showDiscardDialog) {
        TextEditorDiscardDialog(
            onDiscard = viewModel::confirmDiscard,
            onCancel = viewModel::dismissDiscardDialog,
        )
    }

    if (uiState.isFolderLinkFileNotFound) {
        BasicDialog(
            title = stringResource(sharedR.string.file_preview_error_title),
            description = stringResource(sharedR.string.error_fail_to_play_video_message),
            positiveButtonText = stringResource(sharedR.string.error_dialog_confirm_button),
            onPositiveButtonClicked = onBack,
            onDismiss = onBack,
            dismissOnClickOutside = false,
        )
    }

    val snackbarHostState = LocalSnackBarHostState.current ?: remember { SnackbarHostState() }
    val genericErrorMessage = stringResource(sharedR.string.general_request_failed_message)
    val lineTooltipTemplate = stringResource(sharedR.string.text_editor_fast_scroll_line_tooltip)
    EventEffect(
        event = uiState.exitAfterCreateDiscardEvent,
        onConsumed = viewModel::consumeExitAfterCreateDiscardEvent,
    ) {
        onBack()
    }

    EventEffect(
        event = uiState.shareErrorEvent,
        onConsumed = viewModel::consumeShareErrorEvent,
    ) {
        snackbarHostState.showSnackbar(genericErrorMessage)
    }

    EventEffect(
        event = uiState.sendToChatErrorEvent,
        onConsumed = viewModel::consumeSendToChatErrorEvent,
    ) {
        snackbarHostState.showSnackbar(genericErrorMessage)
    }

    EventEffect(
        event = uiState.closeEvent,
        onConsumed = viewModel::consumeCloseEvent,
    ) {
        onBack()
    }

    // The error content replaces the document, so every action that would operate on it -- the
    // toolbar actions, the node options menu, the bottom bar -- has nothing to act on.
    val hasError = uiState.errorEvent == triggered || uiState.isFolderLinkFileNotFound
    // The results bar takes the bottom bar's place while search is active.
    val showBottomBar = uiState.mode != TextEditorMode.Edit
            && uiState.mode != TextEditorMode.Create
            && uiState.visibleBottomBarActions.isNotEmpty()
            && !uiState.isLoading
            && !hasError
            && !isCsvSearchActive
    val useRichText = isEditable &&
            uiState.isWysiwygCapable &&
            markdownFormat?.editMode == MarkdownEditMode.RichText
    val showRichToolbar = useRichText && !uiState.isLoading && !hasError
    CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
        MegaScaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0.dp),
            snackbarHost = {
                // Keeps the snackbar above the navigation bar and the keyboard, because contentWindowInsets is 0.
                Box(modifier = Modifier.navigationBarsPadding().imePadding()) {
                    MegaSnackbar(
                        snackBarHostState = snackbarHostState,
                        safeAreaPadding = PaddingValues(
                            bottom = when {
                                showBottomBar -> SnackbarBottomBarClearance
                                // Keeps the snackbar above RichEditToolbar in the content.
                                showRichToolbar -> RichToolbarStripHeight + SnackbarBottomPadding
                                else -> SnackbarBottomPadding
                            },
                            start = SnackbarHorizontalPadding,
                            end = SnackbarHorizontalPadding,
                        ),
                    )
                }
            },
            topBar = {
                if (isCsvSearchActive) {
                    SearchTopAppBar(
                        searchText = csvSearch?.query.orEmpty(),
                        placeholderText = CsvSearchPlaceholder,
                        onSearchTextChanged = viewModel::onCsvSearchQueryChanged,
                        onBack = viewModel::deactivateCsvSearch,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    CollapsingTopBar(
                        scrollToHideBehavior = scrollToHideBehavior,
                        mode = uiState.mode,
                        fileName = uiState.fileName,
                        scope = scope,
                        lazyListState = lazyListState,
                        viewModel = viewModel,
                        onBack = onBack,
                        onOpenNodeOptions = onOpenNodeOptions,
                        isRenderedPreview = showMarkdownPreview || showCsvGrid || showRtfPreview,
                        hideLineNumbers = uiState.isMarkdown || showCsvGrid || showRtfPreview,
                        showEditModeSwitch = uiState.isWysiwygCapable || csvDisplay.showModeSwitch,
                        isFormattedMode = if (csvFormat != null) {
                            csvFormat.editMode == CsvEditMode.Table
                        } else {
                            markdownFormat?.editMode == MarkdownEditMode.RichText
                        },
                        formattedModeLabel = if (csvFormat != null) CsvTableModeLabel else null,
                        editHistory = csvDocumentState.takeIf { isEditable && showCsvGrid },
                        onSelectFormattedMode = { isFormatted ->
                            if (csvFormat != null) {
                                viewModel.setCsvTableMode(isFormatted)
                            } else {
                                Analytics.tracker.trackEvent(editModeMenuEvent(isFormatted))
                                viewModel.setRichTextMode(isFormatted)
                            }
                        },
                        onSearch = if (showCsvGrid && csvDocumentState != null) {
                            viewModel::activateCsvSearch
                        } else {
                            null
                        },
                        showActions = !hasError,
                    )
                }
            },
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    // The search top bar does not collapse, so the scroll must not hide the bars.
                    .then(
                        if (isCsvSearchActive) {
                            Modifier
                        } else {
                            Modifier.nestedScroll(scrollToHideBehavior.nestedScrollConnection)
                        },
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = barsHidden && !isCsvSearchActive,
                    ) { scope.launch { scrollToHideBehavior.expand() } },
            ) {
                when {
                    uiState.isLoading -> {
                        // Delayed so fast loads (cached/local files) go straight to the
                        // content without flashing the loading UI — same pattern as the
                        // cloud drive skeletons.
                        val showLoadingUi by delayedTrue(TextEditorLoadingUiDelay)
                        if (showLoadingUi) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextEditorLoadingContent()
                            }
                        }
                    }

                    hasError -> {
                        // Only the file not found dialog shows, because "Try again"
                        // cannot find a folder link file.
                        if (!uiState.isFolderLinkFileNotFound) {
                            val messageRes = uiState.errorMessageRes
                            TextEditorErrorContent(
                                description = when {
                                    uiState.isNoInternetError ->
                                        stringResource(sharedR.string.error_no_internet_message)

                                    messageRes != null -> stringResource(messageRes)
                                    else -> stringResource(sharedR.string.file_preview_error_description)
                                },
                                onRetry = if (uiState.isErrorRetryable) viewModel::retryLoad else null,
                            )
                        }
                    }

                    // A Markdown file never falls through to the raw chunked view: while the
                    // content is still streaming in, keep the loading indicator instead of
                    // flashing the raw source before the preview renders.
                    showMarkdownPreview -> {
                        if (markdownContent != null) {
                            MarkdownPreview(
                                content = markdownContent,
                                lazyListState = markdownListState,
                                modifier = Modifier.fillMaxSize(),
                                restoreLine = uiState.restorePreviewLine,
                                onRestoreConsumed = viewModel::consumeRestorePreviewLine,
                                onTopLine = viewModel::updateTopLine,
                            )
                        } else {
                            DelayedLoadingIndicator()
                        }
                    }

                    // Like the Markdown preview, the table shows a spinner instead of the raw
                    // chunked view while the first rows are still being parsed.
                    showCsvGrid -> {
                        val csvState = csvDocumentState
                        if (csvState != null) {
                            CsvTableContent(
                                state = csvState,
                                editable = isEditable,
                                isSaving = uiState.isSaving,
                                lazyListState = csvListState,
                                restoreLine = uiState.restorePreviewLine,
                                onRestoreConsumed = viewModel::consumeRestorePreviewLine,
                                onTopLine = viewModel::updateTopLine,
                                modifier = Modifier.fillMaxSize(),
                                searchMatch = csvSearch?.currentMatch.takeIf { isCsvSearchActive },
                                searchMatchRequest = csvSearch?.matchRequest ?: 0,
                                searchQuery = csvSearch?.matchedQuery
                                    ?.takeIf { isCsvSearchActive }
                                    .orEmpty(),
                                // The file's links open as written, without the noplans parameter.
                                onLinkClick = { url ->
                                    megaNavigator.launchUrl(context, url, appendNoPlansParam = false)
                                },
                            )
                        } else {
                            DelayedLoadingIndicator()
                        }
                    }

                    // Like the Markdown preview, the document shows a spinner instead of the raw
                    // markup until the file is loaded and parsed.
                    showRtfPreview -> {
                        val rtfDocument = rtfFormat?.document
                        if (rtfDocument != null) {
                            LaunchedOnceEffect {
                                Analytics.tracker.trackEvent(TextEditorRtfPreviewScreenEvent)
                            }
                            RtfPreview(
                                document = rtfDocument,
                                lazyListState = rtfListState,
                                onLinkClick = { url -> openContentLink(context, megaNavigator, url) },
                                imagePlaceholder = stringResource(sharedR.string.text_editor_rtf_image_not_supported),
                                modifier = Modifier.fillMaxSize(),
                                restoreLine = uiState.restorePreviewLine,
                                onRestoreConsumed = viewModel::consumeRestorePreviewLine,
                                onTopLine = viewModel::updateTopLine,
                            )
                        } else {
                            DelayedLoadingIndicator()
                        }
                    }

                    else -> {
                        val richDocumentState = markdownFormat?.richDocument
                        LaunchedEffect(useRichText) {
                            if (useRichText) viewModel.ensureRichDocumentState()
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (uiState.isMarkdownTooLargeToFormat && !markdownWarningDismissed) {
                                MarkdownTooLargeBanner(
                                    onDismiss = { markdownWarningDismissed = true },
                                )
                            }
                            if (rtfFormat?.isNotRtf == true && !isEditable && !rtfNotValidDismissed) {
                                RtfNotValidBanner(
                                    onDismiss = { rtfNotValidDismissed = true },
                                )
                            }
                            if (csvDisplay.showTooManyColumnsBanner && !csvTooManyColumnsDismissed) {
                                CsvTooManyColumnsBanner(
                                    onDismiss = { csvTooManyColumnsDismissed = true },
                                )
                            }
                            if (csvDisplay.showTooLargeToEditBanner && !csvTooLargeToEditDismissed) {
                                CsvTooLargeToEditBanner(
                                    onDismiss = { csvTooLargeToEditDismissed = true },
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .then(
                                        // Nav inset stays as editor content padding so text draws
                                        // edge to edge behind the system bar.
                                        if (useRichText) {
                                            Modifier.imePadding()
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    val richState = richDocumentState
                                    if (useRichText && richState != null) {
                                        RichDocumentEditor(
                                            state = richState,
                                            autoFocusWhenEmpty =
                                                uiState.mode == TextEditorMode.Create,
                                            // The viewport ends at the docked toolbar's top edge
                                            // so the cursor handle hides there, exactly like at
                                            // the keyboard.
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .windowInsetsPadding(
                                                    WindowInsets.navigationBars
                                                        .exclude(WindowInsets.ime),
                                                )
                                                .padding(bottom = RichToolbarStripHeight),
                                        )
                                    } else if (useRichText) {
                                        // One frame while ensureRichDocumentState builds the model.
                                    } else {
                                        TextEditorContent(
                                            lazyListState = lazyListState,
                                            chunkCount = chunkCount,
                                            totalLineCount = uiState.totalLineCount,
                                            chunkTextProvider = chunkTextProvider,
                                            chunkStateProvider = chunkStateProvider,
                                            chunkStartLineProvider = chunkStartLineProvider,
                                            onChunkDisposed = onChunkDisposed,
                                            isChunkReadOnly = isChunkReadOnly,
                                            onChunkFocused = onChunkFocused,
                                            showLineNumbers = uiState.showLineNumbers,
                                            readOnly = !isEditable,
                                            requestInitialFocusOnFirstChunk = uiState.mode == TextEditorMode.Create,
                                            restoreScrollIndex = uiState.restoreScrollIndex,
                                            restoreScrollOffset = uiState.restoreScrollOffset,
                                            restoreScrollWithinChunkLine = uiState.restoreScrollWithinChunkLine,
                                            onRestoreScrollConsumed = viewModel::consumeRestoreScrollIndex,
                                            onTopLineChanged = viewModel::updateTopLine,
                                            restoreFocusChunkIndex = uiState.restoreFocusChunkIndex,
                                            onRestoreFocusConsumed = viewModel::consumeRestoreFocusChunkIndex,
                                            // Typing assist for raw Markdown editing — source mode
                                            // and documents too large for rich mode alike, so gated
                                            // on the flag rather than isWysiwygCapable.
                                            inputTransformation = MarkdownEditInputTransformation
                                                .takeIf { markdownFormat?.isWysiwygEnabled == true },
                                        )
                                        TextEditorFastScrollbar(
                                            state = lazyListState,
                                            itemCount = chunkCount,
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .navigationBarsPadding()
                                                .fillMaxHeight(),
                                            tooltipText = { chunkIndex, fractionWithinChunk ->
                                                val startLine = chunkStartLineProvider(chunkIndex)
                                                    .coerceAtLeast(1)
                                                // First line of the next chunk (or one past the last line) bounds this
                                                // chunk's line range; interpolating with the in-chunk scroll fraction
                                                // gives the actual top line even when the whole file is one chunk.
                                                val nextStartLine =
                                                    if (chunkIndex + 1 < chunkCount) {
                                                        chunkStartLineProvider(chunkIndex + 1)
                                                    } else {
                                                        uiState.totalLineCount + 1
                                                    }
                                                val line = (startLine +
                                                        ((nextStartLine - startLine) * fractionWithinChunk).toInt())
                                                    .coerceIn(
                                                        1,
                                                        uiState.totalLineCount.coerceAtLeast(1)
                                                    )
                                                lineTooltipTemplate.format(line)
                                            },
                                        )
                                    }
                                }
                                if (useRichText) {
                                    richDocumentState?.let { richState ->
                                        RichEditToolbar(
                                            viewModel = viewModel,
                                            richState = richState,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                // Above the nav bar when the keyboard is closed; the
                                                // container's imePadding already lifts it otherwise.
                                                .windowInsetsPadding(
                                                    WindowInsets.navigationBars
                                                        .exclude(WindowInsets.ime),
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                        markdownFormat?.linkDialog?.let { dialog ->
                            MarkdownLinkDialog(
                                initialText = dialog.text,
                                initialUrl = dialog.url,
                                showRemove = dialog.isExistingLink,
                                onConfirm = viewModel::confirmLink,
                                onRemove = viewModel::removeLink,
                                onDismiss = viewModel::dismissLinkDialog,
                            )
                        }
                    }
                }
                if (isCsvSearchActive && csvSearch.hasResults) {
                    SearchResultsBar(
                        label = csvSearch.label,
                        onPrev = viewModel::navigateToPreviousCsvMatch,
                        onNext = viewModel::navigateToNextCsvMatch,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding(),
                    )
                }
                if (uiState.isRestoringContent) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LargeInfiniteSpinnerIndicator()
                    }
                }
                LaunchedEffect(showBottomBar) {
                    if (showBottomBar) {
                        bottomBarEntranceOffset.snapTo(bottomBarSlideDistancePx)
                        bottomBarEntranceOffset.animateTo(
                            0f,
                            animationSpec = tween(ENTRANCE_ANIMATION_MS)
                        )
                    } else {
                        bottomBarEntranceOffset.snapTo(bottomBarSlideDistancePx)
                    }
                }
                if (showBottomBar) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp)
                            .graphicsLayer { translationY = bottomBarEntranceOffset.value }
                            .applyScrollToHideBottomBarBehavior(
                                behavior = scrollToHideBehavior,
                                slideDistance = BottomBarSlideDistance,
                            ),
                    ) {
                        MegaFloatingToolbar(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            actions = uiState.visibleBottomBarActions,
                            actionsEnabled = true,
                            onActionPressed = { action ->
                                when (action) {
                                    is TextEditorBottomBarAction.Edit ->
                                        viewModel.setEditMode(lazyListState.firstVisibleItemIndex)

                                    is TextEditorBottomBarAction ->
                                        viewModel.onBottomBarAction(action)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Top bar that collapses upward as the user scrolls down (via the core-ui
 * [ScrollToHideBehavior]) and reveals when scrolling back up or tapping.
 */
@Composable
private fun CollapsingTopBar(
    scrollToHideBehavior: ScrollToHideBehavior,
    mode: TextEditorMode,
    fileName: String,
    scope: CoroutineScope,
    lazyListState: LazyListState,
    viewModel: TextEditorComposeViewModel,
    onBack: () -> Unit,
    onOpenNodeOptions: (() -> Unit)?,
    isRenderedPreview: Boolean,
    hideLineNumbers: Boolean,
    showEditModeSwitch: Boolean,
    isFormattedMode: Boolean,
    formattedModeLabel: String?,
    editHistory: EditHistory?,
    onSelectFormattedMode: (Boolean) -> Unit,
    onSearch: (() -> Unit)?,
    showActions: Boolean,
) {
    Column {
        // Reserve the status-bar height permanently via a window-insets modifier so the content and
        // the fast-scroll thumb never slide under the system status bar when the toolbar collapses
        // (AND-23898 / AND-23897). consumeWindowInsets below stops MegaTopAppBar from re-applying the
        // same top inset, letting the collapsing toolbar shrink all the way to zero behind this spacer.
        // No background needed: MegaScaffold already paints pageBackground behind the top bar.
        Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Box(
            modifier = Modifier
                .applyScrollToHideBehavior(scrollToHideBehavior)
                .consumeWindowInsets(WindowInsets.statusBars),
        ) {
            val onTitleClick: () -> Unit = remember(scope, lazyListState, scrollToHideBehavior) {
                {
                    scope.launch {
                        lazyListState.animateScrollToItem(0)
                        scrollToHideBehavior.expand()
                    }
                }
            }
            val onClose = remember(viewModel) {
                { viewModel.handleClose() }
            }
            val onSaveToolbar = remember(viewModel) {
                { viewModel.saveFile() }
            }
            when (mode) {
                TextEditorMode.Edit, TextEditorMode.Create -> TextEditorEditModeTopAppBar(
                    title = fileName,
                    onClose = onClose,
                    onSave = onSaveToolbar,
                    onMenuAction = viewModel::onMenuAction,
                    onSelectFormattedMode = onSelectFormattedMode,
                    onTitleClick = onTitleClick,
                    hideLineNumbers = hideLineNumbers,
                    showEditModeSwitch = showEditModeSwitch,
                    isFormattedMode = isFormattedMode,
                    formattedModeLabel = formattedModeLabel,
                    editHistory = editHistory,
                    onSearch = onSearch,
                    showActions = showActions,
                )

                else -> TextEditorViewModeTopAppBar(
                    title = fileName,
                    onBack = viewModel::handleClose,
                    onMenuAction = viewModel::onMenuAction,
                    onOpenNodeOptions = onOpenNodeOptions,
                    onTitleClick = onTitleClick,
                    isRenderedPreview = isRenderedPreview,
                    onSearch = onSearch,
                    showActions = showActions,
                )
            }
        }
    }
}

/**
 * True when the top bar is considered fully hidden (for back/tap-to-reveal).
 * Exposed for unit testing the threshold logic.
 */
internal fun isBarsHidden(
    topBarHeightPx: Float,
    topBarOffsetPx: Float,
    epsilon: Float = BARS_HIDDEN_EPSILON_PX,
): Boolean = topBarHeightPx > 0f && topBarOffsetPx <= -topBarHeightPx + epsilon


/**
 * Warns that the open Markdown file is shown as raw Markdown source, because it is too large to
 * edit with formatting.
 */
@Composable
internal fun MarkdownTooLargeBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopWarningBanner(
        body = stringResource(sharedR.string.text_editor_markdown_too_large_warning),
        showCancelButton = true,
        onCancelButtonClick = onDismiss,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TEXT_EDITOR_MARKDOWN_TOO_LARGE_BANNER_TAG),
    )
}

@Composable
internal fun TextEditorErrorContent(
    description: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    EmptyStateView(
        imagePainter = painterResource(id = IconPackR.drawable.glass_error_circle),
        title = stringResource(sharedR.string.file_preview_error_title),
        modifier = modifier.testTag(TEXT_EDITOR_ERROR_CONTENT_TAG),
        description = SpannableText(description),
        primaryAction = if (onRetry != null) {
            @Composable {
                SecondaryFilledButton(
                    modifier = Modifier.testTag(TEXT_EDITOR_ERROR_RETRY_BUTTON_TAG),
                    text = stringResource(sharedR.string.general_try_again),
                    onClick = onRetry,
                )
            }
        } else {
            null
        },
    )
}

/**
 * The spinner shown while a rendered view waits for its content. It appears after
 * [TextEditorLoadingUiDelay], the same delay as the loading screen.
 */
@Composable
private fun DelayedLoadingIndicator() {
    val showLoadingUi by delayedTrue(TextEditorLoadingUiDelay)
    if (showLoadingUi) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            LargeInfiniteSpinnerIndicator()
        }
    }
}

@Composable
private fun TextEditorLoadingContent() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            modifier = Modifier.size(96.dp),
            painter = painterResource(IconPackR.drawable.ic_text_medium_solid),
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

@Composable
private fun TextEditorDiscardDialog(
    onDiscard: () -> Unit,
    onCancel: () -> Unit,
) {
    BasicDialog(
        title = stringResource(sharedR.string.general_dialog_title_discard_changes),
        description = stringResource(sharedR.string.general_dialog_discard_changes_message),
        positiveButtonText = stringResource(sharedR.string.general_dialog_discard_button),
        onPositiveButtonClicked = onDiscard,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onCancel,
        onDismiss = onCancel,
    )
}

/**
 * Edit-mode top app bar. [onTitleClick] scrolls to top and reveals the bar; action buttons
 * (Save, Line numbers, mode menu) use their own hit targets and are not affected.
 *
 * Line numbers are a plain-text affordance and disappear for Markdown files; the plain/rich
 * mode menu appears (in both edit modes) only when the document is WYSIWYG-capable. The
 * trailing icons are laid out here rather than passed as menu actions because the mode menu
 * has to be a sibling of its own anchor button for the popup to position itself against it.
 */
@Composable
private fun TextEditorEditModeTopAppBar(
    title: String,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onMenuAction: (TextEditorTopBarAction) -> Unit,
    onSelectFormattedMode: (Boolean) -> Unit,
    onTitleClick: () -> Unit,
    hideLineNumbers: Boolean,
    showEditModeSwitch: Boolean,
    isFormattedMode: Boolean,
    formattedModeLabel: String?,
    editHistory: EditHistory?,
    onSearch: (() -> Unit)?,
    showActions: Boolean = true,
) {
    MegaTopAppBar(
        title = title,
        navigationType = AppBarNavigationType.Close(onClose),
        trailingIcons = {
            if (showActions) {
                if (onSearch != null) {
                    TopBarActionButton(CommonMenuAction.Search, onSearch)
                }
                if (!hideLineNumbers) {
                    TopBarActionButton(TextEditorTopBarAction.LineNumbers) {
                        onMenuAction(TextEditorTopBarAction.LineNumbers)
                    }
                }
                if (showEditModeSwitch) {
                    TextEditorEditModeMenu(
                        isFormattedMode = isFormattedMode,
                        onSelectFormattedMode = onSelectFormattedMode,
                        formattedModeLabel = formattedModeLabel,
                        history = editHistory,
                    )
                }
                TopBarActionButton(TextEditorTopBarAction.Save, onSave)
            }
        },
        modifier = Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onTitleClick,
        ),
    )
}

/** The menu event for the edit mode the user picked. */
internal fun editModeMenuEvent(isRichText: Boolean): MenuItemEventIdentifier =
    if (isRichText) TextEditorRichTextModeMenuItemEvent else TextEditorPlainTextModeMenuItemEvent

/** Top bar icon button drawn from a menu action's own icon, description and tag. */
@Composable
private fun TopBarActionButton(
    action: MenuActionWithIcon,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(action.testTag)) {
        MegaIcon(
            painter = action.getIconPainter(),
            tint = IconColor.Primary,
            contentDescription = action.getDescription(),
        )
    }
}

/**
 * View-mode top app bar. [onTitleClick] scrolls to top and reveals the bar; action buttons
 * (More, Line numbers) use their own hit targets and are not affected.
 */
@Composable
private fun TextEditorViewModeTopAppBar(
    title: String,
    onBack: () -> Unit,
    onMenuAction: (TextEditorTopBarAction) -> Unit,
    onOpenNodeOptions: (() -> Unit)?,
    onTitleClick: () -> Unit,
    isRenderedPreview: Boolean = false,
    onSearch: (() -> Unit)? = null,
    showActions: Boolean = true,
) {
    val actions = buildList {
        if (!showActions) return@buildList
        if (onSearch != null) add(CommonMenuAction.Search)
        // Line numbers are meaningless in the rendered Markdown preview and the CSV table.
        if (!isRenderedPreview) add(TextEditorTopBarAction.LineNumbers)
        if (onOpenNodeOptions != null) add(TextEditorTopBarAction.More)
    }
    MegaTopAppBar(
        title = title,
        navigationType = AppBarNavigationType.Back(onBack),
        actions = actions,
        onActionPressed = {
            when (it) {
                CommonMenuAction.Search -> onSearch?.invoke()
                is TextEditorTopBarAction.More -> onOpenNodeOptions?.invoke()
                is TextEditorTopBarAction -> onMenuAction(it)
                else -> Unit
            }
        },
        modifier = Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onTitleClick,
        ),
    )
}

/**
 * Formatting toolbar for rich text mode: active states come from the focused block's spans,
 * typing styles, and block kind, and actions route to the ViewModel's rich path.
 */
@Composable
private fun RichEditToolbar(
    viewModel: TextEditorComposeViewModel,
    richState: RichDocumentState,
    modifier: Modifier = Modifier,
) {
    var formats by remember { mutableStateOf(MarkdownSelectionFormats.Empty) }
    val focused = richState.focusedInlineText
    LaunchedEffect(focused, richState) {
        if (focused == null) {
            // A focused code block has no inline text, so only its own button can light up.
            snapshotFlow { richState.isCodeBlockFocused() }
                .collect { formats = MarkdownSelectionFormats(isCodeBlock = it) }
            return@LaunchedEffect
        }
        // Everything the formats derive from (kind included) is read inside the snapshot flow,
        // so structural retypes from the toolbar refresh the active states too. A table cell
        // has no block kind; Paragraph keeps the structural buttons inactive there.
        snapshotFlow {
            val base = richSelectionFormats(
                kind = richState.focusedTextBlock?.kind ?: RichBlockKind.Paragraph,
                spans = focused.spans,
                typingStyles = focused.typingStyles,
                selection = focused.textFieldState.selection,
            )
            // A cross-block selection collapses the field selection; inline states then
            // reflect coverage across the document selection instead.
            val covered = richState.documentSelectionCoveredStyles(InlineToggleStyles)
            if (covered != null) {
                base.copy(
                    isBold = RichSpanStyle.Bold in covered,
                    isItalic = RichSpanStyle.Italic in covered,
                    isStrikethrough = RichSpanStyle.Strikethrough in covered,
                    isUnderline = RichSpanStyle.Underline in covered,
                    isInlineCode = RichSpanStyle.Code in covered,
                )
            } else {
                base
            }.copy(isCodeBlock = richState.isCodeBlockFocused())
        }.collect { formats = it }
    }
    // Structural actions are disabled where they cannot act on what the user sees:
    // table cells take inline styles only, and a selection reaching across blocks would
    // silently retype just the origin block. A selection held inside one block is that
    // block, so the action still does what the user sees it do.
    val selection = richState.documentSelection
    val crossBlockSelection =
        selection != null && selection.start.blockIndex != selection.end.blockIndex
    val structuralDisabled = richState.focusedCell != null || crossBlockSelection
    // The code block action is the exception: it takes the whole selection, so it stays
    // available while every selected block can go into a code block.
    val disabledActions = when {
        !structuralDisabled -> emptySet()
        richState.focusedCell == null && richState.canToggleSelectionCodeBlock() ->
            StructuralFormatActions - MarkdownFormatAction.CodeBlock

        else -> StructuralFormatActions
    }
    MarkdownFormattingToolbar(
        formats = formats,
        onAction = viewModel::applyFormatAction,
        onTextStyleSelected = viewModel::setTextStyle,
        modifier = modifier,
        textStyleEnabled = !structuralDisabled,
        disabledActions = disabledActions,
    )
}

private fun richSelectionFormats(
    kind: RichBlockKind,
    spans: List<RichSpan>,
    typingStyles: Set<RichSpanStyle>,
    selection: TextRange,
): MarkdownSelectionFormats {
    fun active(style: RichSpanStyle): Boolean = if (selection.collapsed) {
        style in typingStyles
    } else {
        RichSpanAdjuster.isCovered(spans, selection.min, selection.max, style)
    }
    return MarkdownSelectionFormats(
        isBold = active(RichSpanStyle.Bold),
        isItalic = active(RichSpanStyle.Italic),
        isStrikethrough = active(RichSpanStyle.Strikethrough),
        isUnderline = active(RichSpanStyle.Underline),
        isInlineCode = active(RichSpanStyle.Code),
        isLink = spans.any {
            it.style is RichSpanStyle.Link &&
                    selection.min > it.start && selection.max <= it.end
        },
        headingLevel = (kind as? RichBlockKind.Heading)?.level,
        // Bullet, numbered, and task lists are three exclusive flavors: a task item lights
        // only the checklist button, whatever its underlying marker type.
        isBulletList = kind is RichBlockKind.Item && !kind.ordered && kind.checked == null,
        isOrderedList = kind is RichBlockKind.Item && kind.ordered && kind.checked == null,
        isTaskList = kind is RichBlockKind.Item && kind.checked != null,
        isQuote = kind is RichBlockKind.Quote,
    )
}

private fun RichDocumentState.isCodeBlockFocused(): Boolean =
    focusedIndex?.let { blocks.getOrNull(it) } is CodeBlockEditState

/**
 * Opens a link in the content of the file. A web link opens as written, without the noplans parameter,
 * because it is the file's content. An email link opens the email app, because [MegaNavigator.launchUrl]
 * opens a browser first.
 */
private fun openContentLink(context: Context, navigator: MegaNavigator, url: String) {
    if (url.startsWith(MailtoScheme)) {
        try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, url.toUri()))
        } catch (e: ActivityNotFoundException) {
            Timber.w(e, "No app opens email links")
        }
    } else {
        navigator.launchUrl(context, url, appendNoPlansParam = false)
    }
}

private val StructuralFormatActions = setOf(
    MarkdownFormatAction.BulletList,
    MarkdownFormatAction.OrderedList,
    MarkdownFormatAction.TaskList,
    MarkdownFormatAction.Quote,
    MarkdownFormatAction.CodeBlock,
)

private val InlineToggleStyles = setOf(
    RichSpanStyle.Bold,
    RichSpanStyle.Italic,
    RichSpanStyle.Underline,
    RichSpanStyle.Strikethrough,
    RichSpanStyle.Code,
)

internal const val TEXT_EDITOR_ERROR_CONTENT_TAG = "text_editor:error_content"
internal const val TEXT_EDITOR_ERROR_RETRY_BUTTON_TAG = "text_editor:error_retry_button"
internal const val TEXT_EDITOR_MARKDOWN_TOO_LARGE_BANNER_TAG =
    "text_editor:markdown_too_large_banner"

// TODO Move the CSV table strings to strings_shared.xml and Weblate once the product team confirms the wording.
private const val CsvTableModeLabel = "Table"
private const val CsvSearchPlaceholder = "Search in table"

private const val MailtoScheme = "mailto:"
