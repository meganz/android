package mega.privacy.android.feature.devicecenter.ui.view

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material.MaterialTheme
import androidx.compose.material.SnackbarHostState
import androidx.compose.material.rememberScaffoldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.launch
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.feature.devicecenter.R
import mega.privacy.android.feature.devicecenter.ui.bottomsheet.DeviceBottomSheetBody
import mega.privacy.android.feature.devicecenter.ui.bottomsheet.body.DeviceFolderBottomSheetBody
import mega.privacy.android.feature.devicecenter.ui.lists.loading.DeviceCenterLoadingScreen
import mega.privacy.android.feature.devicecenter.ui.model.BackupDeviceFolderUINode
import mega.privacy.android.feature.devicecenter.ui.model.DeviceCenterUINode
import mega.privacy.android.feature.devicecenter.ui.model.DeviceCenterUiState
import mega.privacy.android.feature.devicecenter.ui.model.DeviceFolderUINode
import mega.privacy.android.feature.devicecenter.ui.model.DeviceUINode
import mega.privacy.android.feature.devicecenter.ui.model.NonBackupDeviceFolderUINode
import mega.privacy.android.feature.devicecenter.ui.renamedevice.RenameDeviceDialog
import mega.privacy.android.legacy.core.ui.model.SearchWidgetState
import mega.privacy.android.shared.original.core.ui.controls.layouts.MegaScaffold
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.utils.showAutoDurationSnackbar
import mega.privacy.android.shared.resources.R as sharedR

/**
 * A [Composable] that serves as the main View for the Device Center
 *
 * @param uiState The UI State
 * @param snackbarHostState The [SnackbarHostState]
 * @param onDeviceClicked Lambda that performs a specific action when a Device is clicked
 * @param onDeviceMenuClicked Lambda that performs a specific action when a Device's Menu Icon is clicked
 * @param onBackupFolderClicked Lambda that performs a specific action when a Backup Folder is clicked
 * @param onNonBackupFolderClicked Lambda that performs a specific action when a Non Backup Folder is clicked
 * @param onInfoOptionClicked Lambda that performs a specific action when the User clicks the "Info" Bottom Dialog Option
 * @param onAddNewSyncOptionClicked Lambda that performs a specific action when the User clicks the "Add new sync" Bottom Dialog Option
 * @param onRenameDeviceOptionClicked Lambda that performs a specific action when the User clicks the "Rename" Bottom Dialog Option
 * @param onRenameDeviceCancelled Lambda that performs a specific action when cancelling the Rename Device action
 * @param onRenameDeviceSuccessful Lambda that performs a specific action when the Rename Device action is successful
 * @param onRenameDeviceSuccessfulSnackbarShown Lambda that performs a specific action when the Rename Device success Snackbar has been displayed
 * @param onBackPressHandled Lambda that performs a specific action when the Composable handles the Back Press
 * @param onFeatureExited Lambda that performs a specific action when the Device Center is exited
 * @param onActionPressed Action for each available option of the app bar menu
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeviceCenterScreen(
    uiState: DeviceCenterUiState,
    snackbarHostState: SnackbarHostState,
    onDeviceClicked: (DeviceUINode) -> Unit,
    onDeviceMenuClicked: (DeviceUINode) -> Unit,
    onBackupFolderClicked: (BackupDeviceFolderUINode) -> Unit,
    onNonBackupFolderClicked: (NonBackupDeviceFolderUINode) -> Unit,
    onFolderMenuClicked: (DeviceFolderUINode) -> Unit,
    onCameraUploadsClicked: () -> Unit,
    onInfoOptionClicked: (DeviceCenterUINode) -> Unit,
    onAddNewSyncOptionClicked: () -> Unit,
    onAddBackupOptionClicked: () -> Unit,
    onRemoveConnectionClicked: (DeviceFolderUINode) -> Unit,
    onRemoveFolderConnectionSuccessSnackbarShown: () -> Unit,
    onRenameDeviceOptionClicked: (DeviceUINode) -> Unit,
    onRenameDeviceCancelled: () -> Unit,
    onRenameDeviceSuccessful: () -> Unit,
    onRenameDeviceSuccessfulSnackbarShown: () -> Unit,
    onBackPressHandled: () -> Unit,
    onFeatureExited: () -> Unit,
    onSearchQueryChanged: (query: String) -> Unit,
    onSearchCloseClicked: () -> Unit,
    onSearchClicked: () -> Unit,
    onActionPressed: ((MenuAction) -> Unit)? = null,
) {
    val selectedDevice = uiState.selectedDevice
    val onBackPressedDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val localResources = LocalResources.current

    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    var openBottomSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(selectedDevice) {
        if (selectedDevice == null) {
            sheetState.hide()
            openBottomSheet = false
        }
    }

    EventEffect(
        event = uiState.exitFeature,
        onConsumed = onFeatureExited,
        action = { onBackPressedDispatcher?.onBackPressed() },
    )
    EventEffect(
        event = uiState.renameDeviceSuccess,
        onConsumed = onRenameDeviceSuccessfulSnackbarShown,
        action = {
            snackbarHostState.showAutoDurationSnackbar(
                localResources.getString(
                    R.string.device_center_snackbar_message_rename_device_successful
                )
            )
        },
    )
    EventEffect(
        event = uiState.removeFolderConnectionSuccess,
        onConsumed = onRemoveFolderConnectionSuccessSnackbarShown,
        action = {
            snackbarHostState.showAutoDurationSnackbar(
                localResources.getString(
                    sharedR.string.device_center_snackbar_message_connection_removed
                )
            )
        },
    )
    val keyboardController = LocalSoftwareKeyboardController.current
    // Handle the Back Press if the Bottom Dialog is visible and the User is in Folder View
    // Note: Info screen has its own BackHandler, so we don't need to handle it here
    BackHandler(enabled = sheetState.isVisible || selectedDevice != null) {
        when {
            sheetState.isVisible -> {
                coroutineScope
                    .launch { sheetState.hide() }
                    .invokeOnCompletion {
                        if (!sheetState.isVisible) {
                            openBottomSheet = false
                        }
                    }
            }

            else -> onBackPressHandled()
        }
    }

    MegaScaffold(
        scaffoldState = rememberScaffoldState(snackbarHostState = snackbarHostState),
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            DeviceCenterAppBar(
                uiState = uiState,
                selectedDevice = selectedDevice,
                onNavigateUp = {
                    if (sheetState.isVisible) {
                        coroutineScope
                            .launch { sheetState.hide() }
                            .invokeOnCompletion {
                                if (!sheetState.isVisible) {
                                    openBottomSheet = false
                                }
                            }
                    } else {
                        onBackPressHandled()
                    }
                },
                onActionPressed = onActionPressed,
                onSearchQueryChanged = onSearchQueryChanged,
                onSearchCloseClicked = onSearchCloseClicked,
                onSearchClicked = onSearchClicked
            )
        },
        content = { paddingValues ->
            when {
                !uiState.isNetworkConnected -> {
                    DeviceCenterNoNetworkState()
                }

                !uiState.isInitialLoadingFinished -> {
                    DeviceCenterLoadingScreen()
                }

                uiState.filteredUiItems?.isEmpty() == true -> {
                    DeviceCenterNoItemsFound()
                }

                else -> {
                    DeviceCenterContent(
                        itemsToDisplay = uiState.filteredUiItems ?: uiState.itemsToDisplay,
                        onDeviceClicked = { deviceUiNode ->
                            onDeviceClicked(deviceUiNode)
                        },
                        onDeviceMenuClicked = { deviceNode ->
                            keyboardController?.hide()
                            onDeviceMenuClicked(deviceNode)
                            if (!sheetState.isVisible) {
                                openBottomSheet = true
                            }
                        },
                        onBackupFolderClicked = onBackupFolderClicked,
                        onNonBackupFolderClicked = onNonBackupFolderClicked,
                        onFolderMenuClicked = { folderNode ->
                            keyboardController?.hide()
                            onFolderMenuClicked(folderNode)
                            if (!sheetState.isVisible) {
                                openBottomSheet = true
                            }
                        },
                        onInfoClicked = onInfoOptionClicked,
                        modifier = Modifier
                            .background(MaterialTheme.colors.background)
                            .consumeWindowInsets(paddingValues)
                    )
                }
            }

            uiState.deviceToRename?.let { nonNullDevice ->
                RenameDeviceDialog(
                    deviceId = nonNullDevice.id,
                    oldDeviceName = nonNullDevice.name,
                    existingDeviceNames = uiState.devices.map { it.name },
                    onRenameSuccessful = onRenameDeviceSuccessful,
                    onRenameCancelled = onRenameDeviceCancelled,
                )
            }

        },
    )

    if (openBottomSheet) {
        uiState.menuClickedDevice?.let { device ->
            MegaModalBottomSheet(
                sheetState = sheetState,
                bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
                onDismissRequest = { openBottomSheet = false }
            ) {
                DeviceBottomSheetBody(
                    device = device,
                    isCameraUploadsEnabled = uiState.isCameraUploadsEnabled,
                    onCameraUploadsClicked = onCameraUploadsClicked,
                    onRenameDeviceClicked = onRenameDeviceOptionClicked,
                    onInfoClicked = onInfoOptionClicked,
                    onAddNewSyncClicked = { onAddNewSyncOptionClicked() },
                    onAddBackupClicked = { onAddBackupOptionClicked() },
                    onBottomSheetDismissed = {
                        coroutineScope
                            .launch { sheetState.hide() }
                            .invokeOnCompletion {
                                if (!sheetState.isVisible) {
                                    openBottomSheet = false
                                }
                            }
                    },
                )
            }
        } ?: uiState.menuClickedFolder?.let { folder ->
            MegaModalBottomSheet(
                sheetState = sheetState,
                bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
                onDismissRequest = { openBottomSheet = false }
            ) {
                DeviceFolderBottomSheetBody(
                    folder = folder,
                    onInfoClicked = {
                        coroutineScope
                            .launch { sheetState.hide() }
                            .invokeOnCompletion {
                                if (!sheetState.isVisible) {
                                    openBottomSheet = false
                                }
                                onInfoOptionClicked(folder)
                            }
                    },
                    onRemoveConnectionClicked = {
                        coroutineScope
                            .launch { sheetState.hide() }
                            .invokeOnCompletion {
                                if (!sheetState.isVisible) {
                                    openBottomSheet = false
                                }
                                onRemoveConnectionClicked(folder)
                            }
                    },
                )
            }
        }
    }
}


/**
 * A Preview Composable which shows the No network connectivity state
 */
@CombinedThemePreviews
@Composable
private fun DeviceCenterNoNetworkStatePreview() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        DeviceCenterScreen(
            uiState = DeviceCenterUiState(isInitialLoadingFinished = true),
            snackbarHostState = SnackbarHostState(),
            onDeviceClicked = {},
            onDeviceMenuClicked = {},
            onBackupFolderClicked = {},
            onNonBackupFolderClicked = {},
            onFolderMenuClicked = {},
            onCameraUploadsClicked = {},
            onInfoOptionClicked = {},
            onAddNewSyncOptionClicked = {},
            onAddBackupOptionClicked = {},
            onRemoveConnectionClicked = {},
            onRemoveFolderConnectionSuccessSnackbarShown = {},
            onRenameDeviceOptionClicked = {},
            onRenameDeviceCancelled = {},
            onRenameDeviceSuccessful = {},
            onRenameDeviceSuccessfulSnackbarShown = {},
            onBackPressHandled = {},
            onFeatureExited = {},
            onSearchQueryChanged = {},
            onSearchCloseClicked = {},
            onSearchClicked = {},
            onActionPressed = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun DeviceCenterNoItemsFoundPreview() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        DeviceCenterScreen(
            uiState = DeviceCenterUiState(
                isInitialLoadingFinished = true,
                searchQuery = "testing",
                filteredUiItems = emptyList(),
                searchWidgetState = SearchWidgetState.EXPANDED,
                isNetworkConnected = true
            ),
            snackbarHostState = SnackbarHostState(),
            onDeviceClicked = {},
            onDeviceMenuClicked = {},
            onBackupFolderClicked = {},
            onNonBackupFolderClicked = {},
            onFolderMenuClicked = {},
            onCameraUploadsClicked = {},
            onInfoOptionClicked = {},
            onAddNewSyncOptionClicked = {},
            onAddBackupOptionClicked = {},
            onRemoveConnectionClicked = {},
            onRemoveFolderConnectionSuccessSnackbarShown = {},
            onRenameDeviceOptionClicked = {},
            onRenameDeviceCancelled = {},
            onRenameDeviceSuccessful = {},
            onRenameDeviceSuccessfulSnackbarShown = {},
            onBackPressHandled = {},
            onFeatureExited = {},
            onSearchQueryChanged = {},
            onSearchCloseClicked = {},
            onSearchClicked = {},
            onActionPressed = {},
        )
    }
}

/**
 * A Preview Composable that shows the Loading Screen
 */
@CombinedThemePreviews
@Composable
private fun DeviceCenterInInitialLoadingPreview() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        DeviceCenterScreen(
            uiState = DeviceCenterUiState(isNetworkConnected = true),
            snackbarHostState = SnackbarHostState(),
            onDeviceClicked = {},
            onDeviceMenuClicked = {},
            onBackupFolderClicked = {},
            onNonBackupFolderClicked = {},
            onFolderMenuClicked = {},
            onCameraUploadsClicked = {},
            onInfoOptionClicked = {},
            onAddNewSyncOptionClicked = {},
            onAddBackupOptionClicked = {},
            onRemoveConnectionClicked = {},
            onRemoveFolderConnectionSuccessSnackbarShown = {},
            onRenameDeviceOptionClicked = {},
            onRenameDeviceCancelled = {},
            onRenameDeviceSuccessful = {},
            onRenameDeviceSuccessfulSnackbarShown = {},
            onBackPressHandled = {},
            onFeatureExited = {},
            onSearchQueryChanged = {},
            onSearchCloseClicked = {},
            onSearchClicked = {},
            onActionPressed = {},
        )
    }
}

/**
 * A Preview Composable that shows the Device Center in Device View
 */
@CombinedThemePreviews
@Composable
private fun DeviceCenterInDeviceViewPreview() {
    val uiState = DeviceCenterUiState(
        devices = listOf(
            ownDeviceUINode,
            otherDeviceUINodeOne,
            otherDeviceUINodeTwo,
            otherDeviceUINodeThree,
        ),
        isInitialLoadingFinished = true,
        isNetworkConnected = true,
    )
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        DeviceCenterScreen(
            uiState = uiState,
            snackbarHostState = SnackbarHostState(),
            onDeviceClicked = {},
            onDeviceMenuClicked = {},
            onBackupFolderClicked = {},
            onNonBackupFolderClicked = {},
            onFolderMenuClicked = {},
            onCameraUploadsClicked = {},
            onInfoOptionClicked = {},
            onAddNewSyncOptionClicked = {},
            onAddBackupOptionClicked = {},
            onRemoveConnectionClicked = {},
            onRemoveFolderConnectionSuccessSnackbarShown = {},
            onRenameDeviceOptionClicked = {},
            onRenameDeviceCancelled = {},
            onRenameDeviceSuccessful = {},
            onRenameDeviceSuccessfulSnackbarShown = {},
            onBackPressHandled = {},
            onFeatureExited = {},
            onSearchQueryChanged = {},
            onSearchCloseClicked = {},
            onSearchClicked = {},
            onActionPressed = {},
        )
    }
}

/**
 * A Preview Composable that shows the Device Center in Folder View (when the user selects a Device)
 * and there i nothing setup yet (empty state)
 */
@CombinedThemePreviews
@Composable
private fun DeviceCenterInFolderViewEmptyStatePreview() {
    val uiState = DeviceCenterUiState(
        devices = listOf(ownDeviceUINode),
        isInitialLoadingFinished = true,
        selectedDevice = ownDeviceUINode,
        isNetworkConnected = true,
    )
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        DeviceCenterScreen(
            uiState = uiState,
            snackbarHostState = SnackbarHostState(),
            onDeviceClicked = {},
            onDeviceMenuClicked = {},
            onBackupFolderClicked = {},
            onNonBackupFolderClicked = {},
            onFolderMenuClicked = {},
            onCameraUploadsClicked = {},
            onInfoOptionClicked = {},
            onAddNewSyncOptionClicked = {},
            onAddBackupOptionClicked = {},
            onRemoveConnectionClicked = {},
            onRemoveFolderConnectionSuccessSnackbarShown = {},
            onRenameDeviceOptionClicked = {},
            onRenameDeviceCancelled = {},
            onRenameDeviceSuccessful = {},
            onRenameDeviceSuccessfulSnackbarShown = {},
            onBackPressHandled = {},
            onFeatureExited = {},
            onSearchQueryChanged = {},
            onSearchCloseClicked = {},
            onSearchClicked = {},
            onActionPressed = {},
        )
    }
}

/**
 * A Preview Composable that shows the Device Center in Folder View (when the user selects a Device)
 */
@CombinedThemePreviews
@Composable
private fun DeviceCenterInFolderViewPreview() {
    val uiState = DeviceCenterUiState(
        devices = listOf(ownDeviceUINodeTwo),
        isInitialLoadingFinished = true,
        selectedDevice = ownDeviceUINodeTwo,
        isNetworkConnected = true,
    )
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        DeviceCenterScreen(
            uiState = uiState,
            snackbarHostState = SnackbarHostState(),
            onDeviceClicked = {},
            onDeviceMenuClicked = {},
            onBackupFolderClicked = {},
            onNonBackupFolderClicked = {},
            onFolderMenuClicked = {},
            onCameraUploadsClicked = {},
            onInfoOptionClicked = {},
            onAddNewSyncOptionClicked = {},
            onAddBackupOptionClicked = {},
            onRemoveConnectionClicked = {},
            onRemoveFolderConnectionSuccessSnackbarShown = {},
            onRenameDeviceOptionClicked = {},
            onRenameDeviceCancelled = {},
            onRenameDeviceSuccessful = {},
            onRenameDeviceSuccessfulSnackbarShown = {},
            onBackPressHandled = {},
            onFeatureExited = {},
            onSearchQueryChanged = {},
            onSearchCloseClicked = {},
            onSearchClicked = {},
            onActionPressed = {},
        )
    }
}
