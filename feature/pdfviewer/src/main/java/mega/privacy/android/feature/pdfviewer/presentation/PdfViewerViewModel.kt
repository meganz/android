package mega.privacy.android.feature.pdfviewer.presentation

import android.content.Context
import android.graphics.RectF
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shockwave.pdfium.PdfTextMatch
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.mapper.OfflineTypedNodeMapper
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.entity.pdf.LastPageViewedInPdf
import mega.privacy.android.domain.exception.DataTooLargeException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveRecentlyUsedItemIfQualifiesUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetBoundedDataBytesFromUrlUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.GetPublicNodeByIdUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishOrDeletedUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.chat.GetChatFileUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineFileInformationByIdUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.pdf.GetLastPageViewedInPdfUseCase
import mega.privacy.android.domain.usecase.pdf.SetOrUpdateLastPageViewedInPdfUseCase
import mega.privacy.android.feature.pdfviewer.presentation.PdfViewerViewModel.Companion.PREFETCH_RADIUS
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerError
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerSource
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import mega.privacy.android.feature.pdfviewer.presentation.model.pageRangesOf
import mega.privacy.android.feature.pdfviewer.presentation.model.selectionAnchors
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngine
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngineFactory
import mega.privacy.android.feature.pdfviewer.search.PdfTextRange
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.mobile.analytics.event.PdfViewerSearchMenuToolbarEvent
import mega.privacy.mobile.analytics.event.PdfViewerSearchPerformedEvent
import timber.log.Timber
import java.io.File
import java.net.URL

/**
 * ViewModel for the PDF Viewer screen.
 *
 * Owns a [PdfSearchEngine] (from [PdfSearchEngineFactory]) and manages the complete search pipeline.
 * Search results and highlight rects flow down to the UI via [PdfViewerState];
 * the UI never pushes computed data back up to the ViewModel.
 */
@HiltViewModel(assistedFactory = PdfViewerViewModel.Factory::class)
internal class PdfViewerViewModel @AssistedInject constructor(
    @Assisted private val args: Args,
    @ApplicationContext private val context: Context,
    private val pdfSearchEngineFactory: PdfSearchEngineFactory,
    private val getLastPageViewedInPdfUseCase: GetLastPageViewedInPdfUseCase,
    private val setOrUpdateLastPageViewedInPdfUseCase: SetOrUpdateLastPageViewedInPdfUseCase,
    private val getBoundedDataBytesFromUrlUseCase: GetBoundedDataBytesFromUrlUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val isNodeInRubbishOrDeletedUseCase: IsNodeInRubbishOrDeletedUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val saveRecentlyUsedItemIfQualifiesUseCase: SaveRecentlyUsedItemIfQualifiesUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getPublicNodeUseCase: GetPublicNodeUseCase,
    private val getPublicNodeByIdUseCase: GetPublicNodeByIdUseCase,
    private val getChatFileUseCase: GetChatFileUseCase,
    private val getOfflineFileInformationByIdUseCase: GetOfflineFileInformationByIdUseCase,
    private val offlineTypedNodeMapper: OfflineTypedNodeMapper,
) : ViewModel() {

    private val _state = MutableStateFlow(PdfViewerState())
    val state: StateFlow<PdfViewerState> = _state.asStateFlow()

    // External and zip files are plain local documents: there is no MEGA node to resolve, no
    // reading position to persist and nothing to surface in Continue Where Left Off.
    private val hasNoMegaNode = args.isExternalFile || args.isFromZip

    // search text (debounce + flatMapLatest) reacts to this.
    private val _rawQuery = MutableStateFlow("")

    // search engine is ready to accept queries.
    private val _searchEngineReady = MutableStateFlow(false)

    // Guards searchEngine assignment against race between init coroutine and onCleared.
    private val engineLock = Any()

    private var searchEngine: PdfSearchEngine? = null

    // All three fields below are accessed only on Dispatchers.Main (viewModelScope default),
    // so no synchronization is needed.

    // Incremented on every query change; captured once per fetchRectsForVisiblePages call so
    // all coroutines launched from that call skip state updates if the query has since changed.
    private var rectFetchGeneration = 0

    // Pages that currently have an in-flight rect fetch.
    private val fetchingPages = mutableSetOf<Int>()

    // results grouped by pageIndex for O(1) lookup in fetchRectsForVisiblePages.
    private var searchMatchesByPage: Map<Int, List<PdfTextMatch>> = emptyMap()

    // The last search hit count this session: keeps the last non-zero count,
    // falling back to 0 only if no search ever matched. null = no search ran. Logged once on deactivateSearch.
    private var lastPerformedSearchResultCount: Int? = null

    // The text selection fields below are accessed only on Dispatchers.Main.

    // Incremented by every action that replaces or clears the selection, so that a selection
    // computed for an older state is dropped instead of written.
    private var selectionVersion = 0

    private var selectionCache: SelectionCache? = null

    // Conflated so that only the latest point waits while one hit-test runs.
    private val handleMoves = Channel<HandleMove>(Channel.CONFLATED)

    private var copyJob: Job? = null

    init {
        loadFileExplorerFeatureFlag()
        loadTextSelectionFeatureFlag()
        initializeFromArgs()
        observeSearchPipeline()
        observeConnectivity()
        monitorOfflineNodeAvailability()
        loadCurrentNode()
        monitorNodeUpdates()
        observeHandleMoves()
    }

    private fun loadFileExplorerFeatureFlag() {
        viewModelScope.launch {
            val enabled =
                runCatching { getFeatureFlagValueUseCase(AppFeatures.CloudExplorer) }.getOrElse { false }
            _state.update { it.copy(isFileExplorerEnabled = enabled) }
        }
    }

    private fun loadTextSelectionFeatureFlag() {
        viewModelScope.launch {
            val enabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.PdfViewerTextSelection)
            }.getOrElse { false }
            _state.update { it.copy(isTextSelectionEnabled = enabled) }
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            monitorConnectivityUseCase()
                .catch { Timber.e(it, "Connectivity monitoring failed") }
                .collect { connected ->
                    _state.update { it.copy(isOnline = connected) }
                }
        }
    }

    private fun monitorOfflineNodeAvailability() {
        if (args.nodeSourceType != NodeSourceType.OFFLINE) return
        viewModelScope.launch {
            monitorOfflineNodeUpdatesUseCase()
                .catch { Timber.e(it, "Offline node monitoring failed") }
                .collect { offlineList ->
                    val handle = args.nodeHandle.toString()
                    val stillAvailable = offlineList.any { it.handle == handle }
                    if (!stillAvailable) {
                        _state.update { it.copy(dismissEvent = triggered) }
                    }
                }
        }
    }

    private fun initializeFromArgs() {
        _state.update { currentState ->
            currentState.copy(
                title = args.title,
                nodeHandle = args.nodeHandle,
                nodeSourceType = args.nodeSourceType,
                isFromChat = args.chatId != null,
                isFromFolderLink = args.nodeSourceType == NodeSourceType.FOLDER_LINK,
                isFromFileLink = args.nodeSourceType == NodeSourceType.FILE_LINK,
                isOffline = args.nodeSourceType == NodeSourceType.OFFLINE,
                isExternalFile = args.isExternalFile,
                isFromZip = args.isFromZip,
                source = createSourceFromArgs(),
            )
        }

        if (hasNoMegaNode) {
            // Files without a MEGA node don't save currentPage
            _state.update { it.copy(currentPage = 1) }
        } else {
            // Show loading until currentPage is resolved
            loadLastViewedPage()
        }

        // For remote http/https URLs, fetch bytes before rendering (and searching).
        if (!args.isLocalContent &&
            (args.contentUri.startsWith("http://") || args.contentUri.startsWith("https://"))
        ) {
            loadPdfBytes(args.contentUri)
        } else {
            // Local content — initialise search engine immediately from source URI.
            initSearchEngineFromSource()
        }
    }

    private fun loadPdfBytes(url: String) {
        viewModelScope.launch {
            runCatching {
                getBoundedDataBytesFromUrlUseCase(URL(url), maxRemotePdfBytes)
            }.onSuccess { bytes ->
                if (bytes != null) {
                    _state.update { it.copy(pdfBytes = PdfBytes(bytes)) }
                    Timber.d("PDF bytes loaded: ${bytes.size} bytes")
                    // Initialise search engine with the downloaded bytes.
                    initSearchEngineFromBytes(bytes)
                } else {
                    Timber.e("Failed to load PDF bytes: null result")
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = PdfViewerError.StreamingError(null),
                        )
                    }
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                if (error is DataTooLargeException) {
                    Timber.e("PDF exceeds the ${error.maxBytes} byte in-memory limit")
                } else {
                    Timber.e(error, "Exception loading PDF bytes from URL")
                }
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = PdfViewerError.StreamingError(error.message),
                    )
                }
            }
        }
    }

    private fun initSearchEngineFromBytes(bytes: ByteArray) {
        viewModelScope.launch(ioDispatcher) {
            val engine = pdfSearchEngineFactory.create(context)
            val password = _state.value.currentPassword
            val opened = engine.openFromBytes(bytes, password)
            if (opened) {
                synchronized(engineLock) {
                    if (!isActive) {
                        engine.close()
                        return@launch
                    }
                    searchEngine?.close()
                    searchEngine = engine
                }
                _searchEngineReady.value = true
                Timber.d("PdfSearchEngine initialised from bytes")
            } else {
                engine.close()
                Timber.w("PdfSearchEngine failed to open from bytes")
            }
        }
    }

    private fun initSearchEngineFromSource() {
        val source = _state.value.source ?: return
        viewModelScope.launch(ioDispatcher) {
            val engine = pdfSearchEngineFactory.create(context)
            val password = _state.value.currentPassword

            // For offline files, use openFromFilePath for better reliability
            val opened = when (source) {
                is PdfViewerSource.Offline -> {
                    Timber.d("PdfSearchEngine: opening offline file from path: ${source.localPath}")
                    engine.openFromFilePath(source.localPath, password)
                }

                else -> {
                    val uri = resolveLocalUri(source) ?: run {
                        engine.close()
                        Timber.w("PdfSearchEngine: could not resolve local URI for source $source")
                        return@launch
                    }
                    engine.openFromUri(uri, password)
                }
            }

            if (opened) {
                synchronized(engineLock) {
                    if (!isActive) {
                        engine.close()
                        return@launch
                    }
                    searchEngine?.close()
                    searchEngine = engine
                }
                _searchEngineReady.value = true
                Timber.d("PdfSearchEngine initialised from source: $source")
            } else {
                engine.close()
                Timber.w("PdfSearchEngine failed to open from source: $source")
            }
        }
    }

    /**
     * Re-initialise the search engine after a password change.
     * Called when the user submits a new password.
     */
    private fun reinitSearchEngine() {
        _searchEngineReady.value = false
        val bytes = _state.value.pdfBytes?.bytes
        if (bytes != null) {
            initSearchEngineFromBytes(bytes)
        } else {
            initSearchEngineFromSource()
        }
    }

    private fun resolveLocalUri(source: PdfViewerSource): Uri? = when (source) {
        is PdfViewerSource.Offline -> Uri.fromFile(File(source.localPath))
        is PdfViewerSource.ZipFile -> Uri.parse(source.contentUri)
        is PdfViewerSource.ExternalFile -> Uri.parse(source.contentUri)
        is PdfViewerSource.CloudNode ->
            if (source.isLocalContent) source.contentUri.toLocalUri() else null

        is PdfViewerSource.ChatAttachment ->
            if (source.isLocalContent) source.contentUri.toLocalUri() else null

        is PdfViewerSource.FileLink ->
            if (source.isLocalContent) source.contentUri.toLocalUri() else null

        is PdfViewerSource.FolderLink ->
            if (source.isLocalContent) source.contentUri.toLocalUri() else null
    }

    private fun String.toLocalUri(): Uri =
        if (startsWith("/")) Uri.fromFile(File(this)) else this.toUri()

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun observeSearchPipeline() {
        viewModelScope.launch {
            combine(_rawQuery, _searchEngineReady) { query, engineReady ->
                // Emit a non-empty query only when the engine is available.
                if (engineReady && query.length >= 2) query else ""
            }
                .debounce(300)
                .distinctUntilChanged()
                .flatMapLatest { query ->
                    if (query.isEmpty()) {
                        // false = not a real search (empty/cleared query), so it must not affect the count.
                        flow { emit(emptyList<PdfTextMatch>() to false) }
                    } else {
                        flow {
                            val results = runCatching {
                                searchEngine?.searchAllPages(query) ?: emptyList()
                            }.onFailure { e ->
                                // Re-throw so flatMapLatest can cancel this flow when a new query arrives.
                                if (e is CancellationException) throw e
                                Timber.e(e, "Search error")
                            }.getOrDefault(emptyList())
                            emit(results to true)
                        }.flowOn(ioDispatcher)
                    }
                }
                .collect { (results, isRealSearch) ->
                    // Keep the last non-zero hit count (or 0 if no search ever matched) for the analytics event.
                    if (isRealSearch && (results.isNotEmpty() || lastPerformedSearchResultCount == null)) {
                        lastPerformedSearchResultCount = results.size
                    }
                    searchMatchesByPage = results.groupBy { it.pageIndex }
                    val firstMatch = results.firstOrNull()
                    val pdfRects = firstMatch?.let {
                        withContext(ioDispatcher) {
                            runCatching { searchEngine?.getPdfRects(it) }.getOrNull()
                        }
                    }
                    _state.update { current ->
                        current.copy(
                            // Auto-navigate to the first match's page.
                            currentPage = firstMatch?.let { m -> m.pageIndex + 1 }
                                ?: current.currentPage,
                            searchState = current.searchState.copy(
                                results = results,
                                currentMatchIndex = if (results.isEmpty()) -1 else 0,
                                currentMatchPdfRects = pdfRects,
                                currentMatchPageIndex = firstMatch?.pageIndex ?: -1,
                                isSearching = false,
                                allMatchRectsByPage = emptyMap(),
                            )
                        )
                    }
                    if (firstMatch != null) {
                        fetchRectsForVisiblePages(firstMatch.pageIndex)
                    }
                }
        }
    }

    /**
     * Invalidates all in-flight rect fetches by incrementing the generation counter and
     * clearing the in-flight tracking set. Callers are responsible for clearing
     * [PdfViewerSearchState.allMatchRectsByPage] in their own state update.
     */
    private fun clearRectCache() {
        rectFetchGeneration++
        fetchingPages.clear()
        searchMatchesByPage = emptyMap()
    }

    /**
     * Fetches bounding rects for all matches on pages surrounding [centerPageIndex] (±[PREFETCH_RADIUS] pages).
     * Results are stored in [PdfViewerSearchState.allMatchRectsByPage]. Already-fetched or
     * in-flight pages are skipped. All results are retained until the search query changes.
     */
    private fun fetchRectsForVisiblePages(centerPageIndex: Int) {
        val searchState = _state.value.searchState
        if (!searchState.hasResults) return

        val totalPages = _state.value.totalPages
        if (totalPages == 0) return
        val from = (centerPageIndex - PREFETCH_RADIUS).coerceAtLeast(0)
        val to = (centerPageIndex + PREFETCH_RADIUS).coerceAtMost(totalPages - 1)
        val pageRange = from..to
        val generation = rectFetchGeneration

        for (pageIndex in pageRange) {
            if (searchState.allMatchRectsByPage.containsKey(pageIndex)) continue
            val matchesForPage = searchMatchesByPage[pageIndex] ?: emptyList()
            if (matchesForPage.isEmpty()) continue
            if (!fetchingPages.add(pageIndex)) continue  // already in-flight

            viewModelScope.launch {
                val allRects = withContext(ioDispatcher) {
                    matchesForPage.flatMap { match ->
                        runCatching { searchEngine?.getPdfRects(match) ?: emptyList() }
                            .getOrElse { emptyList() }
                    }
                }
                if (generation == rectFetchGeneration) {
                    fetchingPages.remove(pageIndex)
                    _state.update { current ->
                        current.copy(
                            searchState = current.searchState.copy(
                                allMatchRectsByPage = current.searchState.allMatchRectsByPage + (pageIndex to allRects)
                            )
                        )
                    }
                }
            }
        }
    }

    fun toggleToolbarVisibility() {
        _state.update { it.copy(isToolbarVisible = !it.isToolbarVisible) }
    }

    fun hideToolbar() {
        _state.update { it.copy(isToolbarVisible = false) }
    }

    fun onPageChanged(page: Int, totalPages: Int) {
        _state.update { it.copy(currentPage = page, totalPages = totalPages) }
        if (_state.value.searchState.hasResults) {
            fetchRectsForVisiblePages(page - 1) // page is 1-indexed; convert to 0-indexed
        }
        if (!hasNoMegaNode) {
            viewModelScope.launch {
                runCatching {
                    setOrUpdateLastPageViewedInPdfUseCase(
                        LastPageViewedInPdf(
                            nodeHandle = args.nodeHandle,
                            lastPageViewed = page.toLong()
                        )
                    )
                }.onFailure { Timber.e(it, "Failed to persist last viewed PDF page") }
            }
        }
    }

    fun onLoadComplete(pageCount: Int) {
        cancelTextSelectionWork()
        _state.update {
            it.copy(
                isLoading = false,
                totalPages = pageCount,
                error = null,
                textSelection = null,
            )
        }
    }

    fun onLoadError(error: PdfViewerError) {
        _state.update { current ->
            val resolvedError = when {
                error is PdfViewerError.PasswordProtected &&
                        current.currentPassword != null ->
                    PdfViewerError.InvalidPassword

                else -> error
            }
            current.copy(
                isLoading = false,
                error = resolvedError,
            )
        }
    }

    /**
     * Call when the user edits the password field so the inline "incorrect password" hint clears
     * while the dialog stays open.
     */
    fun onPasswordDialogInputChanged() {
        _state.update { current ->
            when (current.error) {
                is PdfViewerError.InvalidPassword ->
                    current.copy(error = PdfViewerError.PasswordProtected)

                else -> current
            }
        }
    }

    fun submitPassword(password: String) {
        cancelTextSelectionWork()
        _state.update {
            it.copy(
                currentPassword = password,
                isLoading = true,
                error = null,
                textSelection = null,
            )
        }
        reinitSearchEngine()
    }

    fun retryLoad() {
        cancelTextSelectionWork()
        _state.update { it.copy(isLoading = true, error = null, textSelection = null) }
        if (!args.isLocalContent &&
            (args.contentUri.startsWith("http://") || args.contentUri.startsWith("https://"))
        ) {
            loadPdfBytes(args.contentUri)
        }
    }

    fun resetDismissEvent() {
        _state.update { it.copy(dismissEvent = consumed) }
    }

    /**
     * Selects the word at a point in PDF coordinates. Does nothing when text selection is
     * disabled, the document forbids copying or no character is near the point.
     */
    fun onTextLongPress(pageIndex: Int, pdfX: Float, pdfY: Float) {
        if (!_state.value.isTextSelectionEnabled) return
        val version = ++selectionVersion
        viewModelScope.launch {
            val selection = withEngine { engine ->
                if (!engine.canCopyText()) return@withEngine null
                val charIndex = engine.charIndexAt(pageIndex, pdfX, pdfY)
                    ?: return@withEngine null
                val word = engine.wordRangeAt(pageIndex, charIndex) ?: return@withEngine null
                buildSelection(
                    engine = engine,
                    start = PdfTextPosition(pageIndex, word.start),
                    end = PdfTextPosition(pageIndex, word.endExclusive - 1),
                )
            } ?: return@launch
            commitSelection(version, selection)
        }
    }

    /**
     * Moves one end of the selection to the character at a point in PDF coordinates, on any page.
     * The handles never cross, so the selection keeps at least one character.
     */
    fun onSelectionHandleMoved(
        handle: SelectionHandle,
        pageIndex: Int,
        pdfX: Float,
        pdfY: Float,
    ) {
        if (_state.value.textSelection == null) return
        handleMoves.trySend(HandleMove(handle, pageIndex, pdfX, pdfY, selectionVersion))
    }

    /**
     * Replaces the selection with all text of [pageIndex]. Does nothing when the page has no text.
     */
    fun selectAllOnPage(pageIndex: Int) {
        val version = ++selectionVersion
        viewModelScope.launch {
            val selection = withEngine { engine ->
                if (!engine.canCopyText()) return@withEngine null
                val page = engine.pageRange(pageIndex) ?: return@withEngine null
                buildSelection(
                    engine = engine,
                    start = PdfTextPosition(pageIndex, page.start),
                    end = PdfTextPosition(pageIndex, page.endExclusive - 1),
                )
            } ?: return@launch
            commitSelection(version, selection)
        }
    }

    /**
     * Emits the selected text as [PdfViewerState.copyTextEvent] and clears the selection.
     * The screen writes the clipboard, so that this ViewModel has no Android clipboard dependency.
     */
    fun copySelection() {
        val selection = _state.value.textSelection ?: return
        val version = selectionVersion
        copyJob?.cancel()
        copyJob = viewModelScope.launch {
            val text = withEngine { engine ->
                pageRangesOf(selection.start, selection.end) { cachedPageRange(engine, it) }
                    .map { range ->
                        currentCoroutineContext().ensureActive()
                        engine.text(range)
                    }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
            }
            if (text.isNullOrEmpty()) return@launch
            // A selection that the user made while the text was read stays.
            val isUnchanged = version == selectionVersion
            if (isUnchanged) selectionVersion++
            _state.update {
                it.copy(
                    copyTextEvent = triggered(text),
                    textSelection = if (isUnchanged) null else it.textSelection,
                )
            }
        }
    }

    fun onCopyTextEventConsumed() {
        _state.update { it.copy(copyTextEvent = consumed()) }
    }

    fun clearTextSelection() {
        cancelTextSelectionWork()
        _state.update { it.copy(textSelection = null) }
    }

    private fun cancelTextSelectionWork() {
        selectionVersion++
        copyJob?.cancel()
        copyJob = null
    }

    private fun observeHandleMoves() {
        viewModelScope.launch {
            for (move in handleMoves) {
                runCatching { applyHandleMove(move) }.onFailure {
                    if (it is CancellationException) throw it
                    Timber.e(it, "Failed to move the text selection handle")
                }
            }
        }
    }

    private suspend fun applyHandleMove(move: HandleMove) {
        if (move.version != selectionVersion) return
        val current = _state.value.textSelection ?: return
        val selection = withEngine { engine ->
            val charIndex = engine.charIndexAt(move.pageIndex, move.pdfX, move.pdfY)
                ?: return@withEngine null
            val position = PdfTextPosition(move.pageIndex, charIndex)
            val (start, end) = when (move.handle) {
                SelectionHandle.Start -> minOf(position, current.end) to current.end
                SelectionHandle.End -> current.start to maxOf(position, current.start)
            }
            if (start == current.start && end == current.end) return@withEngine null
            buildSelection(engine, start, end)
        } ?: return
        commitSelection(move.version, selection, base = current)
    }

    /**
     * Writes [selection] only when no action replaced or cleared the selection since [version],
     * and, for a handle move, only when the selection is still the [base] that it was built from.
     */
    private fun commitSelection(
        version: Int,
        selection: PdfTextSelection,
        base: PdfTextSelection? = null,
    ) {
        if (version != selectionVersion) return
        if (base != null && _state.value.textSelection !== base) return
        _state.update { it.copy(textSelection = selection) }
    }

    private suspend fun buildSelection(
        engine: PdfSearchEngine,
        start: PdfTextPosition,
        end: PdfTextPosition,
    ): PdfTextSelection? {
        val cache = selectionCacheFor(engine)
        val ranges = pageRangesOf(start, end) { cachedPageRange(engine, it) }
        if (ranges.isEmpty()) return null
        val rectsByRange = ranges.associateWith { range ->
            cache.rectsByRange[range] ?: engine.rects(range)
        }
        cache.rectsByRange = rectsByRange
        val pageRects = rectsByRange.entries.associate { (range, rects) -> range.pageIndex to rects }
        val (startAnchor, endAnchor) = selectionAnchors(
            startBox = engine.charBox(start.pageIndex, start.charIndex),
            endBox = engine.charBox(end.pageIndex, end.charIndex),
            startPageRects = pageRects[start.pageIndex].orEmpty(),
            endPageRects = pageRects[end.pageIndex].orEmpty(),
        ) ?: return null
        return PdfTextSelection(start, end, pageRects, startAnchor, endAnchor)
    }

    private suspend fun cachedPageRange(engine: PdfSearchEngine, pageIndex: Int): PdfTextRange? {
        val pageRanges = selectionCacheFor(engine).pageRanges
        if (pageIndex in pageRanges) return pageRanges[pageIndex]
        return engine.pageRange(pageIndex).also { pageRanges[pageIndex] = it }
    }

    private fun selectionCacheFor(engine: PdfSearchEngine): SelectionCache =
        selectionCache?.takeIf { it.engine === engine }
            ?: SelectionCache(engine).also { selectionCache = it }

    /**
     * Returns null when the engine is not open yet; the engine serialises its own native calls.
     */
    private suspend fun <T> withEngine(block: suspend (PdfSearchEngine) -> T?): T? {
        if (!_searchEngineReady.value) return null
        val engine = synchronized(engineLock) { searchEngine } ?: return null
        return block(engine)
    }

    fun activateSearch() {
        lastPerformedSearchResultCount = null
        Analytics.tracker.trackEvent(PdfViewerSearchMenuToolbarEvent)
        cancelTextSelectionWork()
        _state.update {
            it.copy(
                searchState = it.searchState.copy(isSearchActive = true),
                textSelection = null,
            )
        }
    }

    fun deactivateSearch() {
        // Report once per session the last matched hit count (0 if none); null means no search ran, so skip.
        lastPerformedSearchResultCount?.let { resultCount ->
            Analytics.tracker.trackEvent(PdfViewerSearchPerformedEvent(resultCount = resultCount))
        }
        lastPerformedSearchResultCount = null
        clearRectCache()
        _rawQuery.value = ""
        _state.update { it.copy(searchState = PdfViewerSearchState(isSearchActive = false)) }
    }

    /**
     * Called as the user types in the search field.
     * The reactive pipeline ([observeSearchPipeline]) handles debounce and cancellation.
     */
    fun onSearchQueryChanged(text: String) {
        clearRectCache()
        _rawQuery.value = text
        _state.update {
            it.copy(
                searchState = it.searchState.copy(
                    query = text,
                    isSearching = text.length >= 2,
                    allMatchRectsByPage = emptyMap(),
                )
            )
        }
    }

    /**
     * Navigate to the next search result.
     * Updates both [PdfViewerState.currentPage] and [PdfViewerSearchState.currentMatchIndex]
     * so the PDF scrolls to the correct page.
     */
    fun navigateToNextMatch() {
        val search = _state.value.searchState
        if (!search.hasResults) return
        val next = (search.currentMatchIndex + 1) % search.totalMatches
        selectMatch(next)
    }

    /**
     * Navigate to the previous search result.
     * Updates both [PdfViewerState.currentPage] and [PdfViewerSearchState.currentMatchIndex].
     */
    fun navigateToPreviousMatch() {
        val search = _state.value.searchState
        if (!search.hasResults) return
        val prev = if (search.currentMatchIndex <= 0) search.totalMatches - 1
        else search.currentMatchIndex - 1
        selectMatch(prev)
    }

    private fun selectMatch(index: Int) {
        val match = _state.value.searchState.results.getOrNull(index) ?: return
        viewModelScope.launch {
            val pdfRects = withContext(ioDispatcher) {
                runCatching { searchEngine?.getPdfRects(match) }.getOrNull()
            }
            _state.update { current ->
                current.copy(
                    currentPage = match.pageIndex + 1,
                    searchState = current.searchState.copy(
                        currentMatchIndex = index,
                        currentMatchPdfRects = pdfRects,
                        currentMatchPageIndex = match.pageIndex,
                    )
                )
            }
        }
    }

    public override fun onCleared() {
        super.onCleared()
        persistContinueWhereLeftOffOnExit()
        synchronized(engineLock) {
            searchEngine?.close()
            searchEngine = null
        }
    }

    /**
     * Decides whether the PDF belongs in Continue Where Left Off when the user leaves the viewer,
     * rather than adding it on open. A document read through to the near-completion fraction is
     * dropped from the carousel (and any stale entry removed) so a finished document is not
     * surfaced back as resumable; anything less is saved as resumable.
     *
     * The last viewed page is persisted independently in [onPageChanged], so reading progress is
     * retained regardless of this widget decision. Runs on [applicationScope] because
     * [viewModelScope] is already cancelled by the time [onCleared] is called.
     */
    private fun persistContinueWhereLeftOffOnExit() {
        if (hasNoMegaNode) return
        val currentPage = _state.value.currentPage ?: return
        val totalPages = _state.value.totalPages
        if (totalPages <= 0) return
        val nodeHandle = args.nodeHandle
        val fileName = args.title.orEmpty()
        applicationScope.launch {
            runCatching {
                saveRecentlyUsedItemIfQualifiesUseCase(
                    nodeHandle = nodeHandle,
                    type = RecentlyUsedType.PDF,
                    fileName = fileName,
                    progress = currentPage.toFloat() / totalPages,
                )
            }.onFailure { Timber.e(it, "Failed to persist PDF Continue Where Left Off on exit") }
        }
    }

    private fun createSourceFromArgs(): PdfViewerSource {
        val contentUri = args.contentUri
        val isLocal = args.isLocalContent

        if (args.isExternalFile) {
            return PdfViewerSource.ExternalFile(
                contentUri = contentUri,
                fileName = args.title,
            )
        }

        if (args.isFromZip) {
            return PdfViewerSource.ZipFile(contentUri = contentUri)
        }

        if (args.nodeSourceType == NodeSourceType.OFFLINE) {
            return PdfViewerSource.Offline(
                handle = args.nodeHandle.toString(),
                localPath = contentUri,
            )
        }

        if (args.chatId != null) {
            return PdfViewerSource.ChatAttachment(
                chatId = args.chatId,
                messageId = args.messageId ?: -1L,
                nodeHandle = args.nodeHandle,
                contentUri = contentUri,
                isLocalContent = isLocal,
            )
        }

        return when (args.nodeSourceType) {
            NodeSourceType.FOLDER_LINK -> PdfViewerSource.FolderLink(
                nodeHandle = args.nodeHandle,
                contentUri = contentUri,
                isLocalContent = isLocal,
            )

            NodeSourceType.FILE_LINK -> PdfViewerSource.FileLink(
                serializedNode = "",
                url = null,
                contentUri = contentUri,
                isLocalContent = isLocal,
            )

            NodeSourceType.RUBBISH_BIN,
            NodeSourceType.BACKUPS,
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.VERSIONS,
                -> PdfViewerSource.CloudNode(
                nodeHandle = args.nodeHandle,
                contentUri = contentUri,
                isLocalContent = isLocal,
                nodeSourceType = args.nodeSourceType,
            )

            else -> PdfViewerSource.CloudNode(
                nodeHandle = args.nodeHandle,
                contentUri = contentUri,
                isLocalContent = isLocal,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            )
        }
    }

    private fun loadLastViewedPage() {
        viewModelScope.launch {
            val lastPage = runCatching { getLastPageViewedInPdfUseCase(args.nodeHandle)?.toInt() ?: 1 }
                    .onFailure { Timber.e(it, "Failed to load last viewed page for node ${args.nodeHandle}") }
                    .getOrDefault(1)
            _state.update { it.copy(currentPage = lastPage) }
        }
    }

    /**
     * Resolves the current [TypedNode] and stores it on state.
     *
     * The destination feeds this node into [NodeOptionsActionViewModel.updateSelectionModeAvailableActions]
     * to populate the floating-toolbar action list — the same path used by Cloud Drive's
     * selection-mode toolbar.
     *
     * For OFFLINE sources whose original cloud node is gone, falls back to the offline file
     * information so the toolbar still works on orphan offline copies (mirrors
     * `NodeOptionsBottomSheetViewModel.loadOfflineFallbackNode`).
     *
     * For FILE_LINK sources the node is not in the signed-in account, so it is resolved from the
     * public link URL via [GetPublicNodeUseCase] instead of by handle.
     *
     * For FOLDER_LINK sources the node lives in the folder-link session (MegaApiFolder), not the
     * account, so [GetNodeByIdUseCase] (account-only) would return null. It is resolved via
     * [GetPublicNodeByIdUseCase], which falls back to the folder API and authorizes the node.
     *
     * Chat attachments received from others are not in the account, so the handle lookup returns null,
     * and they resolve via [GetChatFileUseCase] instead.
     *
     * No-op for sources without a MEGA node (external and zip files).
     */
    private fun loadCurrentNode() {
        if (hasNoMegaNode || args.nodeHandle == INVALID_NODE_HANDLE) return
        viewModelScope.launch {
            val node: TypedNode? = when (args.nodeSourceType) {
                NodeSourceType.FILE_LINK -> loadPublicLinkNode()

                NodeSourceType.FOLDER_LINK ->
                    runCatching { getPublicNodeByIdUseCase(NodeId(args.nodeHandle)) }
                        .onFailure { Timber.e(it, "Failed to resolve folder-link node for floating toolbar") }
                        .getOrNull()

                else -> {
                    val nodeId = NodeId(args.nodeHandle)
                    runCatching { getNodeByIdUseCase(nodeId) }
                        .getOrElse {
                            Timber.e(it, "Failed to resolve node for floating toolbar")
                            null
                        } ?: loadChatFallbackNode() ?: loadOfflineFallbackNode(nodeId)
                }
            }
            node ?: return@launch
            _state.update { it.copy(currentNode = node, title = node.name) }
        }
    }

    /**
     * Refreshes the title and current node when the open node changes elsewhere (rename, or a
     * permission change on another device / web), keeping the toolbar and action list in sync.
     * Closes the viewer when the open node is moved to the Rubbish Bin or deleted, from this
     * device or elsewhere.
     */
    private fun monitorNodeUpdates() {
        if (hasNoMegaNode || args.nodeHandle == INVALID_NODE_HANDLE) return
        monitorNodeUpdatesUseCase()
            .mapNotNull { update ->
                update.changes.entries.firstOrNull { it.key.id.longValue == args.nodeHandle }?.value
            }
            .onEach { changes ->
                if (isOpenNodeRemoved(changes)) {
                    _state.update { it.copy(dismissEvent = triggered) }
                } else {
                    loadCurrentNode()
                }
            }
            .catch { Timber.e(it, "PDF viewer: node updates flow failed") }
            .launchIn(viewModelScope)
    }

    /**
     * An offline or chat source shows its own copy, so a removed cloud node does not affect it.
     * A Rubbish Bin source is already in the Rubbish Bin, so only a delete removes it.
     * Any other source is removed when the open node moves to the Rubbish Bin or is deleted.
     */
    private suspend fun isOpenNodeRemoved(changes: List<NodeChanges>): Boolean =
        when (args.nodeSourceType) {
            NodeSourceType.OFFLINE, NodeSourceType.CHAT -> false
            NodeSourceType.RUBBISH_BIN -> NodeChanges.Remove in changes
            else -> (NodeChanges.Parent in changes || NodeChanges.Remove in changes) &&
                    runCatching { isNodeInRubbishOrDeletedUseCase(args.nodeHandle) }
                        .onFailure { Timber.e(it, "PDF viewer: Rubbish Bin check failed") }
                        .getOrDefault(false)
        }

    private suspend fun loadPublicLinkNode(): TypedNode? {
        val url = args.publicLinkUrl ?: return null
        return runCatching { getPublicNodeUseCase(url) }
            .onFailure { Timber.e(it, "Failed to resolve public node for file-link toolbar") }
            .getOrNull()
            ?.let { PublicLinkFile(it) }
    }

    private suspend fun loadChatFallbackNode(): TypedNode? {
        if (args.nodeSourceType != NodeSourceType.CHAT) return null
        val chatId = args.chatId ?: return null
        val messageId = args.messageId ?: return null
        return runCatching { getChatFileUseCase(chatId, messageId) }
            .onFailure { Timber.e(it, "Failed to resolve chat file for floating toolbar") }
            .getOrNull()
    }

    private suspend fun loadOfflineFallbackNode(nodeId: NodeId): TypedNode? {
        if (args.nodeSourceType != NodeSourceType.OFFLINE) return null
        return runCatching { getOfflineFileInformationByIdUseCase(nodeId) }
            .onFailure { Timber.e(it, "Failed to load offline file information for $nodeId") }
            .getOrNull()
            ?.let(offlineTypedNodeMapper::invoke)
    }

    /**
     * Arguments for the PdfViewerViewModel.
     *
     * @param nodeHandle The handle of the node to display. -1L for sources without a MEGA node
     * (external and zip files).
     * @param contentUri The content URI string for the PDF (local file path or remote URL)
     * @param isLocalContent True if content is local, false if remote streaming
     * @param nodeSourceType The source type of the node (use FOLDER_LINK/FILE_LINK for links)
     * @param mimeType The MIME type of the file
     * @param title Optional title to display in the toolbar
     * @param chatId The chat ID if opening from chat (optional)
     * @param messageId The message ID if opening from chat (optional)
     * @param shouldStopHttpServer True if HTTP server should be stopped when done
     * @param isExternalFile True if the PDF was opened from an external app intent (no MEGA node)
     * @param isFromZip True if the PDF was opened from a zip file (no MEGA node)
     * @param publicLinkUrl The public file-link URL when opened from a file link
     */
    data class Args(
        val nodeHandle: Long,
        val contentUri: String,
        val isLocalContent: Boolean,
        val nodeSourceType: NodeSourceType,
        val mimeType: String,
        val title: String?,
        val chatId: Long?,
        val messageId: Long?,
        val shouldStopHttpServer: Boolean,
        val isExternalFile: Boolean = false,
        val isFromZip: Boolean = false,
        val publicLinkUrl: String? = null,
    )

    private data class HandleMove(
        val handle: SelectionHandle,
        val pageIndex: Int,
        val pdfX: Float,
        val pdfY: Float,
        val version: Int,
    )

    // Values that depend only on the document of one engine. The rects of the last built
    // selection are kept so that a handle drag recomputes only the pages whose range changed.
    private class SelectionCache(val engine: PdfSearchEngine) {
        val pageRanges = mutableMapOf<Int, PdfTextRange?>()
        var rectsByRange: Map<PdfTextRange, List<RectF>> = emptyMap()
    }

    @AssistedFactory
    interface Factory {
        fun create(args: Args): PdfViewerViewModel
    }

    private companion object {
        // A remote PDF is kept as one contiguous byte array; the other half of the heap is left
        // for the rest of the app, so the limit itself can always be allocated.
        const val REMOTE_PDF_HEAP_FRACTION = 2
        val maxRemotePdfBytes: Int
            get() = (Runtime.getRuntime().maxMemory() / REMOTE_PDF_HEAP_FRACTION)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
        /** Number of pages to prefetch on each side of the current page. */
        const val PREFETCH_RADIUS = 1

        /** Sentinel node handle used for sources that have no MEGA node. */
        const val INVALID_NODE_HANDLE = -1L
    }
}
