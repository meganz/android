package mega.privacy.android.feature.texteditor.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType
import mega.privacy.android.domain.entity.continuewhereleftoff.TextEditorScroll
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.chat.SendToChatResult
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkNode
import mega.privacy.android.domain.entity.texteditor.TextContentChunk
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.entity.texteditor.TextEditorSaveResult
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent.StartDownloadNode
import mega.privacy.android.domain.exception.PublicNodeException
import mega.privacy.android.domain.extension.isCsvFileName
import mega.privacy.android.domain.extension.isMarkdownFileName
import mega.privacy.android.domain.extension.isRtfFileName
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.chat.AttachMultipleNodesUseCase
import mega.privacy.android.domain.usecase.chat.Get1On1ChatIdUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.GetTextEditorScrollUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.RemoveRecentlyUsedItemUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveRecentlyUsedItemIfQualifiesUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveRecentlyUsedItemUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveTextEditorScrollUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.domain.usecase.filenode.GetNodeVersionsByHandleUseCase
import mega.privacy.android.domain.usecase.folderlink.GetPublicChildNodeFromIdUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetNodeAccessUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.ExportNodeUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.chat.GetChatFileUseCase
import mega.privacy.android.domain.usecase.node.publiclink.MapTypedNodeToPublicLinkUseCase
import mega.privacy.android.domain.usecase.texteditor.GetRichTextEditModePreferenceUseCase
import mega.privacy.android.domain.usecase.texteditor.GetShowLineNumbersPreferenceUseCase
import mega.privacy.android.domain.usecase.texteditor.GetTextContentForFileLinkUseCase
import mega.privacy.android.domain.usecase.texteditor.GetTextContentForFolderLinkUseCase
import mega.privacy.android.domain.usecase.texteditor.GetTextContentForTextEditorUseCase
import mega.privacy.android.domain.usecase.texteditor.SaveTextContentForTextEditorUseCase
import mega.privacy.android.domain.usecase.texteditor.SetRichTextEditModePreferenceUseCase
import mega.privacy.android.domain.usecase.texteditor.SetShowLineNumbersPreferenceUseCase
import mega.privacy.android.feature.texteditor.components.markdown.MarkdownFormatAction
import mega.privacy.android.feature.texteditor.components.markdown.rich.MarkdownToRichDocumentConverter
import mega.privacy.android.feature.texteditor.components.markdown.rich.MarkdownSourcePatcher
import mega.privacy.android.feature.texteditor.presentation.format.CsvFormatSession
import mega.privacy.android.feature.texteditor.presentation.format.DocumentFormatSession
import mega.privacy.android.feature.texteditor.presentation.format.MarkdownFormatSession
import mega.privacy.android.feature.texteditor.presentation.format.formatStateHandle
import mega.privacy.android.feature.texteditor.presentation.format.PlainFormatSession
import mega.privacy.android.feature.texteditor.presentation.format.RtfFormatSession
import mega.privacy.android.feature.texteditor.presentation.model.CsvEditMode
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.MarkdownEditMode
import mega.privacy.android.feature.texteditor.presentation.model.INVALID_NODE_HANDLE
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorBottomBarAction
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorComposeUiState
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorNodeEffect
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorTopBarAction
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

/** Maximum characters per chunk. Prevents ANRs caused by native text measurement
 *  (`MeasuredText.nBuildMeasuredText`) blocking the main thread when a chunk contains
 *  very long lines (e.g. minified JSON, base64 blobs). */
internal const val CHUNK_MAX_CHARS = 50_000

/**
 * A chunk boundary pointing to a position in [TextEditorComposeViewModel.fullContentLines].
 * @param lineIndex Index of the line in [TextEditorComposeViewModel.fullContentLines].
 * @param charOffset Character offset within that line (0 = start of line).
 */
internal data class ChunkBoundary(val lineIndex: Int, val charOffset: Int = 0)

/** Chunk size for gradual file read; balances responsiveness and I/O overhead. */
private const val CHUNK_SIZE_LINES = 500

/** Actions that hand over to an external Activity, and so must not present twice. */
private enum class OneShotAction { GetLink, Share, SendToChat }

/**
 * Window in which a repeated download request is dropped. A transfer has no external presentation
 * to key a guard off, so it mirrors `DEFAULT_DEBOUNCE_DURATION` in
 * `:core:ui-components:shared-components`, which this module does not depend on.
 */
private val DOWNLOAD_COOLDOWN = 800.milliseconds

/**
 * Localized message for a failure worth naming, or null to fall back to the generic error copy.
 *
 * A whitelist, so a failure nobody anticipated falls back to the generic copy rather than leaking
 * a message written for the log -- [PublicNodeException]'s is its own class name.
 */
@StringRes
private fun Throwable.presentableMessageRes(): Int? = when (this) {
    is PublicNodeException.Expired -> sharedR.string.file_link_expired_title
    is PublicNodeException.LinkRemoved -> sharedR.string.file_link_unavailable_disabled
    is PublicNodeException.AccountTerminated -> sharedR.string.file_link_unavailable_title
    else -> null
}

/** False for the failures a reload can only reproduce; GenericError stays retryable. */
private val Throwable.isRetryableFailure: Boolean
    get() = when (this) {
        is PublicNodeException.Expired,
        is PublicNodeException.LinkRemoved,
        is PublicNodeException.AccountTerminated,
        is PublicNodeException.DecryptionKeyRequired,
        is PublicNodeException.InvalidDecryptionKey,
            -> false

        else -> true
    }

/**
 * ViewModel for the Compose text editor screen.
 *
 * The full document is stored as [fullContentLines] during loading and view mode.
 * In edit mode, the document is split into [chunkTexts] (each capped at [CHUNK_MAX_CHARS] chars).
 * Each visible chunk gets its own [TextFieldState] held in [chunkStates];
 * only the focused one has the cursor. When a chunk scrolls off-screen its edits
 * are flushed back to [chunkTexts] via [disposeChunkState].
 */
@HiltViewModel(assistedFactory = TextEditorComposeViewModel.Factory::class)
class TextEditorComposeViewModel @AssistedInject constructor(
    @Assisted val args: Args,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    private val getTextContentForTextEditorUseCase: GetTextContentForTextEditorUseCase,
    private val getTextContentForFileLinkUseCase: GetTextContentForFileLinkUseCase,
    private val getTextContentForFolderLinkUseCase: GetTextContentForFolderLinkUseCase,
    private val getPublicChildNodeFromIdUseCase: GetPublicChildNodeFromIdUseCase,
    private val saveTextContentForTextEditorUseCase: SaveTextContentForTextEditorUseCase,
    private val getShowLineNumbersPreferenceUseCase: GetShowLineNumbersPreferenceUseCase,
    private val setShowLineNumbersPreferenceUseCase: SetShowLineNumbersPreferenceUseCase,
    private val getRichTextEditModePreferenceUseCase: GetRichTextEditModePreferenceUseCase,
    private val setRichTextEditModePreferenceUseCase: SetRichTextEditModePreferenceUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getNodeAccessUseCase: GetNodeAccessUseCase,
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase,
    private val textEditorBottomBarActionsMapper: TextEditorBottomBarActionsMapper,
    private val attachMultipleNodesUseCase: AttachMultipleNodesUseCase,
    private val get1On1ChatIdUseCase: Get1On1ChatIdUseCase,
    private val exportNodeUseCase: ExportNodeUseCase,
    private val getChatFileUseCase: GetChatFileUseCase,
    private val getPublicNodeUseCase: GetPublicNodeUseCase,
    private val mapTypedNodeToPublicLinkUseCase: MapTypedNodeToPublicLinkUseCase,
    private val saveTextEditorScrollUseCase: SaveTextEditorScrollUseCase,
    private val getTextEditorScrollUseCase: GetTextEditorScrollUseCase,
    private val saveRecentlyUsedItemUseCase: SaveRecentlyUsedItemUseCase,
    private val saveRecentlyUsedItemIfQualifiesUseCase: SaveRecentlyUsedItemIfQualifiesUseCase,
    private val removeRecentlyUsedItemUseCase: RemoveRecentlyUsedItemUseCase,
    private val getNodeVersionsByHandleUseCase: GetNodeVersionsByHandleUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val richToModelConverter: MarkdownToRichDocumentConverter,
    private val markdownSourcePatcher: MarkdownSourcePatcher,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TextEditorComposeUiState(
            fileName = args.fileName.orEmpty(),
            mode = args.mode,
            isLoading = args.mode != TextEditorMode.Create,
            bottomBarActions = emptyList(),
            nodeHandle = args.nodeHandle,
        )
    )
    val uiState = _uiState.asStateFlow()

    /** Per-line list used during loading and in View mode. */
    private val fullContentLines = mutableListOf<String>()

    /** Per-chunk text list used in Edit/Create mode. Variable-size chunks. */
    private val chunkTexts = mutableListOf<String>()

    /** Active TextFieldStates for visible chunks (created lazily, flushed on dispose). */
    private val chunkStates = mutableMapOf<Int, TextFieldState>()

    /** Original text per chunk at the moment its TextFieldState was created. */
    private val chunkOriginals = mutableMapOf<Int, String>()

    /** Saved cursor/selection per chunk, captured on dispose and restored on recreation (e.g. rotation). */
    private val chunkSelections = mutableMapOf<Int, TextRange>()

    /** Set to true when a disposed chunk had edits. */
    private var hasDisposedEdits: Boolean = false

    /** Cached cumulative start-line for each chunk; rebuilt on content/mode changes. */
    private var cachedStartLines: IntArray = IntArray(0)

    /** Precomputed chunk boundaries: each entry points to a position in [fullContentLines].
     *  Used by both view mode (for on-demand text slicing) and edit mode (to build
     *  [chunkTexts]). Rebuilt on content/mode changes, before triggering recomposition. */
    @Volatile
    private var chunkBoundaries: List<ChunkBoundary> = emptyList()

    /** Content at last load or last successful save; used for discard. */
    private var lastSavedContent: String = ""

    /** The encoding the file was read with; a save writes the file in it again. */
    private var textEncoding: TextEncoding = TextEncoding.Utf8

    /** Resolved node handle; updated from chat file resolution when opening from chat. */
    private var resolvedNodeHandle: Long = args.nodeHandle
        set(value) {
            field = value
            _uiState.update { it.copy(nodeHandle = value) }
        }

    /** Resolved public node for file link; used for download. */
    private var resolvedPublicNode: TypedFileNode? = null

    /** Last known scroll position reported by the UI, used for persistence. */
    private var lastScrollFraction: Float = 0f
    private var lastScrollOffset: Int = 0

    /**
     * Top visible logical line (0-based) reported by whichever view is active. The precise,
     * shared position used to hand the scroll position between the Markdown preview and the
     * chunked Edit/View — unlike [lastScrollFraction] it is a true line, not a chunk-index ratio.
     */
    private var lastTopLine: Int = 0

    /**
     * How far the bottom of the viewport has reached through the document (0.0–1.0),
     * reported by the UI. Unlike [lastScrollFraction] (which anchors on the first visible
     * chunk for restoration), this reflects how much has actually been read and is used to
     * decide near-completion exclusion from Continue Where Left Off.
     */
    private var lastReadThroughFraction: Float = 0f

    /** Active content-load job; cancelled if connectivity drops during a network load. */
    private var loadJob: Job? = null

    /** Mid-load connectivity monitor; held so a retry cancels the previous collector instead of stacking one. */
    private var connectivityJob: Job? = null

    /** Active download request; while it runs, a repeated download request is dropped. */
    private var downloadJob: Job? = null

    /**
     * One-shot action being dispatched; a second one is rejected while it is set. The actions that
     * hand over to an external Activity are held until the editor resumes, because consuming their
     * event only means the launch was requested.
     */
    private var activeOneShotAction: OneShotAction? = null

    /** The session of the format the current file is edited as; see [selectFormat]. */
    private var formatSession: DocumentFormatSession = PlainFormatSession

    private var isWysiwygEnabled = false

    /** The Markdown edit mode the user picked last; a new edit session opens in it. */
    private var prefersRichText = true

    /** The user picked a mode here, so the stored one must not arrive late and replace it. */
    private var hasPickedEditMode = false
    private var isCsvEnabled = false
    private var isRtfEnabled = false

    private val markdownSession: MarkdownFormatSession?
        get() = formatSession as? MarkdownFormatSession

    /**
     * Chooses the format of the current file from its name and the feature flags, and replaces
     * the session and [TextEditorComposeUiState.formatState] when the format changed. Called
     * when the flags resolve and each time the file name changes, so that a rename or a late file
     * name changes the session and the format state together.
     */
    private fun selectFormat() {
        val name = _uiState.value.fileName
        val current = _uiState.value.formatState
        val wanted: FormatState = when {
            isCsvEnabled && isCsvFileName(name) ->
                current as? FormatState.Csv ?: FormatState.Csv()

            isRtfEnabled && isRtfFileName(name) ->
                current as? FormatState.Rtf ?: FormatState.Rtf()

            isMarkdownFileName(name) ->
                (current as? FormatState.Markdown)?.copy(isWysiwygEnabled = isWysiwygEnabled)
                    ?: FormatState.Markdown(
                        isWysiwygEnabled = isWysiwygEnabled,
                        editMode = preferredMarkdownEditMode(),
                    )

            else -> FormatState.Plain
        }
        if (wanted::class != current::class) {
            // The old format's unsaved edits survive as text in the new format.
            formatSession.flush()
            formatSession.reset()
            formatSession = when (wanted) {
                is FormatState.Csv -> CsvFormatSession(
                    state = _uiState.formatStateHandle(),
                    editorLines = { fullContentLines },
                    replaceEditorLines = ::replaceEditLines,
                    scope = viewModelScope,
                    defaultDispatcher = defaultDispatcher,
                )

                is FormatState.Markdown -> MarkdownFormatSession(
                    state = _uiState.formatStateHandle(),
                    canEditRichText = { _uiState.value.isWysiwygCapable },
                    sourceChunk = { getOrCreateChunkState(0) },
                    toModel = richToModelConverter,
                    patcher = markdownSourcePatcher,
                )

                is FormatState.Rtf -> RtfFormatSession(
                    state = _uiState.formatStateHandle(),
                    editorLines = { fullContentLines },
                    scope = viewModelScope,
                    defaultDispatcher = defaultDispatcher,
                )

                FormatState.Plain -> PlainFormatSession
            }
        }
        if (wanted != current) _uiState.update { it.copy(formatState = wanted) }
        // A file that becomes RTF after it loaded (a rename, or a file name that arrives late)
        // streamed no chunk into the new session, so the session reads the loaded text.
        if (wanted is FormatState.Rtf && current !is FormatState.Rtf &&
            _uiState.value.isFullyLoaded && fullContentLines.isNotEmpty()
        ) {
            formatSession.onContentReplaced()
        }
    }

    private fun setFileName(name: String) {
        _uiState.update { it.copy(fileName = name) }
        selectFormat()
    }

    init {
        viewModelScope.launch {
            val saved = runCatching { getShowLineNumbersPreferenceUseCase() }.getOrDefault(false)
            _uiState.update { it.copy(showLineNumbers = saved) }
        }
        viewModelScope.launch {
            val stored = runCatching { getRichTextEditModePreferenceUseCase() }.getOrDefault(true)
            if (hasPickedEditMode) return@launch
            prefersRichText = stored
            applyPreferredMarkdownEditMode()
        }
        monitorNodeRename()
        if (args.mode != TextEditorMode.Create) {
            startLoad()
        } else {
            viewModelScope.launch {
                resolveRenderingFlags()
                // A new CSV file opens as a table with one empty cell to type into.
                formatSession.onChunk(listOf(""))
                formatSession.onLoadComplete()
            }
            lastSavedContent = ""
            chunkTexts.add("")
            rebuildStartLineCache()
            _uiState.update {
                it.copy(isLoading = false, totalLineCount = 0)
            }
        }
    }

    private fun startLoad() {
        loadJob = viewModelScope.launch {
            // No localPath means the editor must reach the network (Cloud Drive open,
            // chat-attached file, or public file link). Short-circuit with a no-internet
            // prompt to avoid kicking off a download that would hang forever.
            if (args.localPath.isNullOrBlank() && !isConnectedToInternetUseCase()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorEvent = triggered,
                        isNoInternetError = true,
                        isErrorRetryable = true,
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isFullyLoaded = false) }
            // Resolved before content streams so the render path (CSV table, RTF document)
            // never flips mid-stream.
            resolveRenderingFlags()
            val chatId = args.chatId
            val messageId = args.messageId
            val publicUrl = args.publicUrl
            var resolvedNode: TypedFileNode? = null
            if (chatId != null && messageId != null) {
                val chatFileResult = runCatching {
                    getChatFileUseCase(chatId, messageId)
                }
                val chatFile = chatFileResult.getOrNull()
                if (chatFile != null) {
                    resolvedNodeHandle = chatFile.id.longValue
                    resolvedNode = chatFile
                    setFileName(chatFile.name)
                } else {
                    val exception = chatFileResult.exceptionOrNull()
                    Timber.e(exception, "Text editor: chat file not found for chatId=$chatId, messageId=$messageId")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorEvent = triggered,
                            errorMessageRes = exception?.presentableMessageRes(),
                            isErrorRetryable = exception?.isRetryableFailure ?: true,
                        )
                    }
                    return@launch
                }
            } else if (!publicUrl.isNullOrBlank()) {
                val publicNodeResult = runCatching {
                    getPublicNodeUseCase(publicUrl)
                }
                val publicNode = publicNodeResult.getOrNull()
                if (publicNode != null) {
                    resolvedNodeHandle = publicNode.id.longValue
                    resolvedNode = publicNode
                    resolvedPublicNode = publicNode
                    setFileName(publicNode.name)
                } else {
                    val exception = publicNodeResult.exceptionOrNull()
                    Timber.e(exception, "Text editor: failed to resolve public node from file link")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorEvent = triggered,
                            errorMessageRes = exception?.presentableMessageRes(),
                            isErrorRetryable = exception?.isRetryableFailure ?: true,
                        )
                    }
                    return@launch
                }
            } else if (args.isFolderLink) {
                // Folder link nodes live in the folder API session, not the main account, so
                // they must be resolved as public child nodes; resolving by handle through the
                // main API would fail and the file would never load.
                val folderNodeResult = runCatching {
                    getPublicChildNodeFromIdUseCase(NodeId(resolvedNodeHandle)) as? TypedFileNode
                }
                val folderNode = folderNodeResult.getOrNull()
                if (folderNode != null) {
                    resolvedNodeHandle = folderNode.id.longValue
                    resolvedNode = folderNode
                    resolvedPublicNode = folderNode
                    setFileName(folderNode.name)
                } else {
                    val exception = folderNodeResult.exceptionOrNull()
                    // `exception` is null when the folder link session does not have the node, for
                    // example after a restore, because only the folder link screen logs in again.
                    if (exception == null) {
                        Timber.w("Text editor: the folder link file is not found")
                        _uiState.update { it.copy(isLoading = false, isFolderLinkFileNotFound = true) }
                        return@launch
                    }
                    Timber.e(exception, "Text editor: failed to resolve folder link node")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorEvent = triggered,
                            errorMessageRes = exception.presentableMessageRes(),
                            isErrorRetryable = exception.isRetryableFailure,
                        )
                    }
                    return@launch
                }
            }
            // The file name drives the Markdown preview routing (isMarkdown). Openers that
            // pass only a node handle would otherwise flash the raw source until the name
            // arrives with the bottom-bar actions, so resolve it before any content shows.
            if (_uiState.value.fileName.isBlank() &&
                resolvedNodeHandle != INVALID_NODE_HANDLE
            ) {
                runCatching { getNodeByIdUseCase(NodeId(resolvedNodeHandle))?.name }
                    .getOrNull()
                    ?.let(::setFileName)
            }
            // A formatted RTF document cannot be edited, so a load that the opener asked to
            // run in Edit mode runs in View mode for such a file.
            val loadMode = if (args.mode == TextEditorMode.Edit && _uiState.value.isRtfRendered) {
                TextEditorMode.View
            } else {
                args.mode
            }
            if (loadMode != args.mode) _uiState.update { it.copy(mode = loadMode) }
            val contentFlow = when {
                !publicUrl.isNullOrBlank() -> getTextContentForFileLinkUseCase(
                    urlFileLink = publicUrl,
                    chunkSizeLines = CHUNK_SIZE_LINES,
                )

                args.isFolderLink && resolvedNode != null -> getTextContentForFolderLinkUseCase(
                    node = resolvedNode,
                    chunkSizeLines = CHUNK_SIZE_LINES,
                )

                resolvedNode != null -> getTextContentForTextEditorUseCase(
                    resolvedNode = resolvedNode,
                    localPath = args.localPath,
                    chunkSizeLines = CHUNK_SIZE_LINES,
                ).withEncoding()

                else -> getTextContentForTextEditorUseCase(
                    nodeHandle = resolvedNodeHandle,
                    localPath = args.localPath,
                    chunkSizeLines = CHUNK_SIZE_LINES,
                ).withEncoding()
            }
            contentFlow
                .catch { e ->
                    Timber.e(e, "Text editor: failed to load content gradually")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorEvent = triggered,
                            errorMessageRes = e.presentableMessageRes(),
                            isErrorRetryable = e.isRetryableFailure,
                        )
                    }
                }
                .collect { chunk ->
                    fullContentLines.addAll(chunk)
                    formatSession.onChunk(chunk)
                    if (loadMode != TextEditorMode.Edit) {
                        buildChunkBoundaries()
                    }
                    // In Edit mode keep isLoading=true until buildChunksFromLines() is
                    // called below; showing the edit UI with empty chunks would cause a
                    // blank screen while the rest of the file is still streaming in.
                    if (_uiState.value.isLoading && loadMode != TextEditorMode.Edit) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorEvent = consumed,
                                totalLineCount = fullContentLines.size,
                            )
                        }
                    } else {
                        _uiState.update { it.copy(totalLineCount = fullContentLines.size) }
                    }
                }
            // An empty local file emits no chunk, so View mode must leave the loading state here.
            if (_uiState.value.isLoading && loadMode != TextEditorMode.Edit) {
                _uiState.update { it.copy(isLoading = false) }
            }
            formatSession.onLoadComplete()
            val linesSnapshot = fullContentLines.toList()
            lastSavedContent = withContext(defaultDispatcher) {
                linesSnapshot.joinToString("\n")
            }
            if (loadMode == TextEditorMode.Edit) {
                buildChunksFromLines()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorEvent = consumed,
                        totalLineCount = fullContentLines.size,
                        contentVersion = it.contentVersion + 1,
                        isSingleChunkDocument = chunkTexts.size <= 1,
                    )
                }
            }
            rebuildStartLineCache()
            _uiState.update { it.copy(isFullyLoaded = true) }
            // The parser found that the content is not RTF, so the file is plain text and the
            // Edit mode that the opener asked for applies.
            if (loadMode != args.mode && !_uiState.value.isRtfRendered) setEditMode()
            restoreScrollPosition()
            saveRecentlyUsed()
            fetchBottomBarActions(resolvedNode)
        }
        // Local files load without the network, so a connectivity drop must not
        // interrupt them; only network-backed loads need the mid-load monitor.
        if (args.localPath.isNullOrBlank()) {
            monitorConnectivityDuringLoad()
        }
    }

    private fun Flow<TextContentChunk>.withEncoding(): Flow<List<String>> =
        onEach { textEncoding = it.encoding }.map { it.lines }

    fun applyFormatAction(action: MarkdownFormatAction) {
        markdownSession?.applyFormatAction(action)
    }

    fun toggleMarkdownEditMode() {
        markdownSession?.toggleEditMode()
        persistMarkdownEditMode()
    }

    /** Picks an edit mode directly, as the top bar's plain/rich menu does. */
    fun setRichTextMode(isRichText: Boolean) {
        if (_uiState.value.isSaving) return
        markdownSession?.setRichTextMode(isRichText)
        persistMarkdownEditMode()
    }

    private fun preferredMarkdownEditMode(): MarkdownEditMode =
        if (prefersRichText) MarkdownEditMode.RichText else MarkdownEditMode.Markdown

    /**
     * Opens the current Markdown file in the remembered mode. The preference is read in the
     * background, so it can arrive after the format state was built with the default.
     */
    private fun applyPreferredMarkdownEditMode() {
        val preferred = preferredMarkdownEditMode()
        _uiState.update { state ->
            val markdown = state.formatState as? FormatState.Markdown ?: return@update state
            if (markdown.editMode == preferred || markdown.richDocument != null) {
                state
            } else {
                state.copy(formatState = markdown.copy(editMode = preferred))
            }
        }
    }

    /** Remembers the mode the user picked, so the next edit session opens in it. */
    private fun persistMarkdownEditMode() {
        val markdown = _uiState.value.formatState as? FormatState.Markdown ?: return
        val isRichText = markdown.editMode == MarkdownEditMode.RichText
        hasPickedEditMode = true
        if (isRichText == prefersRichText) return
        prefersRichText = isRichText
        viewModelScope.launch {
            runCatching { setRichTextEditModePreferenceUseCase(isRichText) }
                .onFailure { Timber.e(it, "Failed to persist the Markdown edit mode preference") }
        }
    }

    /** Switches a CSV file's Edit mode between the table and the plain text. */
    fun setCsvTableMode(isTable: Boolean) {
        if (_uiState.value.isSaving) return
        val session = formatSession as? CsvFormatSession ?: return
        if (isTable) {
            // The table is parsed again from the text, so it must include the plain text edits.
            flushAllActiveChunks()
            rebuildLinesFromChunks()
        }
        session.setEditMode(if (isTable) CsvEditMode.Table else CsvEditMode.PlainText)
    }

    /** Shows the CSV table's search top bar. */
    fun activateCsvSearch() {
        (formatSession as? CsvFormatSession)?.activateSearch()
    }

    /** Searches the CSV table for [query]. */
    fun onCsvSearchQueryChanged(query: String) {
        (formatSession as? CsvFormatSession)?.onSearchQueryChanged(query)
    }

    /** Shows the next match in the CSV table. */
    fun navigateToNextCsvMatch() {
        (formatSession as? CsvFormatSession)?.navigateToNextMatch()
    }

    /** Shows the previous match in the CSV table. */
    fun navigateToPreviousCsvMatch() {
        (formatSession as? CsvFormatSession)?.navigateToPreviousMatch()
    }

    /** Hides the CSV table's search top bar. */
    fun deactivateCsvSearch() {
        (formatSession as? CsvFormatSession)?.deactivateSearch()
    }

    /**
     * Replaces the whole edit-mode text, as a format session writes its edits back. The edit
     * chunks are built again, and the edit counts as unsaved because the text differs from the
     * file.
     */
    private fun replaceEditLines(lines: List<String>) {
        fullContentLines.clear()
        fullContentLines.addAll(lines)
        chunkStates.clear()
        chunkOriginals.clear()
        chunkSelections.clear()
        buildChunksFromLines()
        hasDisposedEdits = true
        rebuildStartLineCache()
        _uiState.update {
            it.copy(
                totalLineCount = fullContentLines.size,
                contentVersion = it.contentVersion + 1,
                isSingleChunkDocument = chunkTexts.size <= 1,
            )
        }
    }

    /**
     * Builds the rich editing state from the raw source if it does not exist yet. Idempotent;
     * called from an effect when rich text mode composes (never from composition itself).
     */
    fun ensureRichDocumentState() {
        markdownSession?.ensureRichDocumentState()
    }

    /** Text style menu selection in rich text mode: null retypes the block back to body. */
    fun setTextStyle(level: Int?) {
        markdownSession?.setTextStyle(level)
    }

    fun confirmLink(linkText: String, url: String) {
        markdownSession?.confirmLink(linkText, url)
    }

    fun removeLink() {
        markdownSession?.removeLink()
    }

    fun dismissLinkDialog() {
        markdownSession?.dismissLinkDialog()
    }

    /**
     * Resolves the flags that choose a file's render path (WYSIWYG, CSV table, RTF document);
     * also called in Create mode (new .md / .csv files).
     */
    private suspend fun resolveRenderingFlags() {
        val wysiwygEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.TextEditorWysiwyg)
        }.getOrDefault(false)
        val csvEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)
        }.getOrDefault(false)
        val rtfEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)
        }.getOrDefault(false)
        isWysiwygEnabled = wysiwygEnabled
        isCsvEnabled = csvEnabled
        isRtfEnabled = rtfEnabled
        selectFormat()
    }

    @AssistedFactory
    interface Factory {
        fun create(args: Args): TextEditorComposeViewModel
    }

    data class Args(
        val nodeHandle: Long,
        val mode: TextEditorMode,
        val fileName: String?,
        val inExcludedAdapterForGetLinkAndEdit: Boolean = false,
        val showDownload: Boolean = true,
        val showShare: Boolean = true,
        val showSendToChat: Boolean = false,
        /** When true (e.g. new file from Home), forwarded to upload as [TransferTriggerEvent.StartUpload.TextFile.fromHomePage]. */
        val fromHome: Boolean = false,
        val chatId: Long? = null,
        val messageId: Long? = null,
        val localPath: String? = null,
        /** Public file link URL; when set the editor resolves the node from this URL. */
        val publicUrl: String? = null,
        /** True when opened from a folder link; the node is resolved and streamed via the folder API. */
        val isFolderLink: Boolean = false,
    )

    /** Total number of chunks in the current mode. */
    fun getChunkCount(): Int {
        return if (isEditMode()) {
            chunkTexts.size.coerceAtLeast(1)
        } else {
            chunkBoundaries.size.coerceAtLeast(if (fullContentLines.isEmpty()) 0 else 1)
        }
    }

    /** Returns the text for a read-only chunk (View mode). */
    fun getChunkText(chunkIndex: Int): String {
        if (chunkIndex >= chunkBoundaries.size) return ""
        val start = chunkBoundaries[chunkIndex]
        val endBoundary = if (chunkIndex + 1 < chunkBoundaries.size) {
            chunkBoundaries[chunkIndex + 1]
        } else {
            ChunkBoundary(fullContentLines.size, 0)
        }
        if (start.lineIndex >= fullContentLines.size) return ""
        return extractChunkText(start, endBoundary)
    }

    /**
     * Extracts the text between two [ChunkBoundary] positions.
     * Handles mid-line offsets for boundaries that split a long line.
     */
    private fun extractChunkText(start: ChunkBoundary, end: ChunkBoundary): String = buildString {
        // Last line to include: end.charOffset > 0 means we partially include end.lineIndex,
        // otherwise we stop before it.
        val lastLine = if (end.charOffset > 0) end.lineIndex else end.lineIndex - 1

        for (i in start.lineIndex..lastLine.coerceAtMost(fullContentLines.lastIndex)) {
            val line = fullContentLines[i]
            val from = if (i == start.lineIndex) start.charOffset else 0
            val to = if (i == end.lineIndex && end.charOffset > 0) {
                end.charOffset.coerceAtMost(line.length)
            } else {
                line.length
            }
            if (i > start.lineIndex) append('\n')
            append(line, from, to)
        }
    }

    /** Updates which chunk is the editing focus. Only the focused chunk ±1 are editable. */
    fun setFocusedEditChunk(chunkIndex: Int) {
        _uiState.update { it.copy(focusedEditChunk = chunkIndex) }
    }

    /**
     * Full document text for the Markdown preview. The preview parses off the main thread and
     * renders in a virtualized LazyColumn that splits long lines, so there is no size cap and no
     * fallback — Markdown files in View mode always render; Edit shows the raw source.
     */
    fun getMarkdownPreviewContent(): String = fullContentLines.joinToString("\n")

    /** Returns the cached starting line number (1-based) for a chunk. O(1) per call. */
    fun getChunkStartLine(chunkIndex: Int): Int =
        cachedStartLines.getOrElse(chunkIndex) { 1 }

    /**
     * Returns or lazily creates a [TextFieldState] for [chunkIndex].
     * Called by the UI layer when a chunk composable enters composition.
     */
    fun getOrCreateChunkState(chunkIndex: Int): TextFieldState {
        return chunkStates.getOrPut(chunkIndex) {
            val text = chunkTexts.getOrElse(chunkIndex) { "" }
            chunkOriginals[chunkIndex] = text
            val savedSelection = chunkSelections.remove(chunkIndex)
            val initialSelection = if (savedSelection != null) {
                TextRange(
                    savedSelection.start.coerceIn(0, text.length),
                    savedSelection.end.coerceIn(0, text.length),
                )
            } else {
                TextRange(text.length)
            }
            TextFieldState(text, initialSelection = initialSelection)
        }
    }

    /**
     * Flushes the content of a chunk's [TextFieldState] back to [chunkTexts]
     * and releases the state. Called when a chunk composable leaves composition.
     */
    fun disposeChunkState(chunkIndex: Int) {
        val state = chunkStates.remove(chunkIndex) ?: return
        chunkSelections[chunkIndex] = state.selection
        if (chunkIndex == _uiState.value.focusedEditChunk) {
            _uiState.update { it.copy(restoreFocusChunkIndex = chunkIndex) }
        }
        val currentText = state.text.toString()
        val original = chunkOriginals.remove(chunkIndex)
        if (currentText != original && chunkIndex < chunkTexts.size) {
            chunkTexts[chunkIndex] = currentText
            hasDisposedEdits = true
        }
    }

    /**
     * Flushes ALL active chunk states back to [chunkTexts] and clears them.
     * After this call, [chunkTexts] is the single source of truth for all chunk content.
     */
    private fun flushAllActiveChunks() {
        chunkStates.forEach { (idx, state) ->
            if (idx < chunkTexts.size) {
                chunkTexts[idx] = state.text.toString()
            }
        }
        chunkStates.clear()
        chunkOriginals.clear()
    }

    /** Rebuilds [fullContentLines] from [chunkTexts].
     *  Chunks that start mid-line ([ChunkBoundary.charOffset] > 0) are concatenated with the
     *  previous chunk's last line before splitting by newlines. */
    private fun rebuildLinesFromChunks() {
        fullContentLines.clear()

        for (i in chunkTexts.indices) {
            val isMidLine = i < chunkBoundaries.size && chunkBoundaries[i].charOffset > 0
            if (isMidLine && fullContentLines.isNotEmpty()) {
                fullContentLines[fullContentLines.lastIndex] += chunkTexts[i]
            } else {
                fullContentLines.addAll(chunkTexts[i].split("\n"))
            }
        }
    }

    /**
     * Returns true when the editor has unsaved changes.
     */
    fun isContentDirty(): Boolean {
        if (hasDisposedEdits || formatSession.hasChanges()) return true
        return chunkStates.any { (idx, state) ->
            state.text.toString() != chunkOriginals[idx]
        }
    }

    /**
     * When the editor was opened in [TextEditorMode.Edit], leaving edit with no unsaved changes
     * should pop the destination. When opened in [TextEditorMode.View] (then user chose Edit),
     * the same action should return to view mode on this screen instead.
     */
    fun shouldPopDestinationOnCleanEditExit(): Boolean = args.mode == TextEditorMode.Edit

    /**
     * Switches to Edit mode, building per-chunk text slices from the loaded content. Ignored while
     * the file still loads, as after a retry, because the chunks would miss the rest of the file
     * and a save would cut it. Also ignored for a formatted RTF document, which cannot be edited.
     */
    fun setEditMode(focusedChunkIndex: Int = 0) {
        if (!_uiState.value.isFullyLoaded || _uiState.value.isRtfRendered) return
        buildChunksFromLines()
        chunkStates.clear()
        chunkOriginals.clear()
        chunkSelections.clear()
        hasDisposedEdits = false
        rebuildStartLineCache()
        val chunkCount = chunkTexts.size
        // Coming from the Markdown preview or the CSV table, the chunked list was never scrolled.
        // Map the reported top line to the chunk that contains it, and offset to that line within
        // the chunk so Edit lands precisely where the rendered view was.
        val fromRenderedView = _uiState.value.isRenderedView
        val targetLine = lastTopLine.coerceIn(0, (fullContentLines.size - 1).coerceAtLeast(0))
        val initialChunk = when {
            chunkCount == 0 -> 0
            fromRenderedView -> chunkIndexForLine(targetLine).coerceIn(0, chunkCount - 1)
            else -> focusedChunkIndex.coerceIn(0, chunkCount - 1)
        }
        // 0-based line offset of the target line within its chunk (chunk start lines are 1-based).
        val withinChunkLine = if (fromRenderedView && chunkCount > 0) {
            (targetLine - (getChunkStartLine(initialChunk) - 1)).coerceAtLeast(0)
        } else {
            null
        }
        _uiState.update {
            it.copy(
                mode = TextEditorMode.Edit,
                totalLineCount = fullContentLines.size,
                contentVersion = it.contentVersion + 1,
                focusedEditChunk = initialChunk,
                isSingleChunkDocument = chunkTexts.size <= 1,
                // Only force a scroll when switching from the preview (different list state);
                // the plain chunked view keeps its position because it shares the list state.
                restoreScrollIndex = if (fromRenderedView) initialChunk else it.restoreScrollIndex,
                restoreScrollWithinChunkLine = withinChunkLine,
            )
        }
    }

    /** Index of the chunk whose line range contains the 0-based [line] (or the last chunk). */
    private fun chunkIndexForLine(line: Int): Int {
        val count = getChunkCount()
        if (count <= 1) return 0
        // getChunkStartLine is 1-based; find the last chunk that starts at or before line+1.
        var result = 0
        for (i in 0 until count) {
            if (getChunkStartLine(i) - 1 <= line) result = i else break
        }
        return result
    }

    /**
     * Switches to View mode.
     * When [discardChanges] is true, restores content from [lastSavedContent] asynchronously.
     */
    fun setViewMode(discardChanges: Boolean = false) {
        if (discardChanges) {
            formatSession.onEditEnded()
            _uiState.update { it.copy(showDiscardDialog = false, isRestoringContent = true) }
            viewModelScope.launch {
                val lines = withContext(defaultDispatcher) { lastSavedContent.split("\n") }
                fullContentLines.clear()
                fullContentLines.addAll(lines)

                clearEditState()
                _uiState.update {
                    it.copy(
                        mode = TextEditorMode.View,
                        isRestoringContent = false,
                        totalLineCount = fullContentLines.size,
                        contentVersion = it.contentVersion + 1,
                    )
                }
                rebuildStartLineCache()
                formatSession.onContentReplaced()
            }
            return
        }
        formatSession.flush()
        flushAllActiveChunks()
        rebuildLinesFromChunks()
        clearEditState()
        _uiState.update {
            it.copy(
                mode = TextEditorMode.View,
                showDiscardDialog = false,
                totalLineCount = fullContentLines.size,
                contentVersion = it.contentVersion + 1,
                // Returning to the Markdown preview or the CSV table: scroll it back to the line that
                // was at the top when Edit mode ended.
                restorePreviewLine = if (it.isRenderedView) lastTopLine else it.restorePreviewLine,
            )
        }
        rebuildStartLineCache()
        formatSession.onContentReplaced()
    }

    /**
     * Handles close action from the UI (back press or close button in edit/create mode).
     * If content is dirty, shows the discard dialog. Otherwise, either pops back
     * (Create mode, or Edit mode opened as Edit) or switches to View mode.
     */
    fun handleClose() {
        if (isContentDirty()) {
            requestShowDiscardDialog()
        } else {
            val mode = _uiState.value.mode
            when {
                mode == TextEditorMode.Create -> emitCloseEvent()
                mode == TextEditorMode.Edit && shouldPopDestinationOnCleanEditExit() -> emitCloseEvent()
                mode == TextEditorMode.Edit -> setViewMode()
                else -> emitCloseEvent()
            }
        }
    }

    private fun emitCloseEvent() {
        viewModelScope.launch {
            // A newly created file's handle is still the destination parent folder until the upload
            // completes, so recording it would add the parent folder (e.g. "Cloud Drive") to the
            // list. Skip; the file is recorded with its real handle the next time it is opened.
            // Otherwise decide whether the document belongs in Continue Where Left Off based on how
            // far it was read: below the near-completion fraction it is saved as resumable, at or
            // above it is removed instead of being resurfaced (mirrors audio/video exclusion).
            val saved = args.mode != TextEditorMode.Create &&
                    resolvedNodeHandle != INVALID_NODE_HANDLE &&
                    runCatching {
                        saveRecentlyUsedItemIfQualifiesUseCase(
                            nodeHandle = resolvedNodeHandle,
                            type = RecentlyUsedType.TextEditor,
                            fileName = _uiState.value.fileName,
                            progress = lastReadThroughFraction,
                        )
                    }.onFailure {
                        Timber.e(it, "Failed to persist text file Continue Where Left Off")
                    }.getOrDefault(false)
            if (saved) {
                // An edit-save uploads a new version with a new handle; drop any previous-version
                // entries of this file so the list does not show a stale duplicate.
                removeSupersededVersionsFromRecentlyUsed(resolvedNodeHandle)
                // The scroll table has a FK to recently_used, so the row must exist first; the
                // save above inserts it before we persist the scroll position here.
                saveScrollState()
            }
            _uiState.update { it.copy(closeEvent = triggered) }
        }
    }

    fun consumeCloseEvent() {
        _uiState.update { it.copy(closeEvent = consumed) }
    }

    /** Shows the discard-changes confirmation dialog. */
    fun requestShowDiscardDialog() {
        _uiState.update { it.copy(showDiscardDialog = true) }
    }

    /**
     * User confirmed discard: in Create mode, emits [TextEditorComposeUiState.exitAfterCreateDiscardEvent]
     * so the UI pops without saving; in Edit mode, reverts content and switches to View mode.
     */
    fun confirmDiscard() {
        if (_uiState.value.mode == TextEditorMode.Create) {
            _uiState.update {
                it.copy(
                    showDiscardDialog = false,
                    exitAfterCreateDiscardEvent = triggered,
                )
            }
        } else {
            setViewMode(discardChanges = true)
        }
    }

    fun consumeExitAfterCreateDiscardEvent() {
        _uiState.update { it.copy(exitAfterCreateDiscardEvent = consumed) }
    }

    /** User dismissed the discard dialog. */
    fun dismissDiscardDialog() {
        _uiState.update { it.copy(showDiscardDialog = false) }
    }

    /** Flushes all chunk edits and persists the full document. No-op in View mode and while a save runs. */
    fun saveFile() {
        if (_uiState.value.mode == TextEditorMode.View || _uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                writeFile()
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    private suspend fun writeFile() {
        // The transfer component discards an upload that starts offline, so the editor must stay
        // open with the edits instead of reporting a save that never reaches the cloud.
        if (!runCatching { isConnectedToInternetUseCase() }.getOrDefault(true)) {
            snackbarEventQueue.queueMessage(sharedR.string.error_server_connection_problem)
            return
        }
        formatSession.flushInBackground()
        flushAllActiveChunks()
        rebuildLinesFromChunks()
        val snapshot = fullContentLines.toList()
        val state = _uiState.value
        val fullTextToSave = withContext(defaultDispatcher) {
            snapshot.joinToString("\n")
        }
        val wasCreateMode = state.mode == TextEditorMode.Create
        runCatching {
            saveTextContentForTextEditorUseCase(
                nodeHandle = resolvedNodeHandle,
                text = fullTextToSave,
                fileName = state.fileName.ifEmpty { "untitled.txt" },
                mode = state.mode,
                fromHome = args.fromHome,
                encoding = textEncoding,
            )
        }.fold(
            onSuccess = { saveResult ->
                when (saveResult) {
                    is TextEditorSaveResult.UploadRequired -> {
                        lastSavedContent = fullTextToSave
                        _uiState.update {
                            it.copy(
                                mode = TextEditorMode.View,
                                totalLineCount = fullContentLines.size,
                                contentVersion = it.contentVersion + 1,
                                transferEvent = triggered(
                                    TransferTriggerEvent.StartUpload.TextFile(
                                        path = saveResult.tempPath,
                                        destinationId = NodeId(saveResult.parentHandle),
                                        isEditMode = saveResult.isEditMode,
                                        fromHomePage = saveResult.fromHome,
                                    )
                                ),
                            )
                        }
                        clearEditState()
                        rebuildStartLineCache()
                        formatSession.onContentReplaced()
                        if (!wasCreateMode) {
                            snackbarEventQueue.queueMessage(sharedR.string.general_changes_saved)
                        }
                        emitCloseEvent()
                    }
                }
            },
            onFailure = { e ->
                Timber.e(e, "Text editor: failed to save content")
                // The edited document must stay on screen rather than be replaced by the
                // error screen, so the unsaved changes survive for the user to save again.
                snackbarEventQueue.queueMessage(
                    e.presentableMessageRes()
                        ?: sharedR.string.general_request_failed_message
                )
            },
        )
    }

    /**
     * Reloads the document after a failure. The accumulated chunks are dropped first: a stream
     * can fail part way through, and the reload appends rather than replaces.
     */
    fun retryLoad() {
        if (args.mode == TextEditorMode.Create) return
        loadJob?.cancel()
        fullContentLines.clear()
        clearEditState()
        chunkBoundaries = emptyList()
        formatSession.reset()
        _uiState.update {
            it.copy(
                isLoading = true,
                isFullyLoaded = false,
                errorEvent = consumed,
                errorMessageRes = null,
                isNoInternetError = false,
                isErrorRetryable = true,
            )
        }
        startLoad()
    }

    fun consumeTransferEvent() {
        _uiState.update { it.copy(transferEvent = consumed()) }
    }

    fun consumeNodeEffectEvent() {
        _uiState.update { it.copy(nodeEffectEvent = consumed()) }
    }

    /** Releases the one-shot action guard; whatever the previous action presented is gone. */
    fun onScreenResumed() {
        activeOneShotAction = null
    }

    fun consumeShareErrorEvent() {
        _uiState.update { it.copy(shareErrorEvent = consumed) }
    }

    fun consumeSendToChatErrorEvent() {
        _uiState.update { it.copy(sendToChatErrorEvent = consumed) }
    }

    fun onMenuAction(action: TextEditorTopBarAction) {
        when (action) {
            TextEditorTopBarAction.LineNumbers -> {
                val newValue = !_uiState.value.showLineNumbers
                _uiState.update { it.copy(showLineNumbers = newValue) }
                viewModelScope.launch {
                    runCatching { setShowLineNumbersPreferenceUseCase(newValue) }
                        .onFailure { Timber.e(it, "Failed to persist show line numbers preference") }
                }
            }

            TextEditorTopBarAction.Download -> emitDownloadTransferEvent()

            TextEditorTopBarAction.GetLink -> emitManageLinkEffect()
            TextEditorTopBarAction.Share -> emitShareEffect()
            TextEditorTopBarAction.SendToChat -> emitSendToChatEffect()

            TextEditorTopBarAction.Save,
            TextEditorTopBarAction.More,
                -> Unit
        }
    }

    fun onBottomBarAction(action: TextEditorBottomBarAction) {
        when (action) {
            is TextEditorBottomBarAction.Download -> emitDownloadTransferEvent()

            is TextEditorBottomBarAction.GetLink -> emitManageLinkEffect()
            is TextEditorBottomBarAction.Share -> emitShareEffect()
            is TextEditorBottomBarAction.SendToChat -> emitSendToChatEffect()
            is TextEditorBottomBarAction.Edit -> setEditMode()
        }
    }

    /**
     * Starts a one-shot action and returns true when it can proceed. A second action is rejected
     * until [activeOneShotAction] is released.
     */
    private fun tryStartOneShotAction(action: OneShotAction): Boolean {
        if (activeOneShotAction != null) return false
        activeOneShotAction = action
        return true
    }

    private fun finishOneShotAction(action: OneShotAction) {
        if (activeOneShotAction == action) {
            activeOneShotAction = null
        }
    }

    private fun emitDownloadTransferEvent() {
        if (resolvedNodeHandle == INVALID_NODE_HANDLE) return
        if (downloadJob?.isActive == true) return
        downloadJob = viewModelScope.launch {
            val publicNode = resolvedPublicNode
            val node = if (publicNode != null) {
                // Folder-link nodes are already PublicLinkNodes; only file-link nodes (plain
                // TypedFileNode) need mapping. Avoids re-wrapping an already-public node.
                if (publicNode is PublicLinkNode) {
                    publicNode
                } else {
                    runCatching {
                        mapTypedNodeToPublicLinkUseCase(publicNode)
                    }.onFailure {
                        Timber.e(it, "Text editor: failed to map public node for download")
                    }.getOrDefault(publicNode)
                }
            } else {
                getNodeByIdUseCase(NodeId(resolvedNodeHandle))
            }
            if (node == null) {
                Timber.w("Text editor: node %d not found for download", resolvedNodeHandle)
                return@launch
            }
            _uiState.update {
                it.copy(
                    transferEvent = triggered(
                        StartDownloadNode(nodes = listOf(node), withStartMessage = true)
                    )
                )
            }
            delay(DOWNLOAD_COOLDOWN)
        }
    }

    private fun emitManageLinkEffect() {
        if (resolvedNodeHandle == INVALID_NODE_HANDLE) return
        if (!tryStartOneShotAction(OneShotAction.GetLink)) return
        _uiState.update {
            it.copy(nodeEffectEvent = triggered(TextEditorNodeEffect.ManageLink(resolvedNodeHandle)))
        }
    }

    private fun emitShareEffect() {
        if (resolvedNodeHandle == INVALID_NODE_HANDLE && args.localPath.isNullOrBlank()) return
        if (!tryStartOneShotAction(OneShotAction.Share)) return
        val name = _uiState.value.fileName.ifBlank { args.fileName.orEmpty() }.ifBlank { null }
        if (!args.localPath.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    nodeEffectEvent = triggered(
                        TextEditorNodeEffect.Share(
                            nodeHandle = resolvedNodeHandle,
                            localPath = args.localPath,
                            fileName = name,
                        ),
                    ),
                )
            }
            return
        }
        if (!args.publicUrl.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    nodeEffectEvent = triggered(
                        TextEditorNodeEffect.Share(
                            nodeHandle = resolvedNodeHandle,
                            localPath = null,
                            fileName = name,
                            resolvedPublicLink = args.publicUrl,
                        ),
                    ),
                )
            }
            return
        }
        viewModelScope.launch {
            runCatching {
                val node = getNodeByIdUseCase(NodeId(resolvedNodeHandle))
                node?.exportedData?.publicLink
                    ?: exportNodeUseCase(
                        nodeToExport = NodeId(resolvedNodeHandle),
                        callerName = "TextEditor:share",
                    )
            }.onSuccess { publicLink ->
                _uiState.update {
                    it.copy(
                        nodeEffectEvent = triggered(
                            TextEditorNodeEffect.Share(
                                nodeHandle = resolvedNodeHandle,
                                localPath = null,
                                fileName = name,
                                resolvedPublicLink = publicLink,
                            ),
                        ),
                    )
                }
            }.onFailure { e ->
                Timber.e(e, "Text editor: failed to resolve public link for share")
                finishOneShotAction(OneShotAction.Share)
                _uiState.update { it.copy(shareErrorEvent = triggered) }
            }
        }
    }

    private fun emitSendToChatEffect() {
        if (resolvedNodeHandle == INVALID_NODE_HANDLE) return
        if (!tryStartOneShotAction(OneShotAction.SendToChat)) return
        _uiState.update {
            it.copy(nodeEffectEvent = triggered(TextEditorNodeEffect.SendToChat(resolvedNodeHandle)))
        }
    }

    /**
     * Attaches nodes to chat conversations after the user picks recipients in the send-to-chat
     * picker. Converts user handles to 1-on-1 chat IDs, then attaches via [AttachMultipleNodesUseCase].
     */
    fun attachNodesToChat(result: SendToChatResult) {
        viewModelScope.launch {
            runCatching {
                val chatIdsFromUserHandles = result.userHandles.toList().mapNotNull { userHandle ->
                    runCatching { get1On1ChatIdUseCase(userHandle) }.getOrNull()
                }
                val allChatIds = chatIdsFromUserHandles + result.chatIds.toList()
                attachMultipleNodesUseCase(
                    nodeIds = result.nodeIds.map { NodeId(it) },
                    chatIds = allChatIds,
                )
            }.onFailure { e ->
                Timber.e(e, "Text editor: failed to attach nodes to chat")
                _uiState.update { it.copy(sendToChatErrorEvent = triggered) }
            }
        }
    }

    private fun isEditMode(): Boolean {
        val mode = _uiState.value.mode
        return mode == TextEditorMode.Edit || mode == TextEditorMode.Create
    }

    private fun buildChunksFromLines() {
        chunkTexts.clear()
        buildChunkBoundaries()
        for (i in chunkBoundaries.indices) {
            val start = chunkBoundaries[i]
            val end = if (i + 1 < chunkBoundaries.size) {
                chunkBoundaries[i + 1]
            } else {
                ChunkBoundary(fullContentLines.size)
            }
            chunkTexts.add(extractChunkText(start, end))
        }
        if (chunkTexts.isEmpty()) chunkTexts.add("")
    }

    /**
     * Builds [chunkBoundaries] from [fullContentLines], capping each chunk at [CHUNK_MAX_CHARS]
     * characters, splitting long lines mid-character when needed.
     */
    private fun buildChunkBoundaries() {
        val boundaries = mutableListOf<ChunkBoundary>()
        var lineIdx = 0
        var charOff = 0
        while (lineIdx < fullContentLines.size) {
            boundaries.add(ChunkBoundary(lineIdx, charOff))
            var chunkChars = 0
            while (lineIdx < fullContentLines.size && chunkChars < CHUNK_MAX_CHARS) {
                val line = fullContentLines[lineIdx]
                val remaining = line.length - charOff
                val available = CHUNK_MAX_CHARS - chunkChars
                if (remaining <= available) {
                    // Whole remaining part of this line fits in the chunk
                    chunkChars += remaining + 1 // +1 for \n separator
                    lineIdx++
                    charOff = 0
                } else if (chunkChars == 0) {
                    // First content in chunk but line is too long — take up to limit
                    charOff += available
                    chunkChars += available
                } else {
                    // Line doesn't fit — start a new chunk
                    break
                }
            }
        }
        chunkBoundaries = boundaries
    }

    private fun clearEditState() {
        chunkStates.clear()
        chunkOriginals.clear()
        chunkSelections.clear()
        chunkTexts.clear()
        hasDisposedEdits = false
        formatSession.onEditEnded()
    }

    private fun rebuildStartLineCache() {
        if (!isEditMode()) {
            buildChunkBoundaries()
        }
        val count = getChunkCount()
        cachedStartLines = IntArray(count)
        if (isEditMode()) {
            var line = 1
            for (i in 0 until count) {
                cachedStartLines[i] = line
                val text = chunkStates[i]?.text?.toString()
                    ?: chunkTexts.getOrElse(i) { "" }
                line += text.count { it == '\n' } + 1
            }
        } else {
            for (i in 0 until count) {
                cachedStartLines[i] = chunkBoundaries[i].lineIndex + 1
            }
        }
    }

    /**
     * Called by the UI to report the current scroll position.
     * [fraction] is the normalised position (0.0–1.0) used to calculate the chunk index.
     * [scrollOffset] is the pixel offset within the first visible chunk, for precise restoration.
     * [readThroughFraction] is how far the bottom of the viewport has reached through the
     * document (0.0–1.0); it defaults to 0f (not read through) for callers that report only
     * the scroll position.
     */
    fun updateScrollPosition(
        fraction: Float,
        scrollOffset: Int,
        readThroughFraction: Float = 0f,
    ) {
        lastScrollFraction = fraction
        lastScrollOffset = scrollOffset
        lastReadThroughFraction = readThroughFraction
    }

    /** Reports the top visible logical line (0-based) for the precise Preview <-> Edit handoff. */
    fun updateTopLine(line: Int) {
        lastTopLine = line.coerceAtLeast(0)
    }

    private suspend fun saveScrollState() {
        if (resolvedNodeHandle == INVALID_NODE_HANDLE) return
        runCatching {
            saveTextEditorScrollUseCase(
                TextEditorScroll(
                    nodeHandle = resolvedNodeHandle,
                    cursorPosition = lastScrollOffset,
                    scrollFraction = lastScrollFraction,
                )
            )
        }.onFailure { Timber.e(it, "Failed to save text editor scroll state") }
    }

    private suspend fun saveRecentlyUsed() {
        if (resolvedNodeHandle == INVALID_NODE_HANDLE) return
        runCatching {
            saveRecentlyUsedItemUseCase(
                nodeHandle = resolvedNodeHandle,
                type = RecentlyUsedType.TextEditor,
                fileName = _uiState.value.fileName,
            )
        }.onFailure { Timber.e(it, "Failed to save recently used item") }
        removeSupersededVersionsFromRecentlyUsed(resolvedNodeHandle)
    }

    private suspend fun restoreScrollPosition() {
        if (resolvedNodeHandle == INVALID_NODE_HANDLE) return
        runCatching {
            getTextEditorScrollUseCase(resolvedNodeHandle)
        }.onSuccess { scroll ->
            if (scroll != null) {
                val chunkCount = getChunkCount()
                val targetIndex = (scroll.scrollFraction * chunkCount).toInt()
                    .coerceIn(0, (chunkCount - 1).coerceAtLeast(0))
                val targetLine = (scroll.scrollFraction * fullContentLines.size).toInt()
                    .coerceIn(0, (fullContentLines.size - 1).coerceAtLeast(0))
                lastTopLine = targetLine
                _uiState.update {
                    it.copy(
                        restoreScrollIndex = targetIndex,
                        restoreScrollOffset = scroll.cursorPosition,
                        // Markdown opens in the preview, which restores by absolute line.
                        restorePreviewLine = targetLine,
                    )
                }
            }
        }.onFailure { Timber.e(it, "Failed to restore text editor scroll state") }
    }

    /**
     * Called by the UI after the scroll restoration has been applied.
     */
    fun consumeRestoreScrollIndex() {
        _uiState.update {
            it.copy(
                restoreScrollIndex = null,
                restoreScrollOffset = 0,
                restoreScrollWithinChunkLine = null,
            )
        }
    }

    /** Called by the rendered view after it has applied [TextEditorComposeUiState.restorePreviewLine]. */
    fun consumeRestorePreviewLine() {
        _uiState.update { it.copy(restorePreviewLine = null) }
    }

    /**
     * Called by the UI after focus has been restored to the chunk.
     */
    fun consumeRestoreFocusChunkIndex() {
        _uiState.update { it.copy(restoreFocusChunkIndex = null) }
    }

    private suspend fun fetchBottomBarActions(resolvedNode: TypedFileNode?) {
        val (nodeName, actions) = runCatching {
            val node = resolvedNode
                ?: getNodeByIdUseCase(NodeId(resolvedNodeHandle))
            val accessPermission = if (resolvedNode != null) null
                else node?.let { getNodeAccessUseCase(NodeId(resolvedNodeHandle)) }
            val isNodeExported = node?.exportedData != null
            val name = node?.name
            val isNodeInBackups = node?.let {
                runCatching { isNodeInBackupsUseCase(resolvedNodeHandle) }
                    .onFailure { error -> Timber.e(error, "Failed to check if node is in backups") }
                    .getOrDefault(false)
            } ?: false
            name to textEditorBottomBarActionsMapper(
                args.mode,
                accessPermission,
                isNodeExported,
                args.inExcludedAdapterForGetLinkAndEdit,
                args.showDownload,
                args.showShare,
                args.showSendToChat,
                isNodeInBackups,
            )
        }.getOrElse { null to emptyList() }
        nodeName?.let(::setFileName)
        _uiState.update { it.copy(bottomBarActions = actions) }
    }

    /**
     * Keeps the displayed file name in sync when the open node is renamed elsewhere
     * (Node options bottom sheet, another device). The Compose editor reads the file name
     * once at load, so without this the toolbar title would go stale after a rename.
     */
    private fun monitorNodeRename() {
        monitorNodeUpdatesUseCase()
            .mapNotNull { update ->
                val handle = resolvedNodeHandle
                if (handle == INVALID_NODE_HANDLE) return@mapNotNull null
                update.changes.entries
                    .firstOrNull { (node, changes) ->
                        node.id.longValue == handle && NodeChanges.Name in changes
                    }
                    ?.key?.name
            }
            .onEach { newName -> setFileName(newName) }
            .catch { Timber.e(it, "Text editor: node updates flow failed") }
            .launchIn(viewModelScope)
    }

    /**
     * Cancels the content load and surfaces a no-internet error if connectivity drops
     * while the editor is still loading. Only started for network-backed loads (no
     * local path). The initial offline case is handled by the synchronous
     * [isConnectedToInternetUseCase] check at the top of the load;
     * `distinctUntilChanged` + `drop(1)` keeps this monitor focused on *transitions*
     * (mid-load drops) — the connectivity flow replays its current state more than
     * once on collection, so dropping by count alone would let a replayed initial
     * `false` cancel a load that is still in flight.
     */
    private fun monitorConnectivityDuringLoad() {
        // Skip checking if a local path existed
        if (!args.localPath.isNullOrBlank()) return
        connectivityJob?.cancel()
        connectivityJob = viewModelScope.launch {
            monitorConnectivityUseCase()
                .distinctUntilChanged()
                .drop(1)
                .collect { isConnected ->
                    if (isConnected) return@collect
                    if (!_uiState.value.isLoading) return@collect
                    loadJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorEvent = triggered,
                            errorMessageRes = null,
                            isNoInternetError = true,
                            isErrorRetryable = true,
                        )
                    }
                }
        }
    }

    /**
     * Saving an edited text file uploads a new version with a new handle, so a recently used entry
     * keyed by a previous version's handle would linger as a duplicate of the same file. Drop any
     * recently used entries that are previous versions of [nodeHandle].
     */
    private suspend fun removeSupersededVersionsFromRecentlyUsed(nodeHandle: Long) {
        runCatching {
            getNodeVersionsByHandleUseCase(NodeId(nodeHandle))
                .map { it.id.longValue }
                .filter { it != nodeHandle }
                .forEach { removeRecentlyUsedItemUseCase(it) }
        }.onFailure {
            Timber.e(it, "Failed to remove superseded text file versions from recently used")
        }
    }
}
