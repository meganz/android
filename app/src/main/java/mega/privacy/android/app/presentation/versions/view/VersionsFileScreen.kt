package mega.privacy.android.app.presentation.versions.view

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.indicators.LargeInfiniteSpinnerIndicator
import mega.android.core.ui.components.toolbar.ForceRiceTopAppBarEffect
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.transfers.starttransfer.StartDownloadViewModel
import mega.privacy.android.app.presentation.transfers.starttransfer.view.StartTransferComponent
import mega.privacy.android.app.presentation.versions.VersionsFileComposeViewModel
import mega.privacy.android.app.presentation.versions.model.VersionsDialogState
import mega.privacy.android.app.presentation.versions.model.VersionsFileUiState
import mega.privacy.android.app.presentation.versions.model.VersionsMessage
import mega.privacy.android.app.presentation.versions.opener.VersionFileOpener
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.shares.AccessPermission

/**
 * The versions screen. It collects the state of [viewModel] and runs its events.
 *
 * @param viewModel The ViewModel of the screen
 * @param versionFileOpener Opens a version in its viewer
 * @param onBackPressed Called when the user leaves the screen with the back button of the top bar
 * @param onFinish Called when the screen must close
 * @param onDeleteHistoryResult Called with the id of the file when the user confirmed the deletion
 * of its version history. The caller must close the screen with the result.
 * @param startDownloadViewModel Starts the download of versions. It is the same download path as
 * the legacy screen, so that the download behaviour does not change.
 */
@Composable
fun VersionsFileScreen(
    viewModel: VersionsFileComposeViewModel,
    versionFileOpener: VersionFileOpener,
    onBackPressed: () -> Unit,
    onFinish: () -> Unit,
    onDeleteHistoryResult: (NodeId) -> Unit,
    @Suppress("DEPRECATION") startDownloadViewModel: StartDownloadViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val transferTriggerEvent by startDownloadViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    VersionsFileScreenContent(
        uiState = uiState,
        onBackPressed = onBackPressed,
        onItemClicked = viewModel::onItemClicked,
        onItemLongClicked = viewModel::onItemLongClicked,
        onMoreClicked = viewModel::onMoreClicked,
        onSelectClicked = viewModel::selectAll,
        onDeleteHistoryClicked = viewModel::onDeleteHistoryClicked,
        onSelectAllClicked = viewModel::selectAll,
        onClearSelectionClicked = viewModel::clearSelection,
        onSelectionDownloadClicked = viewModel::onSelectionDownloadClicked,
        onSelectionRevertClicked = viewModel::onSelectionRevertClicked,
        onSelectionDeleteClicked = viewModel::onSelectionDeleteClicked,
        onSheetDownloadClicked = viewModel::onSheetDownloadClicked,
        onSheetRevertClicked = viewModel::onSheetRevertClicked,
        onSheetDeleteClicked = viewModel::onSheetDeleteClicked,
        onOptionsSheetDismissed = viewModel::onOptionsSheetDismissed,
        onDeleteVersionsConfirmed = viewModel::onDeleteVersionsConfirmed,
        onRevertPermissionConfirmed = viewModel::onRevertPermissionConfirmed,
        onDeleteHistoryConfirmed = viewModel::onDeleteHistoryConfirmed,
        onDialogDismissed = viewModel::onDialogDismissed,
        onMessageEventConsumed = viewModel::onMessageEventConsumed,
    )

    StartTransferComponent(
        event = transferTriggerEvent,
        onConsumeEvent = startDownloadViewModel::consumeDownloadEvent,
    )

    EventEffect(
        event = uiState.openFileEvent,
        onConsumed = viewModel::onOpenFileEventConsumed,
    ) { action ->
        if (!versionFileOpener.open(context, action)) viewModel.onOpenFileFailed(action)
    }
    EventEffect(
        event = uiState.downloadEvent,
        onConsumed = viewModel::onDownloadEventConsumed,
    ) { ids ->
        startDownloadViewModel.onDownloadClicked(nodeIds = ids, withStartMessage = true)
    }
    EventEffect(
        event = uiState.finishEvent,
        onConsumed = viewModel::onFinishEventConsumed,
        action = onFinish,
    )
    EventEffect(
        event = uiState.deleteHistoryResultEvent,
        onConsumed = viewModel::onDeleteHistoryResultEventConsumed,
        action = onDeleteHistoryResult,
    )
}

/**
 * The content of the versions screen: the top bar, the list of versions with the section headers,
 * the dialogs, the options bottom sheet and the messages. The layout is the same as the legacy
 * `activity_versions_file` screen.
 *
 * @param uiState The state of the screen
 * @param onBackPressed Called when the back button of the top bar is clicked outside selection mode
 * @param onItemClicked Called when a version is clicked
 * @param onItemLongClicked Called when a version is long-clicked
 * @param onMoreClicked Called when the more button of a version is clicked
 * @param onSelectClicked Called when Select of the top bar is clicked
 * @param onDeleteHistoryClicked Called when Delete version history of the top bar is clicked
 * @param onSelectAllClicked Called when Select all of the selection top bar is clicked
 * @param onClearSelectionClicked Called when the selection mode must end: the back button of the
 * selection top bar, Clear selection, or the system back in selection mode
 * @param onSelectionDownloadClicked Called when Download of the selection top bar is clicked
 * @param onSelectionRevertClicked Called when Revert of the selection top bar is clicked
 * @param onSelectionDeleteClicked Called when Remove of the selection top bar is clicked
 * @param onSheetDownloadClicked Called when Download of the options bottom sheet is clicked
 * @param onSheetRevertClicked Called when Revert of the options bottom sheet is clicked
 * @param onSheetDeleteClicked Called when Delete of the options bottom sheet is clicked
 * @param onOptionsSheetDismissed Called when the options bottom sheet is dismissed
 * @param onDeleteVersionsConfirmed Called when the deletion of versions is confirmed
 * @param onRevertPermissionConfirmed Called when the user accepts to create a new file from the
 * version
 * @param onDeleteHistoryConfirmed Called when the deletion of the version history is confirmed
 * @param onDialogDismissed Called when a dialog is cancelled or dismissed
 * @param onMessageEventConsumed Called after the message of [VersionsFileUiState.messageEvent] is
 * shown
 * @param modifier [Modifier]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionsFileScreenContent(
    uiState: VersionsFileUiState,
    onBackPressed: () -> Unit,
    onItemClicked: (NodeId) -> Unit,
    onItemLongClicked: (NodeId) -> Unit,
    onMoreClicked: (NodeId) -> Unit,
    onSelectClicked: () -> Unit,
    onDeleteHistoryClicked: () -> Unit,
    onSelectAllClicked: () -> Unit,
    onClearSelectionClicked: () -> Unit,
    onSelectionDownloadClicked: () -> Unit,
    onSelectionRevertClicked: () -> Unit,
    onSelectionDeleteClicked: () -> Unit,
    onSheetDownloadClicked: () -> Unit,
    onSheetRevertClicked: () -> Unit,
    onSheetDeleteClicked: () -> Unit,
    onOptionsSheetDismissed: () -> Unit,
    onDeleteVersionsConfirmed: () -> Unit,
    onRevertPermissionConfirmed: () -> Unit,
    onDeleteHistoryConfirmed: () -> Unit,
    onDialogDismissed: () -> Unit,
    onMessageEventConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = uiState.isInSelectionMode, onBack = onClearSelectionClicked)

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = modifier
            .fillMaxSize()
            .testTag(VERSIONS_FILE_SCREEN_TAG),
        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
        scrollToHideBehavior = null,
        topBar = {
            if (uiState.isInSelectionMode) {
                VersionsSelectionTopBar(
                    selectedCount = uiState.selectedIds.size,
                    showDownload = uiState.showDownload,
                    showRevert = uiState.showRevert,
                    showDelete = uiState.showDelete,
                    showSelectAll = uiState.showSelectAll,
                    showClearSelection = true,
                    onExitSelectionClicked = onClearSelectionClicked,
                    onDownloadClicked = onSelectionDownloadClicked,
                    onRevertClicked = onSelectionRevertClicked,
                    onDeleteClicked = onSelectionDeleteClicked,
                    onSelectAllClicked = onSelectAllClicked,
                    onClearSelectionClicked = onClearSelectionClicked,
                )
            } else {
                VersionsTopBar(
                    showDeleteHistory = uiState.showDeleteHistory,
                    showSelect = uiState.showSelect,
                    onBackPressed = onBackPressed,
                    onDeleteHistoryClicked = onDeleteHistoryClicked,
                    onSelectClicked = onSelectClicked,
                )
            }
        },
    ) { innerPadding ->
        if (uiState.isInSelectionMode) ForceRiceTopAppBarEffect()

        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                LargeInfiniteSpinnerIndicator(modifier = Modifier.testTag(VERSIONS_FILE_LOADING_TAG))
            }
        } else {
            VersionsList(
                uiState = uiState,
                contentPadding = innerPadding,
                onItemClicked = onItemClicked,
                onItemLongClicked = onItemLongClicked,
                onMoreClicked = onMoreClicked,
            )
        }

        val snackbarHostState = LocalSnackBarHostState.current
        val resources = LocalResources.current
        EventEffect(
            event = uiState.messageEvent,
            onConsumed = onMessageEventConsumed,
        ) { message ->
            snackbarHostState?.showSnackbar(versionsMessageText(message, resources))
        }
    }

    VersionsDialog(
        dialog = uiState.dialog,
        onDeleteVersionsConfirmed = onDeleteVersionsConfirmed,
        onRevertPermissionConfirmed = onRevertPermissionConfirmed,
        onDeleteHistoryConfirmed = onDeleteHistoryConfirmed,
        onDialogDismissed = onDialogDismissed,
    )

    uiState.optionsSheet?.let { item ->
        VersionOptionsBottomSheet(
            item = item,
            visibility = uiState.optionsVisibility,
            onDownloadClicked = onSheetDownloadClicked,
            onRevertClicked = onSheetRevertClicked,
            onDeleteClicked = onSheetDeleteClicked,
            onDismissRequest = onOptionsSheetDismissed,
        )
    }
}

@Composable
private fun VersionsList(
    uiState: VersionsFileUiState,
    contentPadding: PaddingValues,
    onItemClicked: (NodeId) -> Unit,
    onItemLongClicked: (NodeId) -> Unit,
    onMoreClicked: (NodeId) -> Unit,
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(VERSIONS_FILE_LIST_TAG),
        contentPadding = contentPadding,
    ) {
        itemsIndexed(
            items = uiState.versions,
            key = { _, item -> item.id.longValue },
        ) { index, item ->
            if (index <= 1) {
                VersionSectionHeader(
                    title = versionSectionTitle(
                        isCurrentVersion = index == 0,
                        previousVersionsCount = uiState.previousVersionsCount,
                    ),
                    size = if (index == 1) formatFileSize(uiState.totalSize, context) else null,
                )
            }
            VersionListItem(
                item = item,
                isSelected = item.id in uiState.selectedIds,
                isInSelectionMode = uiState.isInSelectionMode,
                onItemClicked = { onItemClicked(item.id) },
                // A no-op, not null, because with null a long press opens the file through
                // onItemClicked. The legacy screen ignores this long press.
                onLongClicked = if (uiState.hasFullAccess && !item.isCurrentVersion) {
                    { onItemLongClicked(item.id) }
                } else {
                    {}
                },
                onMoreClicked = { onMoreClicked(item.id) },
            )
        }
    }
}

@Composable
private fun VersionsDialog(
    dialog: VersionsDialogState,
    onDeleteVersionsConfirmed: () -> Unit,
    onRevertPermissionConfirmed: () -> Unit,
    onDeleteHistoryConfirmed: () -> Unit,
    onDialogDismissed: () -> Unit,
) {
    when (dialog) {
        VersionsDialogState.None -> Unit
        is VersionsDialogState.DeleteVersions -> DeleteVersionsDialog(
            count = dialog.ids.size,
            onConfirmClicked = onDeleteVersionsConfirmed,
            onDismissRequest = onDialogDismissed,
        )

        is VersionsDialogState.RevertPermission -> RevertVersionPermissionDialog(
            onConfirmClicked = onRevertPermissionConfirmed,
            onDismissRequest = onDialogDismissed,
        )

        VersionsDialogState.DeleteHistory -> DeleteVersionHistoryDialog(
            onConfirmClicked = onDeleteHistoryConfirmed,
            onDismissRequest = onDialogDismissed,
        )
    }
}

/**
 * The text of a message of the versions screen. A delete result that has both deleted and failed
 * versions shows both counts on two lines, like the legacy screen.
 */
internal fun versionsMessageText(message: VersionsMessage, resources: Resources): String =
    when (message) {
        is VersionsMessage.Text -> resources.getString(message.resId)
        is VersionsMessage.DeleteResult -> listOfNotNull(
            message.deletedCount.takeIf { it > 0 }?.let {
                resources.getQuantityString(R.plurals.versions_deleted_succesfully, it, it)
            },
            message.failedCount.takeIf { it > 0 }?.let {
                resources.getQuantityString(R.plurals.versions_not_deleted, it, it)
            },
        ).joinToString(separator = "\n")
    }

/**
 * The states of [VersionsFileScreenContent] that the previews and the screenshot tests show
 */
internal enum class VersionsFileScreenPreviewState {
    Default,
    Selection,
    Loading,
    Empty,
}

internal class VersionsFileScreenPreviewStateProvider :
    PreviewParameterProvider<VersionsFileScreenPreviewState> {
    override val values = VersionsFileScreenPreviewState.entries.asSequence()
}

/**
 * A [VersionsFileUiState] for the previews, the screenshot tests and the UI tests: a file with
 * three versions and full access
 */
internal fun previewVersionsFileUiState(
    state: VersionsFileScreenPreviewState = VersionsFileScreenPreviewState.Default,
): VersionsFileUiState {
    val versions = listOf(
        previewVersionItem(isCurrentVersion = true).copy(id = NodeId(1L)),
        previewVersionItem(isCurrentVersion = false).copy(
            id = NodeId(2L),
            name = "Quarterly report (2).pdf",
        ),
        previewVersionItem(isCurrentVersion = false).copy(
            id = NodeId(3L),
            name = "Quarterly report (1).pdf",
        ),
    )
    val loaded = VersionsFileUiState(
        isLoading = false,
        versions = versions,
        previousVersionsCount = versions.size - 1,
        totalSize = versions.sumOf { it.subtitle.fileSizeValue },
        accessPermission = AccessPermission.OWNER,
    )
    return when (state) {
        VersionsFileScreenPreviewState.Default -> loaded
        VersionsFileScreenPreviewState.Selection -> loaded.copy(selectedIds = setOf(NodeId(2L)))
        VersionsFileScreenPreviewState.Loading -> VersionsFileUiState()
        VersionsFileScreenPreviewState.Empty -> VersionsFileUiState(isLoading = false)
    }
}

/**
 * [VersionsFileScreenContent] with no-op callbacks, for the previews and the screenshot tests
 */
@Composable
internal fun VersionsFileScreenContentForPreview(uiState: VersionsFileUiState) {
    VersionsFileScreenContent(
        uiState = uiState,
        onBackPressed = {},
        onItemClicked = {},
        onItemLongClicked = {},
        onMoreClicked = {},
        onSelectClicked = {},
        onDeleteHistoryClicked = {},
        onSelectAllClicked = {},
        onClearSelectionClicked = {},
        onSelectionDownloadClicked = {},
        onSelectionRevertClicked = {},
        onSelectionDeleteClicked = {},
        onSheetDownloadClicked = {},
        onSheetRevertClicked = {},
        onSheetDeleteClicked = {},
        onOptionsSheetDismissed = {},
        onDeleteVersionsConfirmed = {},
        onRevertPermissionConfirmed = {},
        onDeleteHistoryConfirmed = {},
        onDialogDismissed = {},
        onMessageEventConsumed = {},
    )
}

@CombinedThemePreviews
@Composable
private fun VersionsFileScreenContentPreview(
    @PreviewParameter(VersionsFileScreenPreviewStateProvider::class)
    state: VersionsFileScreenPreviewState,
) {
    AndroidThemeForPreviews {
        VersionsFileScreenContentForPreview(uiState = previewVersionsFileUiState(state))
    }
}

/**
 * Test tag of [VersionsFileScreenContent]
 */
internal const val VERSIONS_FILE_SCREEN_TAG = "versions_file_screen"

/**
 * Test tag of the list of versions
 */
internal const val VERSIONS_FILE_LIST_TAG = "versions_file_screen:list"

/**
 * Test tag of the loading indicator
 */
internal const val VERSIONS_FILE_LOADING_TAG = "versions_file_screen:loading"
