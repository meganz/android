package mega.privacy.android.feature.sync.ui.progress.item

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionAction
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionActionType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.ui.model.SolvedIssueUiItem
import mega.privacy.android.feature.sync.ui.model.StalledIssueDetailedInfo
import mega.privacy.android.feature.sync.ui.model.StalledIssueUiItem
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.views.TEST_TAG_SYNC_ISSUE_ROW_CHEVRON
import mega.privacy.android.feature.sync.ui.views.TEST_TAG_SYNC_ISSUE_ROW_PATH
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressResolvedIssueSwipeToClearEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp")
internal class SyncItemIssuesContentTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val actions = mutableListOf<SyncItemProgressAction>()

    private val issuesBody = SyncItemIssuesBody.Issues(persistentListOf(), persistentListOf())

    @Test
    fun `test that the loading placeholder is shown when the body is loading`() {
        setContent(body = SyncItemIssuesBody.Loading)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_LOADING).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_LIST).assertDoesNotExist()
    }

    @Test
    fun `test that the no issues state is shown when the body is empty`() {
        setContent(body = SyncItemIssuesBody.Empty)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_EMPTY).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.sync_stalled_issues_empty_message))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_NEEDS_ATTENTION_HEADER)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_RESOLVED_HEADER)
            .assertDoesNotExist()
    }

    @Test
    fun `test that both sections are shown in order when there are needs attention and resolved rows`() {
        setContent(
            needsAttention = persistentListOf(stalled("issue-1")),
            resolved = persistentListOf(solved(9)),
        )

        val needsAttentionHeader =
            composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_NEEDS_ATTENTION_HEADER)
        val stalledRow = composeTestRule.onNodeWithTag(stalledIssueRowTag("issue-1"))
        val resolvedHeader = composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_RESOLVED_HEADER)
        val solvedRow =
            composeTestRule.onNodeWithTag(solvedIssueRowTag(9), useUnmergedTree = true)

        needsAttentionHeader.assertIsDisplayed().assertHasNoClickAction()
        resolvedHeader.assertIsDisplayed().assertHasNoClickAction()
        val tops = listOf(needsAttentionHeader, stalledRow, resolvedHeader, solvedRow)
            .map { it.getBoundsInRoot().top.value }
        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `test that only the needs attention section is shown when there are no resolved rows`() {
        setContent(needsAttention = persistentListOf(stalled("issue-1")))

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_NEEDS_ATTENTION_HEADER)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_RESOLVED_HEADER).assertDoesNotExist()
    }

    @Test
    fun `test that only the resolved section is shown when there are no needs attention rows`() {
        setContent(resolved = persistentListOf(solved(9)))

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_RESOLVED_HEADER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_NEEDS_ATTENTION_HEADER)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the loading placeholder is shown when the body has issues and no row is mapped yet`() {
        setContent()

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_LOADING).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ITEM_ISSUES_LIST).assertDoesNotExist()
    }

    @Test
    fun `test that clicking a needs attention row sends OpenIssue with its id`() {
        setContent(needsAttention = persistentListOf(stalled("issue-1"), stalled("issue-2")))

        composeTestRule.onNodeWithTag(stalledIssueRowTag("issue-2")).performClick()

        assertThat(actions).containsExactly(SyncItemProgressAction.OpenIssue("issue-2"))
    }

    @Test
    fun `test that a needs attention row without actions has no click action and no chevron`() {
        setContent(
            needsAttention = persistentListOf(
                stalled("issue-1"),
                stalled("issue-2", actions = emptyList()),
            ),
        )

        composeTestRule.onNodeWithTag(stalledIssueRowTag("issue-2"))
            .assertHasNoClickAction()
            .performClick()
        composeTestRule.onAllNodes(
            hasTestTag(TEST_TAG_SYNC_ISSUE_ROW_CHEVRON) and
                    hasAnyAncestor(hasTestTag(stalledIssueRowTag("issue-2"))),
            useUnmergedTree = true,
        ).assertCountEquals(0)
        composeTestRule.onAllNodes(
            hasTestTag(TEST_TAG_SYNC_ISSUE_ROW_CHEVRON) and
                    hasAnyAncestor(hasTestTag(stalledIssueRowTag("issue-1"))),
            useUnmergedTree = true,
        ).assertCountEquals(1)
        assertThat(actions).isEmpty()
    }

    @Test
    fun `test that a resolved row has no click action`() {
        setContent(resolved = persistentListOf(solved(9)))

        composeTestRule.onNodeWithTag(solvedIssueRowTag(9), useUnmergedTree = true)
            .assertHasNoClickAction()
    }

    @Test
    fun `test that a resolved row gives its text and the clear action to one accessibility node`() {
        setContent(resolved = persistentListOf(solved(9)))

        val hasCustomActions = SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)
        composeTestRule.onAllNodes(hasCustomActions).assertCountEquals(1)
        val node = composeTestRule.onNode(hasCustomActions)
            .assertTextContains("Solved 9.jpg", substring = true)
        val labels = node.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertThat(labels).containsExactly(fromId(sharedR.string.general_clear))
    }

    @Test
    fun `test that swiping a resolved row to the left sends ClearSolvedIssue with its id`() {
        setContent(resolved = persistentListOf(solved(8), solved(9)))

        composeTestRule.onNodeWithTag(solvedIssueRowTag(9), useUnmergedTree = true)
            .performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(SyncItemProgressAction.ClearSolvedIssue(9))
    }

    @Test
    fun `test that swiping a needs attention row to the left sends nothing`() {
        // A row with no actions is not clickable. A drag that stays inside a clickable row ends
        // as a tap and not as a swipe.
        setContent(
            needsAttention = persistentListOf(stalled("issue-1", actions = emptyList())),
            resolved = persistentListOf(solved(9)),
        )

        composeTestRule.onNodeWithTag(stalledIssueRowTag("issue-1"))
            .performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        assertThat(actions).isEmpty()
    }

    @Test
    fun `test that swiping a resolved row to the left tracks the swipe event once`() {
        setContent(resolved = persistentListOf(solved(8), solved(9)))

        composeTestRule.onNodeWithTag(solvedIssueRowTag(9), useUnmergedTree = true)
            .performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).containsExactly(SyncProgressResolvedIssueSwipeToClearEvent)
    }

    @Test
    fun `test that swiping a needs attention row to the left tracks no event`() {
        setContent(
            needsAttention = persistentListOf(stalled("issue-1", actions = emptyList())),
            resolved = persistentListOf(solved(9)),
        )

        composeTestRule.onNodeWithTag(stalledIssueRowTag("issue-1"))
            .performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).isEmpty()
    }

    @Test
    fun `test that the clear custom action tracks no event`() {
        setContent(resolved = persistentListOf(solved(9)))
        val clearAction = composeTestRule
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .single { it.label == fromId(sharedR.string.general_clear) }

        composeTestRule.runOnUiThread { clearAction.action() }
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(SyncItemProgressAction.ClearSolvedIssue(9))
        assertThat(analyticsRule.events).isEmpty()
    }

    @Test
    fun `test that the resolved row shows the outcome and the day when the day is known`() {
        setContent(
            resolved = persistentListOf(
                solved(9, day = SyncCompletedDay.Yesterday),
                solved(10, day = SyncCompletedDay.Today),
            ),
        )

        val yesterday = fromId(sharedR.string.label_yesterday)
        val today = fromId(sharedR.string.search_dropdown_chip_filter_type_date_today)
        composeTestRule.onNodeWithText(
            fromId(sharedR.string.sync_progress_issue_resolved_line, OUTCOME, yesterday),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            fromId(sharedR.string.sync_progress_issue_resolved_line, OUTCOME, today),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the resolved row shows only the outcome when the day is unknown`() {
        setContent(resolved = persistentListOf(solved(9, day = null)))

        composeTestRule.onNodeWithText(OUTCOME, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that the resolved row shows only the day when the outcome is empty`() {
        setContent(
            resolved = persistentListOf(solved(9, day = SyncCompletedDay.Yesterday, outcome = "")),
        )

        composeTestRule.onNodeWithText(fromId(sharedR.string.label_yesterday), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rGB-w411dp-h891dp")
    fun `test that the resolved row shows the date when the issue was solved before yesterday`() {
        val day = SyncCompletedDay.Date(LocalDate.of(2025, 12, 22).toEpochDay())
        setContent(resolved = persistentListOf(solved(9, day = day)))

        composeTestRule.onNodeWithText("$OUTCOME · 22 Dec 2025", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that a needs attention row shows its folder path when the path is known`() {
        setContent(needsAttention = persistentListOf(stalled("issue-1", path = PATH)))

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ISSUE_ROW_PATH) and
                    hasAnyAncestor(hasTestTag(stalledIssueRowTag("issue-1"))),
            useUnmergedTree = true,
        ).assertTextEquals(PATH)
    }

    @Test
    fun `test that a needs attention row shows no path line when the path is empty`() {
        setContent(needsAttention = persistentListOf(stalled("issue-1", path = "")))

        composeTestRule.onAllNodes(hasTestTag(TEST_TAG_SYNC_ISSUE_ROW_PATH), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `test that a resolved row shows its folder path when the path is known`() {
        setContent(resolved = persistentListOf(solved(9, localPath = PATH)))

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ISSUE_ROW_PATH) and
                    hasAnyAncestor(hasTestTag(solvedIssueRowTag(9))),
            useUnmergedTree = true,
        ).assertTextEquals(PATH)
    }

    @Test
    fun `test that a resolved row shows its cloud folder path instead of the local path`() {
        setContent(
            resolved = persistentListOf(
                solved(9, localPath = "primary:SyncQA/SyncA", cloudFolderPath = PATH),
            ),
        )

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ISSUE_ROW_PATH) and
                    hasAnyAncestor(hasTestTag(solvedIssueRowTag(9))),
            useUnmergedTree = true,
        ).assertTextEquals(PATH)
    }

    private fun setContent(
        body: SyncItemIssuesBody = issuesBody,
        needsAttention: ImmutableList<StalledIssueUiItem> = persistentListOf(),
        resolved: ImmutableList<SolvedIssueUiItem> = persistentListOf(),
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncItemIssuesContent(
                    body = body,
                    needsAttention = needsAttention,
                    resolved = resolved,
                    onAction = { actions += it },
                )
            }
        }
    }

    private fun stalled(
        id: String,
        actions: List<StalledIssueResolutionAction> = listOf(
            StalledIssueResolutionAction(
                actionName = "Choose the local file",
                resolutionActionType = StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
            ),
        ),
        path: String = "",
    ) = StalledIssueUiItem(
        id = id,
        syncId = 1L,
        nodeIds = emptyList(),
        localPaths = emptyList(),
        issueType = StallIssueType.LocalAndRemoteChangedSinceLastSyncedStateUserMustChoose,
        conflictName = "Conflict $id",
        nodeNames = emptyList(),
        displayedName = "File $id.jpg",
        displayedPath = path,
        icon = IconPackR.drawable.ic_image_medium_solid,
        detailedInfo = StalledIssueDetailedInfo("", ""),
        actions = actions,
    )

    private fun solved(
        id: Int,
        day: SyncCompletedDay? = SyncCompletedDay.Today,
        outcome: String = OUTCOME,
        localPath: String = "",
        cloudFolderPath: String? = null,
    ) = SolvedIssueUiItem(
        nodeIds = emptyList(),
        nodeNames = listOf("Solved $id.jpg"),
        localPaths = listOf(localPath),
        resolutionExplanation = outcome,
        icon = IconPackR.drawable.ic_image_medium_solid,
        id = id,
        day = day,
        cloudFolderPath = cloudFolderPath,
    )

    @Test
    fun `test that the empty state scrolls when it does not fit`() {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                    SyncItemIssuesContent(
                        body = SyncItemIssuesBody.Empty,
                        needsAttention = persistentListOf(),
                        resolved = persistentListOf(),
                        onAction = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        val title = fromId(R.string.sync_stalled_issues_empty_message)

        composeTestRule.onNodeWithText(title).performScrollTo()
        composeTestRule.onNodeWithText(title).assertIsDisplayed()
    }

    private companion object {
        const val OUTCOME = "Rename all items"
        const val PATH = "/s1/deep1"
    }
}
