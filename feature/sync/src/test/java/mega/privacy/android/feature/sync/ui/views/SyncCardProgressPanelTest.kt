package mega.privacy.android.feature.sync.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1980dp-xhdpi")
internal class SyncCardProgressPanelTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that the panel shows the items left and the speed`() {
        setPanel(
            SyncCardPanelUi.Progress(
                fraction = 0.42f,
                tone = SyncCardBarTone.Success,
                itemsLeft = 172,
                speedBytesPerSecond = 4_404_019L,
            )
        )

        val speed = fromId(sharedR.string.label_file_upload_speed_mega_byte, "4.2")
        composeTestRule.onNodeWithText(
            fromPluralId(sharedR.plurals.sync_card_panel_items_left_with_speed, 172, "172", speed)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the panel shows the items left without a speed`() {
        setPanel(
            SyncCardPanelUi.Progress(
                fraction = 0.08f,
                tone = SyncCardBarTone.Neutral,
                itemsLeft = 1_204,
                speedBytesPerSecond = null,
            )
        )

        composeTestRule.onNodeWithText(
            fromPluralId(sharedR.plurals.sync_card_panel_items_left, 1_204, "1,204")
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the panel shows one item left in the singular`() {
        setPanel(
            SyncCardPanelUi.Progress(
                fraction = 0.5f,
                tone = SyncCardBarTone.Success,
                itemsLeft = 1,
                speedBytesPerSecond = null,
            )
        )

        composeTestRule.onNodeWithText(
            fromPluralId(sharedR.plurals.sync_card_panel_items_left, 1, "1")
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the panel shows only the bar when no text applies`() {
        setPanel(
            SyncCardPanelUi.Progress(
                fraction = 0.42f,
                tone = SyncCardBarTone.Success,
                itemsLeft = null,
                speedBytesPerSecond = 1_000L,
            )
        )

        val panelText = composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL)
            .fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)
        assertThat(panelText.orEmpty()).isEmpty()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_BAR, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that the checking panel shows its text and an empty bar`() {
        setPanel(SyncCardPanelUi.Checking)

        composeTestRule.onNodeWithText(fromId(sharedR.string.sync_card_panel_checking))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_BAR, useUnmergedTree = true)
            .assertExists()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ProgressBarRangeInfo))
    }

    @Test
    fun `test that the review issues panel shows its text and no bar`() {
        setPanel(SyncCardPanelUi.ReviewIssues)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_REVIEW_ISSUES).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(sharedR.string.sync_card_panel_review_issues))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_BAR, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the upgrade panel shows its text and no bar`() {
        setPanel(SyncCardPanelUi.Upgrade)

        composeTestRule.onNodeWithText(fromId(sharedR.string.sync_card_panel_upgrade))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_BAR, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the progress bar reports its fraction to accessibility`() {
        setPanel(
            SyncCardPanelUi.Progress(
                fraction = 0.42f,
                tone = SyncCardBarTone.Success,
                itemsLeft = 172,
                speedBytesPerSecond = null,
            )
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_BAR, useUnmergedTree = true)
            .assertRangeInfoEquals(ProgressBarRangeInfo(current = 0.42f, range = 0f..1f))
    }

    @Test
    fun `test that clicking the panel invokes the callback once`() {
        var clicks = 0
        setPanel(SyncCardPanelUi.Checking, onClick = { clicks++ })

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `test that the panel is one button for accessibility`() {
        setPanel(SyncCardPanelUi.Upgrade)

        val config = composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .fetchSemanticsNode().config
        assertThat(config.getOrNull(SemanticsActions.OnClick)?.label)
            .isEqualTo(fromId(sharedR.string.sync_card_panel_open_description))
    }

    private fun setPanel(panel: SyncCardPanelUi, onClick: () -> Unit = {}) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncCardProgressPanel(panel = panel, onClick = onClick)
            }
        }
    }
}
