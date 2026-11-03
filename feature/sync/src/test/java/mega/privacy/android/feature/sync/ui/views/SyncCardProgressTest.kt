package mega.privacy.android.feature.sync.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.ui.model.SyncUiItem
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncCardProgressPanelButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncCardReviewIssuesButtonPressedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1980dp-xhdpi")
internal class SyncCardProgressTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private var expandClicks = 0
    private var pauseRunClicks = 0
    private var panelClicks = 0
    private var reviewIssuesClicks = 0

    @Test
    fun `test that the card shows the panel when the flag is on and the sync has progress`() {
        setCard(progress = updating())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertIsDisplayed()
    }

    @Test
    fun `test that the card shows the panel for a backup`() {
        setCard(sync = sync(syncType = SyncType.TYPE_BACKUP), progress = updating())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertIsDisplayed()
    }

    @Test
    fun `test that the card shows no panel when the flag is off`() {
        setCard(progress = updating(), isSyncProgressEnabled = false)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertDoesNotExist()
        composeTestRule.onNodeWithText(sharedR.string.sync_list_sync_state_updating)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the card shows no panel when the sync has no progress`() {
        setCard(progress = null)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertDoesNotExist()
        composeTestRule.onNodeWithText(sharedR.string.sync_list_sync_state_updating)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the card shows no panel for camera uploads`() {
        setCard(sync = sync(syncType = SyncType.TYPE_CAMERA_UPLOADS), progress = updating())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertDoesNotExist()
        composeTestRule.onNodeWithText(fromId(sharedR.string.sync_card_status_updating_percent, 42))
            .assertDoesNotExist()
    }

    @Test
    fun `test that the card shows no panel for media uploads`() {
        setCard(sync = sync(syncType = SyncType.TYPE_MEDIA_UPLOADS), progress = updating())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertDoesNotExist()
        composeTestRule.onNodeWithText(fromId(sharedR.string.sync_card_status_updating_percent, 42))
            .assertDoesNotExist()
    }

    @Test
    fun `test that the card shows no panel when the local root needs changing`() {
        setCard(sync = sync(isLocalRootChangeNeeded = true), progress = updating())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertDoesNotExist()
        composeTestRule.onNodeWithText(sharedR.string.device_center_list_view_item_status_error)
            .assertIsDisplayed()
    }

    @Test
    fun `test that clicking the panel calls the panel callback and not the expand callback`() {
        setCard(progress = updating())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).performClick()

        assertThat(panelClicks).isEqualTo(1)
        assertThat(expandClicks).isEqualTo(0)
    }

    @Test
    fun `test that clicking review issues calls the review callback only`() {
        setCard(sync = sync(hasStalledIssues = true), progress = cantSync())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_REVIEW_ISSUES).performClick()

        assertThat(reviewIssuesClicks).isEqualTo(1)
        assertThat(panelClicks).isEqualTo(0)
        assertThat(expandClicks).isEqualTo(0)
    }

    @Test
    fun `test that clicking the panel sends the progress panel event`() {
        setCard(progress = updating())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncCardProgressPanelButtonPressedEvent)
    }

    @Test
    fun `test that clicking review issues sends the review issues event`() {
        setCard(sync = sync(hasStalledIssues = true), progress = cantSync())

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_REVIEW_ISSUES).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncCardReviewIssuesButtonPressedEvent)
    }

    @Test
    fun `test that clicking the upgrade row calls the panel callback`() {
        setCard(
            sync = sync(status = SyncStatus.PAUSED),
            progress = progress(status = SyncCardStatus.Paused(SyncPauseCause.StorageOverQuota)),
        )

        composeTestRule.onNodeWithText(sharedR.string.sync_card_panel_upgrade).performClick()

        assertThat(panelClicks).isEqualTo(1)
        assertThat(reviewIssuesClicks).isEqualTo(0)
        assertThat(expandClicks).isEqualTo(0)
    }

    @Test
    fun `test that the card shows the status copy of the progress`() {
        setCard(progress = updating())

        composeTestRule.onNodeWithText(fromId(sharedR.string.sync_card_status_updating_percent, 42))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the card shows the issue count in the status line`() {
        setCard(sync = sync(hasStalledIssues = true), progress = cantSync())

        composeTestRule.onNodeWithText(fromPluralId(sharedR.plurals.sync_card_status_cant_sync, 3, 3))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the issues info action is hidden when the card shows review issues`() {
        setCard(sync = sync(hasStalledIssues = true), progress = cantSync())

        composeTestRule.onNodeWithText(R.string.sync_card_sync_issues_info).assertDoesNotExist()
    }

    @Test
    fun `test that the issues info action stays on a stalled card without progress`() {
        setCard(sync = sync(hasStalledIssues = true), progress = null)

        composeTestRule.onNodeWithText(R.string.sync_card_sync_issues_info).assertIsDisplayed()
    }

    @Test
    fun `test that the card offers resume when the progress says resume`() {
        setCard(
            sync = sync(status = SyncStatus.SYNCING),
            progress = progress(
                status = SyncCardStatus.Paused(SyncPauseCause.User),
                pauseAction = SyncPauseAction.Resume,
            ),
        )

        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).assertIsDisplayed()
        composeTestRule.onNodeWithText(R.string.sync_card_pause_sync).assertDoesNotExist()
    }

    @Test
    fun `test that the card offers pause for a sync that only a condition holds`() {
        setCard(
            sync = sync(status = SyncStatus.PAUSED),
            progress = progress(
                status = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
                pauseAction = SyncPauseAction.Pause,
            ),
        )

        composeTestRule.onNodeWithText(R.string.sync_card_pause_sync).assertIsDisplayed()
        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).assertDoesNotExist()
    }

    @Test
    fun `test that the card keeps the old label rule when the sync has no progress`() {
        setCard(sync = sync(status = SyncStatus.PAUSED), progress = null)

        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).assertIsDisplayed()
    }

    @Test
    fun `test that the card keeps resume with the folder picker when the local root needs changing`() {
        setCard(
            sync = sync(isLocalRootChangeNeeded = true),
            progress = updating(pauseAction = SyncPauseAction.Pause),
        )

        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).assertIsDisplayed()
        composeTestRule.onNodeWithText(R.string.sync_card_pause_sync).assertDoesNotExist()
    }

    @Test
    fun `test that the resume action is not clickable when the account is over quota`() {
        setCard(
            sync = sync(status = SyncStatus.PAUSED, isPausedByTheUser = true),
            progress = progress(
                status = SyncCardStatus.Paused(SyncPauseCause.User),
                pauseAction = SyncPauseAction.Resume,
            ),
            isStorageOverQuota = true,
        )

        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).performClick()

        assertThat(pauseRunClicks).isEqualTo(0)
    }

    @Test
    fun `test that clicking pause calls the pause callback`() {
        setCard(progress = updating(pauseAction = SyncPauseAction.Pause))

        composeTestRule.onNodeWithText(R.string.sync_card_pause_sync).performClick()

        assertThat(pauseRunClicks).isEqualTo(1)
    }

    private fun setCard(
        sync: SyncUiItem = sync(),
        progress: SyncCardProgress?,
        isSyncProgressEnabled: Boolean = true,
        isStorageOverQuota: Boolean = false,
    ) {
        composeTestRule.setContent {
            SyncCard(
                sync = sync,
                expandClicked = { expandClicks++ },
                pauseRunClicked = { pauseRunClicks++ },
                removeFolderClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = isStorageOverQuota,
                errorRes = null,
                deviceName = "Device Name",
                progress = progress,
                isSyncProgressEnabled = isSyncProgressEnabled,
                onProgressPanelClicked = { panelClicks++ },
                onReviewIssuesClicked = { reviewIssuesClicks++ },
            )
        }
    }

    private fun sync(
        syncType: SyncType = SyncType.TYPE_TWOWAY,
        status: SyncStatus = SyncStatus.SYNCING,
        hasStalledIssues: Boolean = false,
        isLocalRootChangeNeeded: Boolean = false,
        isPausedByTheUser: Boolean = false,
    ) = SyncUiItem(
        id = 1L,
        syncType = syncType,
        folderPairName = "Assets",
        status = status,
        hasStalledIssues = hasStalledIssues,
        deviceStoragePath = "Device Path",
        megaStoragePath = "MEGA Path",
        megaStorageNodeId = NodeId(1111L),
        expanded = false,
        isLocalRootChangeNeeded = isLocalRootChangeNeeded,
        uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM"),
        isPausedByTheUser = isPausedByTheUser,
    )

    private fun updating(pauseAction: SyncPauseAction = SyncPauseAction.Pause) = progress(
        status = SyncCardStatus.Updating,
        pauseAction = pauseAction,
    )

    private fun cantSync() = progress(status = SyncCardStatus.CantSync(issueCount = 3))

    private fun progress(
        status: SyncCardStatus,
        pauseAction: SyncPauseAction = SyncPauseAction.Pause,
    ) = SyncCardProgress(
        status = status,
        percent = 42,
        itemsLeft = 172,
        uploadSpeed = 4_404_019L,
        downloadSpeed = null,
        pauseAction = pauseAction,
    )
}
