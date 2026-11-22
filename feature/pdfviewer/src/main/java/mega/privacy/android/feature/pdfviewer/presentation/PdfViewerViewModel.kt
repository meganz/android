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
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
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
import mega.privacy.android.domain.usecase.node.GetFileLinkNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetFolderLinkNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriUseCase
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
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionDragAnchor
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import mega.privacy.android.feature.pdfviewer.presentation.model.pageRangesOf
import mega.privacy.android.feature.pdfviewer.presentation.model.selectionAnchors
import mega.privacy.android.feature.pdfviewer.presentation.model.snapToLine
import mega.privacy.android.feature.pdfviewer.presentation.model.textLinesOf
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngine
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngineFactory
import mega.privacy.android.feature.pdfviewer.search.PdfTextRange
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.mobile.analytics.event.PdfViewerAllTextSelectedEvent
import mega.privacy.mobile.analytics.event.PdfViewerSearchMenuToolbarEvent
import mega.privacy.mobile.analytics.event.PdfViewerSearchPerformedEvent
import mega.privacy.mobile.analytics.event.PdfViewerTextCopiedEvent
import mega.privacy.mobile.analytics.event.PdfViewerTextSelectedEvent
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
    private val getNodeContentUriUseCase: GetNodeContentUriUseCase,
    private val getFileLinkNodeContentUriUseCase: GetFileLinkNodeContentUriUseCase,
    private val getFolderLinkNodeContentUriUseCase: GetFolderLinkNodeContentUriUseCase,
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

    // The number of handle moves sent, so that a move is pending until the latest one is applied.
    private var sentHandleMoves = 0

    private var copyJob: Job? = null

    // The selection whose text the screen writes to the clipboard.
    private var copiedSelection: PdfTextSelection? = null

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
            )
        }

        if (hasNoMegaNode) {
            // Files without a MEGA node don't save currentPage
            _state.update { it.copy(currentPage = 1) }
        } else {
            // Show loading until currentPage is resolved
            loadLastViewedPage()
        }

        val uri = args.localOrExternalUri
        when {
            uri == null -> loadNodeContent()
            uri.isHttpUrl() -> {
                _state.update { it.copy(source = createSource(uri, isLocalContent = false)) }
                loadPdfBytes(uri)
            }

            else -> {
                _state.update { it.copy(source = createSource(uri, isLocalContent = true)) }
                initSearchEngineFromSource()
            }
        }
    }

    /**
     * Resolves the content of the node on every load, because a streaming URI is valid only while
     * the local HTTP server of the process that made it runs. After the process is restored, the
     * old URI fails and a new one must be made.
     */
    private fun loadNodeContent() {
        _state.update { it.copy(source = null, pdfBytes = null) }
        viewModelScope.launch {
            runCatching { getNodeContentUri() }
                .onSuccess { content ->
                    when (content) {
                        is NodeContentUri.LocalContentUri -> {
                            val source = createSource(content.file.path, isLocalContent = true)
                            _state.update { it.copy(source = source) }
                            initSearchEngineFromSource()
                        }

                        is NodeContentUri.RemoteContentUri -> {
                            val source = createSource(content.url, isLocalContent = false)
                            _state.update { it.copy(source = source) }
                            loadPdfBytes(content.url)
                        }
                    }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.e(error, "Failed to resolve the PDF content of the node")
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = if (error is FolderLinkFileNotFoundException) {
                                PdfViewerError.FolderLinkFileNotFound
                            } else {
                                PdfViewerError.StreamingError(error.message)
                            },
                        )
                    }
                }
        }
    }

    private suspend fun getNodeContentUri(): NodeContentUri = when (args.nodeSourceType) {
        NodeSourceType.FILE_LINK -> getFileLinkNodeContentUriUseCase(
            args.publicLinkUrl ?: throw IllegalStateException("The file link URL is missing")
        )

        NodeSourceType.FOLDER_LINK -> getFolderLinkNodeContentUriUseCase(
            getPublicNodeByIdUseCase(NodeId(args.nodeHandle)) as? TypedFileNode
                ?: throw FolderLinkFileNotFoundException()
        )

        else -> getNodeContentUriUseCase(
            (getNodeByIdUseCase(NodeId(args.nodeHandle)) ?: loadChatFallbackNode())
                as? TypedFileNode
                ?: throw IllegalStateException("The PDF node is not found")
        )
    }

    private fun String.isHttpUrl() = startsWith("http://") || startsWith("https://")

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
        val uri = args.localOrExternalUri
        when {
            uri == null -> loadNodeContent()
            uri.isHttpUrl() -> loadPdfBytes(uri)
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
            if (commitSelection(version, selection)) {
                Analytics.tracker.trackEvent(PdfViewerTextSelectedEvent)
            }
        }
    }

    /**
     * Moves the end of the selection that [handle] holds to the character at a point in PDF
     * coordinates, on any page; a point on no character snaps to the text of its page. The caret
     * of [anchor] stays still, so that a move sent before a swap reached the screen keeps it. When
     * the point passes it, the handles swap.
     */
    fun onSelectionHandleMoved(
        handle: SelectionHandle,
        anchor: SelectionDragAnchor?,
        pageIndex: Int,
        pdfX: Float,
        pdfY: Float,
    ) {
        if (_state.value.textSelection == null) return
        val sequence = ++sentHandleMoves
        handleMoves.trySend(
            HandleMove(handle, anchor, pageIndex, pdfX, pdfY, selectionVersion, sequence)
        )
        if (!_state.value.isTextSelectionMovePending) {
            _state.update { it.copy(isTextSelectionMovePending = true) }
        }
    }

    /**
     * Extends the selection to all text of the pages that it touches. Does nothing when there is
     * no selection or the selection already covers those pages.
     */
    fun selectAll() {
        val current = _state.value.textSelection?.takeUnless { it.coversWholePages } ?: return
        val version = ++selectionVersion
        viewModelScope.launch {
            val selection = withEngine { engine ->
                buildSelection(engine, current.pagesStart, current.pagesEnd)
            } ?: return@launch
            if (commitSelection(version, selection)) {
                Analytics.tracker.trackEvent(PdfViewerAllTextSelectedEvent)
            }
        }
    }

    /**
     * Emits the selected text as [PdfViewerState.copyTextEvent]. The screen writes the clipboard,
     * so that this ViewModel has no Android clipboard dependency, and calls [onTextCopied] when the
     * write succeeds. A text longer than [PDF_MAX_COPY_TEXT_LENGTH] emits
     * [PdfViewerState.copyTextFailedEvent] instead, and the selection stays.
     */
    fun copySelection() {
        val selection = _state.value.textSelection ?: return
        copyJob?.cancel()
        copyJob = viewModelScope.launch {
            var isTooLong = false
            val text = withEngine { engine ->
                val selectedText = StringBuilder()
                val ranges = pageRangesOf(selection.start, selection.end) {
                    cachedPageRange(engine, it)
                }
                for (range in ranges) {
                    currentCoroutineContext().ensureActive()
                    val pageText = engine.text(range).takeIf { it.isNotEmpty() } ?: continue
                    if (selectedText.isNotEmpty()) selectedText.append('\n')
                    selectedText.append(pageText)
                    if (selectedText.length > PDF_MAX_COPY_TEXT_LENGTH) {
                        isTooLong = true
                        return@withEngine null
                    }
                }
                selectedText.toString()
            }
            if (isTooLong) {
                _state.update { it.copy(copyTextFailedEvent = triggered) }
                return@launch
            }
            if (text.isNullOrEmpty()) return@launch
            copiedSelection = selection
            _state.update { it.copy(copyTextEvent = triggered(text)) }
            Analytics.tracker.trackEvent(PdfViewerTextCopiedEvent(characterCount = text.length))
        }
    }

    fun onCopyTextEventConsumed() {
        _state.update { it.copy(copyTextEvent = consumed()) }
    }

    /**
     * Clears the selection after its text is on the clipboard. A selection that the user changed
     * while the text was read or written stays.
     */
    fun onTextCopied() {
        val copied = copiedSelection ?: return
        copiedSelection = null
        if (_state.value.textSelection === copied) clearTextSelection()
    }

    fun onCopyTextFailedEventConsumed() {
        _state.update { it.copy(copyTextFailedEvent = consumed) }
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
                if (move.sequence == sentHandleMoves) {
                    _state.update { it.copy(isTextSelectionMovePending = false) }
                }
            }
        }
    }

    private suspend fun applyHandleMove(move: HandleMove) {
        if (move.version != selectionVersion) return
        val current = _state.value.textSelection ?: return
        val selection = withEngine { engine ->
            val caret = engine.charIndexAt(move.pageIndex, move.pdfX, move.pdfY)
                ?.let { HandleCaret(PdfTextPosition(move.pageIndex, it)) }
                ?: snappedCaret(engine, move)
                ?: return@withEngine null
            val anchor = anchorCaret(engine, move.anchor, current)
                ?: anchorCaret(engine, roleAnchor(move.handle, current), current)
                ?: return@withEngine null
            val isEndHeld = move.handle == SelectionHandle.End
            val (start, end) = caret.selectionWith(anchor, isEndHeld)
            if (start == current.start && end == current.end) return@withEngine null
            buildSelection(engine, start, end)
        } ?: return
        commitSelection(move.version, selection, base = current)
    }

    /**
     * Writes [selection] only when no action replaced or cleared the selection since [version],
     * and, for a handle move, only when the selection is still the [base] that it was built from.
     * Returns true when it wrote [selection].
     */
    private fun commitSelection(
        version: Int,
        selection: PdfTextSelection,
        base: PdfTextSelection? = null,
    ): Boolean {
        if (version != selectionVersion) return false
        if (base != null && _state.value.textSelection !== base) return false
        _state.update { it.copy(textSelection = selection) }
        return true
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
        val (pagesStart, pagesEnd) = pagesBounds(engine, start, end)
        return PdfTextSelection(start, end, pageRects, startAnchor, endAnchor, pagesStart, pagesEnd)
    }

    /**
     * The first and last characters of the text of the pages from [start] to [end]. When a page at
     * either end has no text, the nearest page with text between them is used. The bounds never
     * fall inside the selection, so that Select all never makes it smaller.
     */
    private suspend fun pagesBounds(
        engine: PdfSearchEngine,
        start: PdfTextPosition,
        end: PdfTextPosition,
    ): Pair<PdfTextPosition, PdfTextPosition> {
        val pages = start.pageIndex..end.pageIndex
        val first = pages.firstNotNullOfOrNull { cachedPageRange(engine, it) }
        val last = pages.reversed().firstNotNullOfOrNull { cachedPageRange(engine, it) }
        val pagesStart = first?.let { minOf(start, it.position(it.start)) } ?: start
        val pagesEnd = last?.let { maxOf(end, it.position(it.endExclusive - 1)) } ?: end
        return pagesStart to pagesEnd
    }

    /**
     * The caret for a handle point on no character, so that the finger still moves the handle in
     * a margin. The point moves onto the text line beside it ([snapToLine]). Past the first line
     * of the column the start follows the finger on it and the end goes before it; past the last
     * line, the reverse. Beyond either end of a line, the caret is at that end.
     */
    private suspend fun snappedCaret(engine: PdfSearchEngine, move: HandleMove): HandleCaret? {
        val page = cachedPageRange(engine, move.pageIndex) ?: return null
        val lines = cachedTextLines(engine, page)
        val snap = snapToLine(lines, move.pdfX, move.pdfY) ?: return null
        val line = lines[snap.line]
        // The characters at the two ends of the line; the lower index is its start.
        suspend fun lineEnd(atLow: Boolean) =
            charIndexNear(engine, page, snap.x, snap.y, line, snap.isHorizontal, atLow)

        suspend fun beforeLine(start: Int) = HandleCaret(
            asStart = page.position(start),
            asEnd = before(engine, page, start),
            atPoint = page.position(start),
        )

        suspend fun afterLine(end: Int) = HandleCaret(
            asStart = after(engine, page, end),
            asEnd = page.position(end),
            atPoint = page.position(end),
        )

        suspend fun underPoint() = charIndexAtOrNear(engine, page, snap.x, snap.y)
            ?.let { HandleCaret(page.position(it)) }
        return when {
            snap.isBeforeText -> {
                val start = listOfNotNull(lineEnd(atLow = true), lineEnd(atLow = false)).minOrNull()
                    ?: return null
                // The start follows the finger on the first line, as the end does on the last.
                val atPoint = underPoint()?.atPoint ?: return null
                HandleCaret(
                    asStart = atPoint,
                    asEnd = before(engine, page, start),
                    atPoint = atPoint,
                )
            }

            snap.isPastText -> {
                val end = listOfNotNull(lineEnd(atLow = true), lineEnd(atLow = false)).maxOrNull()
                    ?: return null
                val atPoint = underPoint()?.atPoint ?: return null
                HandleCaret(asStart = after(engine, page, end), asEnd = atPoint, atPoint = atPoint)
            }

            snap.along != 0f -> {
                val lowEnd = lineEnd(atLow = true)
                val highEnd = lineEnd(atLow = false)
                val end = (if (snap.along < 0f) lowEnd else highEnd) ?: return null
                // A line of one character has no direction, so its low end is taken as its start.
                val isLineStart = if (lowEnd != null && highEnd != null && lowEnd != highEnd) {
                    end == minOf(lowEnd, highEnd)
                } else {
                    snap.along < 0f
                }
                if (isLineStart) beforeLine(end) else afterLine(end)
            }

            else -> underPoint()
        }
    }

    private fun roleAnchor(handle: SelectionHandle, current: PdfTextSelection) =
        if (handle == SelectionHandle.End) {
            SelectionDragAnchor(current.start, isStart = true)
        } else {
            SelectionDragAnchor(current.end, isStart = false)
        }

    /**
     * The caret of [anchor] between two characters, or null when it is no longer an end of the
     * [current] selection, for example after the selection was replaced during the drag.
     */
    private suspend fun anchorCaret(
        engine: PdfSearchEngine,
        anchor: SelectionDragAnchor?,
        current: PdfTextSelection,
    ): AnchorCaret? {
        anchor ?: return null
        val caret = if (anchor.isStart) {
            AnchorCaret(before = charBefore(engine, anchor.position), after = anchor.position)
        } else {
            AnchorCaret(before = anchor.position, after = charAfter(engine, anchor.position))
        }
        val isBoundary = current.start == caret.after || current.end == caret.before
        return caret.takeIf { isBoundary }
    }

    /** The character before [position], past pages without text; null at the document start. */
    private suspend fun charBefore(
        engine: PdfSearchEngine,
        position: PdfTextPosition,
    ): PdfTextPosition? {
        val page = cachedPageRange(engine, position.pageIndex) ?: return null
        if (position.charIndex > page.start) return page.position(position.charIndex - 1)
        for (pageIndex in position.pageIndex - 1 downTo 0) {
            cachedPageRange(engine, pageIndex)?.let { return it.position(it.endExclusive - 1) }
        }
        return null
    }

    /** The character after [position], past pages without text; null at the document end. */
    private suspend fun charAfter(
        engine: PdfSearchEngine,
        position: PdfTextPosition,
    ): PdfTextPosition? {
        val page = cachedPageRange(engine, position.pageIndex) ?: return null
        if (position.charIndex < page.endExclusive - 1) return page.position(position.charIndex + 1)
        for (pageIndex in position.pageIndex + 1 until _state.value.totalPages) {
            cachedPageRange(engine, pageIndex)?.let { return it.position(it.start) }
        }
        return null
    }

    /** The character at the low or high end of [line] on its axis, at the band of ([x], [y]). */
    private suspend fun charIndexNear(
        engine: PdfSearchEngine,
        page: PdfTextRange,
        x: Float,
        y: Float,
        line: RectF,
        isHorizontal: Boolean,
        atLow: Boolean,
    ): Int? {
        val (endX, endY) = when {
            isHorizontal && atLow -> minOf(line.left, line.right) + LINE_END_INSET to y
            isHorizontal -> maxOf(line.left, line.right) - LINE_END_INSET to y
            atLow -> x to minOf(line.top, line.bottom) + LINE_END_INSET
            else -> x to maxOf(line.top, line.bottom) - LINE_END_INSET
        }
        return charIndexAtOrNear(engine, page, endX, endY)
    }

    private suspend fun charIndexAtOrNear(
        engine: PdfSearchEngine,
        page: PdfTextRange,
        x: Float,
        y: Float,
    ): Int? = engine.charIndexAt(page.pageIndex, x, y)
        ?: engine.nearestCharIndex(page.pageIndex, x, y)

    private suspend fun cachedTextLines(engine: PdfSearchEngine, page: PdfTextRange): List<RectF> =
        selectionCacheFor(engine).textLines.getOrPut(page.pageIndex) {
            textLinesOf(engine.rects(page))
        }

    private fun PdfTextRange.position(charIndex: Int) = PdfTextPosition(pageIndex, charIndex)

    /** The character before [charIndex], which is the last one of the page before at its start. */
    private suspend fun before(
        engine: PdfSearchEngine,
        page: PdfTextRange,
        charIndex: Int,
    ): PdfTextPosition {
        if (charIndex > page.start) return page.position(charIndex - 1)
        val previous = page.pageIndex.takeIf { it > 0 }?.let { cachedPageRange(engine, it - 1) }
        return previous?.position(previous.endExclusive - 1) ?: page.position(charIndex)
    }

    /** The character after [charIndex], which is the first one of the next page at its end. */
    private suspend fun after(
        engine: PdfSearchEngine,
        page: PdfTextRange,
        charIndex: Int,
    ): PdfTextPosition {
        if (charIndex < page.endExclusive - 1) return page.position(charIndex + 1)
        val next = cachedPageRange(engine, page.pageIndex + 1)
        return next?.position(next.start) ?: page.position(charIndex)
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

    private fun createSource(contentUri: String, isLocalContent: Boolean): PdfViewerSource {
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
                isLocalContent = isLocalContent,
            )
        }

        return when (args.nodeSourceType) {
            NodeSourceType.FOLDER_LINK -> PdfViewerSource.FolderLink(
                nodeHandle = args.nodeHandle,
                contentUri = contentUri,
                isLocalContent = isLocalContent,
            )

            NodeSourceType.FILE_LINK -> PdfViewerSource.FileLink(
                serializedNode = "",
                url = null,
                contentUri = contentUri,
                isLocalContent = isLocalContent,
            )

            NodeSourceType.RUBBISH_BIN,
            NodeSourceType.BACKUPS,
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.VERSIONS,
                -> PdfViewerSource.CloudNode(
                nodeHandle = args.nodeHandle,
                contentUri = contentUri,
                isLocalContent = isLocalContent,
                nodeSourceType = args.nodeSourceType,
            )

            else -> PdfViewerSource.CloudNode(
                nodeHandle = args.nodeHandle,
                contentUri = contentUri,
                isLocalContent = isLocalContent,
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
     * @param localOrExternalUri The URI of content that is not resolved from a MEGA node: a local
     * file path, a content URI, or an http(s) link from another app. Null when the content is
     * resolved from the node.
     * @param nodeSourceType The source type of the node (use FOLDER_LINK/FILE_LINK for links)
     * @param mimeType The MIME type of the file
     * @param title Optional title to display in the toolbar
     * @param chatId The chat ID if opening from chat (optional)
     * @param messageId The message ID if opening from chat (optional)
     * @param isExternalFile True if the PDF was opened from an external app intent (no MEGA node)
     * @param isFromZip True if the PDF was opened from a zip file (no MEGA node)
     * @param publicLinkUrl The public file-link URL when opened from a file link
     */
    data class Args(
        val nodeHandle: Long,
        val localOrExternalUri: String?,
        val nodeSourceType: NodeSourceType,
        val mimeType: String,
        val title: String?,
        val chatId: Long?,
        val messageId: Long?,
        val isExternalFile: Boolean = false,
        val isFromZip: Boolean = false,
        val publicLinkUrl: String? = null,
    )

    /**
     * Where a handle point selects to: [asStart] when the handle holds the start, [asEnd] when it
     * holds the end. They differ for a caret between characters, for example before a line.
     * [atPoint] is the character nearest to the finger.
     */
    private data class HandleCaret(
        val asStart: PdfTextPosition,
        val asEnd: PdfTextPosition,
        val atPoint: PdfTextPosition,
    ) {
        constructor(position: PdfTextPosition) : this(position, position, position)

        /**
         * The ordered selection between [anchor] and this caret: after the anchor it ends here, and
         * before it, where the handles have swapped, it starts here. A caret at the anchor takes
         * the character under the finger, so the selection is never empty. [isEndHeld] decides
         * for a caret that is on both sides, which only a page in reverse content order can give.
         */
        fun selectionWith(
            anchor: AnchorCaret,
            isEndHeld: Boolean,
        ): Pair<PdfTextPosition, PdfTextPosition> {
            val after = anchor.after
            val before = anchor.before
            val isBefore = before != null && asStart <= before
            return when {
                after != null && asEnd >= after && (!isBefore || isEndHeld) -> after to asEnd
                before != null && asStart <= before -> asStart to before
                after != null && atPoint >= after -> after to atPoint
                before != null && atPoint <= before -> atPoint to before
                else -> atPoint to atPoint
            }
        }
    }

    /** A caret between the characters [before] and [after]; null past a document end. */
    private data class AnchorCaret(val before: PdfTextPosition?, val after: PdfTextPosition?)

    private data class HandleMove(
        val handle: SelectionHandle,
        val anchor: SelectionDragAnchor?,
        val pageIndex: Int,
        val pdfX: Float,
        val pdfY: Float,
        val version: Int,
        val sequence: Int,
    )

    // Values that depend only on the document of one engine. The rects of the last built
    // selection are kept so that a handle drag recomputes only the pages whose range changed.
    private class SelectionCache(val engine: PdfSearchEngine) {
        val pageRanges = mutableMapOf<Int, PdfTextRange?>()
        val textLines = mutableMapOf<Int, List<RectF>>()
        var rectsByRange: Map<PdfTextRange, List<RectF>> = emptyMap()
    }

    @AssistedFactory
    interface Factory {
        fun create(args: Args): PdfViewerViewModel
    }

    private companion object {
        // PDF points inside a line end, so that the hit-test lands on its last character.
        const val LINE_END_INSET = 0.5f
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

private class FolderLinkFileNotFoundException :
    IllegalStateException("The folder link file is not found")

/**
 * The longest text, in UTF-16 values, that a copy writes to the clipboard. At 2 bytes a value it
 * stays below the 1 MB Binder transaction limit, above which the clipboard write fails.
 */
internal const val PDF_MAX_COPY_TEXT_LENGTH = 200_000
