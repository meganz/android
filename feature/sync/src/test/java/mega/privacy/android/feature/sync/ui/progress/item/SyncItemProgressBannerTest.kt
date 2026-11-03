package mega.privacy.android.feature.sync.ui.progress.item

import androidx.activity.ComponentActivity
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressAllowMobileDataButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncProgressResumeBannerButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncProgressUpgradeButtonPressedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1980dp-xhdpi")
internal class SyncItemProgressBannerTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val recorder = mutableListOf<SyncItemProgressAction>()

    private val liveRegionMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private val linkLabels = listOf(
        R.string.sync_card_run_sync,
        sharedR.string.general_upgrade_button,
        sharedR.string.camera_update_network_requirement_not_met_banner_button_text,
    )

    @Test
    fun `test that the offline banner shows no internet connection and no link when the sync is offline`() {
        setBanner(SyncProgressBanner.Offline)

        composeTestRule.onNodeWithText(sharedR.string.sync_no_network_state).assertIsDisplayed()
        assertNoLink()
    }

    @Test
    fun `test that the storage banner shows its message and the upgrade link when the storage is full`() {
        setBanner(SyncProgressBanner.StorageOverQuota)

        composeTestRule.onNodeWithText(sharedR.string.sync_progress_banner_storage_full)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(sharedR.string.general_upgrade_button).assertIsDisplayed()
    }

    @Test
    fun `test that the paused by user banner shows its message and the resume link when the action is resume`() {
        setBanner(SyncProgressBanner.PausedByUser, pauseAction = SyncPauseAction.Resume)

        composeTestRule.onNodeWithText(sharedR.string.sync_progress_banner_paused_by_user)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).assertIsDisplayed()
    }

    @Test
    fun `test that the paused by user banner shows no link when the action is pause`() {
        setBanner(SyncProgressBanner.PausedByUser, pauseAction = SyncPauseAction.Pause)

        composeTestRule.onNodeWithText(sharedR.string.sync_progress_banner_paused_by_user)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).assertDoesNotExist()
        assertNoLink()
    }

    @Test
    fun `test that the no wifi banner shows its message and the allow mobile data link when the sync waits for wifi`() {
        setBanner(SyncProgressBanner.Paused(SyncPauseReason.NoWifi))

        composeTestRule.onNodeWithText(sharedR.string.sync_progress_banner_paused_no_wifi)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(
            sharedR.string.camera_update_network_requirement_not_met_banner_button_text
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the low battery banner shows the low battery message and no link when the battery is low`() {
        setBanner(SyncProgressBanner.Paused(SyncPauseReason.LowBattery))

        composeTestRule.onNodeWithText(sharedR.string.general_message_sync_paused_low_battery_level)
            .assertIsDisplayed()
        assertNoLink()
    }

    @Test
    fun `test that the battery saver banner shows the battery saver message and no link when battery saver is on`() {
        setBanner(SyncProgressBanner.Paused(SyncPauseReason.BatterySaver))

        composeTestRule.onNodeWithText(sharedR.string.sync_list_sync_state_paused_battery_saver)
            .assertIsDisplayed()
        assertNoLink()
    }

    @Test
    fun `test that the not charging banner shows its message and no link when the device is not charging`() {
        setBanner(SyncProgressBanner.Paused(SyncPauseReason.NotCharging))

        composeTestRule.onNodeWithText(sharedR.string.sync_progress_banner_not_charging)
            .assertIsDisplayed()
        assertNoLink()
    }

    @Test
    fun `test that the transfer quota banner shows its message and no link when the transfer quota is used up`() {
        setBanner(SyncProgressBanner.TransferOverQuota)

        composeTestRule.onNodeWithText(
            sharedR.string.camera_uploads_progress_screen_label_transfer_over_quota
        ).assertIsDisplayed()
        assertNoLink()
    }

    @Test
    fun `test that the transfers paused banner shows all transfers paused and no link when all transfers are paused`() {
        setBanner(SyncProgressBanner.TransfersPaused)

        composeTestRule.onNodeWithText(sharedR.string.transfers_all_transfers_paused_warning)
            .assertIsDisplayed()
        assertNoLink()
    }

    @Test
    fun `test that a banner cannot be dismissed when any banner is displayed`() {
        val state = setBanner(SyncProgressBanner.Offline, pauseAction = SyncPauseAction.Resume)
        val banners = listOf(
            SyncProgressBanner.Offline,
            SyncProgressBanner.StorageOverQuota,
            SyncProgressBanner.TransferOverQuota,
            SyncProgressBanner.PausedByUser,
            SyncProgressBanner.Paused(SyncPauseReason.NoWifi),
            SyncProgressBanner.Paused(SyncPauseReason.LowBattery),
            SyncProgressBanner.Paused(SyncPauseReason.BatterySaver),
            SyncProgressBanner.Paused(SyncPauseReason.NotCharging),
            SyncProgressBanner.TransfersPaused,
        )

        banners.forEach { banner ->
            state.value = banner
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_BANNER_TAG, useUnmergedTree = true)
                .assertExists()
            assertThat(
                composeTestRule.onAllNodes(
                    hasAnyAncestor(hasTestTag(SYNC_ITEM_PROGRESS_BANNER_TAG)),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes()
            ).isNotEmpty()
            composeTestRule.onNodeWithContentDescription(BANNER_CANCEL_DESCRIPTION)
                .assertDoesNotExist()
        }
    }

    @Test
    fun `test that the banner root is a polite live region when a banner is displayed`() {
        setBanner(SyncProgressBanner.Offline)

        composeTestRule.onAllNodes(liveRegionMatcher, useUnmergedTree = true).assertCountEquals(1)
        composeTestRule.onNode(
            hasTestTag(SYNC_ITEM_PROGRESS_BANNER_TAG) and hasAnyAncestor(liveRegionMatcher),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `test that the banner text follows the state when the banner changes`() {
        val state = setBanner(SyncProgressBanner.Offline, pauseAction = SyncPauseAction.Resume)
        val liveRegionId = composeTestRule.onNode(liveRegionMatcher, useUnmergedTree = true)
            .fetchSemanticsNode().id

        state.value = SyncProgressBanner.PausedByUser
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(sharedR.string.sync_no_network_state).assertDoesNotExist()
        composeTestRule.onNodeWithText(sharedR.string.sync_progress_banner_paused_by_user)
            .assertIsDisplayed()
        composeTestRule.onAllNodes(liveRegionMatcher, useUnmergedTree = true).assertCountEquals(1)
        // TalkBack announces a change only when the same live-region node stays in the tree.
        assertThat(
            composeTestRule.onNode(liveRegionMatcher, useUnmergedTree = true)
                .fetchSemanticsNode().id
        ).isEqualTo(liveRegionId)
    }

    @Test
    fun `test that a banner link has a touch target of at least 48 dp when a link is displayed`() {
        setBanner(SyncProgressBanner.StorageOverQuota)

        // The click action sits on a child of the text node that wraps the link annotation.
        val touchBounds = composeTestRule.onNode(
            hasClickAction() and hasAnyAncestor(hasText(fromId(sharedR.string.general_upgrade_button))),
            useUnmergedTree = true,
        ).fetchSemanticsNode().touchBoundsInRoot
        val minSize = with(composeTestRule.density) { 48.dp.toPx() }

        assertThat(touchBounds.width).isAtLeast(minSize)
        assertThat(touchBounds.height).isAtLeast(minSize)
    }

    @Test
    fun `test that the resume link sends toggle pause when it is clicked`() {
        setBanner(SyncProgressBanner.PausedByUser, pauseAction = SyncPauseAction.Resume)

        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).performClick()

        assertThat(recorder).containsExactly(SyncItemProgressAction.TogglePause)
    }

    @Test
    fun `test that the allow mobile data link sends allow mobile data when it is clicked`() {
        setBanner(SyncProgressBanner.Paused(SyncPauseReason.NoWifi))

        composeTestRule.onNodeWithText(
            sharedR.string.camera_update_network_requirement_not_met_banner_button_text
        ).performClick()

        assertThat(recorder).containsExactly(SyncItemProgressAction.AllowMobileData)
    }

    @Test
    fun `test that the upgrade link sends open upgrade when it is clicked`() {
        setBanner(SyncProgressBanner.StorageOverQuota)

        composeTestRule.onNodeWithText(sharedR.string.general_upgrade_button).performClick()

        assertThat(recorder).containsExactly(SyncItemProgressAction.OpenUpgrade)
    }

    @Test
    fun `test that the resume link tracks the banner resume event when it is clicked`() {
        setBanner(SyncProgressBanner.PausedByUser, pauseAction = SyncPauseAction.Resume)

        composeTestRule.onNodeWithText(R.string.sync_card_run_sync).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncProgressResumeBannerButtonPressedEvent)
    }

    @Test
    fun `test that the allow mobile data link tracks its event when it is clicked`() {
        setBanner(SyncProgressBanner.Paused(SyncPauseReason.NoWifi))

        composeTestRule.onNodeWithText(
            sharedR.string.camera_update_network_requirement_not_met_banner_button_text
        ).performClick()

        assertThat(analyticsRule.events)
            .containsExactly(SyncProgressAllowMobileDataButtonPressedEvent)
    }

    @Test
    fun `test that the upgrade link tracks the upgrade event when it is clicked`() {
        setBanner(SyncProgressBanner.StorageOverQuota)

        composeTestRule.onNodeWithText(sharedR.string.general_upgrade_button).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncProgressUpgradeButtonPressedEvent)
    }

    @Test
    fun `test that displaying a banner tracks no event when nothing is clicked`() {
        setBanner(SyncProgressBanner.StorageOverQuota)
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).isEmpty()
    }

    private fun setBanner(
        banner: SyncProgressBanner,
        pauseAction: SyncPauseAction = SyncPauseAction.Pause,
        onAction: (SyncItemProgressAction) -> Unit = recorder::add,
    ): MutableState<SyncProgressBanner> {
        val state = mutableStateOf(banner)
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncItemProgressBanner(
                    banner = state.value,
                    pauseAction = pauseAction,
                    onAction = onAction,
                )
            }
        }
        return state
    }

    private fun assertNoLink() {
        composeTestRule.onAllNodes(
            hasClickAction() and hasAnyAncestor(hasTestTag(SYNC_ITEM_PROGRESS_BANNER_TAG)),
            useUnmergedTree = true,
        ).assertCountEquals(0)
        linkLabels.forEach { label ->
            composeTestRule.onNodeWithText(fromId(label), useUnmergedTree = true)
                .assertDoesNotExist()
        }
    }

    private companion object {
        // core-ui hard-codes this description on the close icon of every banner.
        const val BANNER_CANCEL_DESCRIPTION = "Banner Cancel"
    }
}
