package mega.privacy.android.feature.devicecenter.ui

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.backup.RemoveDeviceFolderConnectionUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER_OTHER_DEVICE
import mega.privacy.android.feature.devicecenter.domain.entity.DeviceNode
import mega.privacy.android.feature.devicecenter.domain.entity.OwnDeviceNode
import mega.privacy.android.feature.devicecenter.domain.usecase.GetDevicesUseCase
import mega.privacy.android.feature.devicecenter.ui.mapper.DeviceUINodeListMapper
import mega.privacy.android.feature.devicecenter.ui.model.BackupDeviceFolderUINode
import mega.privacy.android.feature.devicecenter.ui.model.DeviceUINode
import mega.privacy.android.feature.devicecenter.ui.model.FolderMenu
import mega.privacy.android.feature.devicecenter.ui.model.OtherDeviceUINode
import mega.privacy.android.feature.devicecenter.ui.model.NonBackupDeviceFolderUINode
import mega.privacy.android.feature.devicecenter.ui.model.OwnDeviceUINode
import mega.privacy.android.feature.devicecenter.ui.model.icon.DeviceIconType
import mega.privacy.android.feature.devicecenter.ui.model.icon.FolderIconType
import mega.privacy.android.feature.devicecenter.ui.model.status.DeviceCenterUINodeStatus
import mega.privacy.android.legacy.core.ui.model.SearchWidgetState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/**
 * Test class for [DeviceCenterViewModel]
 */
@ExtendWith(CoroutineMainDispatcherExtension::class)
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class DeviceCenterViewModelTest {
    private lateinit var underTest: DeviceCenterViewModel

    private val getDevicesUseCase = mock<GetDevicesUseCase>()
    private val isCameraUploadsEnabledUseCase = mock<IsCameraUploadsEnabledUseCase>()
    private val deviceUINodeListMapper = mock<DeviceUINodeListMapper>()
    private val removeDeviceFolderConnectionUseCase = mock<RemoveDeviceFolderConnectionUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()

    private val monitorConnectivityFlow = MutableSharedFlow<Boolean>(replay = 1)
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase = mock {
        on { invoke() } doReturn monitorConnectivityFlow
    }

    private val isCameraUploadsEnabled = true
    private val ownDeviceFolderUINode = NonBackupDeviceFolderUINode(
        id = "123456",
        name = "Camera uploads",
        icon = FolderIconType.CameraUploads,
        status = DeviceCenterUINodeStatus.UpToDate,
        rootHandle = 789012L,
        localFolderPath = "storage/emulated/0/DCIM/Camera",
    )
    private val otherDeviceFolderUINode = BackupDeviceFolderUINode(
        id = "654321",
        name = "Mega Backup",
        icon = FolderIconType.Folder,
        status = DeviceCenterUINodeStatus.UpToDate,
        rootHandle = 345678L,
    )
    private val otherDeviceUINode = OtherDeviceUINode(
        id = "9012-3456",
        name = "Other Device",
        icon = DeviceIconType.Mac,
        status = DeviceCenterUINodeStatus.UpToDate,
        folders = listOf(otherDeviceFolderUINode),
    )
    private val ownDeviceUINode = OwnDeviceUINode(
        id = "1234-5678",
        name = "Own Device",
        icon = DeviceIconType.Android,
        status = DeviceCenterUINodeStatus.UpToDate,
        folders = listOf(ownDeviceFolderUINode),
    )

    @BeforeEach
    fun resetMocks() {
        reset(
            getDevicesUseCase,
            isCameraUploadsEnabledUseCase,
            deviceUINodeListMapper,
            removeDeviceFolderConnectionUseCase,
            getNodeByIdUseCase,
        )

        underTest = DeviceCenterViewModel(
            getDevicesUseCase = getDevicesUseCase,
            isCameraUploadsEnabledUseCase = isCameraUploadsEnabledUseCase,
            deviceUINodeListMapper = deviceUINodeListMapper,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            removeDeviceFolderConnectionUseCase = removeDeviceFolderConnectionUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
        )
    }

    private suspend fun setupDefaultMocks() {
        whenever(isCameraUploadsEnabledUseCase()).thenReturn(isCameraUploadsEnabled)
        whenever(
            getDevicesUseCase()
        ).thenReturn(listOf(mock<OwnDeviceNode>()))
        whenever(
            deviceUINodeListMapper(
                deviceNodes = any(),
            )
        ).thenReturn(listOf(ownDeviceUINode))
    }

    @Test
    fun `test that the initial state is returned`() = runTest {
        underTest.state.test {
            val initialState = awaitItem()
            assertThat(initialState.devices).isEmpty()
            assertThat(initialState.isCameraUploadsEnabled).isFalse()
            assertThat(initialState.isInitialLoadingFinished).isFalse()
            assertThat(initialState.selectedDevice).isNull()
            assertThat(initialState.menuClickedDevice).isNull()
            assertThat(initialState.deviceToRename).isNull()
            assertThat(initialState.itemsToDisplay).isEmpty()
            assertThat(initialState.exitFeature).isEqualTo(consumed)
            assertThat(initialState.renameDeviceSuccess).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that the backup information is retrieved`() = runTest {
        setupDefaultMocks()
        underTest.getBackupInfo()
        underTest.state.test {
            val state = awaitItem()
            assertThat(state.devices).isEqualTo(listOf(ownDeviceUINode))
            assertThat(state.isCameraUploadsEnabled).isEqualTo(isCameraUploadsEnabled)
            assertThat(state.itemsToDisplay).isEqualTo(listOf(ownDeviceUINode))
        }
    }

    @Test
    fun `test that the initial loading is completed when the backup information is retrieved`() =
        runTest {
            setupDefaultMocks()
            underTest.getBackupInfo()
            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isInitialLoadingFinished).isTrue()
            }
        }

    @Test
    fun `test that the initial loading is still completed when retrieving the backup information throws an exception`() =
        runTest {
            whenever(isCameraUploadsEnabledUseCase()).thenThrow(RuntimeException())
            underTest.getBackupInfo()
            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isInitialLoadingFinished).isTrue()
            }
        }

    @Test
    fun `test that the selected device is updated when the backup information is refreshed`() =
        runTest {
            setupDefaultMocks()
            underTest.getBackupInfo()
            underTest.state.test {
                val firstState = awaitItem()
                assertThat(firstState.devices).isEqualTo(listOf(ownDeviceUINode))
                assertThat(firstState.selectedDevice).isNull()
                assertThat(firstState.itemsToDisplay).isEqualTo(listOf(ownDeviceUINode))

                underTest.showDeviceFolders(ownDeviceUINode)
                val secondState = awaitItem()
                assertThat(secondState.selectedDevice).isEqualTo(ownDeviceUINode)
                assertThat(secondState.itemsToDisplay).isEqualTo(listOf(ownDeviceFolderUINode))

                val updatedOwnDeviceFolderUINode = ownDeviceFolderUINode.copy(
                    status = DeviceCenterUINodeStatus.Updating,
                )
                val updatedOwnDeviceUINode = ownDeviceUINode.copy(
                    status = DeviceCenterUINodeStatus.Updating,
                    folders = listOf(updatedOwnDeviceFolderUINode)
                )
                whenever(
                    deviceUINodeListMapper(
                        deviceNodes = any(),
                    )
                ).thenReturn(listOf(updatedOwnDeviceUINode))

                underTest.getBackupInfo()
                val thirdState = awaitItem()
                assertThat(thirdState.devices).isEqualTo(listOf(updatedOwnDeviceUINode))
                assertThat(thirdState.selectedDevice).isEqualTo(updatedOwnDeviceUINode)
                assertThat(thirdState.itemsToDisplay).isEqualTo(listOf(updatedOwnDeviceFolderUINode))
            }
        }

    @Test
    fun `test that the selected device is null when it is missing from the refreshed backup information`() =
        runTest {
            setupDefaultMocks()
            underTest.getBackupInfo()
            underTest.state.test {
                val firstState = awaitItem()
                assertThat(firstState.devices).isEqualTo(listOf(ownDeviceUINode))
                assertThat(firstState.selectedDevice).isNull()
                assertThat(firstState.itemsToDisplay).isEqualTo(listOf(ownDeviceUINode))

                underTest.showDeviceFolders(ownDeviceUINode)
                val secondState = awaitItem()
                assertThat(secondState.selectedDevice).isEqualTo(ownDeviceUINode)
                assertThat(secondState.itemsToDisplay).isEqualTo(listOf(ownDeviceFolderUINode))

                val updatedOwnDeviceUINode = ownDeviceUINode.copy(
                    id = "9012-3456",
                    status = DeviceCenterUINodeStatus.Updating,
                )
                whenever(
                    deviceUINodeListMapper(
                        deviceNodes = any(),
                    )
                ).thenReturn(listOf(updatedOwnDeviceUINode))

                underTest.getBackupInfo()
                val thirdState = awaitItem()
                assertThat(thirdState.devices).isEqualTo(listOf(updatedOwnDeviceUINode))
                assertThat(thirdState.selectedDevice).isNull()
                assertThat(thirdState.itemsToDisplay).isEqualTo(listOf(updatedOwnDeviceUINode))
            }
        }

    @Test
    fun `test that the selected device is still null when there is no selected device and the backup information is refreshed`() =
        runTest {
            setupDefaultMocks()
            underTest.getBackupInfo()
            underTest.state.test {
                val firstState = awaitItem()
                assertThat(firstState.devices).isEqualTo(listOf(ownDeviceUINode))
                assertThat(firstState.selectedDevice).isNull()
                assertThat(firstState.itemsToDisplay).isEqualTo(listOf(ownDeviceUINode))

                val updatedOwnDeviceUINode = ownDeviceUINode.copy(
                    status = DeviceCenterUINodeStatus.Updating,
                )
                whenever(
                    deviceUINodeListMapper(
                        deviceNodes = any(),
                    )
                ).thenReturn(listOf(updatedOwnDeviceUINode))

                underTest.getBackupInfo()
                val secondState = awaitItem()
                assertThat(secondState.devices).isEqualTo(listOf(updatedOwnDeviceUINode))
                assertThat(secondState.selectedDevice).isNull()
                assertThat(secondState.itemsToDisplay).isEqualTo(listOf(updatedOwnDeviceUINode))
            }
        }

    @Test
    fun `test that the list of folders are shown when a device is selected`() = runTest {
        setupDefaultMocks()
        underTest.getBackupInfo()
        underTest.showDeviceFolders(ownDeviceUINode)

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.devices).isEqualTo(listOf(ownDeviceUINode))
            assertThat(state.selectedDevice).isEqualTo(ownDeviceUINode)
            assertThat(state.itemsToDisplay).isEqualTo(listOf(ownDeviceFolderUINode))
        }
    }

    @Test
    fun `test that the bottom dialog is shown when the device context menu is selected`() =
        runTest {
            setupDefaultMocks()
            underTest.setMenuClickedDevice(ownDeviceUINode)

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.menuClickedDevice).isEqualTo(ownDeviceUINode)
            }
        }

    @Test
    fun `test that the bottom dialog is hidden when a back press event occurs`() = runTest {
        setupDefaultMocks()
        underTest.setMenuClickedDevice(ownDeviceUINode)
        underTest.handleBackPress()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.menuClickedDevice).isNull()
        }
    }

    @Test
    fun `test that the rename device dialog is shown`() =
        runTest {
            setupDefaultMocks()
            underTest.setDeviceToRename(ownDeviceUINode)

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.deviceToRename).isEqualTo(ownDeviceUINode)
            }
        }

    @Test
    fun `test that the rename device dialog is hidden when dismissed by the user`() = runTest {
        setupDefaultMocks()
        underTest.setDeviceToRename(ownDeviceUINode)
        underTest.resetDeviceToRename()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.deviceToRename).isNull()
        }
    }

    @Test
    fun `test that the rename device dialog is hidden when a back press event occurs`() =
        runTest {
            setupDefaultMocks()
            underTest.setDeviceToRename(ownDeviceUINode)
            underTest.handleBackPress()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.deviceToRename).isNull()
            }
        }

    @Test
    fun `test that the user goes back to device view when going back from folder view`() =
        runTest {
            setupDefaultMocks()
            underTest.getBackupInfo()
            underTest.showDeviceFolders(ownDeviceUINode)
            underTest.handleBackPress()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.devices).isEqualTo(listOf(ownDeviceUINode))
                assertThat(state.selectedDevice).isNull()
                assertThat(state.itemsToDisplay).isEqualTo(listOf(ownDeviceUINode))
            }
        }

    @Test
    fun `test that the user exits the device center when going back from device view`() =
        runTest {
            setupDefaultMocks()
            underTest.handleBackPress()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.exitFeature).isEqualTo(triggered)
            }
        }

    @Test
    fun `test that the user has successfully renamed a device`() = runTest {
        underTest.handleRenameDeviceSuccess()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.deviceToRename).isNull()
            assertThat(state.renameDeviceSuccess).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that the rename device success event is consumed`() = runTest {
        underTest.resetRenameDeviceSuccessEvent()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.renameDeviceSuccess).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that onSearchQueryChanged updates the search query and filters results`() = runTest {
        val query = "Galaxy S24"
        val deviceEntities: List<DeviceNode> = mock()
        val firstItem = mock<DeviceUINode> {
            on { it.id } doReturn "1234-5678"
            on { it.name } doReturn "Samsung Galaxy S24"
        }
        val secondItem = mock<DeviceUINode> {
            on { it.id } doReturn "9012-3456"
            on { it.name } doReturn "Samsung Galaxy S24 Ultra"
        }
        val thirdItem = mock<DeviceUINode> {
            on { it.id } doReturn "ABCD-EFGH"
            on { it.name } doReturn "Samsung Galaxy S22"
        }
        val itemsToDisplay = listOf(
            firstItem,
            secondItem,
            thirdItem
        )
        whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)
        whenever(
            getDevicesUseCase()
        ).thenReturn(deviceEntities)
        whenever(
            deviceUINodeListMapper(
                deviceNodes = deviceEntities,
            )
        ).thenReturn(itemsToDisplay)

        underTest.getBackupInfo()
        underTest.onSearchQueryChanged(query)

        assertThat(underTest.state.value.searchQuery).isEqualTo(query)
        assertThat(underTest.state.value.filteredUiItems).isEqualTo(listOf(firstItem, secondItem))
    }

    @Test
    fun `test that on search close clicked resets the filtered items and collapses the search`() =
        runTest {
            val query = "Galaxy S24"
            val deviceEntities: List<DeviceNode> = mock()
            val firstItem = mock<DeviceUINode> {
                on { it.id } doReturn "1234-5678"
                on { it.name } doReturn "Samsung Galaxy S24"
            }
            val secondItem = mock<DeviceUINode> {
                on { it.id } doReturn "9012-3456"
                on { it.name } doReturn "Samsung Galaxy S24 Ultra"
            }
            val thirdItem = mock<DeviceUINode> {
                on { it.id } doReturn "ABCD-EFGH"
                on { it.name } doReturn "Samsung Galaxy S22"
            }
            val itemsToDisplay = listOf(
                firstItem,
                secondItem,
                thirdItem
            )
            whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)
            whenever(
                getDevicesUseCase()
            ).thenReturn(deviceEntities)
            whenever(
                deviceUINodeListMapper(
                    deviceNodes = deviceEntities,
                )
            ).thenReturn(itemsToDisplay)

            underTest.getBackupInfo()
            underTest.onSearchQueryChanged(query)
            underTest.onSearchCloseClicked()

            assertThat(underTest.state.value.searchWidgetState).isEqualTo(SearchWidgetState.COLLAPSED)
            assertThat(underTest.state.value.filteredUiItems).isNull()
        }

    @Test
    fun `test that onSearchClicked expands the searchWidgetState`() = runTest {
        underTest.onSearchClicked()

        assertThat(underTest.state.value.searchWidgetState).isEqualTo(SearchWidgetState.EXPANDED)
    }

    @Test
    fun `test that the folder context menu is hidden when a back press event occurs`() = runTest {
        setupDefaultMocks()
        underTest.setMenuClickedFolder(ownDeviceFolderUINode)
        underTest.handleBackPress()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.menuClickedFolder).isNull()
        }
    }

    @Test
    fun `test that the network connectivity state is updated`() = runTest {

        underTest.state.test {
            var state = awaitItem()
            assertThat(state.isNetworkConnected).isFalse()

            monitorConnectivityFlow.emit(true)
            state = awaitItem()
            assertThat(state.isNetworkConnected).isTrue()

            monitorConnectivityFlow.emit(false)
            state = awaitItem()
            assertThat(state.isNetworkConnected).isFalse()
        }
    }

    @Test
    fun `test that shouldNavigateToSyncs returns true for OwnDeviceUINode`() {
        val result = underTest.shouldNavigateToSyncs(ownDeviceUINode)
        assertThat(result).isTrue()
    }

    @Test
    fun `test that shouldNavigateToSyncs returns false for other DeviceUINode`() {
        val otherDeviceUINode = mock<DeviceUINode>()
        val result = underTest.shouldNavigateToSyncs(otherDeviceUINode)
        assertThat(result).isFalse()
    }

    @Test
    fun `test that the folder context menu is selected`() = runTest {
        underTest.setMenuClickedFolder(ownDeviceFolderUINode)

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.menuClickedFolder).isEqualTo(ownDeviceFolderUINode)
            assertThat(state.menuClickedDevice).isNull()
        }
    }

    @Test
    fun `test that the folder connection is removed successfully`() = runTest {
        setupDefaultMocks()
        underTest.getBackupInfo()
        underTest.showDeviceFolders(ownDeviceUINode)

        underTest.removeFolderConnection(ownDeviceFolderUINode)

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.removeFolderConnectionSuccess).isEqualTo(triggered)
            verify(removeDeviceFolderConnectionUseCase).invoke(ownDeviceFolderUINode.id.toLong())
        }
    }

    @Test
    fun `test that the remove folder connection success event is consumed`() = runTest {
        underTest.resetRemoveFolderConnectionSuccess()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.removeFolderConnectionSuccess).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that the info selected item is updated`() = runTest {
        underTest.onInfoClicked(ownDeviceUINode)

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.infoSelectedItem).isEqualTo(ownDeviceUINode)
        }
    }

    @Test
    fun `test that the info selected item is reset on back press`() = runTest {
        underTest.onInfoClicked(ownDeviceUINode)
        underTest.onInfoBackPressHandle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.infoSelectedItem).isNull()
        }
    }

    @Test
    fun `test that the refresh backup info prompt flow emits periodically`() = runTest {
        underTest.refreshBackupInfoPromptFlow.test {
            awaitItem() // Initial emission
            // Advance time to skip the delay (30 seconds)
            testScheduler.advanceTimeBy(30_000 + 1)
            awaitItem() // Second emission after 30 seconds
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the exit feature event is reset`() = runTest {

        underTest.resetExitFeature()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.exitFeature).isEqualTo(consumed)
        }
    }
    @Test
    fun `test that a folder of this device with a node opens the node options of this device`() =
        runTest {
            underTest.showDeviceFolders(ownDeviceUINode)
            whenever(getNodeByIdUseCase(NodeId(ownDeviceFolderUINode.rootHandle)))
                .thenReturn(mock<TypedFolderNode>())

            underTest.onFolderMenuClicked(ownDeviceFolderUINode)

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.menuClickedFolder).isEqualTo(ownDeviceFolderUINode)
                assertThat(state.folderMenuEvent).isEqualTo(
                    triggered(
                        FolderMenu.NodeOptions(
                            nodeHandle = ownDeviceFolderUINode.rootHandle,
                            nodeSourceType = NodeSourceType.DEVICE_CENTER,
                        )
                    )
                )
            }
        }

    @Test
    fun `test that a folder of another device with a node opens the node options of another device`() =
        runTest {
            underTest.showDeviceFolders(otherDeviceUINode)
            whenever(getNodeByIdUseCase(NodeId(otherDeviceFolderUINode.rootHandle)))
                .thenReturn(mock<TypedFolderNode>())

            underTest.onFolderMenuClicked(otherDeviceFolderUINode)

            underTest.state.test {
                assertThat(awaitItem().folderMenuEvent).isEqualTo(
                    triggered(
                        FolderMenu.NodeOptions(
                            nodeHandle = otherDeviceFolderUINode.rootHandle,
                            nodeSourceType = NodeSourceType.DEVICE_CENTER_OTHER_DEVICE,
                        )
                    )
                )
            }
        }

    @Test
    fun `test that a folder without a node opens the fallback sheet`() = runTest {
        underTest.showDeviceFolders(otherDeviceUINode)
        whenever(getNodeByIdUseCase(NodeId(otherDeviceFolderUINode.rootHandle))).thenReturn(null)

        underTest.onFolderMenuClicked(otherDeviceFolderUINode)

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.menuClickedFolder).isEqualTo(otherDeviceFolderUINode)
            assertThat(state.folderMenuEvent).isEqualTo(triggered(FolderMenu.Fallback))
        }
    }

    @Test
    fun `test that a folder opens the fallback sheet when the node lookup fails`() = runTest {
        underTest.showDeviceFolders(otherDeviceUINode)
        whenever(getNodeByIdUseCase(NodeId(otherDeviceFolderUINode.rootHandle)))
            .thenThrow(RuntimeException())

        underTest.onFolderMenuClicked(otherDeviceFolderUINode)

        underTest.state.test {
            assertThat(awaitItem().folderMenuEvent).isEqualTo(triggered(FolderMenu.Fallback))
        }
    }

    @Test
    fun `test that onFolderMenuEventConsumed consumes the folder menu event`() = runTest {
        underTest.showDeviceFolders(otherDeviceUINode)
        whenever(getNodeByIdUseCase(NodeId(otherDeviceFolderUINode.rootHandle))).thenReturn(null)
        underTest.onFolderMenuClicked(otherDeviceFolderUINode)

        underTest.onFolderMenuEventConsumed()

        underTest.state.test {
            assertThat(awaitItem().folderMenuEvent).isEqualTo(consumed())
        }
    }

    @Test
    fun `test that removeConnectionOfFolderNode removes the connection of a folder of another device`() =
        runTest {
            underTest.showDeviceFolders(otherDeviceUINode)
            underTest.setMenuClickedFolder(otherDeviceFolderUINode)

            underTest.removeConnectionOfFolderNode(NodeId(otherDeviceFolderUINode.rootHandle))

            underTest.state.test {
                assertThat(awaitItem().removeFolderConnectionSuccess).isEqualTo(triggered)
            }
            verify(removeDeviceFolderConnectionUseCase).invoke(otherDeviceFolderUINode.id.toLong())
        }

    @Test
    fun `test that removeConnectionOfFolderNode does nothing for a folder of this device`() =
        runTest {
            underTest.showDeviceFolders(ownDeviceUINode)
            underTest.setMenuClickedFolder(ownDeviceFolderUINode)

            underTest.removeConnectionOfFolderNode(NodeId(ownDeviceFolderUINode.rootHandle))

            verifyNoInteractions(removeDeviceFolderConnectionUseCase)
        }

    @Test
    fun `test that removeConnectionOfFolderNode does nothing when the node is not the selected folder`() =
        runTest {
            underTest.showDeviceFolders(otherDeviceUINode)
            underTest.setMenuClickedFolder(otherDeviceFolderUINode)

            underTest.removeConnectionOfFolderNode(NodeId(999L))

            verify(removeDeviceFolderConnectionUseCase, never()).invoke(any())
        }
    @Test
    fun `test that the folder menu is dropped when the selected device changes during the node lookup`() =
        runTest {
            val lookup = CompletableDeferred<TypedNode?>()
            underTest.showDeviceFolders(otherDeviceUINode)
            getNodeByIdUseCase.stub {
                onBlocking { invoke(NodeId(otherDeviceFolderUINode.rootHandle), false) } doSuspendableAnswer {
                    lookup.await()
                }
            }

            underTest.onFolderMenuClicked(otherDeviceFolderUINode)
            underTest.showDeviceFolders(ownDeviceUINode)
            lookup.complete(mock<TypedFolderNode>())

            underTest.state.test {
                assertThat(awaitItem().folderMenuEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that removeConnectionOfFolderNode does nothing when no device is selected`() =
        runTest {
            underTest.setMenuClickedFolder(otherDeviceFolderUINode)

            underTest.removeConnectionOfFolderNode(NodeId(otherDeviceFolderUINode.rootHandle))

            verifyNoInteractions(removeDeviceFolderConnectionUseCase)
        }

    @Test
    fun `test that removeConnectionOfFolderNode does nothing when the folder is not in the list of the selected device`() =
        runTest {
            underTest.showDeviceFolders(otherDeviceUINode.copy(folders = emptyList()))
            underTest.setMenuClickedFolder(otherDeviceFolderUINode)

            underTest.removeConnectionOfFolderNode(NodeId(otherDeviceFolderUINode.rootHandle))

            verifyNoInteractions(removeDeviceFolderConnectionUseCase)
        }
}
