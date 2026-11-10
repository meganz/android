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
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.model.ZipEntryOpenState
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.feature.zipbrowser.presentation.preview.ZipEntryPreviewSiblings
import mega.privacy.android.feature.zipbrowser.presentation.search.model.ZipSearchUiState
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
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
    private val zipArchivePasswords: ZipArchivePasswords,
    private val zipEntryPreviewSiblings: ZipEntryPreviewSiblings,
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

    private val extractingEntry = MutableStateFlow<ZipEntryOpenState.Extracting?>(null)

    private val entryOpenEventChannel =
        Channel<StateEventWithContent<ZipEntryOpenState>>(Channel.BUFFERED)

    private val passwordPromptEventChannel =
        Channel<StateEventWithContent<Boolean>>(Channel.BUFFERED)

    val uiState: StateFlow<ZipSearchUiState> by lazy(LazyThreadSafetyMode.NONE) {
        val initialState = ZipSearchUiState(scopeName = scopeName, archiveName = archiveName)
        combine(
            query,
            searchState(),
            extractingEntry,
            entryOpenEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            passwordPromptEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        ) { currentQuery, search, extracting, entryOpenEvent, passwordPromptEvent ->
            ZipSearchUiState(
                scopeName = scopeName,
                archiveName = archiveName,
                query = currentQuery,
                isPreSearch = search.isPreSearch,
                results = search.results,
                loadError = search.loadError,
                extractingEntry = extracting,
                entryOpenEvent = entryOpenEvent,
                passwordPromptEvent = passwordPromptEvent,
            )
        }.catch { e ->
            Timber.e(e, "Failed to build the archive search state")
        }.asUiStateFlow(viewModelScope, initialState)
    }

    private var index: ZipArchiveIndex? = null
    private var entryToOpenJob: Job? = null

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
                        passwordPromptEventChannel.send(
                            triggered(cause == ZipArchiveException.WrongPassword)
                        )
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

    fun onEntryOpenEventConsumed() {
        entryOpenEventChannel.trySend(consumed())
    }

    fun onPasswordEntered(password: CharArray) {
        sessionPassword = password
        passwordPromptEventChannel.trySend(consumed())
        pendingAfterPassword?.let { retry ->
            pendingAfterPassword = null
            retry()
        }
    }

    fun onPasswordPromptDismissed() {
        passwordPromptEventChannel.trySend(consumed())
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
        combine(archiveIndex(), query, ::Pair)
            .mapLatest { (indexResult, currentQuery) ->
                when {
                    indexResult == null -> SearchState()

                    indexResult.isFailure -> {
                        val throwable = indexResult.exceptionOrNull()
                        SearchState(
                            loadError = throwable as? ZipArchiveException
                                ?: ZipArchiveException.Corrupted(throwable)
                        )
                    }

                    currentQuery.isBlank() -> SearchState()

                    else -> SearchState(
                        isPreSearch = false,
                        results = search(indexResult.getOrThrow(), currentQuery),
                    )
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
    ): List<TypedNodeItem<TypedNode>> {
        val matches = current.entriesUnder(args.entryPath)
            .filter { entry -> entry.name.contains(query, ignoreCase = true) }
            .sortedBy { it.path }
            .map { zipEntryNodeMapper(it, current) }
        return nodeViewItemMapper(
            nodeList = matches,
            nodeSourceType = NodeSourceType.ZIP_BROWSER,
            highlightedNodeId = null,
            isHiddenNodesEnabled = false,
            highlightedNames = null,
            isContactVerificationOn = false,
        )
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
        val loadError: ZipArchiveException? = null,
    )
}
