package mega.privacy.android.feature.zipbrowser.presentation.browser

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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchPasswordRequest
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.file.GetDocumentEntityUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.GetOrCreateDownloadLocationUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.ShouldAskDownloadDestinationUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.domain.usecase.zipbrowser.ClearUnusedZipStagingFoldersUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntriesForUploadUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.usecase.zipbrowser.SaveZipEntriesToFolderUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ValidateZipPasswordUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.model.ZipBatchAction
import mega.privacy.android.feature.zipbrowser.model.ZipBatchProgress
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserAction
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserListState
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserUiState
import mega.privacy.android.feature.zipbrowser.model.ZipEntryOpenState
import mega.privacy.android.feature.zipbrowser.model.ZipExtractAllInfo
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllCoordinator
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllScheduler
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.feature.zipbrowser.presentation.preview.ZipEntryPreviewSiblings
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import timber.log.Timber
import java.io.File

/**
 * Shows one folder of a local archive. The whole archive is described once from its central
 * directory and every folder below is served from that, so browsing never decompresses anything.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ZipBrowserViewModel.Factory::class)
internal class ZipBrowserViewModel @AssistedInject constructor(
    private val getZipArchiveIndexUseCase: GetZipArchiveIndexUseCase,
    private val zipEntryNodeMapper: ZipEntryNodeMapper,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val monitorViewType: MonitorViewType,
    private val setViewType: SetViewType,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase,
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase,
    private val monitorFolderViewTypeUseCase: MonitorFolderViewTypeUseCase,
    private val setFolderViewTypeUseCase: SetFolderViewTypeUseCase,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val extractZipEntriesForUploadUseCase: ExtractZipEntriesForUploadUseCase,
    private val extractZipEntryToFileUseCase: ExtractZipEntryToFileUseCase,
    private val saveZipEntriesToFolderUseCase: SaveZipEntriesToFolderUseCase,
    private val shouldAskDownloadDestinationUseCase: ShouldAskDownloadDestinationUseCase,
    private val getOrCreateDownloadLocationUseCase: GetOrCreateDownloadLocationUseCase,
    private val getDocumentEntityUseCase: GetDocumentEntityUseCase,
    private val validateZipPasswordUseCase: ValidateZipPasswordUseCase,
    private val zipExtractAllScheduler: ZipExtractAllScheduler,
    private val zipExtractAllCoordinator: ZipExtractAllCoordinator,
    private val clearUnusedZipStagingFoldersUseCase: ClearUnusedZipStagingFoldersUseCase,
    private val zipArchivePasswords: ZipArchivePasswords,
    private val zipEntryPreviewSiblings: ZipEntryPreviewSiblings,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    @Assisted private val args: Args,
) : ViewModel() {

    /**
     * @property entryPath the folder to open at, null for the archive root
     * @property archiveName the name to show at the root, defaults to the file name
     */
    data class Args(
        val archivePath: String,
        val entryPath: String? = null,
        val archiveName: String? = null,
    )

    @AssistedFactory
    interface Factory {
        fun create(args: Args): ZipBrowserViewModel
    }

    private val title: String = args.entryPath?.substringAfterLast('/')
        ?: args.archiveName
        ?: File(args.archivePath).name

    private val loadRequests = MutableStateFlow(0)

    private val batchInProgress = MutableStateFlow<ZipBatchProgress?>(null)

    private val extractingEntry = MutableStateFlow<ZipEntryOpenState.Extracting?>(null)

    private val batchFinishedEventChannel =
        Channel<StateEventWithContent<ZipBatchProgress>>(Channel.BUFFERED)

    private val entryOpenEventChannel =
        Channel<StateEventWithContent<ZipEntryOpenState>>(Channel.BUFFERED)

    private val folderPickerEventChannel = Channel<StateEvent>(Channel.BUFFERED)

    /**
     * The prompt is kept in a [MutableStateFlow], not sent as a one-time event, so that the screen
     * shows it again when it comes back from the background after `uiState` stopped collecting its
     * upstream flows. The prompt closes only when the user answers it or when the batch that asked
     * for the password ends.
     */
    private val passwordPrompt = MutableStateFlow<StateEventWithContent<Boolean>>(consumed())

    private val entryOptionsEventChannel =
        Channel<StateEventWithContent<TypedNode>>(Channel.BUFFERED)
    private val extractAllSheetEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private val extractAllStartedEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private val extractAllAlreadyRunningEventChannel = Channel<StateEvent>(Channel.BUFFERED)

    val uiState: StateFlow<ZipBrowserUiState> by lazy(LazyThreadSafetyMode.NONE) {
        // The folders of the uploads from a zip file that ended are deleted when the screen first
        // reads its state. The root level is enough, because every folder level opens below it.
        if (args.entryPath == null) clearUnusedStagingFolders()
        val initialState = ZipBrowserUiState(listState = ZipBrowserListState.Loading(title))
        combine(
            listState(),
            combine(batchInProgress, extractingEntry, ::Pair),
            combine(
                batchFinishedEventChannel.receiveAsFlow().onStart { emit(consumed()) },
                entryOpenEventChannel.receiveAsFlow().onStart { emit(consumed()) },
                folderPickerEventChannel.receiveAsFlow().onStart { emit(consumed) },
                ::Triple,
            ),
            combine(
                passwordPrompt,
                entryOptionsEventChannel.receiveAsFlow().onStart { emit(consumed()) },
                ::Pair,
            ),
            combine(
                combine(
                    extractAllSheetEventChannel.receiveAsFlow().onStart { emit(consumed) },
                    extractAllStartedEventChannel.receiveAsFlow().onStart { emit(consumed) },
                    extractAllAlreadyRunningEventChannel.receiveAsFlow().onStart { emit(consumed) },
                    ::Triple,
                ),
                zipExtractAllCoordinator.result,
                ::Pair,
            ),
        ) { listState,
            (batch, extracting),
            (batchFinishedEvent, entryOpenEvent, folderPickerEvent),
            (passwordPromptEvent, entryOptionsEvent),
            (extractAllEvents, extractAllResult) ->
            val (extractAllSheetEvent, extractAllStartedEvent, extractAllAlreadyRunningEvent) =
                extractAllEvents
            ZipBrowserUiState(
                listState = listState,
                batchInProgress = batch,
                batchFinishedEvent = batchFinishedEvent,
                extractingEntry = extracting,
                entryOpenEvent = entryOpenEvent,
                folderPickerEvent = folderPickerEvent,
                passwordPromptEvent = passwordPromptEvent,
                entryOptionsEvent = entryOptionsEvent,
                extractAllSheetEvent = extractAllSheetEvent,
                extractAllStartedEvent = extractAllStartedEvent,
                extractAllAlreadyRunningEvent = extractAllAlreadyRunningEvent,
                extractAllResult = extractAllResult,
            )
        }.catch { e ->
            Timber.e(e, "Failed to build the archive browser state")
        }.asUiStateFlow(viewModelScope, initialState)
    }

    private fun clearUnusedStagingFolders() {
        viewModelScope.launch {
            runCatching { clearUnusedZipStagingFoldersUseCase(checksQueuedUploads = true) }
                .rethrowCancellation()
                .onFailure { Timber.e(it, "Could not clear the unused zip staging folders") }
        }
    }

    private var batchJob: Job? = null

    private var entryToOpenJob: Job? = null

    private var entryOptionsJob: Job? = null

    private var index: ZipArchiveIndex? = null
    private var sortOrder = SortOrder.ORDER_DEFAULT_ASC
    private var viewType = ViewType.LIST

    /**
     * The selection that waits for the user to pick a device folder to save it into.
     */
    private var pendingSaveEntryPaths: List<String>? = null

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

    /**
     * The answer that a running batch waits for while the password prompt is open.
     */
    private var pendingBatchPassword: CompletableDeferred<CharArray?>? = null

    /**
     * The last password that the user gave to the running batch, and the entry it was given for.
     * The batch asks again when the password does not work, so the password is correct when that
     * entry is not among the failures at the end.
     */
    private var batchPasswordAnswer: Pair<String, CharArray>? = null

    private val batchPasswordRequest = ZipBatchPasswordRequest { entryPath, cause ->
        val answer = CompletableDeferred<CharArray?>()
        pendingBatchPassword = answer
        passwordPrompt.value = triggered(cause == ZipArchiveException.WrongPassword)
        try {
            answer.await().also { password ->
                batchPasswordAnswer = password?.let { entryPath to it }
            }
        } catch (cancellation: CancellationException) {
            if (pendingBatchPassword === answer) {
                pendingBatchPassword = null
                passwordPrompt.value = consumed()
            }
            throw cancellation
        }
    }

    /**
     * Takes a selection out of the archive to upload to the user's MEGA account. A selected folder
     * stands for every file below it.
     *
     * The files must exist locally before they can be uploaded, so they are extracted first. The
     * screen then gives the roots of the finished batch to the file explorer, which asks for the
     * destination folder and uploads them.
     */
    fun uploadSelection(entryPaths: List<String>) {
        runBatch(ZipBatchAction.UploadToMega) {
            extractZipEntriesForUploadUseCase(
                archivePath = args.archivePath,
                entryPaths = entryPaths,
                password = sessionPassword,
                passwordRequest = batchPasswordRequest,
            )
        }
    }

    /**
     * Copies a selection into a folder on the device.
     *
     * The archive is already a local file, so this is a copy rather than a download: where it goes
     * still follows the app's download location setting, and when that says to ask, the screen is
     * asked to put up a folder picker first.
     */
    fun saveSelection(entryPaths: List<String>) {
        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            // `shouldAskDownloadDestinationUseCase` throws when the download location is the
            // default file path, because a persistable URI permission cannot be taken on a file
            // path. The download flow then uses the default download location, so the selection
            // is saved there too.
            val shouldAsk = runCatching { shouldAskDownloadDestinationUseCase() }
                .rethrowCancellation()
                .onFailure { Timber.e(it, "Could not read the download destination setting") }
                .getOrDefault(false)
            val destination = if (shouldAsk) {
                null
            } else {
                runCatching { getOrCreateDownloadLocationUseCase() }
                    .rethrowCancellation()
                    .onFailure { Timber.e(it, "Could not resolve the download location") }
                    .getOrNull()
            }
            if (destination == null) {
                pendingSaveEntryPaths = entryPaths
                folderPickerEventChannel.send(triggered)
            } else {
                save(entryPaths, destination)
            }
        }
    }

    /**
     * Marks the folder picker request as done when the picker opens, so that a recreated screen
     * does not open the picker again while it is still on screen.
     */
    fun onFolderPickerLaunched() {
        folderPickerEventChannel.trySend(consumed)
    }

    fun onDestinationPicked(destination: String) {
        val entryPaths = pendingSaveEntryPaths ?: return
        pendingSaveEntryPaths = null
        folderPickerEventChannel.trySend(consumed)
        batchJob?.cancel()
        batchJob = viewModelScope.launch { save(entryPaths, destination) }
    }

    fun onDestinationPickerDismissed() {
        pendingSaveEntryPaths = null
        folderPickerEventChannel.trySend(consumed)
    }

    private suspend fun save(entryPaths: List<String>, destination: String) {
        val action = ZipBatchAction.SaveToDevice(folderName(destination))
        collectBatch(action) {
            saveZipEntriesToFolderUseCase(
                archivePath = args.archivePath,
                entryPaths = entryPaths,
                destination = UriPath(destination),
                password = sessionPassword,
                passwordRequest = batchPasswordRequest,
            )
        }
    }

    /**
     * The message that reports a save names the folder, so the user knows where to look. A folder
     * the user picked is a document tree whose name only its provider knows, while a plain path
     * ends with the name.
     */
    private suspend fun folderName(destination: String): String =
        runCatching { getDocumentEntityUseCase(UriPath(destination))?.name }
            .rethrowCancellation()
            .onFailure { Timber.w(it, "Could not read the name of the destination folder") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: destination.trimEnd('/').substringAfterLast('/')

    private fun runBatch(action: ZipBatchAction, batch: () -> Flow<ZipBatchExtractionState>) {
        batchJob?.cancel()
        batchJob = viewModelScope.launch { collectBatch(action, batch) }
    }

    private suspend fun collectBatch(
        action: ZipBatchAction,
        batch: () -> Flow<ZipBatchExtractionState>,
    ) {
        batchPasswordAnswer = null
        batch()
            .catch { throwable ->
                Timber.e(throwable, "Could not take the selection out of the archive")
                emit(
                    ZipBatchExtractionState.Failed(
                        throwable as? ZipArchiveException ?: ZipArchiveException.Corrupted(throwable)
                    )
                )
            }
            .collect { state -> publishBatch(action, state) }
    }

    private suspend fun publishBatch(action: ZipBatchAction, state: ZipBatchExtractionState) {
        when (state) {
            is ZipBatchExtractionState.InProgress ->
                batchInProgress.value = ZipBatchProgress(action, state)

            is ZipBatchExtractionState.Finished -> {
                batchPasswordAnswer?.let { (entryPath, password) ->
                    if (entryPath !in state.failures) onPasswordAccepted(password)
                }
                batchPasswordAnswer = null
                batchInProgress.value = null
                batchFinishedEventChannel.send(triggered(ZipBatchProgress(action, state)))
            }

            is ZipBatchExtractionState.Failed -> {
                batchInProgress.value = null
                batchFinishedEventChannel.send(triggered(ZipBatchProgress(action, state)))
            }
        }
    }

    /**
     * Opens the Extract all options, or tells the user that the archive is already being extracted,
     * because a second extraction of the same archive is not started.
     */
    fun onExtractAllClicked() {
        viewModelScope.launch {
            val isExtracting = runCatching {
                zipExtractAllScheduler.monitorIsExtracting(args.archivePath).first()
            }.rethrowCancellation()
                .onFailure { Timber.w(it, "Could not check whether the archive is being extracted") }
                .getOrDefault(false)
            if (isExtracting) {
                extractAllAlreadyRunningEventChannel.send(triggered)
            } else {
                extractAllSheetEventChannel.send(triggered)
            }
        }
    }

    fun onExtractAllSheetEventConsumed() {
        extractAllSheetEventChannel.trySend(consumed)
    }

    fun onExtractAllAlreadyRunningEventConsumed() {
        extractAllAlreadyRunningEventChannel.trySend(consumed)
    }

    fun extractAllToDevice(destinationUri: String) {
        extractAll(ZipExtractAllDestination.Device(destinationUri))
    }

    fun extractAllToCloudDrive(folderId: NodeId) {
        extractAll(ZipExtractAllDestination.CloudDrive(folderId))
    }

    /**
     * Enqueues the extraction of the whole archive in the background, so that the user can leave
     * the browser while it runs.
     *
     * For an encrypted archive, the password is checked first. Otherwise every encrypted file fails
     * without the password, and the user sees the failure only when the extraction ends.
     */
    private fun extractAll(destination: ZipExtractAllDestination) {
        viewModelScope.launch {
            val password = sessionPassword
            if (index?.isEncrypted == true) {
                val isValid = if (password == null) {
                    false
                } else {
                    // A check that fails, for example because part of a cloud zip file cannot be
                    // read, does not prove the password. Starting anyway would fail every
                    // encrypted file in the background, so the failure is reported instead.
                    runCatching { validateZipPasswordUseCase(args.archivePath, password) }
                        .rethrowCancellation()
                        .getOrElse { throwable ->
                            Timber.e(throwable, "Could not check the archive password")
                            val cause = throwable as? ZipArchiveException
                                ?: ZipArchiveException.Corrupted(throwable)
                            entryOpenEventChannel.send(triggered(ZipEntryOpenState.Failed(cause)))
                            return@launch
                        }
                }
                if (!isValid) {
                    askForPassword(
                        if (password == null) {
                            ZipArchiveException.PasswordRequired
                        } else {
                            ZipArchiveException.WrongPassword
                        }
                    ) { extractAll(destination) }
                    return@launch
                }
                password?.let { onPasswordAccepted(it) }
            }
            runCatching {
                zipExtractAllScheduler.enqueue(
                    ZipExtractAllRequest(
                        archivePath = args.archivePath,
                        archiveName = args.archiveName ?: File(args.archivePath).name,
                        destination = destination,
                    ),
                    password,
                )
            }.rethrowCancellation()
                .onSuccess { isStarted ->
                    if (isStarted) {
                        extractAllStartedEventChannel.send(triggered)
                    } else {
                        extractAllAlreadyRunningEventChannel.send(triggered)
                    }
                }
                .onFailure { Timber.e(it, "Could not start extracting the archive") }
        }
    }

    fun onExtractAllStartedEventConsumed() {
        extractAllStartedEventChannel.trySend(consumed)
    }

    fun onExtractAllResultHandled(result: ZipExtractAllResult) {
        zipExtractAllCoordinator.onResultShown(result)
    }

    /**
     * Tells [ZipExtractAllCoordinator] that a browser is on screen, so that the result of an
     * Extract all shows in the browser and not as a notification.
     */
    fun onScreenShown() {
        zipExtractAllCoordinator.onBrowserShown()
    }

    fun onScreenHidden() {
        zipExtractAllCoordinator.onBrowserHidden()
    }

    fun onBatchFinishedEventConsumed() {
        batchFinishedEventChannel.trySend(consumed())
    }

    fun cancelExtraction() {
        batchJob?.cancel()
        batchJob = null
        batchInProgress.value = null
    }

    /**
     * Takes an entry out to disk so a viewer can read it.
     *
     * Everything but an image goes through here: an image is paged inside the browser, while a
     * text file, a document, a media file or an archive inside the archive is opened by something
     * that reads a file.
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
                        askForPassword(cause) { openEntry(file) }
                    } else {
                        Timber.e(throwable, "Could not take an entry out of the archive")
                        entryOpenEventChannel.send(
                            triggered(ZipEntryOpenState.Failed(cause, file.name))
                        )
                    }
                }
        }
    }

    /**
     * An entry whose name none of the supported charsets could decode is shown with replacement
     * characters, and what it would be saved as is anyone's guess, so it is refused on tap.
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
     * Opens the options of [node]. For an encrypted file, asks for the archive password first if
     * no screen of this archive holds a validated password, because every action in the options
     * reads the file content and the options sheet cannot ask for a password.
     */
    fun onEntryMenuClicked(node: TypedNode) {
        entryOptionsJob?.cancel()
        val isLocked = node is ZipEntryTypedFileNode &&
                index?.entries?.get(node.entryPath)?.isEncrypted == true
        if (!isLocked || zipArchivePasswords[args.archivePath] != null) {
            entryOptionsEventChannel.trySend(triggered(node))
            return
        }
        pendingAfterPassword = { openOptionsWithPassword(node) }
        passwordPrompt.value = triggered(false)
    }

    private fun openOptionsWithPassword(node: TypedNode) {
        val password = sessionPassword ?: return
        entryOptionsJob?.cancel()
        entryOptionsJob = viewModelScope.launch {
            // `validateZipPasswordUseCase` reads an encrypted entry, which can take a long time
            // for a large entry or a cloud zip file, so the screen shows the same progress as
            // when an entry opens.
            extractingEntry.value = ZipEntryOpenState.Extracting(node.name)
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
                entryOptionsEventChannel.send(triggered(node))
            } else {
                askForPassword(ZipArchiveException.WrongPassword) { openOptionsWithPassword(node) }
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
        pendingBatchPassword?.let { answer ->
            pendingBatchPassword = null
            answer.complete(password)
        }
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
        pendingBatchPassword?.let { answer ->
            pendingBatchPassword = null
            answer.complete(null)
        }
    }

    /**
     * An archive only needs a password to read an entry's content, never to list it, so the prompt
     * belongs to the tap that hit a locked entry rather than to opening the archive.
     */
    private suspend fun askForPassword(cause: ZipArchiveException, retry: () -> Unit) {
        pendingAfterPassword = retry
        passwordPrompt.value = triggered(cause == ZipArchiveException.WrongPassword)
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

    fun processAction(action: ZipBrowserAction) {
        when (action) {
            is ZipBrowserAction.ChangeViewType -> viewModelScope.launch {
                runCatching {
                    setFolderViewTypeUseCase(
                        folderKey = FOLDER_PREFERENCE_KEY,
                        viewType = action.viewType,
                        currentSortOrder = sortOrder,
                        orElse = { setViewType(it) },
                    )
                }.onFailure { Timber.e(it, "Could not store the view type of the archive browser") }
            }

            is ZipBrowserAction.SortChanged -> viewModelScope.launch {
                runCatching {
                    setFolderSortOrderUseCase(
                        folderKey = FOLDER_PREFERENCE_KEY,
                        sortOrder = nodeSortConfigurationUiMapper(action.configuration),
                        currentViewType = viewType,
                        orElse = { setCloudSortOrderUseCase(it) },
                    )
                }.onFailure { Timber.e(it, "Could not store the sort order of the archive browser") }
            }

            ZipBrowserAction.Retry -> loadRequests.update { it + 1 }
        }
    }

    /**
     * Stores the entries that the preview [key] of [file] pages through. The caller must call it
     * before it navigates to [key].
     */
    fun putPreviewSiblings(key: ZipEntryPreviewNavKey, file: ZipEntryTypedFileNode) {
        zipEntryPreviewSiblings.put(key, siblingPathsOf(file))
    }

    /**
     * The entries the preview can page through: the files of the current folder that open in the
     * same kind of viewer, in the order the listing shows them. The pager shows every kind of
     * image, so a GIF or an SVG file is a sibling of a JPEG file.
     */
    fun siblingPathsOf(file: ZipEntryTypedFileNode): List<String> =
        (uiState.value.listState as? ZipBrowserListState.Data)
            ?.items
            ?.map { it.node }
            ?.filterIsInstance<ZipEntryTypedFileNode>()
            ?.filter { it.opensInTheSameViewerAs(file) }
            ?.map { it.entryPath }
            .orEmpty()

    private fun ZipEntryTypedFileNode.opensInTheSameViewerAs(file: ZipEntryTypedFileNode) =
        if (file.type is ImageFileTypeInfo) {
            type is ImageFileTypeInfo && !isNestedArchive
        } else {
            type::class == file.type::class
        }

    private fun listState(): Flow<ZipBrowserListState> =
        combine(archiveIndex(), displayPreferences()) { indexResult, preferences ->
            val (currentViewType, currentOrder) = preferences
            when {
                indexResult == null -> ZipBrowserListState.Loading(title)
                indexResult.isFailure -> indexResult.exceptionOrNull().toErrorState()
                // `buildData` visits every entry of the archive, which is slow for a large archive.
                // Only `buildData` runs on `defaultDispatcher`, because `archiveIndex()` and
                // `displayPreferences()` write `index`, `viewType` and `sortOrder`, and the
                // `ZipBrowserAction` handlers read those fields on the main thread.
                else -> runCatching {
                    withContext(defaultDispatcher) {
                        buildData(indexResult.getOrThrow(), currentViewType, currentOrder)
                    }
                }
                    .rethrowCancellation()
                    .getOrElse { throwable ->
                        Timber.e(throwable, "Could not build the listing of the archive")
                        throwable.toErrorState()
                    }
            }
        }

    /**
     * Emits null while the index is read, then the result. [ZipBrowserAction.Retry] reads it again.
     */
    private fun archiveIndex(): Flow<Result<ZipArchiveIndex>?> = loadRequests.flatMapLatest {
        flow {
            emit(null)
            val result = runCatching { getZipArchiveIndexUseCase(args.archivePath) }
                .rethrowCancellation()
                .onSuccess { index = it }
                .onFailure { Timber.e(it, "Could not read the archive") }
            emit(result)
        }
    }

    /**
     * Sort and view type are stored the way the rest of the app stores them, under one key for the
     * whole archive browser: every folder of an archive then shows what the user last chose instead
     * of starting over at each level, and the account's own choice between a per-folder and a
     * single setting is still the one that decides. If the preferences cannot be read, the listing
     * uses the last values that it read, so that the archive can still be browsed.
     */
    private fun displayPreferences(): Flow<Pair<ViewType, SortOrder>> = combine(
        monitorFolderViewTypeUseCase(FOLDER_PREFERENCE_KEY, orElse = monitorViewType()),
        monitorFolderSortOrderUseCase(
            folderKey = FOLDER_PREFERENCE_KEY,
            orElse = monitorSortCloudOrderUseCase().filterNotNull(),
        ),
        ::Pair,
    ).onEach { (currentViewType, currentOrder) ->
        viewType = currentViewType
        sortOrder = currentOrder
    }.catch { throwable ->
        Timber.e(throwable, "Could not read the view type and sort order of the archive browser")
        emit(viewType to sortOrder)
    }

    private suspend fun buildData(
        current: ZipArchiveIndex,
        currentViewType: ViewType,
        currentOrder: SortOrder,
    ): ZipBrowserListState.Data {
        val sortConfiguration = nodeSortConfigurationUiMapper(currentOrder).supportedByArchive()
        val nodes = current.childrenOf(args.entryPath)
            .map { zipEntryNodeMapper(it, current) }
            .sortedWith(comparator(sortConfiguration))
        return ZipBrowserListState.Data(
            title = title,
            archivePath = args.archivePath,
            currentEntryPath = args.entryPath,
            items = nodeViewItemMapper(
                nodeList = nodes,
                nodeSourceType = NodeSourceType.ZIP_BROWSER,
                highlightedNodeId = null,
                isHiddenNodesEnabled = false,
                highlightedNames = null,
                isContactVerificationOn = false,
            ),
            currentViewType = currentViewType,
            sortConfiguration = sortConfiguration,
            isEncrypted = current.isEncrypted,
            extractAll = current.extractAllInfo(),
        )
    }

    private fun Throwable?.toErrorState() = ZipBrowserListState.Error(
        title = title,
        cause = this as? ZipArchiveException ?: ZipArchiveException.Corrupted(this),
        archiveName = args.archiveName ?: File(args.archivePath).name,
    )

    /**
     * Folders come before files whatever the sort is, which is what the rest of the app does and
     * what the archive's own entry order does not give.
     */
    private fun comparator(sortConfiguration: NodeSortConfiguration): Comparator<TypedNode> {
        val byField: Comparator<TypedNode> = when (sortConfiguration.sortOption) {
            NodeSortOption.Size -> compareBy { it.sizeOrZero }
            NodeSortOption.Modified -> compareBy { it.modificationTimeOrZero }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val directed = if (sortConfiguration.sortDirection == SortDirection.Descending) {
            byField.reversed()
        } else {
            byField
        }
        return compareByDescending<TypedNode> { it is TypedFolderNode }.then(directed)
    }

    /**
     * The sort is shared with the Cloud Drive, which offers orders an archive has no data for. Those
     * fall back to the nearest one the archive does support, so the header never names an order
     * the sort sheet does not offer.
     */
    private fun NodeSortConfiguration.supportedByArchive(): NodeSortConfiguration =
        when (sortOption) {
            NodeSortOption.Name, NodeSortOption.Size, NodeSortOption.Modified -> this
            NodeSortOption.Created -> copy(sortOption = NodeSortOption.Modified)
            else -> copy(sortOption = NodeSortOption.Name)
        }

    private fun ZipArchiveIndex.extractAllInfo(): ZipExtractAllInfo? {
        if (args.entryPath != null) return null
        val files = entries.values.filter { !it.isDirectory }
        if (files.isEmpty()) return null
        return ZipExtractAllInfo(
            archiveName = args.archiveName ?: File(args.archivePath).name,
            fileCount = files.size,
            totalBytes = files.sumOf { it.size },
        )
    }

    private val TypedNode.sizeOrZero: Long
        get() = (this as? TypedFileNode)?.size ?: 0L

    private val TypedNode.modificationTimeOrZero: Long
        get() = (this as? TypedFileNode)?.modificationTime ?: 0L

    private val ZipArchiveException.isAboutThePassword: Boolean
        get() = this == ZipArchiveException.PasswordRequired ||
                this == ZipArchiveException.WrongPassword

    /**
     * A cancelled job must stop, so that it does not publish a failure or a request after the job
     * that replaced it started.
     */
    private fun <T> Result<T>.rethrowCancellation(): Result<T> =
        onFailure { if (it is CancellationException) throw it }

    private companion object {
        /**
         * One key for the whole archive browser rather than one per folder: an archive is opened,
         * looked through and left, so carrying the choice down into it is what a user expects.
         */
        const val FOLDER_PREFERENCE_KEY = "zip_browser"
    }
}
