package mega.privacy.android.feature.devicecenter.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.backup.RemoveDeviceFolderConnectionUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER_OTHER_DEVICE
import mega.privacy.android.feature.devicecenter.domain.usecase.GetDevicesUseCase
import mega.privacy.android.feature.devicecenter.ui.DeviceCenterViewModel.Companion.GET_DEVICES_REFRESH_INTERVAL
import mega.privacy.android.feature.devicecenter.ui.mapper.DeviceUINodeListMapper
import mega.privacy.android.feature.devicecenter.ui.model.DeviceCenterUINode
import mega.privacy.android.feature.devicecenter.ui.model.DeviceCenterUiState
import mega.privacy.android.feature.devicecenter.ui.model.DeviceFolderUINode
import mega.privacy.android.feature.devicecenter.ui.model.DeviceUINode
import mega.privacy.android.feature.devicecenter.ui.model.FolderMenu
import mega.privacy.android.feature.devicecenter.ui.model.NonBackupDeviceFolderUINode
import mega.privacy.android.feature.devicecenter.ui.model.OtherDeviceUINode
import mega.privacy.android.feature.devicecenter.ui.model.OwnDeviceUINode
import mega.privacy.android.legacy.core.ui.model.SearchWidgetState
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * [ViewModel] for the Device Center Screen
 *
 * @property getDevicesUseCase [GetDevicesUseCase]
 * @property isCameraUploadsEnabledUseCase [IsCameraUploadsEnabledUseCase]
 * @property deviceUINodeListMapper [DeviceUINodeListMapper]
 * @property monitorConnectivityUseCase [MonitorConnectivityUseCase]
 * @property removeDeviceFolderConnectionUseCase [RemoveDeviceFolderConnectionUseCase]
 * @property getNodeByIdUseCase [GetNodeByIdUseCase]
 */
@HiltViewModel
internal class DeviceCenterViewModel @Inject constructor(
    private val getDevicesUseCase: GetDevicesUseCase,
    private val isCameraUploadsEnabledUseCase: IsCameraUploadsEnabledUseCase,
    private val deviceUINodeListMapper: DeviceUINodeListMapper,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val removeDeviceFolderConnectionUseCase: RemoveDeviceFolderConnectionUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(DeviceCenterUiState())

    /**
     * The State of [mega.privacy.android.feature.devicecenter.ui.view.DeviceCenterScreen]
     */
    val state: StateFlow<DeviceCenterUiState> = _state.asStateFlow()

    private var monitorConnectivityJob: Job? = null

    init {
        monitorNetworkConnectivity()
    }

    private fun monitorNetworkConnectivity() {
        monitorConnectivityJob?.cancel()
        monitorConnectivityJob = viewModelScope.launch {
            monitorConnectivityUseCase()
                .collect { isNetworkConnected ->
                    _state.update {
                        it.copy(isNetworkConnected = isNetworkConnected)
                    }
                }
        }
    }

    /**
     * A Shared Flow prompting Observers to periodically retrieve the User's Backup Information
     * at a specific interval determined by [GET_DEVICES_REFRESH_INTERVAL]
     */
    val refreshBackupInfoPromptFlow = flow {
        while (true) {
            emit(Unit)
            delay(TimeUnit.SECONDS.toMillis(GET_DEVICES_REFRESH_INTERVAL))
        }
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed())

    /**
     * Gets the User's Backup Information
     */
    fun getBackupInfo() = viewModelScope.launch {
        runCatching {
            val isCameraUploadsEnabled = isCameraUploadsEnabledUseCase()
            val devices = deviceUINodeListMapper(
                deviceNodes = getDevicesUseCase(),
            )
            val selectedDevice = getSelectedDevice(devices)
            _state.update {
                it.copy(
                    devices = devices,
                    selectedDevice = selectedDevice,
                    isCameraUploadsEnabled = isCameraUploadsEnabled,
                    isInitialLoadingFinished = true,
                )
            }
        }.onFailure {
            Timber.e(it)
            _state.update { state -> state.copy(isInitialLoadingFinished = true) }
        }
    }

    /**
     * Whenever the User's Backup Information is periodically retrieved, this retrieves the selected
     * Device from the updated Device List, so that in Folder View, the list of Folders are updated
     *
     * The selected Device is automatically null if:
     * 1. The User has not selected any Device, or
     * 2. The User's selected Device no longer exists in the updated Device List
     *
     * @param devices The list of Devices
     * @return the selected Device, or null if any of the conditions above are met
     */
    private fun getSelectedDevice(devices: List<DeviceUINode>): DeviceUINode? =
        devices.firstOrNull { it.id == _state.value.selectedDevice?.id }

    /**
     * Shows the Device Folders of a [DeviceUINode]
     *
     * @param deviceUINode The corresponding Device UI Node
     */
    fun showDeviceFolders(deviceUINode: DeviceUINode) = _state.update {
        it.copy(
            selectedDevice = deviceUINode,
            searchWidgetState = SearchWidgetState.COLLAPSED,
            searchQuery = "",
            filteredUiItems = null
        )
    }

    fun shouldNavigateToSyncs(deviceUINode: DeviceUINode) = deviceUINode is OwnDeviceUINode

    /**
     * Handles specific Back Press behavior
     */
    fun handleBackPress() {
        _state.update {
            it.copy(
                menuClickedDevice = null,
                menuClickedFolder = null
            )
        }
        resetSearchState()
        if (_state.value.deviceToRename != null) {
            // The Rename Device feature is shown. Mark deviceToRename as null to dismiss the feature
            _state.update { it.copy(deviceToRename = null) }
        } else {
            if (_state.value.selectedDevice != null) {
                // The User is in Folder View. Mark selectedDevice as null to go back to Device View
                _state.update { it.copy(selectedDevice = null) }
            } else {
                // The User is in Device View. This will cause the User to leave the Device Center
                _state.update { it.copy(exitFeature = triggered) }
            }
        }
    }

    /**
     * Acknowledges that [DeviceCenterUiState.exitFeature] has been triggered, and therefore resets
     * its value
     */
    fun resetExitFeature() = _state.update { it.copy(exitFeature = consumed) }

    /**
     * Updates the value of [DeviceCenterUiState.menuClickedDevice]
     *
     * @param menuClickedDevice The [DeviceUINode] whose Context Menu is clicked
     */
    fun setMenuClickedDevice(menuClickedDevice: DeviceUINode) =
        _state.update {
            it.copy(
                menuClickedDevice = menuClickedDevice,
                menuClickedFolder = null
            )
        }

    /**
     * Updates the value of [DeviceCenterUiState.menuClickedFolder]
     *
     * @param menuClickedFolder The [DeviceFolderUINode] whose Context Menu is clicked
     */
    fun setMenuClickedFolder(menuClickedFolder: DeviceFolderUINode) =
        _state.update {
            it.copy(
                menuClickedFolder = menuClickedFolder,
                menuClickedDevice = null
            )
        }

    /**
     * Opens the menu of a folder row. A folder with a node opens the node options sheet, so that
     * the folder gets the same options as in Cloud drive. A folder without a node, or a failed
     * lookup, opens the Device centre folder sheet.
     *
     * @param folder The [DeviceFolderUINode] whose Context Menu is clicked
     */
    fun onFolderMenuClicked(folder: DeviceFolderUINode) {
        setMenuClickedFolder(folder)
        val selectedDevice = _state.value.selectedDevice ?: return
        viewModelScope.launch {
            val hasNode = runCatching { getNodeByIdUseCase(NodeId(folder.rootHandle)) != null }
                .logAndSwallowExceptions()
                .getOrDefault(false)
            // The device decides the options, so a menu for a device the user has left is dropped.
            if (_state.value.selectedDevice?.id != selectedDevice.id) return@launch
            val menu = if (hasNode) {
                FolderMenu.NodeOptions(
                    nodeHandle = folder.rootHandle,
                    nodeSourceType = if (selectedDevice is OwnDeviceUINode) {
                        NodeSourceType.DEVICE_CENTER
                    } else {
                        NodeSourceType.DEVICE_CENTER_OTHER_DEVICE
                    },
                )
            } else {
                FolderMenu.Fallback
            }
            _state.update { it.copy(folderMenuEvent = triggered(menu)) }
        }
    }

    /**
     * Acknowledges that [DeviceCenterUiState.folderMenuEvent] has been consumed
     */
    fun onFolderMenuEventConsumed() = _state.update { it.copy(folderMenuEvent = consumed()) }

    /**
     * Removes the connection of the folder row whose node options sheet returned the action. Only
     * a row of another device that is still in its folder list is accepted, because on this device
     * the connection belongs to a sync that still runs.
     *
     * @param nodeId The node of the folder in the node options sheet
     */
    fun removeConnectionOfFolderNode(nodeId: NodeId) {
        val state = _state.value
        val device = state.selectedDevice as? OtherDeviceUINode ?: return
        state.menuClickedFolder
            ?.takeIf { folder ->
                folder.rootHandle == nodeId.longValue && device.folders.any { it.id == folder.id }
            }
            ?.let { removeFolderConnection(it) }
    }

    /**
     * Updates the value of [DeviceCenterUiState.deviceToRename]
     *
     * @param deviceToRename The Device to be renamed by the User
     */
    fun setDeviceToRename(deviceToRename: DeviceUINode) =
        _state.update { it.copy(deviceToRename = deviceToRename) }

    /**
     * Resets the value of [DeviceCenterUiState.deviceToRename] back to null
     */
    fun resetDeviceToRename() = _state.update { it.copy(deviceToRename = null) }

    /**
     * Updates several State parameters when the User has successfully renamed a Device
     */
    fun handleRenameDeviceSuccess() {
        _state.update {
            it.copy(
                deviceToRename = null,
                renameDeviceSuccess = triggered
            )
        }
    }

    /**
     * Notifies [DeviceCenterUiState.renameDeviceSuccess] that it has been consumed
     */
    fun resetRenameDeviceSuccessEvent() =
        _state.update { it.copy(renameDeviceSuccess = consumed) }

    /**
     * Invoke the use case to remove the folder connection
     *
     * @param folder The [DeviceFolderUINode] to remove
     */
    fun removeFolderConnection(folder: DeviceFolderUINode) {
        viewModelScope.launch {
            runCatching {
                removeDeviceFolderConnectionUseCase(folder.id.toLong())
                _state.update { it.copy(removeFolderConnectionSuccess = triggered) }
                getBackupInfo()
                // Reset the selected device if the folder was removed from the currently selected device
                _state.value.selectedDevice?.let { selectedDevice ->
                    if (selectedDevice.folders.any { it.id == folder.id }) {
                        showDeviceFolders(selectedDevice)
                    }
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Acknowledges that [DeviceCenterUiState.removeFolderConnectionSuccess] has been triggered
     */
    fun resetRemoveFolderConnectionSuccess() =
        _state.update { it.copy(removeFolderConnectionSuccess = consumed) }

    fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(searchQuery = query) }

        val filteredItems = if (query.isNotBlank()) {
            _state.value.itemsToDisplay.filter { item ->
                item.name.contains(query, ignoreCase = true) ||
                        (item is NonBackupDeviceFolderUINode && item.localFolderPath.contains(
                            query,
                            ignoreCase = true
                        ))
            }
        } else null

        _state.update { it.copy(filteredUiItems = filteredItems) }
    }

    fun onSearchCloseClicked() {
        resetSearchState()
    }

    fun onSearchClicked() {
        _state.update { it.copy(searchWidgetState = SearchWidgetState.EXPANDED) }
    }

    fun onInfoClicked(selectedItem: DeviceCenterUINode) =
        _state.update { it.copy(infoSelectedItem = selectedItem) }

    fun onInfoBackPressHandle() =
        _state.update { it.copy(infoSelectedItem = null) }

    /**
     * Resets the search-related state properties
     */
    private fun resetSearchState() {
        _state.update {
            it.copy(
                searchWidgetState = SearchWidgetState.COLLAPSED,
                searchQuery = "",
                filteredUiItems = null
            )
        }
    }

    companion object {
        /**
         * Specifies the refresh interval to update the User's Backup Information
         */
        private const val GET_DEVICES_REFRESH_INTERVAL = 30L
    }
}
