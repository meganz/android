package mega.privacy.android.shared.nodes.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class UnverifiedContactShareBannerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun `test that the banner shows the formatted folder name when the name has line breaks and bidi characters`() {
        composeTestRule.setContent {
            UnverifiedContactShareBanner(folderName = "My‮ folder\n\nfake text")
        }

        composeTestRule.onNodeWithText(
            context.getString(
                sharedR.string.incoming_shared_folder_contact_not_approved_alert_text,
                "“My folder fake text”",
            )
        ).assertIsDisplayed()
    }
}
