package mega.privacy.android.feature.sync.ui

import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.StateFlow
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.navigation.SyncProgressInitialTab
import mega.privacy.android.feature.sync.ui.model.SyncUiItem
import mega.privacy.android.feature.sync.ui.stopbackup.STOP_BACKUP_CONFIRMATION_DIALOG_BODY_TEST_TAG
import mega.privacy.android.feature.sync.ui.stopbackup.StopBackupConfirmationDialogBody
import mega.privacy.android.feature.sync.ui.synclist.folders.STOP_SYNC_CONFIRM_DIALOG_TEST_TAG
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersAction
import mega.privacy.android.feature.sync.ui.synclist.folders.StopSyncConfirmDialog
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersRoute
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersScreen
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersUiState
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersViewModel
import mega.privacy.android.feature.sync.ui.synclist.folders.TEST_TAG_SYNC_LIST_SCREEN_EMPTY_STATUS_BACKUP_BUTTON
import mega.privacy.android.feature.sync.ui.synclist.folders.TEST_TAG_SYNC_LIST_SCREEN_EMPTY_STATUS_SYNC_BUTTON
import mega.privacy.android.feature.sync.ui.synclist.folders.TEST_TAG_SYNC_LIST_SCREEN_EMPTY_STATUS_TEXT
import mega.privacy.android.feature.sync.ui.synclist.folders.TEST_TAG_SYNC_LIST_SCREEN_FAB
import mega.privacy.android.feature.sync.ui.synclist.folders.TEST_TAG_SYNC_LIST_SCREEN_LOADING_STATE
import mega.privacy.android.feature.sync.ui.views.TAG_SYNC_LIST_SCREEN_NO_ITEMS
import mega.privacy.android.feature.sync.ui.views.TEST_TAG_SYNC_CARD_EXCLUSIONS
import mega.privacy.android.feature.sync.ui.views.TEST_TAG_SYNC_CARD_PROGRESS_PANEL
import mega.privacy.android.feature.sync.ui.views.TEST_TAG_SYNC_CARD_REVIEW_ISSUES
import mega.privacy.android.feature.sync.ui.views.TEST_TAG_SYNC_ITEM_VIEW
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.resources.R as sharedResR
import mega.privacy.mobile.analytics.event.SyncCardExpandedEvent
import mega.privacy.mobile.analytics.event.SyncFoldersListDisplayedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config

@Config(qualifiers = "fr-rFr-w1080dp-h1920dp")
@RunWith(AndroidJUnit4::class)
class SyncFoldersScreenTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val viewModel: SyncFoldersViewModel = Mockito.mock()
    private val state: StateFlow<SyncFoldersUiState> = Mockito.mock()

    @Test
    fun `test that folders list is displayed when there are folders`() {
        val folderName = "Folder name"
        val syncFoldersUiState = SyncFoldersUiState(persistentListOf(
                SyncUiItem(
                    id = 1L,
                    syncType = SyncType.TYPE_TWOWAY,
                    folderPairName = folderName,
                    status = SyncStatus.SYNCING,
                    hasStalledIssues = false,
                    deviceStoragePath = folderName,
                    megaStoragePath = folderName,
                    megaStorageNodeId = NodeId(1234L),
                    expanded = false,
                    uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM")
                )
            )
        )
        whenever(state.value).thenReturn(
            syncFoldersUiState
        )
        whenever(viewModel.uiState).thenReturn(state)
        composeTestRule.setContent {
            SyncFoldersRoute(
                onAction = viewModel::handleAction,
                onSelectStopBackupDestinationClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenMegaFolderClicked = {},
                onExclusionsClicked = { _, _ -> },
                onOpenSyncProgress = { _, _ -> },
                onCameraUploadsSettingsClicked = {},
                uiState = syncFoldersUiState,
                deviceName = "Device Name",
            )
        }

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_VIEW).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TAG_SYNC_LIST_SCREEN_NO_ITEMS).assertDoesNotExist()
    }

    @Test
    fun `test that folders list empty state is properly displayed when there are no synced folders`() {
        val syncFoldersUiState = SyncFoldersUiState(
            syncUiItems = persistentListOf(),
        )
        whenever(state.value).thenReturn(syncFoldersUiState)
        whenever(viewModel.uiState).thenReturn(state)
        composeTestRule.setContent {
            SyncFoldersRoute(
                onAction = viewModel::handleAction,
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                onSelectStopBackupDestinationClicked = {},
                issuesInfoClicked = {},
                uiState = syncFoldersUiState,
                deviceName = "Device Name",
                onOpenMegaFolderClicked = {},
                onExclusionsClicked = { _, _ -> },
                onOpenSyncProgress = { _, _ -> },
                onCameraUploadsSettingsClicked = {},
            )
        }

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_VIEW).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TAG_SYNC_LIST_SCREEN_NO_ITEMS).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(sharedResR.string.sync_list_empty_state_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_LIST_SCREEN_EMPTY_STATUS_TEXT)
            .assertIsDisplayed()
            .assertTextEquals(context.getString(sharedResR.string.sync_list_empty_state_message))
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_LIST_SCREEN_EMPTY_STATUS_SYNC_BUTTON)
            .assertIsDisplayed()
            .assertTextEquals(context.getString(sharedResR.string.device_center_sync_add_new_syn_button_option))
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_LIST_SCREEN_EMPTY_STATUS_BACKUP_BUTTON)
            .assertIsDisplayed()
            .assertTextEquals(context.getString(sharedResR.string.device_center_sync_add_new_backup_button_option))
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_LIST_SCREEN_FAB).assertIsNotDisplayed()
    }

    @Test
    fun `test that click the empty state buttons don't send any analytics tracker event`() {
        val syncFoldersUiState = SyncFoldersUiState(
            syncUiItems = persistentListOf(),
        )
        whenever(state.value).thenReturn(syncFoldersUiState)
        whenever(viewModel.uiState).thenReturn(state)
        composeTestRule.setContent {
            SyncFoldersRoute(
                onAction = viewModel::handleAction,
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                onSelectStopBackupDestinationClicked = {},
                issuesInfoClicked = {},
                uiState = syncFoldersUiState,
                deviceName = "Device Name",
                onOpenMegaFolderClicked = {},
                onExclusionsClicked = { _, _ -> },
                onOpenSyncProgress = { _, _ -> },
                onCameraUploadsSettingsClicked = {},
            )
        }

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_LIST_SCREEN_EMPTY_STATUS_SYNC_BUTTON)
            .performClick()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_LIST_SCREEN_EMPTY_STATUS_BACKUP_BUTTON)
            .performClick()
        assertThat(analyticsRule.events).isEmpty()
    }

    @Test
    fun `test that the loading screen is shown`() {
        composeTestRule.setContent {
            SyncFoldersScreen(
                syncUiItems = persistentListOf(),
                cardExpanded = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                isLoading = true,
                deviceName = "Device Name",
            )
        }
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_LIST_SCREEN_LOADING_STATE).assertIsDisplayed()
    }

    @Test
    fun `test that stop sync confirm dialog is properly displayed `() {
        composeTestRule.setContent {
            StopSyncConfirmDialog(
                onConfirm = {},
                onDismiss = {},
            )
        }

        composeTestRule.onNodeWithTag(STOP_SYNC_CONFIRM_DIALOG_TEST_TAG)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedResR.string.sync_stop_sync_confirm_dialog_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedResR.string.sync_stop_sync_confirm_dialog_message))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedResR.string.sync_stop_sync_button))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedResR.string.general_dialog_cancel_button))
            .assertIsDisplayed()
    }

    @Test
    fun `test that stop backup confirm dialog is properly displayed `() {
        composeTestRule.setContent {
            StopBackupConfirmationDialogBody(
                onConfirm = { _, _ -> },
                onDismiss = {},
                onSelectStopBackupDestinationClicked = {},
                folderName = null
            )
        }
        composeTestRule.onNodeWithTag(STOP_BACKUP_CONFIRMATION_DIALOG_BODY_TEST_TAG)
            .assertIsDisplayed()
            .assertHasNoClickAction()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.sync_stop_backup_confirm_dialog_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.sync_stop_backup_confirm_dialog_text))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.sync_stop_backup_confirm_dialog_delete_explanation))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.sync_stop_backup_confirm_dialog_move_cloud_drive))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.sync_stop_backup_confirm_dialog_delete_permanently))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.general_dialog_cancel_button))
            .assertIsDisplayed()
    }

    @Test
    fun `test that display the list of Sync Folders send the right analytics tracker event`() {
        composeTestRule.setContent {
            SyncFoldersScreen(
                syncUiItems = persistentListOf(
                    SyncUiItem(
                        id = 1L,
                        syncType = SyncType.TYPE_TWOWAY,
                        folderPairName = "Sync Name",
                        status = SyncStatus.SYNCING,
                        deviceStoragePath = "Device Path",
                        hasStalledIssues = false,
                        megaStoragePath = "MEGA Path",
                        megaStorageNodeId = NodeId(1111L),
                        expanded = false,
                        uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM")
                    ),
                    SyncUiItem(
                        id = 2L,
                        syncType = SyncType.TYPE_BACKUP,
                        folderPairName = "Backup Name",
                        status = SyncStatus.SYNCING,
                        deviceStoragePath = "Device Path",
                        hasStalledIssues = false,
                        megaStoragePath = "MEGA Path",
                        megaStorageNodeId = NodeId(2222L),
                        expanded = false,
                        uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM")
                    )
                ),
                cardExpanded = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                isLoading = false,
                deviceName = "Device Name",
            )
        }
        assertThat(analyticsRule.events).contains(SyncFoldersListDisplayedEvent)
    }

    @Test
    fun `test that expand a Sync card sends the right analytics tracker event`() {
        composeTestRule.setContent {
            SyncFoldersScreen(
                syncUiItems = persistentListOf(
                    SyncUiItem(
                        id = 1L,
                        syncType = SyncType.TYPE_TWOWAY,
                        folderPairName = "Sync Name",
                        status = SyncStatus.SYNCING,
                        deviceStoragePath = "Device Path",
                        hasStalledIssues = false,
                        megaStoragePath = "MEGA Path",
                        megaStorageNodeId = NodeId(1111L),
                        expanded = false,
                        uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM")
                    ),
                ),
                cardExpanded = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                isLoading = false,
                deviceName = "Device Name",
            )
        }
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_VIEW).assertIsDisplayed().performClick()
        assertThat(analyticsRule.events).contains(SyncCardExpandedEvent)
    }

    @Test
    fun `test that collapse a Sync card does not send any analytics tracker event `() {
        composeTestRule.setContent {
            SyncFoldersScreen(
                syncUiItems = persistentListOf(
                    SyncUiItem(
                        id = 1L,
                        syncType = SyncType.TYPE_TWOWAY,
                        folderPairName = "Sync Name",
                        status = SyncStatus.SYNCING,
                        deviceStoragePath = "Device Path",
                        hasStalledIssues = false,
                        megaStoragePath = "MEGA Path",
                        megaStorageNodeId = NodeId(1111L),
                        expanded = true,
                        uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM")
                    ),
                ),
                cardExpanded = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                isLoading = false,
                deviceName = "Device Name",
            )
        }
        analyticsRule.events.clear()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_VIEW).assertIsDisplayed().performClick()
        assertThat(analyticsRule.events).isEmpty()
    }


    /**
     * The route is the only place that reads the flag out of state and turns a card into the pair
     * the Manage destination is keyed on, so both are asserted here rather than on the screen.
     */
    @Test
    fun `test that the route passes the exclusions flag down to the card`() {
        setRouteContent(isExclusionsEnabled = true)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_EXCLUSIONS).assertIsDisplayed()
    }

    @Test
    fun `test that the route hides the exclusions action when the flag is off`() {
        setRouteContent(isExclusionsEnabled = false)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_EXCLUSIONS).assertDoesNotExist()
    }

    @Test
    fun `test that the route reports the sync id and local root of the card that was tapped`() {
        var reported: Pair<Long, UriPath>? = null
        setRouteContent(
            isExclusionsEnabled = true,
            onExclusionsClicked = { syncId, localRoot -> reported = syncId to localRoot },
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_EXCLUSIONS).performClick()

        assertThat(reported).isEqualTo(EXCLUSIONS_SYNC_ID to UriPath(EXCLUSIONS_LOCAL_ROOT))
    }

    @Test
    fun `test that the route opens the progress screen on the Active tab when the progress panel is tapped`() {
        val opened = mutableListOf<Pair<Long, SyncProgressInitialTab>>()
        setRouteContent(
            isSyncProgressEnabled = true,
            cardProgress = persistentMapOf(EXCLUSIONS_SYNC_ID to progress(SyncCardStatus.Updating)),
            onOpenSyncProgress = { syncId, tab -> opened += syncId to tab },
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).performClick()

        assertThat(opened).containsExactly(EXCLUSIONS_SYNC_ID to SyncProgressInitialTab.Active)
    }

    @Test
    fun `test that the route opens the progress screen on the Issues tab when review issues is tapped`() {
        val opened = mutableListOf<Pair<Long, SyncProgressInitialTab>>()
        setRouteContent(
            isSyncProgressEnabled = true,
            cardProgress = persistentMapOf(EXCLUSIONS_SYNC_ID to progress(SyncCardStatus.CantSync(3))),
            onOpenSyncProgress = { syncId, tab -> opened += syncId to tab },
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_REVIEW_ISSUES).performClick()

        assertThat(opened).containsExactly(EXCLUSIONS_SYNC_ID to SyncProgressInitialTab.Issues)
    }

    @Test
    fun `test that the route draws no progress panel when the sync progress flag is off`() {
        setRouteContent(
            isSyncProgressEnabled = false,
            cardProgress = persistentMapOf(EXCLUSIONS_SYNC_ID to progress(SyncCardStatus.CantSync(3))),
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_REVIEW_ISSUES).assertDoesNotExist()
    }

    @Test
    fun `test that the route draws no progress panel for a card without a progress entry`() {
        val opened = mutableListOf<Pair<Long, SyncProgressInitialTab>>()
        setRouteContent(
            isSyncProgressEnabled = true,
            onOpenSyncProgress = { syncId, tab -> opened += syncId to tab },
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertDoesNotExist()
        assertThat(opened).isEmpty()
    }

    @Test
    fun `test that the route draws no progress panel for a camera uploads card`() {
        setRouteContent(
            isSyncProgressEnabled = true,
            cardProgress = persistentMapOf(EXCLUSIONS_SYNC_ID to progress(SyncCardStatus.Updating)),
            syncType = SyncType.TYPE_CAMERA_UPLOADS,
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertDoesNotExist()
    }

    @Test
    fun `test that tapping the card name still expands the card when the progress panel is drawn`() {
        val actions = mutableListOf<SyncFoldersAction>()
        val opened = mutableListOf<Pair<Long, SyncProgressInitialTab>>()
        setRouteContent(
            isSyncProgressEnabled = true,
            cardProgress = persistentMapOf(EXCLUSIONS_SYNC_ID to progress(SyncCardStatus.Updating)),
            expanded = false,
            onOpenSyncProgress = { syncId, tab -> opened += syncId to tab },
            onAction = { actions += it },
        )
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertExists()

        composeTestRule.onNodeWithText("Folder name", useUnmergedTree = true).performClick()

        val expanded = actions.filterIsInstance<SyncFoldersAction.CardExpanded>().single()
        assertThat(expanded.syncUiItem.id).isEqualTo(EXCLUSIONS_SYNC_ID)
        assertThat(expanded.expanded).isTrue()
        assertThat(opened).isEmpty()
    }

    private fun progress(status: SyncCardStatus) = SyncCardProgress(
        status = status,
        percent = 42,
        itemsLeft = 172,
        uploadSpeed = 4_404_019L,
        downloadSpeed = null,
        pauseAction = SyncPauseAction.Pause,
    )

    private fun setRouteContent(
        isExclusionsEnabled: Boolean = false,
        onExclusionsClicked: (Long, UriPath) -> Unit = { _, _ -> },
        isSyncProgressEnabled: Boolean = false,
        cardProgress: ImmutableMap<Long, SyncCardProgress> = persistentMapOf(),
        syncType: SyncType = SyncType.TYPE_TWOWAY,
        expanded: Boolean = true,
        onOpenSyncProgress: (Long, SyncProgressInitialTab) -> Unit = { _, _ -> },
        onAction: (SyncFoldersAction) -> Unit = viewModel::handleAction,
    ) {
        val uiState = SyncFoldersUiState(
            syncUiItems = persistentListOf(
                SyncUiItem(
                    id = EXCLUSIONS_SYNC_ID,
                    syncType = syncType,
                    folderPairName = "Folder name",
                    status = SyncStatus.SYNCING,
                    hasStalledIssues = false,
                    deviceStoragePath = "Folder name",
                    megaStoragePath = "Folder name",
                    megaStorageNodeId = NodeId(9999L),
                    expanded = expanded,
                    uriPath = UriPath(EXCLUSIONS_LOCAL_ROOT),
                )
            ),
            isExclusionsEnabled = isExclusionsEnabled,
            cardProgress = cardProgress,
            isSyncProgressEnabled = isSyncProgressEnabled,
        )
        whenever(state.value).thenReturn(uiState)
        whenever(viewModel.uiState).thenReturn(state)
        composeTestRule.setContent {
            SyncFoldersRoute(
                onAction = onAction,
                onSelectStopBackupDestinationClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenMegaFolderClicked = {},
                onExclusionsClicked = onExclusionsClicked,
                onOpenSyncProgress = onOpenSyncProgress,
                onCameraUploadsSettingsClicked = {},
                uiState = uiState,
                deviceName = "Device Name",
            )
        }
    }
}

/** Distinct from the card's MEGA node handle, so a mix-up of the two fails the assertion. */
private const val EXCLUSIONS_SYNC_ID = 4321L
private const val EXCLUSIONS_LOCAL_ROOT =
    "content://com.android.externalstorage.documents/tree/primary%3ADocuments"
