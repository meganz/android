package mega.privacy.android.feature.zipbrowser.presentation.preview

import android.annotation.SuppressLint
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.triggered
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.feature.zipbrowser.presentation.preview.model.ZipEntryPreviewUiState
import mega.privacy.android.feature.zipbrowser.presentation.preview.model.ZipPreviewPageState
import mega.privacy.android.feature.zipbrowser.presentation.preview.view.ZipEntryPreviewPager
import mega.privacy.android.feature.zipbrowser.presentation.preview.view.ZipPasswordDialog
import mega.privacy.android.navigation.contract.NavigationHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.model.menu.MenuAction
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.rememberSingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.menu.CopyToMegaMenuAction
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.navigation.destination.contentKey

/**
 * Registers the entry preview. Opening a file pushes onto the same back stack as the listing, so
 * closing the preview returns to the folder it was opened from.
 */
fun EntryProviderScope<NavKey>.zipEntryPreviewScreen(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
) {
    entry<ZipEntryPreviewNavKey>(clazzContentKey = ZipEntryPreviewNavKey::contentKey) { key ->
        val viewModel = hiltViewModel<ZipEntryPreviewViewModel, ZipEntryPreviewViewModel.Factory>(
            creationCallback = { factory ->
                factory.create(
                    ZipEntryPreviewViewModel.Args(
                        archivePath = key.zipFilePath,
                        entryPath = key.entryPath,
                    )
                )
            }
        )

        // The page's actions are the listing's, run by the same handlers the options sheet uses.
        val nodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { factory -> factory.create(NodeSourceType.ZIP_BROWSER) }
            )
        val nodeActionHandler = rememberSingleNodeActionHandler(
            viewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
        )
        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            nodeActionHandler = nodeActionHandler,
            onTransfer = transferHandler::setTransferEvent,
        )

        ZipEntryPreviewScreen(
            viewModel = viewModel,
            onBack = navigationHandler::back,
            onEntryAction = nodeActionHandler::invoke,
        )
    }
}

@SuppressLint("ComposeModifierMissing")
@Composable
private fun ZipEntryPreviewScreen(
    viewModel: ZipEntryPreviewViewModel,
    onBack: () -> Unit,
    onEntryAction: (MenuAction, ZipEntryTypedFileNode) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ZipEntryPreviewContent(
        uiState = uiState,
        onBack = onBack,
        onEntryAction = onEntryAction,
        onPageSettled = viewModel::onPageSettled,
        onRetry = viewModel::retry,
        onDecodeFailed = viewModel::onPageDecodeFailed,
        onDamagedEntryEventConsumed = viewModel::onDamagedEntryEventConsumed,
        onPasswordEntered = viewModel::onPasswordEntered,
        onPasswordPromptDismissed = viewModel::onPasswordPromptDismissed,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ZipEntryPreviewContent(
    uiState: ZipEntryPreviewUiState,
    onBack: () -> Unit,
    onEntryAction: (MenuAction, ZipEntryTypedFileNode) -> Unit,
    onPageSettled: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDecodeFailed: (String) -> Unit,
    onDamagedEntryEventConsumed: () -> Unit,
    onPasswordEntered: (CharArray) -> Unit,
    onPasswordPromptDismissed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entryPaths = uiState.entryPaths
    val pagerState = rememberPagerState(
        initialPage = uiState.initialPageIndex,
        pageCount = { entryPaths.size },
    )
    val currentEntry = entryPaths.getOrNull(pagerState.currentPage)
    val currentNode = currentEntry?.let { uiState.entryNodes[it] }

    MegaScaffold(
        modifier = modifier,
        topBar = {
            MegaTopAppBar(
                modifier = Modifier.testTag(ZIP_PREVIEW_APP_BAR_TAG),
                title = currentEntry?.substringAfterLast('/').orEmpty(),
                subtitle = pluralStringResource(
                    sharedR.plurals.zip_browser_preview_position,
                    entryPaths.size,
                    pagerState.currentPage + 1,
                    entryPaths.size,
                ),
                navigationType = AppBarNavigationType.Back(onBack),
                actions = currentNode?.let { node ->
                    PAGE_ACTIONS.map { action ->
                        MenuActionWithClick(action) { onEntryAction(action, node) }
                    }
                }.orEmpty(),
            )
        },
        content = { innerPadding ->
            ZipEntryPreviewPager(
                modifier = Modifier.padding(innerPadding),
                pagerState = pagerState,
                entryPaths = entryPaths,
                pages = uiState.pages,
                fileTypes = uiState.fileTypes,
                onPageSettled = onPageSettled,
                onRetry = onRetry,
                onDecodeFailed = onDecodeFailed,
            )
        },
    )

    (uiState.damagedEntryEvent as? StateEventWithContentTriggered)?.let { event ->
        BasicDialog(
            modifier = Modifier.testTag(ZIP_PREVIEW_DAMAGED_DIALOG_TAG),
            title = stringResource(sharedR.string.zip_browser_preview_damaged_dialog_title),
            description = stringResource(
                sharedR.string.zip_browser_preview_damaged_dialog_message,
                event.content,
            ),
            positiveButtonText = stringResource(sharedR.string.general_ok_only),
            onPositiveButtonClicked = onDamagedEntryEventConsumed,
            onDismiss = onDamagedEntryEventConsumed,
        )
    }

    if (uiState.passwordPromptEvent == triggered) {
        ZipPasswordDialog(
            onPasswordEntered = onPasswordEntered,
            onDismiss = onPasswordPromptDismissed,
            isPasswordIncorrect = uiState.pages.values.any {
                it is ZipPreviewPageState.Failed && it.cause == ZipArchiveException.WrongPassword
            },
        )
    }
}

private val PAGE_ACTIONS = listOf(DownloadMenuAction(), CopyToMegaMenuAction())

internal const val ZIP_PREVIEW_APP_BAR_TAG = "zip_entry_preview:app_bar"
internal const val ZIP_PREVIEW_DAMAGED_DIALOG_TAG = "zip_entry_preview:damaged_dialog"
