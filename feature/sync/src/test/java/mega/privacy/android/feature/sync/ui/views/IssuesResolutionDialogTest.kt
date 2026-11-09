package mega.privacy.android.feature.sync.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionAction
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionActionType
import mega.privacy.android.icon.pack.R as IconPackR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class IssuesResolutionDialogTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that the sheet shows the folder path when the path is known`() {
        setSheet(nodePath = PATH)

        composeTestRule.onNodeWithTag(TEST_TAG_STALLED_ISSUE_CARD_TEXT_NODE_PATH)
            .assertExists()
            .assertTextEquals(PATH)
    }

    @Test
    fun `test that the sheet shows no path when the path is empty`() {
        setSheet(nodePath = "")

        composeTestRule.onNodeWithTag(TEST_TAG_STALLED_ISSUE_CARD_TEXT_NODE_PATH)
            .assertDoesNotExist()
    }

    private fun setSheet(nodePath: String) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                IssuesResolutionDialog(
                    icon = IconPackR.drawable.ic_folder_medium_solid,
                    conflictName = "Names would clash in the local folder",
                    nodeName = "Competitors documentation",
                    nodePath = nodePath,
                    actions = listOf(
                        StalledIssueResolutionAction(
                            actionName = "Merge folders",
                            resolutionActionType = StalledIssueResolutionActionType.MERGE_FOLDERS,
                        ),
                    ),
                    actionSelected = {},
                )
            }
        }
    }

    private companion object {
        const val PATH = "/s1/deep1/deep2"
    }
}
