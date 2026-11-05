package mega.privacy.android.feature.sync.ui.synclist

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.ui.SyncMonitorState
import mega.privacy.android.feature.sync.ui.model.SyncUiItem
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersUiState
import mega.privacy.android.feature.sync.ui.synclist.solvedissues.SyncSolvedIssuesState
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.SyncStalledIssuesState
import mega.privacy.android.feature.sync.ui.views.SYNC_PAUSE_REASON_BANNER_TAG
import mega.privacy.android.shared.sync.ui.permissions.SyncPermissionsManager
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
internal class SyncListTabContentTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val syncUiItem = mock<SyncUiItem> {
        on { syncType } doReturn SyncType.TYPE_TWOWAY
    }

    @Test
    fun `test that the pause reason banner is not shown when the list has only camera uploads`() {
        val cameraUploadsItem = mock<SyncUiItem> {
            on { syncType } doReturn SyncType.TYPE_CAMERA_UPLOADS
        }
        setContent(
            SyncFoldersUiState(
                syncUiItems = persistentListOf(cameraUploadsItem),
                syncPauseReason = SyncPauseReason.NotCharging,
            )
        )

        composeTestRule.onNodeWithTag(SYNC_PAUSE_REASON_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the pause reason banner is shown when the syncs are paused by a condition`() {
        setContent(
            SyncFoldersUiState(
                syncUiItems = persistentListOf(syncUiItem),
                syncPauseReason = SyncPauseReason.NotCharging,
            )
        )

        composeTestRule.onNodeWithTag(SYNC_PAUSE_REASON_BANNER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the pause reason banner is not shown when there is no pause reason`() {
        setContent(SyncFoldersUiState(syncUiItems = persistentListOf(syncUiItem)))

        composeTestRule.onNodeWithTag(SYNC_PAUSE_REASON_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the pause reason banner is not shown when there are no syncs`() {
        setContent(
            SyncFoldersUiState(
                syncUiItems = persistentListOf(),
                syncPauseReason = SyncPauseReason.NotCharging,
            )
        )

        composeTestRule.onNodeWithTag(SYNC_PAUSE_REASON_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the pause reason banner is not shown when the storage is over quota`() {
        setContent(
            SyncFoldersUiState(
                syncUiItems = persistentListOf(syncUiItem),
                syncPauseReason = SyncPauseReason.NotCharging,
                isStorageOverQuota = true,
            )
        )

        composeTestRule.onNodeWithTag(SYNC_PAUSE_REASON_BANNER_TAG).assertDoesNotExist()
    }

    private fun setContent(syncFoldersUiState: SyncFoldersUiState) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncListTabContent(
                    syncFoldersUiState = syncFoldersUiState,
                    syncStalledIssuesState = SyncStalledIssuesState(stalledIssues = emptyList()),
                    syncSolvedIssuesState = SyncSolvedIssuesState(),
                    syncNotificationState = SyncMonitorState(),
                    stalledIssuesCount = 0,
                    syncPermissionsManager = SyncPermissionsManager(LocalContext.current),
                    onOpenUpgradeAccountClicked = {},
                    onSyncRefresh = {},
                    chipContent = { _, _ -> },
                )
            }
        }
    }
}
