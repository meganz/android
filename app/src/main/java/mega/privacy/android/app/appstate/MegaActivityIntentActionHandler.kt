package mega.privacy.android.app.appstate

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import dagger.hilt.android.scopes.ActivityScoped
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.appstate.MegaActivityInternalLauncher.isInternalEntry
import mega.privacy.android.app.appstate.content.navigation.NavigationResultManager
import mega.privacy.android.app.appstate.incoming.IncomingRequest
import mega.privacy.android.app.appstate.incoming.IncomingRequestResult
import mega.privacy.android.app.appstate.incoming.IncomingRequestRouter
import mega.privacy.android.app.appstate.incoming.RejectReason
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.nodecomponents.sheet.home.HomeFabOption
import mega.privacy.android.core.nodecomponents.sheet.home.HomeFabOptionsBottomSheetNavKey
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager.Companion.accountHandle
import mega.privacy.android.core.sharedcomponents.parcelable
import mega.privacy.android.core.sharedcomponents.parcelableArrayList
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.root.RefreshEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.account.GetCurrentStorageStateUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.network.GetCurrentConnectivityStateUseCase
import mega.privacy.android.domain.usecase.node.GetNodeLocationUseCase
import mega.privacy.android.navigation.ACTION_PENDING_DEEP_LINK
import mega.privacy.android.navigation.contract.navOptions
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.ChatListNavKey
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.DeepLinksDialogNavKey
import mega.privacy.android.navigation.destination.QuotaWarningUpgradeNavKey
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.navigation.destination.ShareTextToMegaNavKey
import mega.privacy.android.navigation.payment.QuotaWarningTrigger
import mega.privacy.android.navigation.payment.QuotaWarningType
import mega.privacy.mobile.analytics.event.ShortcutActionChatButtonPressedEvent
import mega.privacy.mobile.analytics.event.ShortcutActionFolderButtonPressedEvent
import mega.privacy.mobile.analytics.event.ShortcutActionScanDocumentButtonPressedEvent
import mega.privacy.mobile.analytics.event.ShortcutActionUploadButtonPressedEvent
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject

@ActivityScoped
class MegaActivityIntentActionHandler @Inject constructor(
    private val activity: Activity,
    private val navigationEventQueue: NavigationEventQueue,
    private val navigationResultManager: NavigationResultManager,
    private val snackbarEventQueue: SnackbarEventQueue,
    private val getCurrentConnectivityStateUseCase: GetCurrentConnectivityStateUseCase,
    private val incomingRequestRouter: IncomingRequestRouter,
    private val rootNodeExistsUseCase: RootNodeExistsUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val getNodeLocationUseCase: GetNodeLocationUseCase,
    private val folderShortcutManager: FolderShortcutManager,
    private val getCurrentStorageStateUseCase: GetCurrentStorageStateUseCase,
) {

    private var pendingRequest: IncomingRequest? = null
    private var pendingFolderShortcut: PendingFolderShortcut? = null
    private var pendingUploadShortcut = false

    /**
     * Save the pending request from the current intent before it gets overwritten by a new intent.
     */
    fun savePendingDeepLink(intent: Intent) {
        if (isPendingDeepLinkAction(intent)) {
            pendingRequest = incomingRequestRouter.fromIntent(intent)
        }
    }

    /**
     * Persist the pending request to the outState bundle for config change or process death.
     */
    fun savePendingDeepLinkToBundle(outState: Bundle) {
        pendingRequest?.let { outState.putParcelable(EXTRA_PENDING_REQUEST, it) }
        pendingFolderShortcut?.let {
            outState.putLong(EXTRA_PENDING_FOLDER_SHORTCUT_HANDLE, it.folderHandle)
            it.accountHandle?.let { accountHandle ->
                outState.putLong(EXTRA_PENDING_FOLDER_SHORTCUT_ACCOUNT, accountHandle)
            }
        }
        if (pendingUploadShortcut) outState.putBoolean(EXTRA_PENDING_UPLOAD_SHORTCUT, true)
    }

    /**
     * Restore the pending request from the saved instance state bundle.
     */
    fun restorePendingDeepLinkFromBundle(savedInstanceState: Bundle?) {
        pendingRequest = savedInstanceState?.parcelable(EXTRA_PENDING_REQUEST)
        pendingFolderShortcut = savedInstanceState
            ?.takeIf { it.containsKey(EXTRA_PENDING_FOLDER_SHORTCUT_HANDLE) }
            ?.let {
                PendingFolderShortcut(
                    folderHandle = it.getLong(EXTRA_PENDING_FOLDER_SHORTCUT_HANDLE),
                    accountHandle = it.takeIf { it.containsKey(EXTRA_PENDING_FOLDER_SHORTCUT_ACCOUNT) }
                        ?.getLong(EXTRA_PENDING_FOLDER_SHORTCUT_ACCOUNT),
                )
            }
        pendingUploadShortcut =
            savedInstanceState?.getBoolean(EXTRA_PENDING_UPLOAD_SHORTCUT, false) == true
    }

    /**
     * Open the saved pending request and the pending request of [intent] after login completes
     * and the root node exists.
     */
    suspend fun handlePendingDeepLinks(intent: Intent, rootNodeExists: Boolean) {
        if (!rootNodeExists) return
        pendingFolderShortcut?.let {
            pendingFolderShortcut = null
            openFolderShortcut(it)
        }
        if (pendingUploadShortcut) {
            pendingUploadShortcut = false
            openUploadShortcut()
        }
        val currentRequest = if (isPendingDeepLinkAction(intent)) {
            incomingRequestRouter.fromIntent(intent).also {
                intent.action = null
                intent.data = null
            }
        } else {
            null
        }
        val savedRequest = pendingRequest
        pendingRequest = null
        listOfNotNull(savedRequest, currentRequest).distinct().forEach { open(it) }
    }

    private fun isPendingDeepLinkAction(intent: Intent): Boolean =
        intent.action == ACTION_PENDING_DEEP_LINK

    suspend fun handleAction(
        intent: Intent,
        refreshSession: suspend (RefreshEvent) -> Unit,
    ) {
        when (intent.action) {
            Intent.ACTION_VIEW, MegaActivity.ACTION_DEEP_LINKS -> {
                incomingRequestRouter.fromIntent(intent)?.let { request ->
                    intent.action = null
                    intent.data = null
                    open(request)
                }
            }

            Constants.ACTION_REFRESH_API_SERVER -> {
                refreshSession(RefreshEvent.ChangeEnvironment)
                intent.action = null
            }

            RefreshEvent.SdkReload.name -> {
                refreshSession(RefreshEvent.SdkReload)
                intent.action = null
            }

            Intent.ACTION_SEND_MULTIPLE, Intent.ACTION_SEND -> {
                val shareUris = getShareUris(intent)
                when {
                    shareUris != null ->
                        navigationEventQueue.emit(ShareFilesToMegaNavKey(shareUris))

                    intent.action == Intent.ACTION_SEND
                            && intent.type == Constants.TYPE_TEXT_PLAIN ->
                        buildShareTextNavKey(intent)?.let { navKey ->
                            navigationEventQueue.emit(navKey)
                        } ?: Timber.w("Action send text but nothing to share")

                    else -> Timber.w("Action send or send multiple but nothing to share")
                }
                intent.action = null
                intent.removeExtra(Intent.EXTRA_STREAM)
            }

            FolderShortcutManager.ACTION_OPEN_FOLDER -> {
                Timber.d("Shortcut open folder action received")
                Analytics.tracker.trackEvent(ShortcutActionFolderButtonPressedEvent)
                val handle = intent.getLongExtra(FolderShortcutManager.EXTRA_FOLDER_HANDLE, -1L)
                val shortcut = PendingFolderShortcut(
                    folderHandle = handle,
                    accountHandle = intent.accountHandle(),
                )
                intent.action = null
                intent.removeExtra(FolderShortcutManager.EXTRA_FOLDER_HANDLE)
                intent.removeExtra(FolderShortcutManager.EXTRA_ACCOUNT_HANDLE)
                if (handle != -1L) {
                    if (rootNodeExistsUseCase()) {
                        openFolderShortcut(shortcut)
                    } else {
                        pendingFolderShortcut = shortcut
                    }
                }
            }

            Constants.ACTION_SHORTCUT_UPLOAD -> {
                Timber.d("Shortcut upload action received")
                Analytics.tracker.trackEvent(ShortcutActionUploadButtonPressedEvent)
                handleIfConnected {
                    if (rootNodeExistsUseCase()) {
                        openUploadShortcut()
                    } else {
                        pendingUploadShortcut = true
                    }
                }
                intent.action = null
            }

            Constants.ACTION_SHORTCUT_SCAN_DOCUMENT -> {
                Timber.d("Shortcut scan document action received")
                Analytics.tracker.trackEvent(ShortcutActionScanDocumentButtonPressedEvent)
                handleIfConnected {
                    navigationResultManager.returnResult(
                        HomeFabOptionsBottomSheetNavKey.KEY,
                        HomeFabOption.ScanDocument
                    )
                }
                intent.action = null
            }

            Constants.ACTION_SHORTCUT_CHAT -> {
                Timber.d("Shortcut chat action received")
                Analytics.tracker.trackEvent(ShortcutActionChatButtonPressedEvent)
                handleIfConnected {
                    navigationEventQueue.emit(ChatListNavKey())
                }
                intent.action = null
            }
        }
    }

    private fun buildShareTextNavKey(intent: Intent) =
        (intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.clipData?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.text?.toString())?.let { text ->
            ShareTextToMegaNavKey(
                text = text,
                subject = intent.getStringExtra(Intent.EXTRA_SUBJECT),
                email = intent.getStringExtra(Intent.EXTRA_EMAIL),
            )
        }

    private fun getShareUris(intent: Intent) = with(intent) {
        parcelableArrayList<Parcelable>(Intent.EXTRA_STREAM)?.let {
            it.mapNotNull { item -> item as? Uri }.let { uris ->
                Timber.d("Multiple files")
                grantUriPermission(uris)
                uris.map { uri -> UriPath(uri.toString()) }.ifEmpty { null }
            }
        } ?: (parcelable<Parcelable>(Intent.EXTRA_STREAM) as? Uri)
            ?.let { uri ->
                Timber.d("Single file")
                grantUriPermission(listOf(uri))
                listOf(UriPath(uri.toString()))
            }
    }

    private fun grantUriPermission(uris: List<Uri>) {
        uris.forEach { uri ->
            runCatching {
                activity.grantUriPermission(
                    activity.packageName,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }.onFailure {
                Timber.e(it, "Error granting uri permission")
            }
        }
    }

    /**
     * Replays the intent parked in [MegaActivityInternalLauncher.LAUNCH_INTENT] once the root
     * node is available, then closes this entry point.
     *
     * The parked intent is built while another screen is still alive, so by the time it is
     * replayed the content uris it carries may no longer be readable: a uri grant belongs to
     * the activity that received it and dies with it. Starting an activity with a stale grant
     * throws, so the replay is best-effort and the user is asked to retry instead.
     *
     * @param rootNodeExists whether the root node is ready; nothing is replayed before that.
     */
    @SuppressLint("UnsafeIntentLaunch")
    suspend fun launchLastActivityIfNeeded(rootNodeExists: Boolean) {
        val intent = activity.intent
        val hasParkedIntent =
            intent.extras?.containsKey(MegaActivityInternalLauncher.LAUNCH_INTENT) == true
        if (!rootNodeExists || !hasParkedIntent) return

        if (!intent.isInternalEntry()) {
            Timber.w("Rejected LAUNCH_INTENT from non-internal entry point")
            activity.finish()
            return
        }

        intent.parcelable<Intent>(MegaActivityInternalLauncher.LAUNCH_INTENT)
            ?.let { originalIntent ->
                runCatching {
                    if (originalIntent.component?.packageName == activity.packageName) {
                        activity.startActivity(originalIntent)
                    }
                    activity.finish()
                }.onFailure { error ->
                    Timber.e(error, "Failed to replay the parked launch intent")
                    snackbarEventQueue.queueMessage(sharedR.string.general_request_failed_message)
                }
            }
        intent.removeExtra(MegaActivityInternalLauncher.LAUNCH_INTENT)
    }

    private suspend fun open(request: IncomingRequest) {
        when (val result = incomingRequestRouter.resolve(request)) {
            is IncomingRequestResult.MegaLink ->
                navigationEventQueue.emit(DeepLinksDialogNavKey(result.url))

            is IncomingRequestResult.ExternalContent ->
                navigationEventQueue.emit(
                    navKeys = result.navKeys,
                    navOptions = result.navOptions,
                )

            is IncomingRequestResult.Rejected -> snackbarEventQueue.queueMessage(
                when (result.reason) {
                    // A general message, so that the message does not confirm that a private file exists.
                    RejectReason.PrivateStorage -> sharedR.string.general_request_failed_message
                    RejectReason.UnsupportedType,
                    RejectReason.AccessDenied,
                    RejectReason.InvalidUri,
                        -> R.string.dialog_cannot_open_file_title
                }
            )
        }
    }

    /**
     * Opens the folder that [shortcut] points to. A shortcut from another account stays enabled,
     * because its folder still exists once the user logs in to that account again. A folder in the
     * Rubbish Bin opens like any other folder; only a folder that no longer exists disables the
     * shortcut.
     */
    private suspend fun openFolderShortcut(shortcut: PendingFolderShortcut) {
        if (shortcut.belongsToAnotherAccount()) {
            snackbarEventQueue.queueMessage(sharedR.string.folder_shortcut_other_account)
            return
        }
        val nodeId = NodeId(shortcut.folderHandle)
        val folder = runCatching { getNodeByIdUseCase(nodeId) }.getOrNull() as? TypedFolderNode
        if (folder == null) {
            snackbarEventQueue.queueMessage(sharedR.string.folder_shortcut_unavailable)
            runCatching { folderShortcutManager.disable(nodeId) }
                .onFailure { Timber.e(it, "Could not disable the folder shortcut") }
            return
        }
        runCatching { folderShortcutManager.syncLabel(folder) }
            .onFailure { Timber.e(it, "Could not refresh the folder shortcut label") }
        val nodeSourceType = runCatching { getNodeLocationUseCase(folder).nodeSourceType }
            .getOrDefault(NodeSourceType.CLOUD_DRIVE)
        navigationEventQueue.emit(
            CloudDriveNavKey(
                nodeHandle = shortcut.folderHandle,
                nodeName = folder.name,
                nodeSourceType = nodeSourceType,
            )
        )
    }

    /**
     * Opens the file picker for the upload shortcut, or the storage quota warning when the storage
     * is full.
     *
     * The upload flow checks the storage state only after the user picks files. The shortcut must
     * check it before it opens the picker, because the picker is a separate activity: it opens on
     * top of the storage quota warning that the app shows at login, and the user then sees a second
     * storage quota warning after picking files. The storage state is read from the server, because
     * the local state is [StorageState.Unknown] until the first storage event arrives.
     */
    private suspend fun openUploadShortcut() {
        val storageState = runCatching { getCurrentStorageStateUseCase() }
            .onFailure { Timber.e(it, "Could not get the storage state for the upload shortcut") }
            .getOrDefault(StorageState.Unknown)
        if (storageState == StorageState.Red) {
            navigationEventQueue.emit(
                navKey = QuotaWarningUpgradeNavKey(
                    type = QuotaWarningType.Storage,
                    trigger = QuotaWarningTrigger.Upload,
                ),
                navOptions = navOptions { dropIfAlreadyShown = true },
            )
        } else {
            navigationResultManager.returnResult(
                HomeFabOptionsBottomSheetNavKey.KEY,
                HomeFabOption.UploadFiles
            )
        }
    }

    private suspend fun PendingFolderShortcut.belongsToAnotherAccount(): Boolean {
        val pinnedFrom = accountHandle ?: return false
        return runCatching { getMyUserHandleUseCase() }
            .map { it != pinnedFrom }
            .getOrDefault(false)
    }

    private data class PendingFolderShortcut(
        val folderHandle: Long,
        val accountHandle: Long?,
    )

    private suspend fun handleIfConnected(action: suspend () -> Unit) {
        if (getCurrentConnectivityStateUseCase().connected) {
            action()
        } else {
            snackbarEventQueue.queueMessage(R.string.error_server_connection_problem)
        }
    }

    companion object {
        private const val EXTRA_PENDING_REQUEST = "pendingRequest"
        private const val EXTRA_PENDING_FOLDER_SHORTCUT_HANDLE = "pendingFolderShortcutHandle"
        private const val EXTRA_PENDING_FOLDER_SHORTCUT_ACCOUNT = "pendingFolderShortcutAccount"
        private const val EXTRA_PENDING_UPLOAD_SHORTCUT = "pendingUploadShortcut"
    }
}
