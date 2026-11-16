package mega.privacy.android.app.nav

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
import android.net.Uri
import android.os.Parcelable
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.app.R
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.contacts.ContactsActivity
import mega.privacy.android.app.extensions.launchUrl
import mega.privacy.android.app.globalmanagement.ActivityLifecycleHandler
import mega.privacy.android.app.main.legacycontact.AddContactActivity
import mega.privacy.android.app.main.megachat.NodeAttachmentHistoryActivity
import mega.privacy.android.app.mediaplayer.AudioPlayerActivity
import mega.privacy.android.app.mediaplayer.Nav3AudioPlayerRouteLauncher
import mega.privacy.android.app.presentation.chat.sharedfiles.SharedFilesComposeActivity
import mega.privacy.android.app.presentation.contact.AddContactToShareComposeActivity
import mega.privacy.android.app.presentation.contact.AddContactsComposeActivity
import mega.privacy.android.app.presentation.contact.AddParticipantsComposeActivity
import mega.privacy.android.app.presentation.contact.CreateGroupChatComposeActivity
import mega.privacy.android.app.presentation.contact.NewChatComposeActivity
import mega.privacy.android.app.presentation.contact.invite.InviteContactActivity
import mega.privacy.android.app.presentation.contact.invite.InviteContactViewModel
import mega.privacy.android.app.presentation.contactinfo.ContactInfoActivity
import mega.privacy.android.app.presentation.contactinfo.ContactInfoComposeActivity
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewActivity
import mega.privacy.android.app.presentation.imagepreview.fetcher.OfflineImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.app.presentation.meeting.chat.ChatActivity
import mega.privacy.android.app.presentation.meeting.chat.model.EXTRA_ACTION
import mega.privacy.android.app.presentation.meeting.chat.model.EXTRA_LINK
import mega.privacy.android.app.presentation.meeting.managechathistory.view.screen.ManageChatHistoryActivity
import mega.privacy.android.app.presentation.meeting.managechathistory.view.screen.ManageChatHistoryComposeActivity
import mega.privacy.android.app.presentation.pdfviewer.PdfViewerActivity
import mega.privacy.android.app.presentation.photos.mediadiscovery.MediaDiscoveryActivity
import mega.privacy.android.app.presentation.qrcode.QRCodeComposeActivity
import mega.privacy.android.app.presentation.settings.compose.navigation.SettingsNavigatorImpl
import mega.privacy.android.app.presentation.videoplayer.Nav3VideoPlayerRouteLauncher
import mega.privacy.android.app.presentation.videoplayer.VideoPlayerActivity
import mega.privacy.android.app.presentation.zipbrowser.ZipBrowserComposeActivity
import mega.privacy.android.app.presentation.zipbrowser.ZipBrowserHostActivity
import mega.privacy.android.app.textEditor.TextEditorActivity
import mega.privacy.android.app.uploadFolder.UploadFolderActivity
import mega.privacy.android.app.uploadFolder.UploadFolderType
import mega.privacy.android.app.utils.AlertsAndWarnings
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.app.utils.Constants.CONTACT_TYPE_BOTH
import mega.privacy.android.app.utils.Constants.CONTACT_TYPE_MEGA
import mega.privacy.android.app.utils.Constants.DISPUTE_URL
import mega.privacy.android.app.utils.Constants.EXTRA_HANDLE_ZIP
import mega.privacy.android.app.utils.Constants.EXTRA_PATH_ZIP
import mega.privacy.android.app.utils.Constants.FILE_LINK_ADAPTER
import mega.privacy.android.app.utils.Constants.FROM_CHAT
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_IS_FROM_MEETING
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_ADAPTER_TYPE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_APP
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_CHAT
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_CHAT_ID
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_CONTACT_TYPE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_FILE_NAME
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_HANDLE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_INSIDE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_IS_PLAYLIST
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_MAX_USER
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_MSG_ID
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_PARENT_NODE_HANDLE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_TOOL_BAR_TITLE
import mega.privacy.android.app.utils.Constants.TAKEDOWN_URL
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.MainDispatcher
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetFileTypeInfoUseCase
import mega.privacy.android.feature.payment.presentation.cancelaccountplan.CancelAccountPlanActivity
import mega.privacy.android.feature.payment.presentation.upgrade.UpgradeAccountActivity
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.OpenTextEditorParams
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.AchievementNavKey
import mega.privacy.android.navigation.destination.AuthenticityCredentialsNavKey
import mega.privacy.android.navigation.destination.ChatListNavKey
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.ContactAttachmentNavKey
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.android.navigation.destination.ContactRequestsNavKey
import mega.privacy.android.navigation.destination.ContactsNavKey
import mega.privacy.android.navigation.destination.DeviceCenterNavKey
import mega.privacy.android.navigation.destination.FileContactInfoNavKey
import mega.privacy.android.navigation.destination.FileInfoNavKey
import mega.privacy.android.navigation.destination.HomeScreensNavKey
import mega.privacy.android.navigation.destination.InviteContactNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.LoginNavKey
import mega.privacy.android.navigation.destination.ManageChatHistoryNavKey
import mega.privacy.android.navigation.destination.MyAccountNavKey
import mega.privacy.android.navigation.destination.OfflineInfoNavKey
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import mega.privacy.android.navigation.destination.QrCodeNavKey
import mega.privacy.android.navigation.destination.QuotaWarningUpgradeNavKey
import mega.privacy.android.navigation.destination.SettingsCameraUploadsNavKey
import mega.privacy.android.navigation.destination.ShareLinkNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import mega.privacy.android.navigation.destination.SyncListNavKey
import mega.privacy.android.navigation.destination.SyncNewFolderNavKey
import mega.privacy.android.navigation.destination.SyncSelectStopBackupDestinationNavKey
import mega.privacy.android.navigation.destination.TransfersNavKey
import mega.privacy.android.navigation.destination.UpgradeAccountNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import mega.privacy.android.navigation.payment.QuotaWarningTrigger
import mega.privacy.android.navigation.payment.QuotaWarningType
import mega.privacy.android.navigation.payment.UpgradeAccountSource
import mega.privacy.android.navigation.settings.SettingsNavigator
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * Mega navigator impl
 * Centralized navigation logic instead of call navigator separately
 * We will replace with navigation component in the future
 */
internal class MegaNavigatorImpl @Inject constructor(
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val nodeContentUriIntentMapper: NodeContentUriIntentMapper,
    private val getFileTypeInfoUseCase: GetFileTypeInfoUseCase,
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
    private val settingsNavigator: SettingsNavigatorImpl,
    private val getDomainNameUseCase: GetDomainNameUseCase,
    private val mediaPlayerIntentMapper: MediaPlayerIntentMapper,
    private val nav3VideoPlayerRouteLauncher: Nav3VideoPlayerRouteLauncher,
    private val nav3AudioPlayerRouteLauncher: Nav3AudioPlayerRouteLauncher,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val navigationQueue: NavigationEventQueue,
    private val activityLifecycleHandler: ActivityLifecycleHandler,
    private val snackbarEventQueue: SnackbarEventQueue,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) : MegaNavigator,
    AppNavigatorImpl, SettingsNavigator by settingsNavigator {

    private fun navigateForSingleActivity(
        context: Context,
        singleActivityDestination: NavKey?,
        singleActivityMessage: String? = null,
    ) = navigateForSingleActivity(
        context = context,
        singleActivityDestinations = listOfNotNull(singleActivityDestination),
        singleActivityMessage = singleActivityMessage,
    )

    private fun navigateForSingleActivity(
        context: Context,
        singleActivityDestinations: List<NavKey>,
        singleActivityMessage: String? = null,
    ) {
        applicationScope.launch {
            withContext(mainDispatcher) {
                launchMegaActivityIfNeeded(context)
                singleActivityDestinations.takeIf { it.isNotEmpty() }?.let {
                    navigationQueue.emit(it)
                }
                singleActivityMessage?.let {
                    snackbarEventQueue.queueMessage(singleActivityMessage)
                }
            }
        }
    }

    /**
     * Only use navKey if current activity is MegaActivity
     * Otherwise, use legacy navigation
     */
    private fun navigateIfInSingleActivity(
        singleActivityDestination: NavKey?,
        legacyNavigation: suspend () -> Unit,
    ) {
        applicationScope.launch {
            val isMegaActivity =
                activityLifecycleHandler.getCurrentActivity() is MegaActivity
            if (isMegaActivity) {
                singleActivityDestination?.let { navigationQueue.emit(it) }
            } else {
                legacyNavigation()
            }
        }
    }

    override fun launchMegaActivityIfNeeded(context: Context) {
        val isMegaActivity =
            activityLifecycleHandler.getCurrentActivity() is MegaActivity
        if (!isMegaActivity) {
            context.startActivity(
                Intent(context, MegaActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
        }
    }

    override fun openSettingsCameraUploads(context: Context) {
        navigateForSingleActivity(
            context = context, singleActivityDestination = SettingsCameraUploadsNavKey()
        )
    }

    override fun openChat(
        context: Context,
        chatId: Long,
        action: String?,
        link: String?,
        text: String?,
        messageId: Long?,
        isOverQuota: Int?,
        flags: Int,
    ) {
        val chatNavKey = ChatNavKey(
            chatId = chatId,
            action = action,
            link = link,
            snackbarText = text,
            messageId = messageId,
            isOverQuota = isOverQuota,
        )
        navigateIfInSingleActivity(singleActivityDestination = chatNavKey) {
            val isSingleActivityChatRoomEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.SingleActivityChatRoom)
            }.getOrDefault(false)
            if (isSingleActivityChatRoomEnabled) {
                navigateForSingleActivity(
                    context = context,
                    singleActivityDestination = chatNavKey,
                )
            } else {
                val intent = getChatActivityIntent(
                    context = context,
                    action = action,
                    link = link,
                    text = text,
                    chatId = chatId,
                    messageId = messageId,
                    isOverQuota = isOverQuota,
                    flags = flags
                )
                context.startActivity(intent)
            }
        }
    }

    override fun openChatAfterSharing(context: Context, chatIds: List<Long>) {
        val singleChatId = chatIds.singleOrNull()
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = singleChatId?.let {
                ShowChatMessagesNavKey(chatId = it)
            } ?: ChatListNavKey(),
        )
    }

    override fun openUpgradeAccount(context: Context, source: UpgradeAccountSource) {
        navigateIfInSingleActivity(
            singleActivityDestination = UpgradeAccountNavKey(source = source)
        ) {
            UpgradeAccountActivity.navigateToUpgradeAccount(
                context = context, source = source
            )
        }
    }

    override fun openLogin(context: Context) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = LoginNavKey(),
        )
    }

    override fun openQuotaWarningUpsell(
        context: Context,
        type: QuotaWarningType,
        trigger: QuotaWarningTrigger,
    ) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = QuotaWarningUpgradeNavKey(
                type = type,
                trigger = trigger,
            ),
        )
    }

    override fun navigateToCancelAccountPlan(context: Context, usedStorage: String) {
        CancelAccountPlanActivity.navigateToCancelAccountPlan(
            context = context,
            usedStorage = usedStorage,
        )
    }

    private fun getChatActivityIntent(
        context: Context,
        action: String?,
        link: String?,
        text: String?,
        chatId: Long,
        messageId: Long?,
        isOverQuota: Int?,
        flags: Int,
    ): Intent {
        val intent = Intent(context, ChatActivity::class.java).apply {
            this.action = action
            putExtra(EXTRA_ACTION, action)
            text?.let { putExtra(Constants.SHOW_SNACKBAR, text) }
            putExtra(ChatNavKey.LEGACY_CHAT_ID, chatId)
            messageId?.let { putExtra(Constants.ID_MSG, messageId) }
            isOverQuota?.let { putExtra(Constants.IS_OVER_QUOTA, isOverQuota) }
            // Use setFlags for consistency with ChatHostDestination
            if (flags > 0) {
                setFlags(flags)
            }
        }
        link?.let {
            intent.putExtra(EXTRA_LINK, it)
        }
        return intent
    }

    override fun openManageChatHistoryActivity(
        context: Context,
        chatId: Long,
        email: String?,
    ) {
        navigateIfInSingleActivity(
            singleActivityDestination = ManageChatHistoryNavKey(chatId = chatId, email = email)
        ) {
            val isCustomisableBottomNavigationEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation)
            }.getOrDefault(false)
            val intent = if (isCustomisableBottomNavigationEnabled) {
                ManageChatHistoryComposeActivity.getIntent(context, chatId, email)
            } else {
                Intent(context, ManageChatHistoryActivity::class.java).apply {
                    putExtra(ChatNavKey.LEGACY_CHAT_ID, chatId)
                    email?.let { putExtra(Constants.EMAIL, it) }
                }
            }
            withContext(mainDispatcher) { context.startActivity(intent) }
        }
    }

    override fun openZipBrowserActivity(
        context: Context,
        zipFilePath: String,
        nodeHandle: Long?,
        onError: () -> Unit,
    ) {
        applicationScope.launch {
            val isRevampEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)
            }.getOrDefault(false)

            if (isRevampEnabled) {
                // The revamped browser reports what is wrong with a zip file itself, so there is no
                // format check here, and an encrypted zip file opens and lists.
                //
                // Chat, folder links and the legacy Offline list call this from their own
                // activities. Bringing `MegaActivity` forward would finish them, so Back would
                // not return to them. The browser opens in `ZipBrowserHostActivity` on top of
                // them instead.
                val navKey = ZipBrowserNavKey(
                    zipFilePath = zipFilePath,
                    archiveName = File(zipFilePath).name,
                )
                navigateIfInSingleActivity(
                    singleActivityDestination = navKey,
                    legacyNavigation = {
                        withContext(mainDispatcher) {
                            context.startActivity(
                                ZipBrowserHostActivity.createIntent(context, navKey)
                            )
                        }
                    },
                )
                return@launch
            }

            if (ZipBrowserComposeActivity.zipFileFormatCheck(context, zipFilePath)) {
                context.startActivity(Intent(context, ZipBrowserComposeActivity::class.java).apply {
                    putExtra(EXTRA_PATH_ZIP, zipFilePath)
                    putExtra(EXTRA_HANDLE_ZIP, nodeHandle)
                })
            } else {
                onError()
            }
        }
    }

    /**
     * Reads [ApiFeatures.ContactComposeFeature] off the main thread and then, on the main
     * dispatcher, either emits [composeNavKeys] into the single activity or runs [legacy].
     * [onNavigated] runs once the navigation has been dispatched, so callers that finish
     * themselves afterwards do not race the flag read.
     */
    private fun navigateWithContactComposeFlag(
        context: Context,
        composeNavKeys: () -> List<NavKey>,
        legacy: () -> Unit,
        onNavigated: (() -> Unit)? = null,
    ) {
        applicationScope.launch {
            val isContactComposeFeatureEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
            }.getOrDefault(false)
            withContext(mainDispatcher) {
                if (isContactComposeFeatureEnabled) {
                    launchMegaActivityIfNeeded(context)
                    navigationQueue.emit(composeNavKeys())
                } else {
                    legacy()
                }
                onNavigated?.invoke()
            }
        }
    }

    override fun openInviteContactActivity(
        context: Context,
        isFromAchievement: Boolean,
        onNavigated: (() -> Unit)?,
    ) {
        navigateWithContactComposeFlag(
            context = context,
            composeNavKeys = {
                listOf(InviteContactNavKey(isFromAchievement = isFromAchievement))
            },
            legacy = {
                context.startActivity(
                    Intent(context, InviteContactActivity::class.java).apply {
                        putExtra(InviteContactViewModel.KEY_FROM, isFromAchievement)
                    }
                )
            },
            onNavigated = onNavigated,
        )
    }

    override fun openContactList(context: Context) {
        navigateForSingleActivity(
            context = context, singleActivityDestination = ContactsNavKey
        )
    }

    override fun openSentRequests(context: Context) {
        navigateWithContactComposeFlag(
            context = context,
            composeNavKeys = {
                listOf(ContactRequestsNavKey(ContactRequestsNavKey.NavType.SentRequests))
            },
            legacy = { context.startActivity(ContactsActivity.getSentRequestsIntent(context)) },
        )
    }

    override fun openMyQrCode(context: Context) {
        navigateWithContactComposeFlag(
            context = context,
            composeNavKeys = { listOf(QrCodeNavKey) },
            legacy = { context.startActivity(Intent(context, QRCodeComposeActivity::class.java)) },
        )
    }

    override fun openTransfers(context: Context) {
        navigateForSingleActivity(
            context = context, singleActivityDestination = TransfersNavKey()
        )
    }

    override fun openMediaPlayerActivityByFileNode(
        context: Context,
        contentUri: NodeContentUri,
        fileNode: TypedFileNode,
        viewType: Int?,
        sortOrder: SortOrder,
        isFolderLink: Boolean,
        isMediaQueueAvailable: Boolean,
        searchedItems: List<Long>?,
        mediaQueueTitle: String?,
        collectionTitle: String?,
        collectionId: Long?,
        enableAddToAlbum: Boolean?,
        serializedData: String?,
        publicLinkUrl: String?,
    ) {
        val scope = (context as? LifecycleOwner)?.lifecycleScope ?: applicationScope
        scope.launch {
            val intent = mediaPlayerIntentMapper(
                context = context,
                contentUri = contentUri,
                fileTypeInfo = fileNode.type,
                sortOrder = sortOrder,
                viewType = viewType ?: NodeSourceTypeInt.FILE_BROWSER_ADAPTER,
                name = fileNode.name,
                handle = fileNode.id.longValue,
                parentHandle = fileNode.parentId.longValue,
                isFolderLink = isFolderLink,
                isMediaQueueAvailable = isMediaQueueAvailable,
                searchedItems = searchedItems,
                mediaQueueTitle = mediaQueueTitle,
                collectionTitle = collectionTitle,
                collectionId = collectionId,
                enableAddToAlbum = enableAddToAlbum ?: run {
                    viewType in listOf(
                        NodeSourceTypeInt.FILE_BROWSER_ADAPTER,
                        NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER,
                    )
                },
                serializedData = serializedData,
                publicLinkUrl = publicLinkUrl,
            )
            withContext(mainDispatcher) {
                runCatching {
                    launchMediaPlayer(context, intent)
                }.onFailure { e ->
                    Timber.e(e, "Exception when opening media player activity")
                    Toast.makeText(
                        context,
                        context.getString(R.string.intent_not_available),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    /**
     * Launch the media player for [intent]. Route launchers decide whether to use the
     * single-activity Compose destination for video or audio; otherwise the activity is started
     * as before.
     */
    private suspend fun launchMediaPlayer(context: Context, intent: Intent) {
        val videoRouteKey = nav3VideoPlayerRouteLauncher.routeOrNull(intent)
        if (videoRouteKey != null) {
            // `VideoPlayerActivity` shows the same route, so a caller outside `MegaActivity`
            // keeps its screen under the player instead of being finished.
            navigateIfInSingleActivity(
                singleActivityDestination = videoRouteKey,
                legacyNavigation = {
                    withContext(mainDispatcher) { context.startActivity(intent) }
                },
            )
            return
        }
        // Asked before the route is built: tapping another audio file while the bar is on
        // screen changes the track without taking the user off the screen they are on.
        if (nav3AudioPlayerRouteLauncher.playInVisibleMiniPlayer(context, intent)) return
        val audioRouteKey = nav3AudioPlayerRouteLauncher.routeOrNull(intent)
        if (audioRouteKey != null) {
            navigateForSingleActivity(context, audioRouteKey)
            return
        }
        context.startActivity(intent)
    }

    private fun getIntent(
        context: Context,
        fileTypeInfo: FileTypeInfo,
    ) = when {
        fileTypeInfo.isSupported && fileTypeInfo is VideoFileTypeInfo ->
            Intent(context, VideoPlayerActivity::class.java)

        fileTypeInfo.isSupported && fileTypeInfo is AudioFileTypeInfo ->
            Intent(context, AudioPlayerActivity::class.java)

        else -> Intent(Intent.ACTION_VIEW)
    }

    override suspend fun openMediaPlayerActivityByLocalFile(
        context: Context,
        localFile: File,
        handle: Long,
        viewType: Int?,
        parentId: Long,
        offlineParentId: Int?,
        fileTypeInfo: FileTypeInfo?,
        sortOrder: SortOrder,
        isFolderLink: Boolean,
        isMediaQueueAvailable: Boolean,
        searchedItems: List<Long>?,
        mediaQueueTitle: String?,
        collectionTitle: String?,
        collectionId: Long?,
        publicLinkUrl: String?,
        localFilePath: String?,
    ) {
        val contentUri = NodeContentUri.LocalContentUri(localFile)
        val info = fileTypeInfo ?: getFileTypeInfoUseCase(localFile)
        val intent = mediaPlayerIntentMapper(
            context = context,
            contentUri = contentUri,
            fileTypeInfo = info,
            sortOrder = sortOrder,
            viewType = viewType,
            name = localFile.name,
            handle = handle,
            parentHandle = parentId,
            isFolderLink = isFolderLink,
            isMediaQueueAvailable = isMediaQueueAvailable,
            path = localFile.absolutePath,
            offlineParentId = offlineParentId,
            offlineParent = localFile.parent,
            searchedItems = searchedItems,
            mediaQueueTitle = mediaQueueTitle,
            collectionTitle = collectionTitle,
            collectionId = collectionId,
            publicLinkUrl = publicLinkUrl,
            localFilePath = localFilePath,
        )
        launchMediaPlayer(context, intent)
    }

    override suspend fun openMediaPlayerActivityFromChat(
        context: Context,
        contentUri: NodeContentUri,
        message: NodeAttachmentMessage,
        fileNode: FileNode,
    ) {
        val intent = getIntent(context, fileNode.type).apply {
            putExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, FROM_CHAT)
            putExtra(INTENT_EXTRA_KEY_IS_PLAYLIST, false)
            putExtra(INTENT_EXTRA_KEY_MSG_ID, message.msgId)
            putExtra(INTENT_EXTRA_KEY_CHAT_ID, message.chatId)
            putExtra(INTENT_EXTRA_KEY_FILE_NAME, fileNode.name)
            putExtra(INTENT_EXTRA_KEY_HANDLE, fileNode.id.longValue)
        }

        val mimeType =
            if (fileNode.type.extension == "opus") "audio/*" else fileNode.type.mimeType
        nodeContentUriIntentMapper(intent, contentUri, mimeType, fileNode.type.isSupported)
        launchMediaPlayer(context, intent)
    }

    override suspend fun openMediaPlayerActivityFromChat(
        context: Context,
        contentUri: NodeContentUri,
        handle: Long,
        messageId: Long,
        chatId: Long,
        name: String,
    ) {
        val fileType = getFileTypeInfoByNameUseCase(name)
        val intent = getIntent(context, fileType).apply {
            putExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, FROM_CHAT)
            putExtra(INTENT_EXTRA_KEY_IS_PLAYLIST, false)
            putExtra(INTENT_EXTRA_KEY_MSG_ID, messageId)
            putExtra(INTENT_EXTRA_KEY_CHAT_ID, chatId)
            putExtra(INTENT_EXTRA_KEY_FILE_NAME, name)
            putExtra(INTENT_EXTRA_KEY_HANDLE, handle)
        }

        val mimeType =
            if (fileType.extension == "opus") "audio/*" else fileType.mimeType
        nodeContentUriIntentMapper(intent, contentUri, mimeType, fileType.isSupported)
        launchMediaPlayer(context, intent)
    }

    override suspend fun openMediaPlayerActivity(
        context: Context,
        contentUri: NodeContentUri,
        name: String,
        handle: Long,
        viewType: Int?,
        parentId: Long,
        fileTypeInfo: FileTypeInfo?,
        sortOrder: SortOrder,
        isFolderLink: Boolean,
        isMediaQueueAvailable: Boolean,
        searchedItems: List<Long>?,
        mediaQueueTitle: String?,
        nodeHandles: List<Long>?,
        enableAddToAlbum: Boolean,
    ) {
        val info = fileTypeInfo ?: getFileTypeInfoByNameUseCase(name)
        val intent = mediaPlayerIntentMapper(
            context = context,
            contentUri = contentUri,
            fileTypeInfo = info,
            sortOrder = sortOrder,
            viewType = viewType,
            name = name,
            handle = handle,
            parentHandle = parentId,
            isFolderLink = isFolderLink,
            isMediaQueueAvailable = isMediaQueueAvailable,
            searchedItems = searchedItems,
            mediaQueueTitle = mediaQueueTitle,
            nodeHandles = nodeHandles,
            enableAddToAlbum = enableAddToAlbum,
        )
        launchMediaPlayer(context, intent)
    }

    override fun openSyncs(context: Context) {
        navigateForSingleActivity(
            context = context, singleActivityDestination = SyncListNavKey()
        )
    }


    override fun openNewSync(
        context: Context,
        syncType: SyncType,
        isFromCloudDrive: Boolean,
        remoteFolderHandle: Long?,
        remoteFolderName: String?,
    ) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = SyncNewFolderNavKey(
                syncType = syncType,
                isFromDeviceCenter = !isFromCloudDrive,
                remoteFolderHandle = remoteFolderHandle,
                remoteFolderName = remoteFolderName,
            ),
        )
    }

    override fun openInternalFolderPicker(
        context: Context,
        launcher: ActivityResultLauncher<Intent>,
        initialUri: Uri?,
        isUpload: Boolean,
        parentId: NodeId?,
    ) {
        launcher.launch(
            Intent(context, UploadFolderActivity::class.java).apply {
                data = initialUri
                if (isUpload) {
                    putExtra(
                        UploadFolderActivity.UPLOAD_FOLDER_TYPE,
                        UploadFolderType.SELECT_AND_UPLOAD
                    )
                } else {
                    putExtra(
                        UploadFolderActivity.UPLOAD_FOLDER_TYPE,
                        UploadFolderType.SINGLE_SELECT
                    )
                }
                putExtra(INTENT_EXTRA_KEY_PARENT_NODE_HANDLE, parentId?.longValue ?: -1L)
            }
        )
    }

    override fun openAddContactToShare(
        context: Context,
        launcher: ActivityResultLauncher<Intent>,
        nodeHandles: List<Long>,
    ) {
        applicationScope.launch {
            val isContactComposeFeatureEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
            }.getOrDefault(false)
            val intent = if (isContactComposeFeatureEnabled) {
                AddContactToShareComposeActivity.getIntent(
                    context = context,
                    nodeHandles = nodeHandles,
                )
            } else {
                Intent(context, AddContactActivity::class.java).apply {
                    putExtra(INTENT_EXTRA_KEY_CONTACT_TYPE, CONTACT_TYPE_BOTH)
                    if (nodeHandles.size == 1) {
                        putExtra(AddContactActivity.EXTRA_NODE_HANDLE, nodeHandles.first())
                        putExtra(AddContactActivity.EXTRA_MULTISELECT, 0)
                    } else if (nodeHandles.size > 1) {
                        putExtra(AddContactActivity.EXTRA_NODE_HANDLE, nodeHandles.toLongArray())
                        putExtra(AddContactActivity.EXTRA_MULTISELECT, 1)
                    }
                }
            }
            withContext(mainDispatcher) {
                launcher.launch(intent)
            }
        }
    }

    override fun openSyncMegaFolder(context: Context, handle: Long) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = CloudDriveNavKey(nodeHandle = handle),
        )
    }

    override fun openDeviceCenter(context: Context) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = DeviceCenterNavKey,
        )
    }

    override fun openSelectStopBackupDestinationFromSyncsTab(
        context: Context,
        folderName: String?,
    ) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = SyncSelectStopBackupDestinationNavKey(
                folderName = folderName,
            ),
        )
    }

    override fun openPdfActivity(
        context: Context,
        content: NodeContentUri,
        type: Int?,
        currentFileNode: TypedFileNode,
    ) {
        val pdfIntent = PdfViewerActivity.createIntent(
            context = context,
            nodeHandle = currentFileNode.id.longValue,
            nodeSourceType = type,
        )
        val mimeType = currentFileNode.type.mimeType
        nodeContentUriIntentMapper(
            intent = pdfIntent,
            content = content,
            mimeType = mimeType,
        )
        context.startActivity(pdfIntent)
    }

    override suspend fun openPdfActivity(
        context: Context,
        content: NodeContentUri.LocalContentUri,
        type: Int?,
        nodeId: NodeId,
    ) {
        val pdfIntent = Intent(context, PdfViewerActivity::class.java)
        val mimeType = getFileTypeInfoUseCase(content.file).mimeType
        pdfIntent.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(INTENT_EXTRA_KEY_HANDLE, nodeId.longValue)
            putExtra(INTENT_EXTRA_KEY_INSIDE, true)
            putExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, type)
            putExtra(INTENT_EXTRA_KEY_APP, true)
        }
        nodeContentUriIntentMapper(
            intent = pdfIntent,
            content = content,
            mimeType = mimeType,
        )
        context.startActivity(pdfIntent)
    }

    override fun openPdfViewer(
        context: Context,
        nodeHandle: Long,
        fileName: String,
        mimeType: String,
        content: NodeContentUri,
        nodeSourceType: NodeSourceType,
    ) {
        val (contentUri, isLocalContent, shouldStopHttpServer) = when (content) {
            is NodeContentUri.LocalContentUri -> Triple(content.file.path, true, false)
            is NodeContentUri.RemoteContentUri -> Triple(
                content.url,
                false,
                content.shouldStopHttpSever,
            )
        }
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = PdfViewerNavKey(
                nodeHandle = nodeHandle,
                contentUri = contentUri,
                isLocalContent = isLocalContent,
                shouldStopHttpServer = shouldStopHttpServer,
                nodeSourceType = nodeSourceType,
                mimeType = mimeType,
                title = fileName,
            ),
        )
    }

    override fun openImageViewerActivity(
        context: Context,
        currentFileNode: TypedFileNode,
        nodeSourceType: Int?,
    ) {
        ImagePreviewActivity.createIntent(
            context,
            currentFileNode.id.longValue,
            currentFileNode.parentId.longValue,
            nodeSourceType
        )?.let { intent ->
            context.startActivity(intent)
        }
    }

    override fun openImageViewerForOfflineNode(
        context: Context,
        node: NodeId,
        path: String,
        parentId: Int,
    ) {
        val intent = ImagePreviewActivity.createIntent(
            context = context,
            imageSource = ImagePreviewFetcherSource.OFFLINE,
            menuOptionsSource = ImagePreviewMenuSource.OFFLINE,
            anchorImageNodeId = node,
            params = mapOf(
                OfflineImageNodeFetcher.PATH to path,
                OfflineImageNodeFetcher.PARENT_ID to parentId,
            ),
        )

        context.startActivity(intent)
    }

    override fun openTextEditor(
        context: Context,
        params: OpenTextEditorParams,
    ) {
        when (params) {
            is OpenTextEditorParams.CloudNode -> navigateForSingleActivity(
                context = context,
                singleActivityDestinations = listOf(
                    LegacyTextEditorNavKey(
                        nodeHandle = params.nodeId.longValue,
                        mode = params.mode.value,
                        nodeSourceType = params.nodeSourceType,
                        fileName = params.fileName,
                        fromHome = params.fromHome,
                    )
                ),
            )

            is OpenTextEditorParams.LocalFile -> {
                val navKey = LegacyTextEditorNavKey(
                    localPath = params.localPath,
                    fileName = params.fileName,
                    nodeSourceType = params.nodeSourceType,
                )
                navigateIfInSingleActivity(
                    singleActivityDestination = navKey,
                    legacyNavigation = {
                        withContext(mainDispatcher) {
                            context.startActivity(TextEditorActivity.createIntent(context, navKey))
                        }
                    },
                )
            }

            is OpenTextEditorParams.Chat -> {
                val navKey = LegacyTextEditorNavKey(
                    chatId = params.chatId,
                    messageId = params.messageId,
                )
                navigateIfInSingleActivity(
                    singleActivityDestination = navKey,
                    legacyNavigation = {
                        withContext(mainDispatcher) {
                            context.startActivity(TextEditorActivity.createIntent(context, navKey))
                        }
                    },
                )
            }

            is OpenTextEditorParams.FileLink -> context.startActivity(
                TextEditorActivity.createIntent(
                    context = context,
                    navKey = LegacyTextEditorNavKey(
                        mode = params.mode.value,
                        nodeSourceType = FILE_LINK_ADAPTER,
                        publicUrl = params.urlFileLink,
                        serializedNode = params.serializedNode,
                    ),
                )
            )
        }
    }

    override fun openGetLinkActivity(context: Context, vararg handles: Long) {
        if (handles.isEmpty()) {
            Timber.e("openGetLinkActivity: No handles provided, aborting operation.")
            return
        }

        val handlesList = handles.toList()
        // ShareLinkNavKey, not GetLinkNavKey: the ShareLinkRevamp flag is read by the share-link
        // destination, which falls back to GetLinkNavKey when it is off. Targeting the legacy key
        // here would skip that gate and pin every caller to the old screen.
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = ShareLinkNavKey(handles = handlesList)
        )
    }

    override fun openFileInfoActivity(context: Context, handle: Long) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = FileInfoNavKey(nodeHandle = handle)
        )
    }

    override fun openOfflineFileInfoActivity(
        context: Context,
        handle: String,
    ) {
        navigateForSingleActivity(
            context = context, singleActivityDestination = OfflineInfoNavKey(handle = handle)
        )
    }

    override fun openFileContactListActivity(
        context: Context,
        handle: Long,
        nodeName: String,
    ) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = FileContactInfoNavKey(
                folderHandle = handle,
                folderName = nodeName
            )
        )
    }

    override fun openAuthenticityCredentialsActivity(
        context: Context,
        email: String,
        isIncomingShares: Boolean,
    ) {
        navigateForSingleActivity(
            context = context,
            singleActivityDestination = AuthenticityCredentialsNavKey(
                email = email,
                isIncomingShares = isIncomingShares
            )
        )
    }

    override fun launchUrl(context: Context?, url: String?, appendNoPlansParam: Boolean) {
        context?.launchUrl(url, appendNoPlansParam)
    }

    override fun openTakedownPolicyLink(context: Context) {
        launchUrl(
            context = context,
            url = TAKEDOWN_URL,
        )
    }

    override fun openDisputeTakedownLink(context: Context) {
        launchUrl(
            context = context,
            url = DISPUTE_URL,
        )
    }

    override fun openAchievements(context: Context) {
        navigateForSingleActivity(
            context = context, singleActivityDestination = AchievementNavKey
        )
    }

    override fun openAskForCustomizedPlan(
        context: Context,
        email: String?,
        accountType: AccountType,
    ) {
        AlertsAndWarnings.askForCustomizedPlan(
            context = context,
            myEmail = email,
            accountType = accountType
        )
    }

    override fun openMyAccountActivity(context: Context, flags: Int?) {
        navigateForSingleActivity(
            context = context, singleActivityDestination = MyAccountNavKey()
        )
    }

    override suspend fun <T> getPendingIntentWithDestination(
        context: Context,
        singleActivityDestination: () -> T,
    ): PendingIntent where T : NavKey, T : Parcelable =
        MegaActivity.getPendingIntentWithExtraDestination(context, singleActivityDestination())

    override fun openMediaDiscoveryActivity(
        context: Context,
        folderId: NodeId,
        folderName: String,
        isFromFolderLink: Boolean,
    ) {
        MediaDiscoveryActivity.startMDActivity(
            context = context,
            mediaHandle = folderId.longValue,
            folderName = folderName,
            isFromFolderLink = isFromFolderLink
        )
    }

    override suspend fun sendMessageConsideringSingleActivity(context: Context, message: String) {
        launchMegaActivityIfNeeded(context)
        snackbarEventQueue.queueMessage(message)
    }

    override fun openContactInfoActivity(context: Context, email: String) {
        navigateIfInSingleActivity(
            singleActivityDestination = ContactInfoNavKey(email = email)
        ) {
            val isContactComposeFeatureEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
            }.getOrDefault(false)
            val intent = if (isContactComposeFeatureEnabled) {
                ContactInfoComposeActivity.getIntent(context, email)
            } else {
                Intent(context, ContactInfoActivity::class.java)
                    .apply { putExtra(Constants.NAME, email) }
            }
            context.startActivity(intent)
        }
    }

    override fun openContactInfoActivity(context: Context, chatId: Long) {
        navigateIfInSingleActivity(
            singleActivityDestination = ContactInfoNavKey(chatId = chatId)
        ) {
            val isContactComposeFeatureEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
            }.getOrDefault(false)
            val intent = if (isContactComposeFeatureEnabled) {
                ContactInfoComposeActivity.getIntent(context, chatId)
            } else {
                Intent(context, ContactInfoActivity::class.java)
                    .apply { putExtra(Constants.HANDLE, chatId) }
            }
            context.startActivity(intent)
        }
    }


    override fun openChatSharedFiles(context: Context, chatId: Long) {
        applicationScope.launch {
            val isChatSharedFilesComposeEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ChatSharedFilesCompose)
            }.getOrDefault(false)
            val intent = if (isChatSharedFilesComposeEnabled) {
                SharedFilesComposeActivity.getIntent(context, chatId)
            } else {
                Intent(context, NodeAttachmentHistoryActivity::class.java)
                    .putExtra("chatId", chatId)
            }
            withContext(mainDispatcher) { context.startActivity(intent) }
        }
    }

    override fun openContactAttachmentActivity(context: Context, chatId: Long, msgId: Long) {
        navigateForSingleActivity(
            context = context, singleActivityDestination = ContactAttachmentNavKey(
                chatId = chatId,
                messageId = msgId
            )
        )
    }

    @Suppress("deprecation")
    override fun openAddMeetingParticipantsForResult(
        activity: Activity,
        chatId: Long,
        callUsersLimit: Int?,
        requestCode: Int,
    ) {
        applicationScope.launch {
            val isContactComposeFeatureEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
            }.getOrDefault(false)
            val intent = if (isContactComposeFeatureEnabled) {
                AddParticipantsComposeActivity.getMeetingIntent(
                    context = activity,
                    chatId = chatId,
                )
            } else {
                Intent(activity, AddContactActivity::class.java).apply {
                    putExtra(INTENT_EXTRA_KEY_CONTACT_TYPE, CONTACT_TYPE_MEGA)
                    putExtra(INTENT_EXTRA_KEY_CHAT, true)
                    putExtra(INTENT_EXTRA_IS_FROM_MEETING, true)
                    putExtra(INTENT_EXTRA_KEY_CHAT_ID, chatId)
                    putExtra(INTENT_EXTRA_KEY_MAX_USER, callUsersLimit)
                    putExtra(
                        INTENT_EXTRA_KEY_TOOL_BAR_TITLE,
                        activity.getString(R.string.invite_participants)
                    )
                }
            }
            withContext(mainDispatcher) {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.startActivityForResult(intent, requestCode)
                }
            }
        }
    }

    @Suppress("deprecation")
    override fun openAddChatParticipantsForResult(
        activity: Activity,
        chatId: Long,
        requestCode: Int,
    ) {
        applicationScope.launch {
            val isContactComposeFeatureEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
            }.getOrDefault(false)
            val intent = if (isContactComposeFeatureEnabled) {
                AddParticipantsComposeActivity.getChatIntent(
                    context = activity,
                    chatId = chatId,
                )
            } else {
                Intent(activity, AddContactActivity::class.java).apply {
                    putExtra(INTENT_EXTRA_KEY_CONTACT_TYPE, CONTACT_TYPE_MEGA)
                    putExtra(INTENT_EXTRA_KEY_CHAT, true)
                    putExtra(INTENT_EXTRA_KEY_CHAT_ID, chatId)
                    putExtra(
                        INTENT_EXTRA_KEY_TOOL_BAR_TITLE,
                        activity.getString(R.string.add_participants_menu_item)
                    )
                }
            }
            withContext(mainDispatcher) {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.startActivityForResult(intent, requestCode)
                }
            }
        }
    }

    override fun openAddChatParticipantsForResult(
        context: Context,
        launcher: ActivityResultLauncher<Intent>,
        chatId: Long,
    ) {
        applicationScope.launch {
            val isContactComposeFeatureEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
            }.getOrDefault(false)
            val intent = if (isContactComposeFeatureEnabled) {
                AddParticipantsComposeActivity.getChatIntent(
                    context = context,
                    chatId = chatId,
                )
            } else {
                Intent(context, AddContactActivity::class.java).apply {
                    putExtra(INTENT_EXTRA_KEY_CONTACT_TYPE, CONTACT_TYPE_MEGA)
                    putExtra(INTENT_EXTRA_KEY_CHAT, true)
                    putExtra(INTENT_EXTRA_KEY_CHAT_ID, chatId)
                    putExtra(
                        INTENT_EXTRA_KEY_TOOL_BAR_TITLE,
                        context.getString(R.string.add_participants_menu_item)
                    )
                }
            }
            withContext(mainDispatcher) {
                launcher.launch(intent)
            }
        }
    }

    override fun openAddContactsForResult(
        context: Context,
        launcher: ActivityResultLauncher<Intent>,
        preselectedHandles: List<Long>,
        preselectedEmails: List<String>,
    ) {
        applicationScope.launch {
            val isContactComposeFeatureEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
            }.getOrDefault(false)
            val intent = if (isContactComposeFeatureEnabled) {
                AddContactsComposeActivity.getIntent(
                    context = context,
                    preselectedHandles = preselectedHandles,
                )
            } else {
                Intent(context, AddContactActivity::class.java).apply {
                    putExtra(INTENT_EXTRA_KEY_CONTACT_TYPE, CONTACT_TYPE_MEGA)
                    putStringArrayListExtra(
                        Constants.INTENT_EXTRA_KEY_CONTACTS_SELECTED,
                        ArrayList(preselectedEmails),
                    )
                    putExtra(INTENT_EXTRA_KEY_CHAT, true)
                    putExtra(
                        INTENT_EXTRA_KEY_TOOL_BAR_TITLE,
                        context.getString(R.string.add_participants_menu_item),
                    )
                }
            }
            withContext(mainDispatcher) {
                launcher.launch(intent)
            }
        }
    }

    @Suppress("deprecation")
    override fun openCreateGroupChatForResult(
        activity: Activity,
        requestCode: Int,
        allowEmptyGroup: Boolean,
    ) {
        applicationScope.launch {
            val intent = createGroupChatIntent(activity, allowEmptyGroup)
            withContext(mainDispatcher) {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.startActivityForResult(intent, requestCode)
                }
            }
        }
    }

    override fun openCreateGroupChatForResult(
        context: Context,
        launcher: ActivityResultLauncher<Intent>,
        allowEmptyGroup: Boolean,
    ) {
        applicationScope.launch {
            val intent = createGroupChatIntent(context, allowEmptyGroup)
            withContext(mainDispatcher) {
                launcher.launch(intent)
            }
        }
    }

    private suspend fun createGroupChatIntent(
        context: Context,
        allowEmptyGroup: Boolean,
    ): Intent {
        val isContactComposeFeatureEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
        }.getOrDefault(false)
        return if (isContactComposeFeatureEnabled) {
            CreateGroupChatComposeActivity.getIntent(context, allowEmptyGroup = allowEmptyGroup)
        } else {
            Intent(context, AddContactActivity::class.java).apply {
                putExtra(INTENT_EXTRA_KEY_CONTACT_TYPE, CONTACT_TYPE_MEGA)
                putExtra(AddContactActivity.EXTRA_ONLY_CREATE_GROUP, true)
                if (allowEmptyGroup) {
                    putExtra(AddContactActivity.EXTRA_IS_START_CONVERSATION, true)
                }
            }
        }
    }

    override fun openNewChatForResult(
        activity: Activity,
        requestCode: Int,
    ) {
        applicationScope.launch {
            val intent = newChatIntent(activity)
            withContext(mainDispatcher) {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.startActivityForResult(intent, requestCode)
                }
            }
        }
    }

    override fun openNewChatForResult(
        context: Context,
        launcher: ActivityResultLauncher<Intent>,
    ) {
        applicationScope.launch {
            val intent = newChatIntent(context)
            withContext(mainDispatcher) {
                launcher.launch(intent)
            }
        }
    }

    private suspend fun newChatIntent(context: Context): Intent {
        val isContactComposeFeatureEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
        }.getOrDefault(false)
        return if (isContactComposeFeatureEnabled) {
            NewChatComposeActivity.getIntent(context)
        } else {
            Intent(context, AddContactActivity::class.java).apply {
                putExtra(INTENT_EXTRA_KEY_CONTACT_TYPE, CONTACT_TYPE_MEGA)
            }
        }
    }

    override fun openHomeScreen(context: Context) {
        navigateForSingleActivity(context, HomeScreensNavKey())
    }
}
