package mega.privacy.android.feature.devicecenter.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.launch
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.rememberSingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER
import mega.privacy.android.feature.devicecenter.ui.DeviceCenterViewModel
import mega.privacy.android.feature.devicecenter.ui.model.DeviceMenuAction
import mega.privacy.android.feature.devicecenter.ui.view.DeviceCenterAppBarM3
import mega.privacy.android.feature.devicecenter.ui.view.DeviceCenterScreenM3
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.DeviceCenterNavKey
import mega.privacy.mobile.analytics.event.AndroidSyncNavigationItemEvent
import mega.privacy.mobile.analytics.event.DeviceCenterDeviceOptionsButtonEvent
import mega.privacy.mobile.analytics.event.DeviceCenterItemClicked
import mega.privacy.mobile.analytics.event.DeviceCenterItemClickedEvent

@OptIn(ExperimentalMaterial3Api::class)
fun EntryProviderScope<NavKey>.deviceCenterScreen(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
    onNavigateToBackupFolder: (handle: Long, errorMessage: Int?) -> Unit,
    onNavigateToNonBackupFolder: (handle: Long, errorMessage: Int?) -> Unit,
    onNavigateToSyncs: () -> Unit,
    onNavigateToNewSync: (syncType: SyncType) -> Unit,
    onNavigateToCameraUploads: () -> Unit,
) {
    entry<DeviceCenterNavKey> {
        val viewModel = hiltViewModel<DeviceCenterViewModel>()
        val uiState by viewModel.state.collectAsStateWithLifecycle()
        val lifecycleOwner = LocalLifecycleOwner.current
        val coroutineScope = rememberCoroutineScope()
        val nodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(NodeSourceType.DEVICE_CENTER) }
            )
        val baseNodeActionHandler = rememberSingleNodeActionHandler(
            viewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
        )
        val nodeActionHandler = remember(baseNodeActionHandler, viewModel) {
            deviceCenterNodeActionHandler(
                baseHandler = baseNodeActionHandler,
                onRemoveConnection = viewModel::removeConnectionOfFolderNode,
            )
        }
        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            nodeActionHandler = nodeActionHandler,
            onTransfer = transferHandler::setTransferEvent,
        )


        LifecycleResumeEffect(Unit, lifecycleOwner = lifecycleOwner) {
            val job = coroutineScope.launch {
                viewModel.refreshBackupInfoPromptFlow.collect {
                    viewModel.getBackupInfo()
                }
            }
            onPauseOrDispose {
                job.cancel()
            }
        }

        var isSearchMode by rememberSaveable { mutableStateOf(false) }

        // Auto-close search when info screen opens
        LaunchedEffect(uiState.infoSelectedItem) {
            if (uiState.infoSelectedItem != null && isSearchMode) {
                isSearchMode = false
                viewModel.onSearchCloseClicked()
            }
        }

        MegaScaffoldWithTopAppBarScrollBehavior(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
                .navigationBarsPadding(),
            topBar = {
                DeviceCenterAppBarM3(
                    uiState = uiState,
                    selectedDevice = uiState.selectedDevice,
                    isSearchMode = isSearchMode,
                    onBackPressed = {
                        when {
                            uiState.infoSelectedItem != null -> viewModel.onInfoBackPressHandle()
                            uiState.selectedDevice != null -> viewModel.handleBackPress()
                            else -> navigationHandler.back()
                        }
                    },
                    onActionPressed = { menuAction ->
                        when (menuAction) {
                            is DeviceMenuAction.Rename -> {
                                uiState.selectedDevice?.let { device ->
                                    viewModel.setDeviceToRename(device)
                                }
                            }

                            is DeviceMenuAction.Info -> {
                                uiState.selectedDevice?.let { device ->
                                    viewModel.onInfoClicked(device)
                                }
                            }

                            is DeviceMenuAction.CameraUploads -> {
                                onNavigateToCameraUploads()
                            }
                        }
                    },
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    onSearchModeChanged = { searching ->
                        isSearchMode = searching
                        if (!searching) {
                            viewModel.onSearchCloseClicked()
                        }
                    },
                )
            },
        ) { innerPadding ->
            DeviceCenterScreenM3(
                uiState = uiState,
                onDeviceClicked = { device ->
                    Analytics.tracker.trackEvent(
                        DeviceCenterItemClickedEvent(
                            DeviceCenterItemClicked.ItemType.Device
                        )
                    )
                    if (viewModel.shouldNavigateToSyncs(device)) {
                        Analytics.tracker.trackEvent(AndroidSyncNavigationItemEvent)
                        onNavigateToSyncs()
                    } else {
                        viewModel.showDeviceFolders(device)
                    }
                },
                onDeviceMenuClicked = {
                    Analytics.tracker.trackEvent(DeviceCenterDeviceOptionsButtonEvent)
                    viewModel.setMenuClickedDevice(it)
                },
                onBackupFolderClicked = { backupFolderUINode ->
                    Analytics.tracker.trackEvent(
                        DeviceCenterItemClickedEvent(
                            DeviceCenterItemClicked.ItemType.Connection
                        )
                    )
                    onNavigateToBackupFolder(
                        backupFolderUINode.rootHandle,
                        backupFolderUINode.status.localizedErrorMessage
                    )
                },
                onNonBackupFolderClicked = { nonBackupDeviceFolderUINode ->
                    Analytics.tracker.trackEvent(
                        DeviceCenterItemClickedEvent(
                            DeviceCenterItemClicked.ItemType.Connection
                        )
                    )
                    onNavigateToNonBackupFolder(
                        nonBackupDeviceFolderUINode.rootHandle,
                        nonBackupDeviceFolderUINode.status.localizedErrorMessage
                    )
                },
                onCameraUploadsClicked = onNavigateToCameraUploads,
                onInfoOptionClicked = viewModel::onInfoClicked,
                onFolderMenuClicked = viewModel::onFolderMenuClicked,
                onFolderNodeOptionsRequested = { menu ->
                    navigationHandler.navigate(
                        NodeOptionsBottomSheetNavKey(
                            nodeHandle = menu.nodeHandle,
                            nodeSourceType = menu.nodeSourceType,
                        )
                    )
                },
                onFolderMenuEventConsumed = viewModel::onFolderMenuEventConsumed,
                onRemoveConnectionClicked = viewModel::removeFolderConnection,
                onShowFoldersOptionClicked = { device ->
                    Analytics.tracker.trackEvent(
                        DeviceCenterItemClickedEvent(
                            DeviceCenterItemClicked.ItemType.Device
                        )
                    )
                    viewModel.showDeviceFolders(device)
                },
                onRemoveFolderConnectionSuccessSnackbarShown = viewModel::resetRemoveFolderConnectionSuccess,
                onAddNewSyncOptionClicked = { onNavigateToNewSync(SyncType.TYPE_TWOWAY) },
                onAddBackupOptionClicked = { onNavigateToNewSync(SyncType.TYPE_BACKUP) },
                onRenameDeviceOptionClicked = viewModel::setDeviceToRename,
                onRenameDeviceCancelled = viewModel::resetDeviceToRename,
                onRenameDeviceSuccessful = {
                    viewModel.handleRenameDeviceSuccess()
                    viewModel.getBackupInfo()
                },
                onRenameDeviceSuccessfulSnackbarShown = viewModel::resetRenameDeviceSuccessEvent,
                onBackPressHandled = {
                    if (uiState.selectedDevice != null) {
                        viewModel.handleBackPress()
                    } else {
                        navigationHandler.back()
                    }
                },
                onFeatureExited = navigationHandler::back,
                paddingValues = innerPadding,
            )
            uiState.infoSelectedItem?.let { selectedItem ->
                DeviceCenterInfoScreenRouteM3(
                    viewModel = hiltViewModel(),
                    selectedItem = selectedItem,
                    onBackPressHandled = viewModel::onInfoBackPressHandle,
                    paddingValues = innerPadding,
                )
            }
        }
    }
}
