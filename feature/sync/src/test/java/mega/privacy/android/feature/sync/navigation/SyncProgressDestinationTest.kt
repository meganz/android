package mega.privacy.android.feature.sync.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.decorator.withScreenViewEvent
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedDay
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemSolvedIssuesUiState
import mega.privacy.android.feature.sync.ui.progress.item.SyncItemProgressViewModel
import mega.privacy.android.feature.sync.ui.progress.item.SyncItemSolvedIssuesViewModel
import mega.privacy.android.feature.sync.ui.progress.item.SyncTransferThumbnailViewModel
import mega.privacy.android.feature.sync.ui.progress.item.completedRowTestTag
import mega.privacy.android.feature.sync.ui.progress.item.syncItemProgressViewModelKey
import mega.privacy.android.feature.sync.ui.progress.item.syncItemSolvedIssuesViewModelKey
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.SyncStalledIssuesState
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.SyncStalledIssuesViewModel
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.syncStalledIssuesViewModelKey
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagResolver
import mega.privacy.android.navigation.contract.featureflag.LocalFeatureFlagResolver
import mega.privacy.android.navigation.contract.metadata.buildMetadata
import mega.privacy.android.navigation.contract.state.CompletedTransferActionsSheetSlot
import mega.privacy.android.navigation.contract.state.LocalCompletedTransferActionsSheet
import mega.privacy.mobile.analytics.event.SyncProgressScreenEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
internal class SyncProgressDestinationTest {

    private val composeTestRule = createComposeRule()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val navigationHandler = mock<NavigationHandler>()
    private val key = SyncProgressNavKey(syncId = 42L, initialTab = SyncProgressInitialTab.Issues)

    private var contentKey: SyncProgressNavKey? = null
    private var contentNavigator: SyncProgressNavigator? = null

    private val viewModelStoreOwner: ViewModelStoreOwner by lazy {
        val progressViewModel = mock<SyncItemProgressViewModel> {
            on { uiState } doReturn MutableStateFlow(
                SyncItemProgressUiState(
                    selectedTab = SyncItemProgressTab.Completed,
                    completedBody = SyncItemCompletedBody.Days(
                        persistentListOf(
                            SyncItemCompletedDay(
                                day = SyncCompletedDay.Today,
                                items = persistentListOf(
                                    SyncCompletedTransferUiModel(
                                        tag = ROW_TAG,
                                        fileName = "IMG_1.jpg",
                                        direction = SyncTransferDirection.Upload,
                                        location = "Camera",
                                        sizeBytes = 2_048L,
                                        finishedAtMillis = 1_760_538_420_000L,
                                        averageSpeed = 0L,
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            )
        }
        val stalledIssuesViewModel = mock<SyncStalledIssuesViewModel> {
            on { state } doReturn MutableStateFlow(SyncStalledIssuesState(emptyList()))
        }
        val solvedIssuesViewModel = mock<SyncItemSolvedIssuesViewModel> {
            on { uiState } doReturn MutableStateFlow<SyncItemSolvedIssuesUiState>(
                SyncItemSolvedIssuesUiState.Loading,
            )
        }
        val thumbnailViewModel = mock<SyncTransferThumbnailViewModel> {
            on { thumbnail(any()) } doReturn MutableStateFlow(null)
        }
        val store = mock<ViewModelStore> {
            on {
                get(argThat<String> {
                    contains(SyncTransferThumbnailViewModel::class.java.canonicalName.orEmpty())
                })
            } doReturn thumbnailViewModel
            on { get(syncItemProgressViewModelKey(key.syncId)) } doReturn progressViewModel
            on { get(checkNotNull(syncStalledIssuesViewModelKey(key.syncId))) } doReturn
                    stalledIssuesViewModel
            on { get(syncItemSolvedIssuesViewModelKey(key.syncId)) } doReturn solvedIssuesViewModel
        }
        mock<ViewModelStoreOwner> { on { viewModelStore } doReturn store }
    }

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        syncProgressScreen(
            navigationHandler = navigationHandler,
            openUpgradeAccountPage = {},
            content = { key, navigator ->
                contentKey = key
                contentNavigator = navigator
                Box(Modifier.fillMaxSize().testTag(CONTENT_TAG))
            },
        )
    }

    @Test
    fun `test that the entry shows the screen and keeps its key when the flag is on`() {
        setContent(isFlagEnabled = true)

        composeTestRule.onNodeWithTag(CONTENT_TAG).assertIsDisplayed()
        verify(navigationHandler, never()).remove(any())
        assertThat(contentKey).isEqualTo(key)
        checkNotNull(contentNavigator).closed()
        verify(navigationHandler).remove(key)
    }

    @Test
    fun `test that the entry removes its key and shows nothing when the flag is off`() {
        setContent(isFlagEnabled = false)

        composeTestRule.onNodeWithTag(CONTENT_TAG).assertDoesNotExist()
        verify(navigationHandler).remove(key)
        verifyNoMoreInteractions(navigationHandler)
    }

    @Test
    fun `test that the entry carries the screen view event`() {
        assertThat(underTest(key).metadata).containsAtLeastEntriesIn(
            buildMetadata { withScreenViewEvent(SyncProgressScreenEvent) },
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `test that the default content passes the navigation handler to the completed row actions`() {
        val shownNavigationHandlers = mutableListOf<NavigationHandler?>()
        val defaultContent: (NavKey) -> NavEntry<NavKey> = entryProvider {
            syncProgressScreen(navigationHandler = navigationHandler, openUpgradeAccountPage = {})
        }

        setContent(
            isFlagEnabled = true,
            entry = defaultContent(key),
            completedActionsSheet = { _, _, _, sheetNavigationHandler, _, _ ->
                shownNavigationHandlers.add(sheetNavigationHandler)
            },
        )
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag(completedRowTestTag(ROW_TAG))) and hasClickAction(),
            useUnmergedTree = true,
        ).performClick()
        composeTestRule.waitForIdle()

        assertThat(shownNavigationHandlers.distinct()).containsExactly(navigationHandler)
    }

    private fun setContent(
        isFlagEnabled: Boolean,
        entry: NavEntry<NavKey> = underTest(key),
        completedActionsSheet: CompletedTransferActionsSheetSlot = { _, _, _, _, _, _ -> },
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(
                    LocalFeatureFlagResolver provides FeatureFlagResolver { feature ->
                        feature == ApiFeatures.SyncProgress && isFlagEnabled
                    },
                    LocalViewModelStoreOwner provides viewModelStoreOwner,
                    LocalCompletedTransferActionsSheet provides completedActionsSheet,
                ) {
                    entry.Content()
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val CONTENT_TAG = "test:sync_progress_content"
        const val ROW_TAG = 5
    }
}
