package mega.privacy.android.app.presentation.photos.albums.view

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.app.R
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CreateNewAlbumDialogTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(AnalyticsTestRule()).around(composeTestRule)

    private var confirmedName: String? = null

    private fun setContent() {
        composeTestRule.setContent {
            CreateNewAlbumDialog(
                titleResID = R.string.photos_album_creation_dialog_title,
                positiveButtonTextResID = sharedR.string.general_create_label,
                onDialogPositiveButtonClicked = { confirmedName = it },
            )
        }
    }

    private fun typeAlbumName(name: String) {
        composeTestRule.onNode(hasSetTextAction()).performTextInput(name)
    }

    @Test
    fun `test that create button is enabled when the album name is empty`() {
        setContent()

        composeTestRule.onNodeWithText(sharedR.string.general_create_label)
            .assertIsEnabled()
            .performClick()

        assertThat(confirmedName).isEmpty()
    }

    @Test
    fun `test that create button is disabled when the album name contains only spaces`() {
        setContent()

        typeAlbumName("     ")

        composeTestRule.onNodeWithText(sharedR.string.general_create_label)
            .assertIsNotEnabled()
            .performClick()
        assertThat(confirmedName).isNull()
    }

    @Test
    fun `test that create button is enabled when the album name contains text and spaces`() {
        setContent()

        typeAlbumName("  Trip  ")

        composeTestRule.onNodeWithText(sharedR.string.general_create_label)
            .assertIsEnabled()
            .performClick()
        assertThat(confirmedName).isEqualTo("  Trip  ")
    }
}
