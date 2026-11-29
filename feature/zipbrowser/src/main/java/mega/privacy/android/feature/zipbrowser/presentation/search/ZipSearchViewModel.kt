package mega.privacy.android.feature.zipbrowser.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ValidateZipPasswordUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.model.ZipEntryOpenState
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.feature.zipbrowser.presentation.preview.ZipEntryPreviewSiblings
import mega.privacy.android.feature.zipbrowser.presentation.search.mapper.ZipDateFilterRangeMapper
import mega.privacy.android.feature.zipbrowser.presentation.search.mapper.ZipEntryTypeFilterMapper
import mega.privacy.android.feature.zipbrowser.presentation.search.model.ZipSearchFilterType
import mega.privacy.android.feature.zipbrowser.presentation.search.model.ZipSearchUiState
import mega.privacy.android.feature.zipbrowser.presentation.search.model.filterOptionsFor
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import mega.privacy.android.shared.nodes.model.NodeSubtitleText
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.search.presentation.model.SearchFilterOptions
import timber.log.Timber
import java.io.File

/**
 * Searches entry names below a folder of an archive.
 *
 * The whole archive is already described in memory, so a search is a filter over that rather than
 * anything that touches the disk - which is what lets it answer as the user types.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ZipSearchViewModel.Factory::class)
internal class ZipSearchViewModel @AssistedInject constructor(
    private val getZipArchiveIndexUseCase: GetZipArchiveIndexUseCase,
    private val zipEntryNodeMapper: ZipEntryNodeMapper,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val extractZipEntryToFileUseCase: ExtractZipEntryToFileUseCase,
    private val zipEntryTypeFilterMapper: ZipEntryTypeFilterMapper,
    private val zipDateFilterRangeMapper: ZipDateFilterRangeMapper,
    private val zipArchivePasswords: ZipArchivePasswords,
    private val zipEntryPreviewSiblings: ZipEntryPreviewSiblings,
    private val validateZipPasswordUseCase: ValidateZipPasswordUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    @Assisted private val args: Args,
) : ViewModel() {

    /**
     * @property entryPath the folder the search is rooted at, null for the whole archive
     * @property archiveName the name to show for the archive, defaults to the file name
     */
    data class Args(
        val archivePath: String,
        val entryPath: String? = null,
        val archiveName: String? = null,
    )

    @AssistedFactory
    interface Factory {
        fun create(args: Args): ZipSearchViewModel
    }

    private val archiveName: String = args.archiveName ?: File(args.archivePath).name

    private val scopeName: String = args.entryPath?.substringAfterLast('/') ?: archiveName

    private val loadRequests = MutableStateFlow(0)

    private val query = MutableStateFlow("")

    private val filters = MutableStateFlow(SearchFilters())

    private val extractingEntry = MutableStateFlow<ZipEntryOpenState.Extracting?>(null)

    private val entryOpenEventChannel =
        Channel<StateEventWithContent<ZipEntryOpenState>>(Channel.BUFFERED)

    /**
     * The prompt is kept in a [MutableStateFlow], not sent as a one-time event, so that the screen
     * shows it again when it comes back from the background after `uiState` stopped collecting its
     * upstream flows. The prompt closes only when the user answers it.
     */
    private val passwordPrompt = MutableStateFlow<StateEventWithContent<Boolean>>(consumed())

    private val entryOptionsEventChannel =
        Channel<StateEventWithContent<ZipEntryTypedFileNode>>(Channel.BUFFERED)

    val uiState: StateFlow<ZipSearchUiState> by lazy(LazyThreadSafetyMode.NONE) {
        val initialState = ZipSearchUiState(scopeName = scopeName, archiveName = archiveName)
        combine(
            combine(query, filters, ::Pair),
            searchState(),
            extractingEntry,
            entryOpenEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            combine(
                passwordPrompt,
                entryOptionsEventChannel.receiveAsFlow().onStart { emit(consumed()) },
                ::Pair,
            ),
        ) { (currentQuery, currentFilters), search, extracting, entryOpenEvent,
            (passwordPromptEvent, entryOptionsEvent) ->
            ZipSearchUiState(
                scopeName = scopeName,
                archiveName = archiveName,
                query = currentQuery,
                isPreSearch = search.isPreSearch,
                results = search.results,
                resultPaths = search.resultPaths,
                typeFilter = currentFilters.type,
                dateModifiedFilter = currentFilters.dateModified,
                loadError = search.loadError,
                extractingEntry = extracting,
                entryOpenEvent = entryOpenEvent,
                passwordPromptEvent = passwordPromptEvent,
                entryOptionsEvent = entryOptionsEvent,
            )
        }.catch { e ->
            Timber.e(e, "Failed to build the archive search state")
        }.asUiStateFlow(viewModelScope, initialState)
    }

    private var index: ZipArchiveIndex? = null
    private var entryToOpenJob: Job? = null

    private var entryOptionsJob: Job? = null

    /**
     * The password that extractions use, held for the session only and never written anywhere.
     * It starts as a copy of the password that another screen of this archive holds, so that the
     * user does not enter the same password twice.
     */
    private var sessionPassword: CharArray? = zipArchivePasswords[args.archivePath]?.copyOf()

    /**
     * The password that this screen holds in [zipArchivePasswords] for the entry actions. It is
     * held only after an entry that needed it extracted with it, because otherwise a mistyped
     * password makes the actions on the archive fail. The copy of a password held by another
     * screen is a separate instance, so that each screen releases only its own.
     */
    private var heldPassword: CharArray? =
        sessionPassword?.also { zipArchivePasswords.hold(args.archivePath, it) }

    /**
     * Entries that failed because of the password. Only such an entry proves that a password is
     * correct, because an entry without encryption extracts with any password.
     */
    private val passwordProtectedEntries = mutableSetOf<String>()

    /**
     * What to run once a password has been given, so the tap that hit the locked entry is not lost.
     */
    private var pendingAfterPassword: (() -> Unit)? = null

    fun onRetry() {
        loadRequests.update { it + 1 }
    }

    fun onQueryChanged(query: String) {
        this.query.value = query
    }

    /**
     * Returns the options that the filter sheet lists for [filterId], or null if this search
     * does not know [filterId].
     */
    fun filterOptions(filterId: String): SearchFilterOptions? = ZipSearchUiState(
        typeFilter = filters.value.type,
        dateModifiedFilter = filters.value.dateModified,
    ).filterOptionsFor(filterId)

    /**
     * Applies an option picked in the filter sheet; a null option clears that filter.
     */
    fun onFilterOptionSelected(filterId: String, optionId: String?) {
        when (ZipSearchFilterType.entries.firstOrNull { it.name == filterId }) {
            ZipSearchFilterType.Type -> filters.update { current ->
                current.copy(
                    type = optionId?.let { id ->
                        TypeFilterOption.entries.firstOrNull { it.name == id }
                    }
                )
            }

            ZipSearchFilterType.LastModified -> filters.update { current ->
                current.copy(
                    dateModified = optionId?.let { id ->
                        DateFilterOption.entries.firstOrNull { it.name == id }
                    }
                )
            }

            null -> Unit
        }
    }

    /**
     * Stores the image results for the preview that [key] opens, so that the pager swipes between
     * them in the order shown. The caller must call it before it navigates to [key].
     */
    fun putPreviewSiblings(key: ZipEntryPreviewNavKey) {
        zipEntryPreviewSiblings.put(key, uiState.value.imageResultPaths)
    }

    /**
     * Takes a result out to disk so a viewer can read it, exactly as the listing does for anything
     * that is not an image.
     */
    fun openEntry(file: ZipEntryTypedFileNode) {
        if (rejectIfNameUnreadable(file)) return
        entryToOpenJob?.cancel()
        entryToOpenJob = viewModelScope.launch {
            extractingEntry.value = ZipEntryOpenState.Extracting(file.name)
            val password = sessionPassword
            runCatching {
                extractZipEntryToFileUseCase(args.archivePath, file.entryPath, password)
            }
                .rethrowCancellation()
                .onSuccess { localPath ->
                    extractingEntry.value = null
                    if (password != null && file.entryPath in passwordProtectedEntries) {
                        onPasswordAccepted(password)
                    }
                    entryOpenEventChannel.send(
                        triggered(
                            ZipEntryOpenState.Extracted(
                                localPath = localPath,
                                name = file.name,
                                size = file.size,
                                type = file.type,
                                isNestedArchive = file.isNestedArchive,
                            )
                        )
                    )
                }
                .onFailure { throwable ->
                    extractingEntry.value = null
                    val cause = throwable as? ZipArchiveException
                        ?: ZipArchiveException.EntryExtractionFailed(file.entryPath)
                    if (cause.isAboutThePassword) {
                        passwordProtectedEntries += file.entryPath
                        pendingAfterPassword = { openEntry(file) }
                        passwordPrompt.value =
                            triggered(cause == ZipArchiveException.WrongPassword)
                    } else {
                        Timber.e(throwable, "Could not take a search result out of the archive")
                        entryOpenEventChannel.send(
                            triggered(ZipEntryOpenState.Failed(cause, file.name))
                        )
                    }
                }
        }
    }

    /**
     * An entry whose name none of the supported charsets could decode is refused on tap, the same
     * as in the listing, because what it would be saved as is not known.
     *
     * @return true when the entry was refused and the reason published
     */
    fun rejectIfNameUnreadable(file: ZipEntryTypedFileNode): Boolean {
        val isNameDecodable = index?.entries?.get(file.entryPath)?.isNameDecodable ?: true
        if (isNameDecodable) return false
        entryOpenEventChannel.trySend(
            triggered(
                ZipEntryOpenState.Failed(
                    cause = ZipArchiveException.EntryNameUndecodable(file.name),
                    name = file.name,
                )
            )
        )
        return true
    }

    /**
     * Opens the options of [file]. For an encrypted file, asks for the archive password first if
     * no screen of this archive holds a validated password, because every action in the options
     * reads the file content and the options sheet cannot ask for a password.
     */
    fun onEntryMenuClicked(file: ZipEntryTypedFileNode) {
        entryOptionsJob?.cancel()
        val isLocked = index?.entries?.get(file.entryPath)?.isEncrypted == true
        if (!isLocked || zipArchivePasswords[args.archivePath] != null) {
            entryOptionsEventChannel.trySend(triggered(file))
            return
        }
        pendingAfterPassword = { openOptionsWithPassword(file) }
        passwordPrompt.value = triggered(false)
    }

    private fun openOptionsWithPassword(file: ZipEntryTypedFileNode) {
        val password = sessionPassword ?: return
        entryOptionsJob?.cancel()
        entryOptionsJob = viewModelScope.launch {
            // `validateZipPasswordUseCase` reads an encrypted entry, which can take a long time
            // for a large entry or a cloud zip file, so the screen shows the same progress as
            // when an entry opens.
            extractingEntry.value = ZipEntryOpenState.Extracting(file.name)
            val result = try {
                runCatching { validateZipPasswordUseCase(args.archivePath, password) }
                    .rethrowCancellation()
            } finally {
                extractingEntry.value = null
            }
            val isValid = result
                .getOrElse { throwable ->
                    Timber.e(throwable, "Could not check the archive password")
                    val cause = throwable as? ZipArchiveException
                        ?: ZipArchiveException.Corrupted(throwable)
                    entryOpenEventChannel.send(triggered(ZipEntryOpenState.Failed(cause)))
                    return@launch
                }
            if (isValid) {
                onPasswordAccepted(password)
                entryOptionsEventChannel.send(triggered(file))
            } else {
                pendingAfterPassword = { openOptionsWithPassword(file) }
                passwordPrompt.value = triggered(true)
            }
        }
    }

    fun onEntryOptionsEventConsumed() {
        entryOptionsEventChannel.trySend(consumed())
    }

    fun onEntryOpenEventConsumed() {
        entryOpenEventChannel.trySend(consumed())
    }

    fun onPasswordEntered(password: CharArray) {
        sessionPassword = password
        passwordPrompt.value = consumed()
        pendingAfterPassword?.let { retry ->
            pendingAfterPassword = null
            retry()
        }
    }

    fun onPasswordPromptDismissed() {
        // The prompt shows only when the session password is missing or wrong, so it is not kept.
        // Otherwise the next locked entry would try it again and show "Incorrect password" before
        // the user types anything.
        sessionPassword = heldPassword
        passwordPrompt.value = consumed()
        pendingAfterPassword = null
    }

    private fun onPasswordAccepted(password: CharArray) {
        if (heldPassword === password) return
        heldPassword?.let { zipArchivePasswords.release(args.archivePath, it) }
        zipArchivePasswords.hold(args.archivePath, password)
        heldPassword = password
    }

    override fun onCleared() {
        heldPassword?.let { zipArchivePasswords.release(args.archivePath, it) }
        super.onCleared()
    }

    /**
     * The results of the latest query. A query typed before the archive is read runs once it is
     * read. [mapLatest] cancels the search of an earlier query, so that a slower search cannot put
     * the results for a prefix of what was typed back on screen. A search walks the whole subtree
     * on every keystroke, so it runs off the main thread.
     */
    private fun searchState(): Flow<SearchState> =
        combine(archiveIndex(), query, filters, ::Triple)
            .mapLatest { (indexResult, currentQuery, currentFilters) ->
                when {
                    indexResult == null -> SearchState()

                    indexResult.isFailure -> {
                        val throwable = indexResult.exceptionOrNull()
                        SearchState(
                            loadError = throwable as? ZipArchiveException
                                ?: ZipArchiveException.Corrupted(throwable)
                        )
                    }

                    // As in Cloud Drive, an active filter without a query also starts a search,
                    // which lists every entry that matches the filter.
                    currentQuery.isBlank() && !currentFilters.isActive -> SearchState()

                    else -> search(indexResult.getOrThrow(), currentQuery, currentFilters)
                }
            }
            .flowOn(defaultDispatcher)

    /**
     * Emits null while the index is read, then the result. [onRetry] reads it again.
     */
    private fun archiveIndex(): Flow<Result<ZipArchiveIndex>?> = loadRequests.flatMapLatest {
        flow {
            emit(null)
            val result = runCatching { getZipArchiveIndexUseCase(args.archivePath) }
                .rethrowCancellation()
                .onSuccess { index = it }
                .onFailure { Timber.e(it, "Could not read the archive to search it") }
            emit(result)
        }
    }

    private suspend fun search(
        current: ZipArchiveIndex,
        query: String,
        filters: SearchFilters,
    ): SearchState {
        val dateRange = filters.dateModified?.let { zipDateFilterRangeMapper(it) }
        val matches = current.entriesUnder(args.entryPath)
            .filter { entry ->
                (query.isBlank() || entry.name.contains(query, ignoreCase = true)) &&
                        (dateRange == null || (entry.hasModificationTime && entry.modificationTime in dateRange))
            }
            .sortedBy { it.path }
            .map { it to zipEntryNodeMapper(it, current) }
            .filter { (_, node) ->
                filters.type == null || zipEntryTypeFilterMapper(node) == filters.type
            }

        // A result can be anywhere below the folder, so each row says where it came from.
        val resultPaths = matches.associate { (entry, _) ->
            entry.path to (entry.parentPath ?: archiveName)
        }
        val locationById = matches.associate { (entry, node) ->
            node.id to resultPaths.getValue(entry.path)
        }
        val items = nodeViewItemMapper(
            nodeList = matches.map { (_, node) -> node },
            nodeSourceType = NodeSourceType.ZIP_BROWSER,
            highlightedNodeId = null,
            isHiddenNodesEnabled = false,
            highlightedNames = null,
            isContactVerificationOn = false,
        ).map { item ->
            locationById[item.node.id]?.let { location ->
                item.copy(subtitle = NodeSubtitleText.WithLocation(location, item.subtitle))
            } ?: item
        }
        return SearchState(isPreSearch = false, results = items, resultPaths = resultPaths)
    }

    /**
     * Every entry below a folder, at any depth, which is what makes the search recursive.
     */
    private fun ZipArchiveIndex.entriesUnder(parentPath: String?): List<ZipArchiveEntry> =
        childrenOf(parentPath).flatMap { child ->
            if (child.isDirectory) listOf(child) + entriesUnder(child.path) else listOf(child)
        }

    private val ZipArchiveException.isAboutThePassword: Boolean
        get() = this == ZipArchiveException.PasswordRequired ||
                this == ZipArchiveException.WrongPassword

    /**
     * A cancelled job must stop, so that it does not publish a failure after the job that replaced
     * it started.
     */
    private fun <T> Result<T>.rethrowCancellation(): Result<T> =
        onFailure { if (it is CancellationException) throw it }

    private data class SearchState(
        val isPreSearch: Boolean = true,
        val results: List<TypedNodeItem<TypedNode>> = emptyList(),
        val resultPaths: Map<String, String> = emptyMap(),
        val loadError: ZipArchiveException? = null,
    )

    private data class SearchFilters(
        val type: TypeFilterOption? = null,
        val dateModified: DateFilterOption? = null,
    ) {
        val isActive: Boolean get() = type != null || dateModified != null
    }
}

/**
 * A folder that the archive does not declare has no header, so its modification time is 0. Such
 * an entry must not match a date filter, because 0 means "no date", not 1 January 1970.
 */
private val ZipArchiveEntry.hasModificationTime: Boolean get() = modificationTime > 0L
