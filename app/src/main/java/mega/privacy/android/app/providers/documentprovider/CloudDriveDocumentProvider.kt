package mega.privacy.android.app.providers.documentprovider

import android.app.AuthenticationRequiredException
import android.app.PendingIntent
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.HandlerThread
import android.os.OperationCanceledException
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.BuildConfig
import mega.privacy.android.app.R
import mega.privacy.android.app.appstate.MegaActivityInternalLauncher
import mega.privacy.android.app.providers.documentprovider.CloudDriveDocumentDataProvider.Companion.CLOUD_DRIVE_ROOT_ID
import mega.privacy.android.app.providers.documentprovider.model.ChildrenSlot
import mega.privacy.android.app.providers.documentprovider.model.CloudDriveDocumentRow
import mega.privacy.android.app.providers.documentprovider.model.CloudDriveRootState
import mega.privacy.android.app.providers.documentprovider.model.CloudDriveSessionState
import mega.privacy.android.app.providers.documentprovider.model.DocumentSlot
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.CloudDriveDocumentProviderFileOpenedEvent
import mega.privacy.mobile.analytics.event.CloudDriveDocumentProviderFolderOpenedEvent
import timber.log.Timber
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.time.Duration.Companion.seconds

/**
 * Document provider that exposes the user's MEGA Cloud Drive via the Storage Access Framework.
 * Data and use cases are delegated to [CloudDriveDocumentDataProvider], which is injected via the dependency container.
 */
class CloudDriveDocumentProvider : DocumentsProvider() {

    companion object {

        private val DEFAULT_ROOT_PROJECTION: Array<String> = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_MIME_TYPES,
            Root.COLUMN_FLAGS,
            Root.COLUMN_ICON,
            Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_AVAILABLE_BYTES
        )

        private val DEFAULT_DOCUMENT_PROJECTION: Array<String> = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
            Document.COLUMN_SIZE
        )

        private const val LOGIN_PENDING_INTENT_REQUEST_CODE = 1001

        /**
         * Maximum wait for the session state and the load in [notifyWhenSessionResolved], so that
         * a session that does not resolve does not keep the job and the session upstream active.
         */
        private val SESSION_NOTIFY_TIMEOUT = 20.seconds

        /** Delay before notifying SAF so it has time to register its ContentObserver on the cursor's notification URI. */
        private const val NOTIFY_DELAY_MS = 200L

        /** Distinct Root.COLUMN_ROOT_ID returned while NotLoggedIn so SAF treats it as a separate root and forces the picker to back out of any cached navigation when session transitions. */
        private const val LOGGED_OUT_ROOT_ID = "mega_cloud_drive_root_loggedout"

        /** Prefix for the per-account Root.COLUMN_ROOT_ID. Suffixing with a hash of the account name makes account A and account B distinct roots in SAF's RootsCache, so the picker refreshes the row's summary on account switch instead of reusing the cached entry keyed by a constant root id. */
        private const val LOGGED_IN_ROOT_ID_PREFIX = "mega_cloud_drive_root_account_"

        /** Daemon dispatcher so open work is not on the viewer thread. */
        private val openDocumentDispatcher: CoroutineDispatcher =
            Executors.newCachedThreadPool { r ->
                Thread(r, "CloudDriveDocOpen").apply { isDaemon = true }
            }.asCoroutineDispatcher()

        /** Background handler used to deliver ParcelFileDescriptor close callbacks for write opens. */
        private val writeCloseHandler: Handler by lazy {
            HandlerThread("CloudDriveDocWriteClose").apply {
                isDaemon = true
                start()
            }.let { Handler(it.looper) }
        }
    }

    private val dependencyContainer: CloudDriveDocumentProviderEntryPoint by lazy {
        EntryPointAccessors.fromApplication(
            context!!.applicationContext,
            CloudDriveDocumentProviderEntryPoint::class.java
        )
    }

    private val dataProvider: CloudDriveDocumentDataProvider by lazy {
        dependencyContainer.cloudDriveDocumentDataProvider()
    }

    private val applicationScope: CoroutineScope by lazy {
        dependencyContainer.applicationScope()
    }

    private val authority = BuildConfig.CLOUD_DRIVE_DOCUMENT_PROVIDER_AUTHORITY

    private var rootNotifyJob: Job? = null
    private var documentNotifyJob: Job? = null
    private var childDocumentsNotifyJob: Job? = null
    private val sessionNotifyJobs = ConcurrentHashMap<Uri, Job>()

    private var lastFolderOpenParent: String? = null
    private var lastFileOpenDocumentId: String? = null

    /**
     * Content providers are installed before the application (and, in instrumented tests, before
     * the dependency graph) exists, so no dependency may be touched here. Connectivity monitoring
     * is started by `CloudDriveDocumentProviderInitialiser` at app create.
     */
    override fun onCreate(): Boolean {
        Timber.d("CloudDriveDocumentProvider onCreate called")
        return true
    }

    /**
     * Uses [CloudDriveDocumentDataProvider.rootState], not `sessionState`, because DocumentsUI and
     * the file pickers of other apps call this for every enabled provider. A `sessionState`
     * subscriber would start a background fast login although the user did not open MEGA.
     */
    override fun queryRoots(projection: Array<String>?): Cursor {
        val rootState = dataProvider.rootState.value
        val summary = when (rootState) {
            is CloudDriveRootState.LoggedIn -> rootState.accountName
            CloudDriveRootState.NotLoggedIn -> getLoginToMEGAString()
            CloudDriveRootState.Initialising -> getLoadingString()
        }
        val rootId = rootIdForState(rootState)
        val result =
            getMatrixCursor(resolveRootProjection(projection), withLoadingInfo = false).apply {
                addRootRow(rootId, summary)
            }

        setNotificationUriForRoot(result)
        listenForRootChanges()
        return result
    }

    private fun listenForRootChanges() {
        rootNotifyJob?.cancel()
        val before = dataProvider.rootState.value
        rootNotifyJob = applicationScope.launch {
            dataProvider.rootState.first { it != before }
            delay(NOTIFY_DELAY_MS)
            notifyRootChanged(CLOUD_DRIVE_ROOT_ID)
            notifyDocumentChanged(CLOUD_DRIVE_ROOT_ID)
        }
    }

    private fun rootIdForState(rootState: CloudDriveRootState): String = when (rootState) {
        CloudDriveRootState.NotLoggedIn -> LOGGED_OUT_ROOT_ID
        CloudDriveRootState.Initialising -> CLOUD_DRIVE_ROOT_ID
        is CloudDriveRootState.LoggedIn -> accountScopedRootId(rootState.accountName)
    }

    private fun accountScopedRootId(accountName: String): String =
        "$LOGGED_IN_ROOT_ID_PREFIX${accountName.hashCode().toUInt().toString(16)}"

    private fun MatrixCursor.addRootRow(rootId: String, summary: String) {
        newRow().apply {
            add(Root.COLUMN_ROOT_ID, rootId)
            add(
                Root.COLUMN_TITLE,
                getAppNameString()
            )
            add(Root.COLUMN_SUMMARY, summary)
            add(Root.COLUMN_DOCUMENT_ID, CLOUD_DRIVE_ROOT_ID)
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            add(Root.COLUMN_FLAGS, 0)
        }
    }

    override fun queryDocument(documentId: String?, projection: Array<String>?): Cursor {
        if (documentId.isNullOrEmpty()) {
            throw FileNotFoundException("Invalid document id: $documentId")
        }

        if (documentId == CLOUD_DRIVE_ROOT_ID) {
            return documentCursorForRootDocument(projection)
        }

        if (dataProvider.isPendingDocumentId(documentId)) {
            val pendingRow = dataProvider.getPendingDocumentRow(documentId)
                ?: throw FileNotFoundException("Pending document not found: $documentId")
            return documentCursor(row = pendingRow, projection = projection)
        }

        val result = documentQueryCursor(documentId, projection)
        setNotificationUriForDocument(documentId, result)
        if (result.isLoading) {
            listenForDocumentChanges(documentId)
        }
        return result
    }

    private fun documentQueryCursor(
        documentId: String,
        projection: Array<String>?,
    ): MatrixCursor {
        // Session-level cases first — they don't depend on the document slot.
        when (val session = dataProvider.sessionState.value) {
            CloudDriveSessionState.NotLoggedIn -> throwAuthenticationRequired()
            is CloudDriveSessionState.PasscodeLockEnabled ->
                return getErrorCursor(
                    resolveDocumentProjection(projection),
                    getPasscodeLockEnabledString(),
                )

            is CloudDriveSessionState.Offline ->
                return getErrorCursor(
                    resolveDocumentProjection(projection),
                    getOfflineString(),
                )

            is CloudDriveSessionState.RootNodeNotLoaded -> {
                dataProvider.refreshRootNode()
                return loadDocumentAsync(documentId, projection)
            }

            // The passcode lock state is not known yet, so cached rows must not be served.
            CloudDriveSessionState.Initialising -> {
                notifyWhenSessionResolved(DocumentsContract.buildDocumentUri(authority, documentId)) {
                    dataProvider.documentState.first { slot ->
                        slot is DocumentSlot.Loaded && slot.documentId == documentId ||
                                slot is DocumentSlot.NotFound && slot.documentId == documentId
                    }
                }
                return loadDocumentAsync(documentId, projection)
            }

            is CloudDriveSessionState.Ready -> Unit
        }

        return when (val slot = dataProvider.documentState.value) {
            is DocumentSlot.Loaded ->
                if (slot.documentId == documentId) {
                    documentCursor(row = slot.row, projection = projection)
                } else {
                    serveDocumentFromCacheOrLoad(documentId, projection)
                }

            is DocumentSlot.Loading -> serveDocumentFromCacheOrLoad(documentId, projection)

            is DocumentSlot.NotFound ->
                if (slot.documentId == documentId) {
                    throw FileNotFoundException("Node not found: $documentId")
                } else {
                    serveDocumentFromCacheOrLoad(documentId, projection)
                }

            DocumentSlot.Idle -> serveDocumentFromCacheOrLoad(documentId, projection)
        }
    }

    private fun serveDocumentFromCacheOrLoad(
        documentId: String,
        projection: Array<String>?,
    ): MatrixCursor {
        val cachedRow = dataProvider.findCachedChildRow(documentId)
            ?: return loadDocumentAsync(documentId, projection)
        // Cache hit: still kick off documentState load so it's warm for subsequent queries.
        dataProvider.loadDocumentInBackground(documentId)
        return documentCursor(row = cachedRow, projection = projection)
    }

    private fun listenForDocumentChanges(documentId: String) {
        documentNotifyJob?.cancel()
        documentNotifyJob = applicationScope.launch {
            dataProvider.documentState.first { slot ->
                when (slot) {
                    is DocumentSlot.Loaded -> slot.documentId == documentId
                    is DocumentSlot.NotFound -> slot.documentId == documentId
                    else -> false
                }
            }
            delay(NOTIFY_DELAY_MS)
            notifyDocumentChanged(documentId)
        }
    }

    /**
     * Notifies [uri] after a query returned a loading cursor for a
     * [CloudDriveSessionState.Initialising] session, so that SAF queries again. The notification
     * is sent when the session resolves to a state that refuses access, when [awaitLoaded] returns
     * for a [CloudDriveSessionState.Ready] session, or after [SESSION_NOTIFY_TIMEOUT].
     *
     * Each [uri] has its own job, because SAF can query several documents and folders at the same
     * time and each loading cursor needs its notification. The job collects
     * [CloudDriveDocumentDataProvider.sessionState] until the notification is sent. The session
     * state goes back to [CloudDriveSessionState.Initialising] when nothing collects it, so
     * without this the query that follows a slow load can get a loading cursor again.
     */
    private fun notifyWhenSessionResolved(uri: Uri, awaitLoaded: suspend () -> Unit) {
        val job = applicationScope.launch(start = CoroutineStart.LAZY) {
            coroutineScope {
                val sessionSubscription = launch { dataProvider.sessionState.collect {} }
                withTimeoutOrNull(SESSION_NOTIFY_TIMEOUT) {
                    val resolved = dataProvider.sessionState.first {
                        it !is CloudDriveSessionState.Initialising
                    }
                    if (resolved is CloudDriveSessionState.Ready) awaitLoaded()
                }
                delay(NOTIFY_DELAY_MS)
                context?.contentResolver?.notifyChange(uri, null)
                sessionSubscription.cancel()
            }
        }
        sessionNotifyJobs.put(uri, job)?.cancel()
        job.invokeOnCompletion { sessionNotifyJobs.remove(uri, job) }
        job.start()
    }

    private fun documentCursorForRootDocument(projection: Array<String>?): MatrixCursor {
        val row = CloudDriveDocumentRow(
            documentId = CLOUD_DRIVE_ROOT_ID,
            displayName = getAppNameString(),
            mimeType = Document.MIME_TYPE_DIR,
            size = 0L,
            lastModified = 0L,
            flags = 0,
        )
        return documentCursor(row = row, projection = projection)
    }

    private fun loadDocumentAsync(
        documentId: String,
        projection: Array<String>?,
    ): MatrixCursor {
        dataProvider.loadDocumentInBackground(documentId)
        return getMatrixCursor(resolveDocumentProjection(projection), withLoadingInfo = true)
    }

    /** Read or write open; not the root. @throws FileNotFoundException, AuthenticationRequiredException, OperationCanceledException */
    override fun openDocument(
        documentId: String?,
        mode: String?,
        signal: CancellationSignal?,
    ): ParcelFileDescriptor {
        if (documentId.isNullOrEmpty()) {
            throw FileNotFoundException("Invalid document id: $documentId")
        }
        if (documentId == CLOUD_DRIVE_ROOT_ID) {
            throw FileNotFoundException("Cannot open root as document")
        }

        val isWrite = dataProvider.isPendingDocumentId(documentId)

        when (awaitResolvedSessionState(signal)) {
            CloudDriveSessionState.NotLoggedIn -> throwAuthenticationRequired()
            is CloudDriveSessionState.PasscodeLockEnabled ->
                throw FileNotFoundException(getPasscodeLockEnabledString())

            is CloudDriveSessionState.Offline ->
                if (!isWrite) throw FileNotFoundException(getOfflineString())

            is CloudDriveSessionState.RootNodeNotLoaded ->
                dataProvider.refreshRootNode()

            CloudDriveSessionState.Initialising ->
                throw FileNotFoundException("Session state not known")

            is CloudDriveSessionState.Ready -> Unit
        }

        if (isWrite) {
            val parcelMode = ParcelFileDescriptor.parseMode(mode ?: "w")
            val scratchFile = resolveScratchFile(documentId, signal)
            return ParcelFileDescriptor.open(
                scratchFile,
                parcelMode,
                writeCloseHandler,
            ) { err ->
                dataProvider.onWriteScratchClosed(documentId, scratchFile, err)
            }
        }

        trackFileOpenIfNew(documentId)
        val file = resolveLocalFile(documentId, signal)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    /**
     * Returns the resolved session state for [openDocument]. An app that has a URI permission can
     * call [openDocument] after a cold start, before any query has started the fast login. The
     * wait starts the fast login, so that [openDocument] does not fail with "Node not found".
     * Throws [OperationCanceledException] when [signal] is cancelled.
     */
    private fun awaitResolvedSessionState(signal: CancellationSignal?): CloudDriveSessionState =
        try {
            runBlocking(openDocumentDispatcher) {
                val job = coroutineContext[Job]
                signal?.setOnCancelListener { job?.cancel() }
                try {
                    dataProvider.awaitResolvedSessionState()
                } finally {
                    signal?.setOnCancelListener(null)
                }
            }
        } catch (e: CancellationException) {
            throw OperationCanceledException(e.message)
        }

    @Synchronized
    private fun trackFileOpenIfNew(documentId: String) {
        if (documentId == lastFileOpenDocumentId) return
        lastFileOpenDocumentId = documentId
        Analytics.tracker.trackEvent(CloudDriveDocumentProviderFileOpenedEvent)
    }

    private fun resolveScratchFile(documentId: String, signal: CancellationSignal?): File = try {
        runBlocking(openDocumentDispatcher) {
            val job = coroutineContext[Job]
            signal?.setOnCancelListener { job?.cancel() }
            try {
                dataProvider.prepareWriteScratchFile(documentId)
            } finally {
                signal?.setOnCancelListener(null)
            }
        }
    } catch (e: CancellationException) {
        throw OperationCanceledException(e.message)
    } catch (e: FileNotFoundException) {
        throw e
    } catch (e: Throwable) {
        throw FileNotFoundException("Failed to prepare scratch file: ${e.message}").also {
            it.initCause(e)
        }
    }

    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String,
    ): String {
        Timber.d("CloudDriveDocumentProvider createDocument parent=$parentDocumentId mime=$mimeType")
        val pendingId = try {
            runBlocking(openDocumentDispatcher) {
                if (mimeType == Document.MIME_TYPE_DIR) {
                    dataProvider.registerPendingFolder(parentDocumentId, displayName)
                } else {
                    dataProvider.registerPendingFile(parentDocumentId, displayName, mimeType)
                }
            }
        } catch (e: FileNotFoundException) {
            throw e
        } catch (e: AuthenticationRequiredException) {
            throw e
        } catch (e: Throwable) {
            throw FileNotFoundException("Failed to create document: ${e.message}").also {
                it.initCause(e)
            }
        }
        if (mimeType == Document.MIME_TYPE_DIR) {
            applicationScope.launch {
                runCatching { dataProvider.completeFolderCreation(pendingId) }
                    .onFailure {
                        Timber.e(
                            it,
                            "CloudDriveDocumentProvider completeFolderCreation failed for $pendingId"
                        )
                    }
                notifyDocumentChanged(pendingId)
                notifyChildDocumentsChanged(parentDocumentId)
            }
        } else {
            // Surface the placeholder in the listing immediately, then wait for the data provider
            // to finalize the pending entry (upload completed/failed/timed out) and re-notify so
            // SAF re-queries with the real node in place of the placeholder.
            notifyChildDocumentsChanged(parentDocumentId)
            applicationScope.launch {
                dataProvider.awaitFileFinalized(pendingId)
                notifyChildDocumentsChanged(parentDocumentId)
            }
        }
        return pendingId
    }

    override fun renameDocument(documentId: String, displayName: String): String? {
        Timber.d("CloudDriveDocumentProvider renameDocument documentId=$documentId")
        return try {
            val parentDocumentId = runBlocking(openDocumentDispatcher) {
                dataProvider.renameDocument(documentId, displayName)
            }
            notifyChildDocumentsChanged(parentDocumentId)
            // DocumentsUI re-queries via DocumentInfo.fromUri using the URI returned here. Returning
            // null surfaces a null URI, which DocumentInfo.fromUri throws NPE on; that is caught
            // upstream and shown as "Failed to rename" even though the rename succeeded. Returning
            // the (unchanged) document id keeps the URI valid so the rename completes cleanly.
            documentId
        } catch (e: FileNotFoundException) {
            throw e
        } catch (e: AuthenticationRequiredException) {
            throw e
        } catch (e: Throwable) {
            Timber.e(e, "CloudDriveDocumentProvider renameDocument failed for $documentId")
            throw FileNotFoundException("Failed to rename document: ${e.message}").also {
                it.initCause(e)
            }
        }
    }

    private fun resolveLocalFile(documentId: String, signal: CancellationSignal?): File = try {
        runBlocking(openDocumentDispatcher) {
            val job = coroutineContext[Job]
            signal?.setOnCancelListener { job?.cancel() }
            try {
                dataProvider.openDocumentFile(documentId)
            } finally {
                signal?.setOnCancelListener(null)
            }
        }
    } catch (e: CancellationException) {
        throw OperationCanceledException(e.message)
    } catch (e: FileNotFoundException) {
        throw e
    } catch (e: AuthenticationRequiredException) {
        throw e
    } catch (e: Throwable) {
        throw FileNotFoundException("Failed to open document: ${e.message}").also {
            it.initCause(e)
        }
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<String>?,
        sortOrder: String?,
    ): Cursor {
        if (parentDocumentId.isEmpty()) {
            throw FileNotFoundException("Invalid parent document id: $parentDocumentId")
        }

        trackFolderOpenIfNew(parentDocumentId)
        val sessionAtQuery = dataProvider.sessionState.value
        val result = childDocumentsCursor(parentDocumentId, projection)
        setNotificationUriForChildDocuments(parentDocumentId, result)
        listenForChildDocumentChanges(parentDocumentId, sessionAtQuery)
        return result
    }

    @Synchronized
    private fun trackFolderOpenIfNew(parentDocumentId: String) {
        if (parentDocumentId == lastFolderOpenParent) return
        lastFolderOpenParent = parentDocumentId
        Analytics.tracker.trackEvent(CloudDriveDocumentProviderFolderOpenedEvent)
    }

    private fun childDocumentsCursor(
        parentDocumentId: String,
        projection: Array<String>?,
    ): MatrixCursor {
        // Session-level cases first.
        when (val session = dataProvider.sessionState.value) {
            CloudDriveSessionState.NotLoggedIn -> throwAuthenticationRequired()
            is CloudDriveSessionState.PasscodeLockEnabled ->
                return getErrorCursor(
                    resolveDocumentProjection(projection),
                    getPasscodeLockEnabledString(),
                )

            is CloudDriveSessionState.Offline ->
                return getErrorCursor(
                    resolveDocumentProjection(projection),
                    getOfflineString(),
                )

            is CloudDriveSessionState.RootNodeNotLoaded -> {
                dataProvider.refreshRootNode()
                return loadChildrenAsync(parentDocumentId, projection)
            }

            // The passcode lock state is not known yet, so cached rows must not be served.
            CloudDriveSessionState.Initialising -> {
                notifyWhenSessionResolved(
                    DocumentsContract.buildChildDocumentsUri(authority, parentDocumentId)
                ) {
                    dataProvider.childrenState.first { slot ->
                        slot is ChildrenSlot.Loaded && slot.parentDocumentId == parentDocumentId ||
                                slot is ChildrenSlot.NotFound && slot.parentDocumentId == parentDocumentId
                    }
                }
                return loadChildrenAsync(parentDocumentId, projection)
            }

            is CloudDriveSessionState.Ready -> Unit
        }

        // Fast path for the folder Info screen: serve a non-loading empty cursor so
        if (dataProvider.findCachedChildRow(parentDocumentId) != null) {
            val current = dataProvider.childrenState.value
            val alreadyHandled = current is ChildrenSlot.Loaded &&
                    current.parentDocumentId == parentDocumentId
            if (!alreadyHandled) {
                dataProvider.loadChildrenInBackground(parentDocumentId)
                return getMatrixCursor(
                    resolveDocumentProjection(projection),
                    withLoadingInfo = false,
                )
            }
        }

        return when (val slot = dataProvider.childrenState.value) {
            is ChildrenSlot.Loaded ->
                if (slot.parentDocumentId == parentDocumentId) {
                    documentCursor(
                        rows = slot.children + dataProvider.getPendingChildrenForParent(
                            parentDocumentId
                        ),
                        projection = projection,
                        isLoading = slot.hasMore,
                    )
                } else {
                    loadChildrenAsync(parentDocumentId, projection)
                }

            is ChildrenSlot.Loading ->
                if (slot.parentDocumentId != parentDocumentId) {
                    dataProvider.loadChildrenInBackground(parentDocumentId)
                    getMatrixCursor(resolveDocumentProjection(projection), withLoadingInfo = true)
                } else {
                    getMatrixCursor(resolveDocumentProjection(projection), withLoadingInfo = true)
                }

            is ChildrenSlot.NotFound ->
                if (slot.parentDocumentId == parentDocumentId) {
                    throw FileNotFoundException("Invalid parent document id: $parentDocumentId")
                } else {
                    loadChildrenAsync(parentDocumentId, projection)
                }

            ChildrenSlot.Idle -> loadChildrenAsync(parentDocumentId, projection)
        }
    }

    private fun listenForChildDocumentChanges(
        parentDocumentId: String,
        sessionAtQuery: CloudDriveSessionState,
    ) {
        childDocumentsNotifyJob?.cancel()
        childDocumentsNotifyJob = applicationScope.launch {
            // If the cursor was returned while the session was Initialising and the session then
            // changes to Offline, PasscodeLockEnabled or NotLoggedIn, `childrenState` never sends
            // a matching `ChildrenSlot`, so the client keeps showing the loading cursor. Notify
            // only on a change from `sessionAtQuery`, so that the re-query in the same state does
            // not notify again in a loop.
            launch {
                dataProvider.sessionState.first {
                    it != sessionAtQuery && it.hasNoChildrenSlot()
                }
                delay(NOTIFY_DELAY_MS)
                notifyChildDocumentsChanged(parentDocumentId)
            }
            dataProvider.childrenState.collect { slot ->
                val matches = when (slot) {
                    is ChildrenSlot.Loaded -> slot.parentDocumentId == parentDocumentId
                    is ChildrenSlot.NotFound -> slot.parentDocumentId == parentDocumentId
                    else -> false
                }
                if (!matches) return@collect
                Timber.d("listenForChildDocumentChanges notify parent=$parentDocumentId slot=$slot")
                delay(NOTIFY_DELAY_MS)
                notifyChildDocumentsChanged(parentDocumentId)
            }
        }
    }

    private fun CloudDriveSessionState.hasNoChildrenSlot(): Boolean =
        this is CloudDriveSessionState.Offline ||
                this is CloudDriveSessionState.PasscodeLockEnabled ||
                this == CloudDriveSessionState.NotLoggedIn

    private fun loadChildrenAsync(
        parentId: String,
        projection: Array<String>?,
    ): MatrixCursor {
        dataProvider.loadChildrenInBackground(parentId)
        return getMatrixCursor(resolveDocumentProjection(projection), withLoadingInfo = true)
    }

    private fun createLoginPendingIntent(): PendingIntent {
        val appContext = requireNotNull(context).applicationContext

        val loginIntent = MegaActivityInternalLauncher.getIntent(
            context = appContext,
            action = Intent.ACTION_VIEW,
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MegaActivityInternalLauncher.LAUNCH_INTENT, Intent())
        }

        return PendingIntent.getActivity(
            appContext,
            LOGIN_PENDING_INTENT_REQUEST_CODE,
            loginIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun throwAuthenticationRequired(): Nothing {
        throw AuthenticationRequiredException(
            IllegalStateException(getLoginToMEGAString()),
            createLoginPendingIntent()
        )
    }

    private val MatrixCursor.isLoading: Boolean
        get() = extras?.getBoolean(DocumentsContract.EXTRA_LOADING) == true

    private fun getMatrixCursor(
        projection: Array<String>,
        withLoadingInfo: Boolean,
    ): MatrixCursor {
        if (!withLoadingInfo) {
            return MatrixCursor(projection)
        } else {
            val loadingMessage = getLoadingString()
            return object : MatrixCursor(projection) {
                override fun getExtras(): Bundle {
                    return Bundle().apply {
                        putBoolean(DocumentsContract.EXTRA_LOADING, true)
                        putString(DocumentsContract.EXTRA_INFO, loadingMessage)
                    }
                }
            }
        }
    }

    private fun getErrorCursor(projection: Array<String>, errorMessage: String): MatrixCursor {
        return object : MatrixCursor(projection) {
            override fun getExtras(): Bundle = Bundle().apply {
                putString(DocumentsContract.EXTRA_ERROR, errorMessage)
            }
        }
    }

    private fun getLoadingString() =
        context?.getString(sharedR.string.photos_loading_indicator_text) ?: "Loading"

    private fun getAppNameString() = context?.getString(R.string.app_name) ?: "MEGA"
    private fun getLoginToMEGAString() =
        context?.getString(R.string.login_to_mega) ?: "Log in to MEGA"

    private fun getPasscodeLockEnabledString() =
        context?.getString(sharedR.string.saf_passcode_lock_enabled_message)
            ?: "To browse your MEGA files, disable your passcode in the MEGA app. Go to Settings, then tap Security."

    private fun getOfflineString() = context?.getString(sharedR.string.saf_no_internet_message)
        ?: "Connect to the internet to browse your MEGA files. Files saved for offline are available in the MEGA app."

    private fun notifyDocumentChanged(documentId: String) {
        context?.let {
            val documentUri = DocumentsContract.buildDocumentUri(authority, documentId)
            it.contentResolver.notifyChange(documentUri, null)
        }
    }

    private fun notifyChildDocumentsChanged(parentDocumentId: String) {
        context?.let {
            val childDocumentsUri =
                DocumentsContract.buildChildDocumentsUri(authority, parentDocumentId)
            it.contentResolver.notifyChange(childDocumentsUri, null)
        }
    }

    private fun setNotificationUriForRoot(result: MatrixCursor) {
        context?.let {
            result.setNotificationUri(
                it.contentResolver,
                DocumentsContract.buildRootsUri(authority)
            )
        }
    }

    private fun notifyRootChanged(rootDocumentId: String? = null) {
        context?.let { context ->
            val rootsUri = DocumentsContract.buildRootsUri(authority)
            context.contentResolver?.notifyChange(rootsUri, null)
            rootDocumentId?.let {
                val rootChildrenUri =
                    DocumentsContract.buildChildDocumentsUri(authority, rootDocumentId)
                context.contentResolver?.notifyChange(rootChildrenUri, null)
            }
        }
    }

    private fun setNotificationUriForDocument(documentId: String, result: MatrixCursor) {
        context?.let {
            result.setNotificationUri(
                it.contentResolver,
                DocumentsContract.buildDocumentUri(authority, documentId)
            )
        }
    }

    private fun setNotificationUriForChildDocuments(
        parentDocumentId: String,
        result: MatrixCursor,
    ) {
        context?.let {
            result.setNotificationUri(
                it.contentResolver,
                DocumentsContract.buildChildDocumentsUri(authority, parentDocumentId)
            )
        }
    }

    private fun resolveDocumentProjection(projection: Array<String>?) =
        projection ?: DEFAULT_DOCUMENT_PROJECTION

    private fun resolveRootProjection(projection: Array<String>?) =
        projection ?: DEFAULT_ROOT_PROJECTION

    private fun documentCursor(
        row: CloudDriveDocumentRow,
        projection: Array<String>?,
        isLoading: Boolean = false,
    ) = documentCursor(
        rows = listOf(row),
        isLoading = isLoading,
        projection = projection
    )

    private fun documentCursor(
        rows: List<CloudDriveDocumentRow>,
        projection: Array<String>?,
        isLoading: Boolean = false,
    ) = getMatrixCursor(resolveDocumentProjection(projection), isLoading)
        .apply {
            rows.forEach { row ->
                newRow().apply {
                    add(Document.COLUMN_DOCUMENT_ID, row.documentId)
                    add(Document.COLUMN_DISPLAY_NAME, row.displayName)
                    add(Document.COLUMN_SIZE, row.size)
                    add(Document.COLUMN_MIME_TYPE, row.mimeType)
                    add(Document.COLUMN_LAST_MODIFIED, row.lastModified)
                    add(Document.COLUMN_FLAGS, row.flags)
                }
            }
        }

}

/**
 * Entry point for Cloud Drive Document Provider dependencies.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface CloudDriveDocumentProviderEntryPoint {
    fun cloudDriveDocumentDataProvider(): CloudDriveDocumentDataProvider

    @ApplicationScope
    fun applicationScope(): CoroutineScope
}
