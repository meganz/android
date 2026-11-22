package mega.privacy.android.app.textEditor

import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.flow.drop
import mega.privacy.android.app.R
import mega.privacy.android.app.utils.Constants.FILE_LINK_ADAPTER
import mega.privacy.android.app.utils.Constants.FOLDER_LINK_ADAPTER
import mega.privacy.android.app.utils.Constants.FROM_CHAT
import mega.privacy.android.app.utils.Constants.OFFLINE_ADAPTER
import mega.privacy.android.app.utils.Constants.VERSIONS_ADAPTER
import mega.privacy.android.app.utils.Constants.ZIP_ADAPTER
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.buildDownloadAwareActionHandler
import mega.privacy.android.core.nodecomponents.action.rememberSingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.dialog.delete.MoveToRubbishOrDeleteDialogArgs
import mega.privacy.android.core.nodecomponents.dialog.delete.MoveToRubbishOrDeleteDialogResult
import mega.privacy.android.core.nodecomponents.mapper.ViewTypeToNodeSourceTypeMapper
import mega.privacy.android.core.nodecomponents.menu.menuaction.EditMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.LeaveShareMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.MoveMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveShareDropdownMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveShareMenuAction
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetResult
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.entity.texteditor.textEditorModeFromValue
import mega.privacy.android.feature.texteditor.presentation.TextEditorComposeViewModel
import mega.privacy.android.feature.texteditor.presentation.TextEditorScreen
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.navOptions
import mega.privacy.android.navigation.destination.CreateAccountNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.LoginNavKey
import mega.privacy.android.navigation.setPendingDeepLink
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.INCOMING_SHARES_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.RUBBISH_BIN_ADAPTER
import mega.privacy.android.shared.nodes.sheet.PublicLinkAuthAlertBottomSheet
import mega.privacy.android.shared.nodes.sheet.PublicLinkType
import nz.mega.sdk.MegaApiJava
import java.io.File

/**
 * Returns true when the node options bottom sheet result indicates the editor should close
 * immediately because the node may no longer be valid (moved, link removed, share removed).
 * Non-destructive actions (share, label, download, etc.) keep the editor open.
 *
 * Move-to-Rubbish and Delete-Permanently route through a confirmation dialog and are NOT
 * closed here — the editor closes when the dialog publishes
 * [MoveToRubbishOrDeleteDialogArgs.RESULT] (see the monitor in [TextEditorComposeContent]).
 */
internal fun shouldCloseTextEditorOnNodeOptionsResult(
    result: NodeOptionsBottomSheetResult?,
): Boolean = when (result?.action) {
    is RemoveMenuAction,
    is MoveMenuAction,
    is LeaveShareMenuAction,
    is RemoveShareMenuAction,
    is RemoveShareDropdownMenuAction -> true
    else -> false
}

/** True when adapter is rubbish bin, offline, folder link, zip, file link, chat, or versions (hides Get Link and Edit). */
private fun inExcludedAdapterForGetLinkAndEdit(nodeSourceType: Int?): Boolean {
    if (nodeSourceType == null) return false
    return nodeSourceType in setOf(
        RUBBISH_BIN_ADAPTER,
        OFFLINE_ADAPTER,
        FOLDER_LINK_ADAPTER,
        ZIP_ADAPTER,
        FILE_LINK_ADAPTER,
        FROM_CHAT,
        VERSIONS_ADAPTER,
    )
}

/** True when Download should be shown for this source type (not offline, not rubbish bin). */
private fun shouldShowDownload(nodeSourceType: Int?): Boolean {
    if (nodeSourceType == null) return true
    return nodeSourceType != OFFLINE_ADAPTER && nodeSourceType != RUBBISH_BIN_ADAPTER
}

/**
 * True when Share should be shown for this source type.
 * Rubbish bin hides Share (only Remove + line numbers);
 * also hidden for folder link, versions, incoming shares, chat, and zip entries.
 */
internal fun shouldShowShare(nodeSourceType: Int?): Boolean {
    if (nodeSourceType == null) return true
    return nodeSourceType !in setOf(
        RUBBISH_BIN_ADAPTER,
        FOLDER_LINK_ADAPTER,
        VERSIONS_ADAPTER,
        INCOMING_SHARES_ADAPTER,
        FROM_CHAT,
        ZIP_ADAPTER,
    )
}

/** True when Send to chat should be shown (cloud opens only; hidden for rubbish, versions, links, chat, offline). */
internal fun shouldShowSendToChat(nodeSourceType: Int?): Boolean {
    if (nodeSourceType == null) return true
    return nodeSourceType !in setOf(
        RUBBISH_BIN_ADAPTER,
        VERSIONS_ADAPTER,
        FOLDER_LINK_ADAPTER,
        FILE_LINK_ADAPTER,
        FROM_CHAT,
        OFFLINE_ADAPTER,
    )
}

/**
 * True when the editor offers the node options sheet. Chat attachments and public links are
 * included, because the sheet resolves them from the chat message or the link.
 */
internal fun shouldShowNodeOptions(navKey: LegacyTextEditorNavKey): Boolean =
    navKey.localPath == null && textEditorModeFromValue(navKey.mode) != TextEditorMode.Create

/** True when the open node lives behind a public link, so the sheet must resolve it publicly. */
internal fun isPublicLinkEditor(navKey: LegacyTextEditorNavKey): Boolean =
    navKey.publicUrl != null || navKey.nodeSourceType == FOLDER_LINK_ADAPTER

/**
 * Builds [TextEditorComposeViewModel.Args] from [navKey].
 */
internal fun buildTextEditorViewModelArgs(
    navKey: LegacyTextEditorNavKey,
): TextEditorComposeViewModel.Args {
    val nodeSourceType = navKey.nodeSourceType
    return when {
        navKey.chatId != null && navKey.messageId != null ->
            TextEditorComposeViewModel.Args(
                nodeHandle = MegaApiJava.INVALID_HANDLE,
                mode = TextEditorMode.View,
                fileName = null,
                inExcludedAdapterForGetLinkAndEdit = true,
                showDownload = true,
                showShare = false,
                showSendToChat = false,
                chatId = navKey.chatId,
                messageId = navKey.messageId,
            )
        navKey.localPath != null -> {
            val sourceType = nodeSourceType ?: OFFLINE_ADAPTER
            TextEditorComposeViewModel.Args(
                nodeHandle = MegaApiJava.INVALID_HANDLE,
                mode = TextEditorMode.View,
                fileName = navKey.fileName ?: "",
                inExcludedAdapterForGetLinkAndEdit = inExcludedAdapterForGetLinkAndEdit(sourceType),
                showDownload = shouldShowDownload(sourceType),
                showShare = shouldShowShare(sourceType),
                showSendToChat = false,
                localPath = navKey.localPath,
            )
        }
        // Folder link and file link are routed as distinct cases by source type. Folder link is
        // matched first so it is resolved via the folder API by handle (isFolderLink), and never
        // as a public file node through the publicUrl branch — which would call getPublicNode()
        // on a folder URL and throw PublicNodeException.
        nodeSourceType == FOLDER_LINK_ADAPTER -> cloudNodeArgs(navKey, isFolderLink = true)
        // File link: resolved from its public URL via getPublicNode().
        navKey.publicUrl != null ->
            TextEditorComposeViewModel.Args(
                nodeHandle = navKey.nodeHandle ?: MegaApiJava.INVALID_HANDLE,
                mode = textEditorModeFromValue(navKey.mode),
                fileName = navKey.fileName,
                inExcludedAdapterForGetLinkAndEdit = true,
                showDownload = true,
                showShare = true,
                showSendToChat = false,
                publicUrl = navKey.publicUrl,
            )
        // Regular Cloud Drive / shares / rubbish node.
        else -> cloudNodeArgs(navKey, isFolderLink = false)
    }
}

/**
 * Builds [TextEditorComposeViewModel.Args] for a Cloud Drive node or a folder-link node. Both share
 * the same source-type-derived menu visibility and differ only by [isFolderLink], which makes the
 * ViewModel resolve the node via the folder API (folder link) instead of the main API (Cloud Drive).
 */
private fun cloudNodeArgs(
    navKey: LegacyTextEditorNavKey,
    isFolderLink: Boolean,
): TextEditorComposeViewModel.Args {
    val nodeSourceType = navKey.nodeSourceType
    return TextEditorComposeViewModel.Args(
        nodeHandle = navKey.nodeHandle ?: MegaApiJava.INVALID_HANDLE,
        mode = textEditorModeFromValue(navKey.mode),
        fileName = navKey.fileName,
        inExcludedAdapterForGetLinkAndEdit = inExcludedAdapterForGetLinkAndEdit(nodeSourceType),
        showDownload = shouldShowDownload(nodeSourceType),
        showShare = shouldShowShare(nodeSourceType),
        showSendToChat = shouldShowSendToChat(nodeSourceType),
        fromHome = navKey.fromHome,
        isFolderLink = isFolderLink,
    )
}

/**
 * Text editor destination. Renders the Compose [TextEditorScreen].
 * Tapping More opens the Node Options Bottom Sheet (cloud node or public link). When the user deletes or
 * moves the node (Navigation or most Transfer results), the editor is closed; preview/Open-with
 * downloads stay on the editor and forward the transfer.
 */
fun EntryProviderScope<NavKey>.legacyTextEditorScreen(
    navigationHandler: NavigationHandler,
    viewTypeToNodeSourceTypeMapper: ViewTypeToNodeSourceTypeMapper,
    transferHandler: TransferHandler,
) {
    entry<LegacyTextEditorNavKey> { key ->
        TextEditorEntry(
            navKey = key,
            navigationHandler = navigationHandler,
            viewTypeToNodeSourceTypeMapper = viewTypeToNodeSourceTypeMapper,
            transferHandler = transferHandler,
        )
    }
}

@Composable
private fun TextEditorEntry(
    navKey: LegacyTextEditorNavKey,
    navigationHandler: NavigationHandler,
    viewTypeToNodeSourceTypeMapper: ViewTypeToNodeSourceTypeMapper,
    transferHandler: TransferHandler,
) {
    TextEditorComposeContent(
        navKey = navKey,
        navigationHandler = navigationHandler,
        removeDestination = navigationHandler::back,
        transferHandler = transferHandler,
        viewTypeToNodeSourceTypeMapper = viewTypeToNodeSourceTypeMapper,
    )
}

@Composable
private fun TextEditorComposeContent(
    navKey: LegacyTextEditorNavKey,
    navigationHandler: NavigationHandler,
    removeDestination: () -> Unit,
    transferHandler: TransferHandler,
    viewTypeToNodeSourceTypeMapper: ViewTypeToNodeSourceTypeMapper,
) {
    val args = remember(navKey) {
        buildTextEditorViewModelArgs(navKey)
    }

    val viewModel =
        hiltViewModel<TextEditorComposeViewModel, TextEditorComposeViewModel.Factory> { factory ->
            factory.create(args)
        }

    val isFromChat = navKey.chatId != null && navKey.messageId != null
    val nodeSourceType = if (isFromChat) {
        NodeSourceType.CHAT
    } else {
        viewTypeToNodeSourceTypeMapper(navKey.nodeSourceType)
    }
    val showNodeOptions = shouldShowNodeOptions(navKey)
    val isPublicLink = isPublicLinkEditor(navKey)

    val uiState = viewModel.uiState.collectAsStateWithLifecycle()

    if (showNodeOptions) {
        val nodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(nodeSourceType) }
            )
        val nodeActionHandler = rememberSingleNodeActionHandler(
            viewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            onDeferredAction = { action, executeAction ->
                if (action is EditMenuAction) {
                    viewModel.setEditMode()
                } else {
                    executeAction()
                }
            },
        )
        // The editor has no transfers widget, so Download shows the "Downloading" snackbar.
        val downloadAwareActionHandler =
            remember(nodeActionHandler, nodeOptionsActionViewModel) {
                buildDownloadAwareActionHandler(
                    delegate = nodeActionHandler,
                    onDownload = { node ->
                        nodeOptionsActionViewModel.updateSelectedNodes(listOf(node))
                        nodeOptionsActionViewModel.downloadNode(withStartMessage = true)
                    },
                )
            }
        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            nodeActionHandler = downloadAwareActionHandler,
            onTransfer = transferHandler::setTransferEvent,
            onNavResultConsumed = { result ->
                if (shouldCloseTextEditorOnNodeOptionsResult(result)) {
                    removeDestination()
                }
            },
        )

        TextEditorSaveToMegaLoginPrompt(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            resumeUrl = navKey.publicUrl ?: navKey.folderLinkUrl,
        )

        // Close the editor when the user confirms the Move to Rubbish / Delete dialog.
        // The result key is shared across the app (other screens use the same dialog and may
        // not clear it after consumption), so we (a) clear any stale value on entry and (b)
        // drop the StateFlow's sticky replay so the editor only reacts to a value produced
        // during this composition's lifetime.
        LaunchedEffect(navigationHandler) {
            navigationHandler.clearResult(MoveToRubbishOrDeleteDialogArgs.RESULT)
        }
        val moveToRubbishResult by remember(navigationHandler) {
            navigationHandler
                .monitorResult<MoveToRubbishOrDeleteDialogResult?>(MoveToRubbishOrDeleteDialogArgs.RESULT)
                .drop(1)
        }.collectAsStateWithLifecycle(null)
        LaunchedEffect(moveToRubbishResult) {
            if (moveToRubbishResult == null) return@LaunchedEffect
            navigationHandler.clearResult(MoveToRubbishOrDeleteDialogArgs.RESULT)
            removeDestination()
        }
    }
    // LegacyTextEditorNavKey has no nodeHandle for a chat file; use the one the editor resolved.
    val nodeHandle = if (isFromChat) {
        uiState.value.nodeHandle
    } else {
        navKey.nodeHandle ?: MegaApiJava.INVALID_HANDLE
    }
    val onOpenNodeOptions: (() -> Unit)? = if (showNodeOptions) {
        remember(
            navKey,
            nodeHandle,
            nodeSourceType,
            navigationHandler,
            isPublicLink,
        ) {
            {
                navigationHandler.navigate(
                    NodeOptionsBottomSheetNavKey(
                        nodeHandle = nodeHandle,
                        nodeSourceType = nodeSourceType,
                        chatId = navKey.chatId,
                        msgId = navKey.messageId,
                        // A link node is not in the account; the sheet resolves it from these.
                        publicLinkUrl = navKey.publicUrl,
                        serializedData = navKey.serializedNode,
                        // Links offer only two options, so half-screen would collapse at once.
                        partiallyExpand = !isPublicLink,
                    ),
                    navOptions { dropIfAlreadyShown = true },
                )
            }
        }
    } else {
        null
    }

    val context = LocalContext.current
    val onShare: (String?, String?) -> Unit = remember {
        { localPath, fileName ->
            if (!localPath.isNullOrBlank()) {
                val file = File(localPath)
                if (file.exists()) {
                    val name = fileName?.ifBlank { null } ?: file.name
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.providers.fileprovider",
                        file,
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "*/*"
                        putParcelableArrayListExtra(
                            Intent.EXTRA_STREAM,
                            arrayListOf(uri),
                        )
                        putExtra(Intent.EXTRA_SUBJECT, name)
                        addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }
                    context.startActivity(
                        Intent.createChooser(
                            shareIntent,
                            context.getString(R.string.context_share),
                        )
                    )
                }
            }
        }
    }

    TextEditorScreen(
        viewModel = viewModel,
        onBack = removeDestination,
        onOpenNodeOptions = onOpenNodeOptions.takeUnless { uiState.value.isLoading },
        onTransfer = { transferHandler.setTransferEvent(it) },
        onShare = onShare,
    )
}

/**
 * Prompts sign in / sign up when a logged-out user taps Save to MEGA, as the file link and PDF
 * viewer screens do.
 *
 * @param resumeUrl link reopened after authentication so the user can tap Save again.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextEditorSaveToMegaLoginPrompt(
    nodeOptionsActionViewModel: NodeOptionsActionViewModel,
    navigationHandler: NavigationHandler,
    resumeUrl: String?,
) {
    val activity = LocalActivity.current
    val nodeActionState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()
    var showLoginRequiredSheet by rememberSaveable { mutableStateOf(false) }

    EventEffect(
        event = nodeActionState.loginRequiredEvent,
        onConsumed = nodeOptionsActionViewModel::resetLoginRequiredEvent,
    ) {
        showLoginRequiredSheet = true
    }

    if (!showLoginRequiredSheet) return

    val stashPendingDeepLink: () -> Unit = {
        resumeUrl?.let { activity.setPendingDeepLink(it) }
    }
    PublicLinkAuthAlertBottomSheet(
        // Always File: the editor imports the open text file, never the folder that contains it.
        type = PublicLinkType.File,
        onSignupClicked = {
            showLoginRequiredSheet = false
            stashPendingDeepLink()
            navigationHandler.navigate(CreateAccountNavKey())
        },
        onLoginClicked = {
            showLoginRequiredSheet = false
            stashPendingDeepLink()
            navigationHandler.navigate(LoginNavKey())
        },
        onDismissSheet = { showLoginRequiredSheet = false },
    )
}
