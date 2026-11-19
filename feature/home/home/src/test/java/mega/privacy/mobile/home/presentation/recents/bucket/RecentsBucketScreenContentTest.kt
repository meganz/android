package mega.privacy.mobile.home.presentation.recents.bucket

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.mobile.home.presentation.recents.bucket.model.RecentsBucketUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecentsBucketScreenContentTest {

    @get:Rule
    var composeRule = createComposeRule()

    private fun setContent(uiState: RecentsBucketUiState) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsBucketScreenContent(
                    uiState = uiState,
                    listState = rememberLazyListState(),
                    selection = rememberNodeSelection<TypedNode>(items = uiState.items),
                    onItemClicked = {},
                    onMenuClick = {},
                    onLongClick = {},
                    contentPadding = PaddingValues(),
                )
            }
        }
    }

    private fun uiState(isOfflineMode: Boolean) = RecentsBucketUiState(
        isLoading = false,
        isOfflineMode = isOfflineMode,
        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        isSharedSource = false,
    )

    @Test
    fun `test that RecentsBucketScreenContent shows the offline empty state when the bucket is empty offline`() {
        setContent(uiState(isOfflineMode = true))

        composeRule.onNodeWithTag(RECENTS_BUCKET_OFFLINE_EMPTY_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that RecentsBucketScreenContent does not show the offline empty state when the bucket is empty online`() {
        setContent(uiState(isOfflineMode = false))

        composeRule.onNodeWithTag(RECENTS_BUCKET_OFFLINE_EMPTY_TEST_TAG).assertDoesNotExist()
    }
}
