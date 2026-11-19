package mega.privacy.android.feature.sync.ui.progress.item

import org.mockito.kotlin.whenever
import org.mockito.kotlin.any
import java.io.File
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionAction
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionActionType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.SolvedIssueUiItem
import mega.privacy.android.feature.sync.ui.model.StalledIssueDetailedInfo
import mega.privacy.android.feature.sync.ui.model.StalledIssueUiItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedDay
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssueTarget
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemSolvedIssuesUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import mega.privacy.android.feature.sync.ui.synclist.SyncListAction
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.SyncStalledIssuesState
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.SyncStalledIssuesViewModel
import mega.privacy.android.feature.transfers.components.TEST_TAG_COMPLETED_TRANSFER_ITEM
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.state.CompletedTransferActionsSheetSlot
import mega.privacy.android.navigation.contract.state.LocalCompletedTransferActionsSheet
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeast
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp")
internal class SyncItemProgressRouteTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val state = MutableStateFlow(SyncItemProgressUiState())
    private val viewModel = mock<SyncItemProgressViewModel> {
        on { this.uiState } doReturn state
    }
    private val stalledState = MutableStateFlow(SyncStalledIssuesState(emptyList()))
    private val stalledIssuesViewModel = mock<SyncStalledIssuesViewModel> {
        on { this.state } doReturn stalledState
    }
    private val solvedState =
        MutableStateFlow<SyncItemSolvedIssuesUiState>(SyncItemSolvedIssuesUiState.Loading)
    private val solvedIssuesViewModel = mock<SyncItemSolvedIssuesViewModel> {
        on { this.uiState } doReturn solvedState
    }
    private val thumbnailViewModel = mock<SyncTransferThumbnailViewModel> {
        on { thumbnail(any()) } doReturn MutableStateFlow(null)
    }

    @Test
    fun `test that the route shows the screen from the view model state`() {
        state.value = SyncItemProgressUiState(title = SyncItemTitle("Photos", SyncType.TYPE_BACKUP))

        setRoute()

        composeTestRule.onNodeWithText("Photos").assertIsDisplayed()
    }

    @Test
    fun `test that the route shows a new state when the view model state changes`() {
        state.value = SyncItemProgressUiState(title = SyncItemTitle("Photos", SyncType.TYPE_BACKUP))
        setRoute()

        state.value = SyncItemProgressUiState(title = SyncItemTitle("Music", SyncType.TYPE_TWOWAY))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Music").assertIsDisplayed()
    }

    @Test
    fun `test that the route selects the initial tab on the view model once when it first shows`() {
        setRoute(initialTab = SyncItemProgressTab.Issues)

        verify(viewModel, times(1)).handleAction(
            SyncItemProgressAction.SelectTab(SyncItemProgressTab.Issues),
        )
    }

    @Test
    fun `test that the route does not select the initial tab again when the state changes`() {
        setRoute(initialTab = SyncItemProgressTab.Issues)

        state.value = SyncItemProgressUiState(title = SyncItemTitle("Photos", SyncType.TYPE_BACKUP))
        composeTestRule.waitForIdle()

        assertThat(sentActions().filterIsInstance<SyncItemProgressAction.SelectTab>())
            .containsExactly(SyncItemProgressAction.SelectTab(SyncItemProgressTab.Issues))
    }

    @Test
    fun `test that the route sends a select tab action when a tab is selected`() {
        setRoute()

        composeTestRule.onNodeWithText(sharedR.string.transfers_section_tab_title_completed_transfers)
            .performClick()

        verify(viewModel).handleAction(
            SyncItemProgressAction.SelectTab(SyncItemProgressTab.Completed),
        )
    }

    @Test
    fun `test that the route invokes onNavigateUp when the back button is clicked`() {
        var calls = 0
        setRoute(onNavigateUp = { calls++ })

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON).performClick()

        assertThat(calls).isEqualTo(1)
    }

    @Test
    fun `test that an open issue event invokes onOpenIssue with its target and is consumed`() {
        val target = SyncItemIssueTarget(syncId = 42L, issueId = "issue-3")
        val targets = mutableListOf<SyncItemIssueTarget>()
        setRoute(onOpenIssue = { targets += it })

        state.value = SyncItemProgressUiState(openIssueEvent = triggered(target))
        composeTestRule.waitForIdle()

        assertThat(targets).containsExactly(target)
        verify(viewModel, times(1)).handleAction(SyncItemProgressAction.OpenIssueEventConsumed)
    }

    @Test
    fun `test that an open settings event invokes onOpenSettings and is consumed`() {
        var calls = 0
        setRoute(onOpenSettings = { calls++ })

        state.value = SyncItemProgressUiState(openSettingsEvent = triggered(42L))
        composeTestRule.waitForIdle()

        assertThat(calls).isEqualTo(1)
        verify(viewModel, times(1)).handleAction(SyncItemProgressAction.OpenSettingsEventConsumed)
    }

    @Test
    fun `test that an open upgrade event invokes onOpenUpgrade and is consumed`() {
        var calls = 0
        setRoute(onOpenUpgrade = { calls++ })

        state.value = SyncItemProgressUiState(openUpgradeEvent = triggered)
        composeTestRule.waitForIdle()

        assertThat(calls).isEqualTo(1)
        verify(viewModel, times(1)).handleAction(SyncItemProgressAction.OpenUpgradeEventConsumed)
    }

    @Test
    fun `test that a closed event invokes onClosed and is consumed`() {
        var calls = 0
        setRoute(onClosed = { calls++ })

        state.value = SyncItemProgressUiState(closedEvent = triggered)
        composeTestRule.waitForIdle()

        assertThat(calls).isEqualTo(1)
        verify(viewModel, times(1)).handleAction(SyncItemProgressAction.ClosedEventConsumed)
    }

    @Test
    fun `test that the route runs no callback and consumes no event when the state has no event`() {
        var calls = 0
        setRoute(
            onOpenIssue = { calls++ },
            onOpenSettings = { calls++ },
            onOpenUpgrade = { calls++ },
            onClosed = { calls++ },
        )

        assertThat(calls).isEqualTo(0)
        assertThat(sentActions()).containsExactly(
            SyncItemProgressAction.SelectTab(SyncItemProgressTab.Active),
        )
    }

    @Test
    fun `test that the route sends toggle pause when the banner resume link is clicked`() {
        state.value = SyncItemProgressUiState(
            banner = SyncProgressBanner.PausedByUser,
            pauseAction = SyncPauseAction.Resume,
        )
        setRoute()

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_BANNER_TAG).assertExists()
        composeTestRule.onNode(
            hasText(fromId(R.string.sync_card_run_sync)) and
                    hasAnyAncestor(hasTestTag(SYNC_ITEM_PROGRESS_BANNER_TAG)),
            useUnmergedTree = true,
        ).performClick()

        verify(viewModel).handleAction(SyncItemProgressAction.TogglePause)
    }

    @Test
    fun `test that the route shows the transfer rows of the active body in the list slot`() {
        state.value = SyncItemProgressUiState(
            activeBody = SyncProgressBody.Transfers(persistentListOf(activeRow(3))),
            inProgressCount = 1,
        )

        setRoute()

        composeTestRule.onNodeWithTag(syncActiveRowTag(3)).assertExists()
    }

    @Test
    fun `test that the route shows the preparing body in the state slot`() {
        state.value = SyncItemProgressUiState(activeBody = SyncProgressBody.Preparing(5))

        setRoute()

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_PREPARING).assertExists()
    }

    @Test
    fun `test that the route sends clear completed row with its tag when a completed row is swiped`() {
        state.value = SyncItemProgressUiState(
            selectedTab = SyncItemProgressTab.Completed,
            completedBody = SyncItemCompletedBody.Days(
                persistentListOf(
                    SyncItemCompletedDay(
                        day = SyncCompletedDay.Today,
                        items = persistentListOf(completedRow(5)),
                    ),
                ),
            ),
        )
        setRoute()

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_COMPLETED_TRANSFER_ITEM) and
                    hasAnyAncestor(hasTestTag(completedRowTestTag(5))),
            useUnmergedTree = true,
        ).performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        verify(viewModel).handleAction(SyncItemProgressAction.ClearCompletedRow(5))
    }

    @Test
    fun `test that the route fills the completed row actions with the clear action of the row`() {
        state.value = SyncItemProgressUiState(
            selectedTab = SyncItemProgressTab.Completed,
            completedBody = SyncItemCompletedBody.Days(
                persistentListOf(
                    SyncItemCompletedDay(
                        day = SyncCompletedDay.Today,
                        items = persistentListOf(completedRow(5)),
                    ),
                ),
            ),
        )
        val navigationHandler = mock<NavigationHandler>()
        val shownNavigationHandlers = mutableListOf<NavigationHandler?>()
        setRoute(
            completedActionsNavigationHandler = navigationHandler,
            completedActionsSheet = { _, _, _, sheetNavigationHandler, onClear, _ ->
                shownNavigationHandlers.add(sheetNavigationHandler)
                BasicText(
                    text = "Clear",
                    modifier = Modifier
                        .testTag(FAKE_SHEET_CLEAR_TAG)
                        .clickable { onClear() },
                )
            },
        )

        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag(completedRowTestTag(5))) and hasClickAction(),
            useUnmergedTree = true,
        ).performClick()
        composeTestRule.onNodeWithTag(FAKE_SHEET_CLEAR_TAG).performClick()

        verify(viewModel, times(1)).handleAction(SyncItemProgressAction.ClearCompletedRow(5))
        assertThat(shownNavigationHandlers.distinct()).containsExactly(navigationHandler)
    }

    @Test
    fun `test that the route gives the thumbnail of the node of a completed row to its actions sheet`() {
        val thumbnail = File("/data/thumbnails/IMG_5.jpg")
        whenever(thumbnailViewModel.thumbnail(NODE_HANDLE)) doReturn MutableStateFlow(thumbnail)
        state.value = SyncItemProgressUiState(
            selectedTab = SyncItemProgressTab.Completed,
            completedBody = SyncItemCompletedBody.Days(
                persistentListOf(
                    SyncItemCompletedDay(
                        day = SyncCompletedDay.Today,
                        items = persistentListOf(completedRow(5).copy(nodeHandle = NODE_HANDLE)),
                    ),
                ),
            ),
        )
        val shownPreviewUris = mutableListOf<Uri?>()
        setRoute(
            completedActionsSheet = { _, _, previewUri, _, _, _ ->
                shownPreviewUris.add(previewUri)
            },
        )

        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag(completedRowTestTag(5))) and hasClickAction(),
            useUnmergedTree = true,
        ).performClick()
        composeTestRule.waitForIdle()

        assertThat(shownPreviewUris.last()).isEqualTo(Uri.fromFile(thumbnail))
    }

    @Test
    fun `test that the route sends open issue with its id when a needs attention row is clicked`() {
        setIssuesState()
        setRoute()

        composeTestRule.onNodeWithTag(stalledIssueRowTag("a")).performClick()

        verify(viewModel).handleAction(SyncItemProgressAction.OpenIssue("a"))
    }

    @Test
    fun `test that the route sends clear solved issue with its id when a resolved row is swiped`() {
        setIssuesState()
        solvedState.value = SyncItemSolvedIssuesUiState.Data(persistentListOf(solvedIssue(9)))
        setRoute()

        composeTestRule.onNodeWithTag(solvedIssueRowTag(9), useUnmergedTree = true)
            .performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        verify(viewModel).handleAction(SyncItemProgressAction.ClearSolvedIssue(9))
    }

    @Test
    fun `test that the route shows a resolved issue message once and acknowledges it`() {
        state.value = SyncItemProgressUiState(selectedTab = SyncItemProgressTab.Completed)
        stalledState.value = SyncStalledIssuesState(
            stalledIssues = emptyList(),
            snackbarMessageContent = triggered(sharedR.string.sync_stalled_issue_resolved),
        )
        val hostState = SnackbarHostState()

        setRoute(snackbarHostState = hostState)

        assertThat(hostState.currentSnackbarData?.visuals?.message)
            .isEqualTo(composeTestRule.activity.getString(sharedR.string.sync_stalled_issue_resolved))
        verify(stalledIssuesViewModel, times(1)).handleAction(SyncListAction.SnackBarShown)
    }

    private fun setRoute(
        initialTab: SyncItemProgressTab = SyncItemProgressTab.Active,
        onNavigateUp: () -> Unit = {},
        onOpenIssue: (SyncItemIssueTarget) -> Unit = {},
        onOpenSettings: () -> Unit = {},
        onOpenUpgrade: () -> Unit = {},
        onClosed: () -> Unit = {},
        snackbarHostState: SnackbarHostState? = null,
        completedActionsSheet: CompletedTransferActionsSheetSlot = { _, _, _, _, _, _ -> },
        completedActionsNavigationHandler: NavigationHandler? = null,
    ) {
        composeTestRule.setContent {
            val route: @Composable () -> Unit = {
                AndroidThemeForPreviews {
                    CompositionLocalProvider(
                        LocalCompletedTransferActionsSheet provides completedActionsSheet,
                    ) {
                        SyncItemProgressRoute(
                            syncId = SYNC_ID,
                            initialTab = initialTab,
                            onNavigateUp = onNavigateUp,
                            onOpenIssue = onOpenIssue,
                            onOpenSettings = onOpenSettings,
                            onOpenUpgrade = onOpenUpgrade,
                            onClosed = onClosed,
                            completedActionsNavigationHandler = completedActionsNavigationHandler,
                            viewModel = viewModel,
                            stalledIssuesViewModel = stalledIssuesViewModel,
                            solvedIssuesViewModel = solvedIssuesViewModel,
                            thumbnailViewModel = thumbnailViewModel,
                        )
                    }
                }
            }
            if (snackbarHostState == null) {
                route()
            } else {
                CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                    route()
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun sentActions(): List<SyncItemProgressAction> {
        val captor = argumentCaptor<SyncItemProgressAction>()
        verify(viewModel, atLeast(0)).handleAction(captor.capture())
        return captor.allValues
    }

    private fun setIssuesState() {
        state.value = SyncItemProgressUiState(
            selectedTab = SyncItemProgressTab.Issues,
            issuesBody = SyncItemIssuesBody.Issues(persistentListOf(), persistentListOf()),
            issuesCount = 1,
        )
        stalledState.value = SyncStalledIssuesState(listOf(stalledIssue("a")))
    }

    private fun activeRow(tag: Int) = SyncActiveListItem.Row(
        SyncActiveTransferUiModel(
            tag = tag,
            fileName = "IMG_$tag.jpg",
            direction = SyncTransferDirection.Upload,
            status = SyncTransferStatus.Transferring,
            transferredBytes = 419_430L,
            totalBytes = 1_048_576L,
            progressPermille = 400,
            speed = 4_404_019L,
            etaSeconds = null,
            isOwnPause = false,
            isStorageOverQuota = false,
            isTransferOverQuota = false,
            hasIssues = false,
            lastErrorCode = null,
            isDraggable = true,
            band = 0,
        )
    )

    private fun completedRow(tag: Int) = SyncCompletedTransferUiModel(
        tag = tag,
        fileName = "IMG_$tag.jpg",
        direction = SyncTransferDirection.Upload,
        location = "Camera",
        sizeBytes = 2_048L,
        finishedAtMillis = FINISHED_AT_MILLIS,
        averageSpeed = 0L,
    )

    private fun stalledIssue(id: String) = StalledIssueUiItem(
        id = id,
        syncId = SYNC_ID,
        nodeIds = emptyList(),
        localPaths = emptyList(),
        issueType = StallIssueType.LocalAndRemoteChangedSinceLastSyncedStateUserMustChoose,
        conflictName = "Conflict $id",
        nodeNames = emptyList(),
        displayedName = "File $id.jpg",
        displayedPath = "",
        icon = IconPackR.drawable.ic_image_medium_solid,
        detailedInfo = StalledIssueDetailedInfo("", ""),
        actions = listOf(
            StalledIssueResolutionAction(
                actionName = "Choose the local file",
                resolutionActionType = StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
            ),
        ),
    )

    private fun solvedIssue(id: Int) = SolvedIssueUiItem(
        nodeIds = emptyList(),
        nodeNames = listOf("Solved $id.jpg"),
        localPaths = emptyList(),
        resolutionExplanation = "Rename all items",
        icon = IconPackR.drawable.ic_image_medium_solid,
        id = id,
        day = SyncCompletedDay.Today,
    )

    private companion object {
        const val SYNC_ID = 7L
        const val NODE_HANDLE = 50L
        const val FINISHED_AT_MILLIS = 1_760_538_420_000L
        const val NAVIGATION_ICON = "Navigation Icon"
        const val FAKE_SHEET_CLEAR_TAG = "sync_item_progress_route_test:sheet_clear"
    }
}
