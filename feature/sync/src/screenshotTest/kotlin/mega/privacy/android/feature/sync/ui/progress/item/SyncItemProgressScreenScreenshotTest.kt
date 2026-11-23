package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.banner.InlineInfoBanner
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import mega.privacy.android.feature.sync.ui.preview.CombinedThemeLargeFontPreviews
import mega.privacy.android.feature.sync.ui.preview.CombinedThemePhoneLandscapePreviews

class SyncItemProgressScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemProgressScreenLoading() {
        AndroidThemeForPreviews { Screen(loadingState) }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemProgressScreenBackupIssuesTab() {
        AndroidThemeForPreviews {
            Screen(
                SyncItemProgressUiState(
                    title = SyncItemTitle("Photos 2026", SyncType.TYPE_BACKUP),
                    selectedTab = SyncItemProgressTab.Issues,
                    issuesCount = 3,
                    activeBody = SyncProgressBody.UpToDate(false),
                ),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemProgressScreenResumeWithBanner() {
        AndroidThemeForPreviews {
            Screen(
                state = SyncItemProgressUiState(
                    title = SyncItemTitle("Assets", SyncType.TYPE_TWOWAY),
                    activeBody = SyncProgressBody.UpToDate(false),
                    pauseAction = SyncPauseAction.Resume,
                    selectedTab = SyncItemProgressTab.Completed,
                    banner = SyncProgressBanner.Offline,
                ),
                slots = SyncItemProgressSlots(
                    banner = { _, _, _, modifier ->
                        InlineInfoBanner(
                            body = "Banner slot",
                            showCancelButton = false,
                            modifier = modifier,
                        )
                    },
                ),
            )
        }
    }

    @PreviewTest
    @CombinedThemeLargeFontPreviews
    @Composable
    fun SyncItemProgressScreenLongNameLargeFont() {
        AndroidThemeForPreviews {
            Screen(
                SyncItemProgressUiState(
                    title = SyncItemTitle(
                        "Family photos and videos from the long summer holidays, 2026",
                        SyncType.TYPE_TWOWAY,
                    ),
                    activeBody = SyncProgressBody.UpToDate(false),
                    issuesCount = 12,
                ),
            )
        }
    }

    @PreviewTest
    @CombinedThemePhoneLandscapePreviews
    @Composable
    fun SyncItemProgressScreenLandscape() {
        AndroidThemeForPreviews { Screen(loadingState) }
    }

    @PreviewTest
    @CombinedThemePhoneLandscapePreviews
    @Composable
    fun SyncItemProgressScreenCompletedEmptyLandscapeWithBanner() {
        AndroidThemeForPreviews {
            Screen(
                state = emptyTabsWithBanner(SyncItemProgressTab.Completed),
                slots = emptyTabSlots,
            )
        }
    }

    @PreviewTest
    @CombinedThemePhoneLandscapePreviews
    @Composable
    fun SyncItemProgressScreenIssuesEmptyLandscapeWithBanner() {
        AndroidThemeForPreviews {
            Screen(
                state = emptyTabsWithBanner(SyncItemProgressTab.Issues),
                slots = emptyTabSlots,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemProgressMoreSheetRows() {
        AndroidThemeForPreviews {
            SyncItemProgressMoreSheetContent(onClearCompletedClick = {}, onSyncSettingsClick = {})
        }
    }

    @PreviewTest
    @CombinedThemeLargeFontPreviews
    @Composable
    fun SyncItemProgressMoreSheetRowsLargeFont() {
        AndroidThemeForPreviews {
            SyncItemProgressMoreSheetContent(onClearCompletedClick = {}, onSyncSettingsClick = {})
        }
    }

    @Composable
    private fun Screen(
        state: SyncItemProgressUiState,
        slots: SyncItemProgressSlots = SyncItemProgressSlots(),
    ) {
        SyncItemProgressScreen(uiState = state, onAction = {}, onNavigateUp = {}, slots = slots)
    }

    private val loadingState = SyncItemProgressUiState(
        title = SyncItemTitle("Assets", SyncType.TYPE_TWOWAY),
    )

    private fun emptyTabsWithBanner(tab: SyncItemProgressTab) = SyncItemProgressUiState(
        title = SyncItemTitle("Assets", SyncType.TYPE_TWOWAY),
        activeBody = SyncProgressBody.UpToDate(false),
        completedBody = SyncItemCompletedBody.Empty,
        issuesBody = SyncItemIssuesBody.Empty,
        pauseAction = SyncPauseAction.Resume,
        selectedTab = tab,
        banner = SyncProgressBanner.Offline,
    )

    private val emptyTabSlots = SyncItemProgressSlots(
        banner = { banner, pauseAction, onAction, modifier ->
            SyncItemProgressBanner(banner, pauseAction, onAction, modifier)
        },
        completed = { body, onAction, modifier -> SyncItemCompletedList(body, onAction, modifier) },
        issues = { body, onAction, modifier ->
            SyncItemIssuesContent(body, persistentListOf(), persistentListOf(), onAction, modifier)
        },
    )
}
