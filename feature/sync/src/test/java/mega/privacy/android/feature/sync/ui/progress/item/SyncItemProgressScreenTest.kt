package mega.privacy.android.feature.sync.ui.progress.item

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressActiveTabEvent
import mega.privacy.mobile.analytics.event.SyncProgressClearCompletedMenuItemEvent
import mega.privacy.mobile.analytics.event.SyncProgressCompletedTabEvent
import mega.privacy.mobile.analytics.event.SyncProgressIssuesTabEvent
import mega.privacy.mobile.analytics.event.SyncProgressMoreOptionsMenuItemEvent
import mega.privacy.mobile.analytics.event.SyncProgressPauseMenuItemEvent
import mega.privacy.mobile.analytics.event.SyncProgressResumeMenuItemEvent
import mega.privacy.mobile.analytics.event.SyncProgressSyncSettingsMenuItemEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp")
internal class SyncItemProgressScreenTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val actions = mutableListOf<SyncItemProgressAction>()
    private var navigateUpCount = 0

    private val stateWithData = SyncItemProgressUiState(
        title = SyncItemTitle("Assets", SyncType.TYPE_TWOWAY),
        activeBody = SyncProgressBody.UpToDate(false),
    )

    @Test
    fun `test that the top bar shows the sync name when the title is known`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText("Assets").assertIsDisplayed()
    }

    @Test
    fun `test that the top bar shows the two-way type when the sync is two-way`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText(R.string.sync_two_way).assertIsDisplayed()
    }

    @Test
    fun `test that the top bar shows the backup type when the sync is a backup`() {
        setScreen(stateWithData.copy(title = SyncItemTitle("Photos", SyncType.TYPE_BACKUP)))

        composeTestRule.onNodeWithText(sharedR.string.sync_add_new_backup_card_sync_type_text)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the top bar shows no name and no type when the title is not known`() {
        setScreen()

        composeTestRule.onNodeWithText("Assets").assertDoesNotExist()
        composeTestRule.onNodeWithText(R.string.sync_two_way).assertDoesNotExist()
        composeTestRule.onNodeWithText(sharedR.string.sync_add_new_backup_card_sync_type_text)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the back button invokes onNavigateUp`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON).performClick()

        assertThat(navigateUpCount).isEqualTo(1)
    }

    @Test
    fun `test that the pause action is displayed when the pause action is pause`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_PAUSE_ACTION_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_RESUME_ACTION_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(fromId(R.string.sync_card_pause_sync))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the resume action is displayed when the pause action is resume`() {
        setScreen(stateWithData.copy(pauseAction = SyncPauseAction.Resume))

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_RESUME_ACTION_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_PAUSE_ACTION_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(fromId(R.string.sync_card_run_sync))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the pause action sends toggle pause`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_PAUSE_ACTION_TAG).performClick()

        assertThat(actions).containsExactly(SyncItemProgressAction.TogglePause)
    }

    @Test
    fun `test that the resume action sends toggle pause`() {
        setScreen(stateWithData.copy(pauseAction = SyncPauseAction.Resume))

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_RESUME_ACTION_TAG).performClick()

        assertThat(actions).containsExactly(SyncItemProgressAction.TogglePause)
    }

    @Test
    fun `test that the pause action is disabled when the active body is loading`() {
        setScreen()

        composeTestRule.onNodeWithContentDescription(fromId(R.string.sync_card_pause_sync))
            .assertIsNotEnabled()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_PAUSE_ACTION_TAG).performClick()
        assertThat(actions).isEmpty()
        composeTestRule.onNodeWithContentDescription(fromId(sharedR.string.general_menu))
            .assertIsEnabled()
    }

    @Test
    fun `test that the more action opens the sheet with clear completed and sync settings`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).performClick()

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_CLEAR_COMPLETED_TAG).assertExists()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_SYNC_SETTINGS_TAG).assertExists()
    }

    @Test
    fun `test that clear completed sends ClearCompleted and closes the sheet`() {
        setScreen(stateWithData)
        composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).performClick()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_MORE_SHEET_TAG).assertExists()

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_CLEAR_COMPLETED_TAG).performClick()
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(SyncItemProgressAction.ClearCompleted)
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_MORE_SHEET_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that sync settings sends OpenSettings and closes the sheet`() {
        setScreen(stateWithData)
        composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).performClick()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_MORE_SHEET_TAG).assertExists()

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_SYNC_SETTINGS_TAG).performClick()
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(SyncItemProgressAction.OpenSettings)
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_MORE_SHEET_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the more action is displayed on every tab`() {
        val holder = setScreen(stateWithData)

        SyncItemProgressTab.entries.forEach { tab ->
            holder.value = stateWithData.copy(selectedTab = tab)
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the tab row shows the active completed and issues tabs`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText(sharedR.string.transfers_section_tab_title_active_transfers)
            .assertExists()
        composeTestRule.onNodeWithText(sharedR.string.transfers_section_tab_title_completed_transfers)
            .assertExists()
        composeTestRule.onNodeWithText(R.string.sync_stalled_issue_zero).assertExists()
        composeTestRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertCountEquals(3)
    }

    @Test
    fun `test that the issues tab shows the count when there are issues`() {
        setScreen(stateWithData.copy(issuesCount = 3))

        composeTestRule.onNodeWithText(fromId(R.string.sync_stalled_issues, 3)).assertIsDisplayed()
    }

    @Test
    fun `test that the issues tab shows no count when there are no issues`() {
        setScreen(stateWithData.copy(issuesCount = 0))

        composeTestRule.onNodeWithText(R.string.sync_stalled_issue_zero).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.sync_stalled_issues, 0)).assertDoesNotExist()
    }

    @Test
    fun `test that the active and completed tabs show no count when transfers are counted`() {
        setScreen(stateWithData.copy(inProgressCount = 5, queuedCount = 167))

        composeTestRule.onNodeWithText(
            fromId(sharedR.string.transfers_section_tab_title_active_transfers),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            fromId(sharedR.string.transfers_section_tab_title_completed_transfers),
        ).assertIsDisplayed()
    }

    @Test
    fun `test that tapping the completed tab sends SelectTab`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText(sharedR.string.transfers_section_tab_title_completed_transfers)
            .performClick()

        assertThat(actions).containsExactly(
            SyncItemProgressAction.SelectTab(SyncItemProgressTab.Completed),
        )
    }

    @Test
    fun `test that tapping the issues tab sends SelectTab`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText(R.string.sync_stalled_issue_zero).performClick()

        assertThat(actions).containsExactly(
            SyncItemProgressAction.SelectTab(SyncItemProgressTab.Issues),
        )
    }

    @Test
    fun `test that tapping the selected tab sends no action`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText(sharedR.string.transfers_section_tab_title_active_transfers)
            .performClick()

        assertThat(actions).isEmpty()
    }

    @Test
    fun `test that the pause action tracks the pause event`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_PAUSE_ACTION_TAG).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncProgressPauseMenuItemEvent)
    }

    @Test
    fun `test that the resume action tracks the resume event`() {
        setScreen(stateWithData.copy(pauseAction = SyncPauseAction.Resume))

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_RESUME_ACTION_TAG).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncProgressResumeMenuItemEvent)
    }

    @Test
    fun `test that the more action tracks the more options event`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncProgressMoreOptionsMenuItemEvent)
    }

    @Test
    fun `test that clear completed tracks the more options and clear completed events in order`() {
        setScreen(stateWithData)
        composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).performClick()

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_CLEAR_COMPLETED_TAG).performClick()
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).containsExactly(
            SyncProgressMoreOptionsMenuItemEvent,
            SyncProgressClearCompletedMenuItemEvent,
        ).inOrder()
    }

    @Test
    fun `test that sync settings tracks the more options and sync settings events in order`() {
        setScreen(stateWithData)
        composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).performClick()

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_SYNC_SETTINGS_TAG).performClick()
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).containsExactly(
            SyncProgressMoreOptionsMenuItemEvent,
            SyncProgressSyncSettingsMenuItemEvent,
        ).inOrder()
    }

    @Test
    fun `test that the sheet content tracks each row event when its rows are clicked`() {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncItemProgressMoreSheetContent(
                    onClearCompletedClick = {},
                    onSyncSettingsClick = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_CLEAR_COMPLETED_TAG).performClick()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_SYNC_SETTINGS_TAG).performClick()

        assertThat(analyticsRule.events).containsExactly(
            SyncProgressClearCompletedMenuItemEvent,
            SyncProgressSyncSettingsMenuItemEvent,
        ).inOrder()
    }

    @Test
    fun `test that tapping the active tab tracks the active tab event when another tab is selected`() {
        setScreen(stateWithData.copy(selectedTab = SyncItemProgressTab.Completed))

        composeTestRule.onNodeWithText(sharedR.string.transfers_section_tab_title_active_transfers)
            .performClick()

        assertThat(analyticsRule.events).containsExactly(SyncProgressActiveTabEvent)
    }

    @Test
    fun `test that tapping the completed tab tracks the completed tab event`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText(sharedR.string.transfers_section_tab_title_completed_transfers)
            .performClick()

        assertThat(analyticsRule.events).containsExactly(SyncProgressCompletedTabEvent)
    }

    @Test
    fun `test that tapping the issues tab tracks the issues tab event`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText(R.string.sync_stalled_issue_zero).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncProgressIssuesTabEvent)
    }

    @Test
    fun `test that tapping the selected tab tracks no event`() {
        setScreen(stateWithData)

        composeTestRule.onNodeWithText(sharedR.string.transfers_section_tab_title_active_transfers)
            .performClick()

        assertThat(analyticsRule.events).isEmpty()
    }

    @Test
    fun `test that showing the screen tracks no event`() {
        setScreen(stateWithData)
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).isEmpty()
    }

    @Test
    fun `test that only the body of the selected tab is composed`() {
        val fake = FakeSlots()
        setScreen(stateWithData.copy(selectedTab = SyncItemProgressTab.Completed), fake.slots())

        composeTestRule.onNodeWithTag(FAKE_COMPLETED_TAG).assertExists()
        composeTestRule.onNodeWithTag(FAKE_ACTIVE_STATE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(FAKE_ACTIVE_TRANSFERS_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(FAKE_ISSUES_TAG).assertDoesNotExist()
        assertThat(fake.activeStateBodies).isEmpty()
        assertThat(fake.issuesBodies).isEmpty()
    }

    @Test
    fun `test that the loading skeleton is displayed when the active body is loading`() {
        setScreen()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(
            hasTestTag(SYNC_ITEM_PROGRESS_LOADING_TAG) and
                    hasAnyAncestor(hasTestTag(SYNC_ITEM_PROGRESS_ACTIVE_BODY_TAG)),
        ).assertIsDisplayed()
        composeTestRule.onAllNodes(
            hasAnyAncestor(hasTestTag(SYNC_ITEM_PROGRESS_LOADING_TAG)),
            useUnmergedTree = true,
        ).onFirst().assertExists()
    }

    @Test
    fun `test that the transfers slot receives the body and the counts when the active body is transfers`() {
        val fake = FakeSlots()
        val body = SyncProgressBody.Transfers(persistentListOf())
        setScreen(
            stateWithData.copy(activeBody = body, inProgressCount = 5, queuedCount = 167),
            fake.slots(),
        )

        val (receivedBody, inProgress, queued) = fake.activeTransfersCalls.last()
        assertThat(receivedBody).isSameInstanceAs(body)
        assertThat(inProgress).isEqualTo(5)
        assertThat(queued).isEqualTo(167)
        assertThat(fake.activeStateBodies).isEmpty()
    }

    @Test
    fun `test that the state slot receives the body when the active body is not a list`() {
        val fake = FakeSlots()
        val holder = setScreen(stateWithData, fake.slots())

        listOf(
            SyncProgressBody.Preparing(filesLeft = 4),
            SyncProgressBody.Busy(SyncEngineWork.Scanning),
            SyncProgressBody.Paused(SyncEnginePauseCause.TransfersPaused, filesLeft = 2),
            SyncProgressBody.Completed,
            SyncProgressBody.UpToDate(isAccountFull = true),
            SyncProgressBody.NoSyncs,
        ).forEach { body ->
            holder.value = stateWithData.copy(activeBody = body)
            composeTestRule.waitForIdle()

            assertThat(fake.activeStateBodies.last()).isEqualTo(body)
        }
        assertThat(fake.activeTransfersCalls).isEmpty()
    }

    @Test
    fun `test that the completed slot receives the completed body and the actions callback`() {
        val fake = FakeSlots()
        setScreen(
            stateWithData.copy(
                selectedTab = SyncItemProgressTab.Completed,
                completedBody = SyncItemCompletedBody.Empty,
            ),
            fake.slots(),
        )

        composeTestRule.onNodeWithTag(FAKE_COMPLETED_TAG).performClick()

        assertThat(fake.completedBodies.last()).isEqualTo(SyncItemCompletedBody.Empty)
        assertThat(actions).containsExactly(SyncItemProgressAction.ClearCompletedRow(7))
    }

    @Test
    fun `test that the issues slot receives the issues body and the actions callback`() {
        val fake = FakeSlots()
        setScreen(
            stateWithData.copy(
                selectedTab = SyncItemProgressTab.Issues,
                issuesBody = SyncItemIssuesBody.Empty,
            ),
            fake.slots(),
        )

        composeTestRule.onNodeWithTag(FAKE_ISSUES_TAG).performClick()

        assertThat(fake.issuesBodies.last()).isEqualTo(SyncItemIssuesBody.Empty)
        assertThat(actions).containsExactly(SyncItemProgressAction.OpenIssue("x"))
    }

    @Test
    fun `test that the banner slot is not composed when there is no banner`() {
        val fake = FakeSlots()
        setScreen(slots = fake.slots())

        assertThat(fake.bannerCount).isEqualTo(0)
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_BANNER_SLOT_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the banner slot is composed between the top bar and the tabs when there is a banner`() {
        val fake = FakeSlots()
        setScreen(stateWithData.copy(banner = SyncProgressBanner.Offline), fake.slots())

        val topBar = composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_TOP_BAR_TAG).getBoundsInRoot()
        val banner =
            composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_BANNER_SLOT_TAG).getBoundsInRoot()
        val tabRow = composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_TAB_ROW_TAG).getBoundsInRoot()
        assertThat(banner.top).isAtLeast(topBar.bottom)
        assertThat(banner.bottom).isAtMost(tabRow.top)
        assertThat(banner.bottom).isGreaterThan(banner.top)
    }

    @Test
    fun `test that the active body container is a polite live region`() {
        val fake = FakeSlots()
        setScreen(stateWithData, fake.slots())

        val container = composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_ACTIVE_BODY_TAG)
            .fetchSemanticsNode()
        val slotRoot = composeTestRule.onNodeWithTag(FAKE_ACTIVE_STATE_TAG, useUnmergedTree = true)
            .fetchSemanticsNode()
        assertThat(container.config.getOrNull(SemanticsProperties.LiveRegion))
            .isEqualTo(LiveRegionMode.Polite)
        assertThat(slotRoot.config.getOrNull(SemanticsProperties.LiveRegion)).isNull()
    }

    @Test
    fun `test that the active body container stays the same node when the active body changes`() {
        val fake = FakeSlots()
        val holder = setScreen(stateWithData, fake.slots())
        val containerId = composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_ACTIVE_BODY_TAG)
            .fetchSemanticsNode().id

        listOf(
            SyncProgressBody.Transfers(persistentListOf()),
            SyncProgressBody.Completed,
            SyncProgressBody.UpToDate(false),
        ).forEach { body ->
            holder.value = stateWithData.copy(activeBody = body)
            composeTestRule.waitForIdle()

            val container = composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_ACTIVE_BODY_TAG)
                .fetchSemanticsNode()
            assertThat(container.id).isEqualTo(containerId)
            assertThat(container.config.getOrNull(SemanticsProperties.LiveRegion))
                .isEqualTo(LiveRegionMode.Polite)
        }
    }

    private fun setScreen(
        state: SyncItemProgressUiState = SyncItemProgressUiState(),
        slots: SyncItemProgressSlots = SyncItemProgressSlots(),
    ): MutableState<SyncItemProgressUiState> {
        val holder = mutableStateOf(state)
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncItemProgressScreen(
                    uiState = holder.value,
                    onAction = { actions += it },
                    onNavigateUp = { navigateUpCount++ },
                    slots = slots,
                )
            }
        }
        return holder
    }

    private class FakeSlots {
        var bannerCount = 0
        val activeTransfersCalls = mutableListOf<Triple<SyncProgressBody.Transfers, Int, Int>>()
        val activeStateBodies = mutableListOf<SyncProgressBody>()
        val completedBodies = mutableListOf<SyncItemCompletedBody>()
        val issuesBodies = mutableListOf<SyncItemIssuesBody>()

        fun slots() = SyncItemProgressSlots(
            banner = { _, _, _, modifier ->
                bannerCount++
                Box(modifier.size(48.dp))
            },
            activeTransfers = { body, inProgressCount, queuedCount, modifier ->
                activeTransfersCalls += Triple(body, inProgressCount, queuedCount)
                Box(modifier.testTag(FAKE_ACTIVE_TRANSFERS_TAG))
            },
            activeState = { body, modifier ->
                activeStateBodies += body
                Box(modifier.testTag(FAKE_ACTIVE_STATE_TAG))
            },
            completed = { body, onAction, modifier ->
                completedBodies += body
                Box(
                    modifier
                        .testTag(FAKE_COMPLETED_TAG)
                        .clickable { onAction(SyncItemProgressAction.ClearCompletedRow(7)) },
                )
            },
            issues = { body, onAction, modifier ->
                issuesBodies += body
                Box(
                    modifier
                        .testTag(FAKE_ISSUES_TAG)
                        .clickable { onAction(SyncItemProgressAction.OpenIssue("x")) },
                )
            },
        )
    }

    private companion object {
        const val NAVIGATION_ICON = "Navigation Icon"
        const val FAKE_ACTIVE_TRANSFERS_TAG = "fake:active_transfers"
        const val FAKE_ACTIVE_STATE_TAG = "fake:active_state"
        const val FAKE_COMPLETED_TAG = "fake:completed"
        const val FAKE_ISSUES_TAG = "fake:issues"
    }
}
