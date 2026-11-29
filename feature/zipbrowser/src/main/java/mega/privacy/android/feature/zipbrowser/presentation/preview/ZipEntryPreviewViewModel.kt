package mega.privacy.android.feature.zipbrowser.presentation.preview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.feature.zipbrowser.presentation.preview.model.ZipEntryPreviewUiState
import mega.privacy.android.feature.zipbrowser.presentation.preview.model.ZipPreviewPageState
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import timber.log.Timber
import java.io.File

/**
 * Resolves the pages of the preview pager out of the archive, one entry at a time.
 *
 * A neighbour is still inside the archive when a swipe starts, so settling on a page extracts that
 * entry and its immediate neighbours in the background and drops the work for pages the user has
 * swiped past. Without that, flicking through twenty images would queue twenty decompressions.
 */
@HiltViewModel(assistedFactory = ZipEntryPreviewViewModel.Factory::class)
internal class ZipEntryPreviewViewModel @AssistedInject constructor(
    private val extractZipEntryUseCase: ExtractZipEntryUseCase,
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
    private val getZipArchiveIndexUseCase: GetZipArchiveIndexUseCase,
    private val zipEntryNodeMapper: ZipEntryNodeMapper,
    private val zipArchivePasswords: ZipArchivePasswords,
    private val zipEntryPreviewSiblings: ZipEntryPreviewSiblings,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @Assisted private val args: Args,
) : ViewModel() {

    data class Args(
        val archivePath: String,
        val entryPath: String,
    )

    @AssistedFactory
    interface Factory {
        fun create(args: Args): ZipEntryPreviewViewModel
    }

    private val entryPaths = zipEntryPreviewSiblings.peek(args.archivePath, args.entryPath)
        .orEmpty()
        .ifEmpty { listOf(args.entryPath) }

    private val pages = MutableStateFlow<Map<String, ZipPreviewPageState>>(emptyMap())

    private val damagedEntryEventChannel =
        Channel<StateEventWithContent<String>>(Channel.BUFFERED)

    /**
     * The prompt is kept in a [MutableStateFlow], not sent as a one-time event, so that the screen
     * shows it again when it comes back from the background after `uiState` stopped collecting its
     * upstream flows. The prompt closes only when the user answers it.
     */
    private val passwordPrompt = MutableStateFlow<StateEvent>(consumed)

    val uiState: StateFlow<ZipEntryPreviewUiState> by lazy(LazyThreadSafetyMode.NONE) {
        val initialState = ZipEntryPreviewUiState(
            entryPaths = entryPaths,
            initialPageIndex = entryPaths.indexOf(args.entryPath).coerceAtLeast(0),
            fileTypes = entryPaths.associateWith {
                getFileTypeInfoByNameUseCase(it.substringAfterLast('/'))
            },
        )
        combine(
            pages,
            entryNodes(),
            damagedEntryEventChannel.receiveAsFlow()
                .onStart { emit(consumed()) },
            passwordPrompt,
        ) { pages, entryNodes, damagedEntryEvent, passwordPromptEvent ->
            initialState.copy(
                pages = pages,
                entryNodes = entryNodes,
                damagedEntryEvent = damagedEntryEvent,
                passwordPromptEvent = passwordPromptEvent,
            )
        }.catch { e ->
            Timber.e(e, "Failed to build the preview state")
        }.asUiStateFlow(viewModelScope, initialState)
    }

    /**
     * Entries already explained, so swiping back to one does not bring the dialog up again.
     */
    private val explainedDamage = mutableSetOf<String>()

    /**
     * Entries that failed because of the password. Only such an entry proves that a password is
     * correct, because an entry without encryption extracts with any password.
     */
    private val passwordProtectedEntries = mutableSetOf<String>()

    private var settledEntryPath: String? = null

    /**
     * True after the user dismissed the password prompt, so that the prompt does not come back on
     * every swipe. Retrying a page or entering a password clears it.
     */
    private var isPasswordPromptDeclined = false

    private val jobs = mutableMapOf<String, Job>()

    /**
     * The password that extractions use, held for the session only and never written anywhere.
     * It starts as a copy of the password that another screen of this archive holds, so that the
     * user does not enter the same password twice.
     */
    private var sessionPassword: CharArray? = zipArchivePasswords[args.archivePath]?.copyOf()

    /**
     * The password that this screen holds in [zipArchivePasswords] for the actions on its pages.
     * It is held only after an entry accepted it, because otherwise a mistyped password makes the
     * actions on the archive fail. The copy of a password held by another screen is a separate
     * instance, so that each screen releases only its own.
     */
    private var heldPassword: CharArray? =
        sessionPassword?.also { zipArchivePasswords.hold(args.archivePath, it) }

    fun onPageSettled(entryPath: String) {
        settledEntryPath = entryPath
        explainIfDamaged(entryPath)
        askForPasswordIfNeeded(entryPath)
        val window = windowAround(entryPath)

        jobs.keys.filterNot { it in window }.toList().forEach { path ->
            jobs.remove(path)?.cancel()
        }
        pages.update { current -> current.filterKeys { it in window } }

        // A cloud archive reads one range at a time, so the page on screen goes first.
        (listOf(entryPath) + window.filter { it != entryPath }).forEach(::resolve)
    }

    fun onPasswordEntered(password: CharArray) {
        sessionPassword = password
        isPasswordPromptDeclined = false
        passwordPrompt.value = consumed
        // A page still extracting was started with the old password. A cloud archive reads one
        // range at a time, so that page checks the old password only when its turn comes and fails.
        pages.value
            .filterValues { it.isUnresolved }
            .keys
            .forEach(::restart)
    }

    fun onPasswordPromptDismissed() {
        isPasswordPromptDeclined = true
        passwordPrompt.value = consumed
    }

    fun onDamagedEntryEventConsumed() {
        damagedEntryEventChannel.trySend(consumed())
    }

    /**
     * The entry came out of the archive intact, but its bytes are not something the viewer can
     * draw: to the user that is as damaged as an entry that fails to extract.
     */
    fun onPageDecodeFailed(entryPath: String) {
        if (pages.value[entryPath] !is ZipPreviewPageState.Ready) return
        val damaged = ZipPreviewPageState.Failed(
            ZipArchiveException.EntryExtractionFailed(entryPath)
        )
        pages.update { it + (entryPath to damaged) }
        explainIfDamaged(entryPath)
    }

    /**
     * Resolves one page again, leaving every other page as it is. A page that stopped on the
     * password asks for it again instead, because extracting again without a new password fails
     * the same way.
     */
    fun retry(entryPath: String) {
        if (pages.value[entryPath]?.needsPassword == true) {
            isPasswordPromptDeclined = false
            passwordPrompt.value = triggered
            return
        }
        restart(entryPath)
    }

    override fun onCleared() {
        heldPassword?.let { zipArchivePasswords.release(args.archivePath, it) }
        zipEntryPreviewSiblings.remove(args.archivePath, args.entryPath)
        super.onCleared()
    }

    private fun entryNodes(): Flow<Map<String, ZipEntryTypedFileNode>> = flow {
        emit(emptyMap())
        val index = getZipArchiveIndexUseCase(args.archivePath)
        emit(
            entryPaths.mapNotNull { path ->
                val node = index.entries[path]
                    ?.let { zipEntryNodeMapper(it, index) } as? ZipEntryTypedFileNode
                node?.let { path to it }
            }.toMap()
        )
    }.catch { Timber.e(it, "Could not describe the entries of the preview") }

    private fun restart(entryPath: String) {
        jobs.remove(entryPath)?.cancel()
        pages.update { it - entryPath }
        resolve(entryPath)
    }

    private fun resolve(entryPath: String) {
        val current = pages.value[entryPath]
        if (current is ZipPreviewPageState.Ready) return
        // Reading a damaged entry again only gives the same bad bytes. An entry that stopped on
        // the password fails the same way without a new password, so only onPasswordEntered and
        // retry start it again.
        if (current is ZipPreviewPageState.Failed && (current.isDamaged || current.needsPassword)) {
            return
        }
        if (jobs.containsKey(entryPath)) return

        val password = sessionPassword
        pages.update { it + (entryPath to ZipPreviewPageState.Pending) }
        val job = viewModelScope.launch {
            extractZipEntryUseCase(args.archivePath, entryPath, password)
                .collect { state ->
                    val page = state.toPageState()
                    pages.update { it + (entryPath to page) }
                    if (page.needsPassword) passwordProtectedEntries += entryPath
                    if (page is ZipPreviewPageState.Ready && password != null &&
                        entryPath in passwordProtectedEntries
                    ) {
                        onPasswordAccepted(password)
                    }
                    askForPasswordIfNeeded(entryPath)
                    explainIfDamaged(entryPath)
                }
        }
        jobs[entryPath] = job
        // A cancelled job can complete after a new job for the same page took its place.
        job.invokeOnCompletion { jobs.remove(entryPath, job) }
    }

    private fun onPasswordAccepted(password: CharArray) {
        if (heldPassword === password) return
        heldPassword?.let { zipArchivePasswords.release(args.archivePath, it) }
        zipArchivePasswords.hold(args.archivePath, password)
        heldPassword = password
    }

    /**
     * A neighbour that needs the password fails in the background, and a prompt for it would
     * interrupt the page on screen. The prompt therefore comes when the user reaches that page.
     */
    private fun askForPasswordIfNeeded(entryPath: String) {
        if (entryPath != settledEntryPath || isPasswordPromptDeclined) return
        if (pages.value[entryPath]?.needsPassword == true) {
            passwordPrompt.value = triggered
        }
    }

    /**
     * A neighbour that fails in the background is explained once the user reaches it, not while
     * another page is on screen.
     */
    private fun explainIfDamaged(entryPath: String) {
        if (entryPath != settledEntryPath) return
        val page = pages.value[entryPath] as? ZipPreviewPageState.Failed ?: return
        if (page.isDamaged && explainedDamage.add(entryPath)) {
            damagedEntryEventChannel.trySend(triggered(entryPath.substringAfterLast('/')))
        }
    }

    /**
     * The settled page plus the neighbours a back-and-forth swipe reaches immediately.
     */
    private fun windowAround(entryPath: String): Set<String> {
        val index = entryPaths.indexOf(entryPath)
        if (index == -1) return setOf(entryPath)
        val first = (index - PREFETCH_RADIUS).coerceAtLeast(0)
        val last = (index + PREFETCH_RADIUS).coerceAtMost(entryPaths.lastIndex)
        return entryPaths.subList(first, last + 1).toSet()
    }

    private suspend fun ZipExtractionState.toPageState(): ZipPreviewPageState = when (this) {
        is ZipExtractionState.InProgress -> ZipPreviewPageState.Extracting(fraction)
        is ZipExtractionState.Completed -> ZipPreviewPageState.Ready(
            localPath = absolutePath,
            sizeInBytes = withContext(ioDispatcher) { File(absolutePath).length() },
        )

        is ZipExtractionState.Failed -> ZipPreviewPageState.Failed(cause)
    }

    private val ZipPreviewPageState.needsPassword: Boolean
        get() = this is ZipPreviewPageState.Failed && cause.isAboutThePassword

    private val ZipPreviewPageState.isUnresolved: Boolean
        get() = this == ZipPreviewPageState.Pending ||
                this is ZipPreviewPageState.Extracting ||
                needsPassword

    private val ZipArchiveException.isAboutThePassword: Boolean
        get() = this == ZipArchiveException.PasswordRequired ||
                this == ZipArchiveException.WrongPassword

    private companion object {
        const val PREFETCH_RADIUS = 1
    }
}
