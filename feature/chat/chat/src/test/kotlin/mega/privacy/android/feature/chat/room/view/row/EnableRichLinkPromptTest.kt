package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.core.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.annotation.Config
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EnableRichLinkPromptTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onAlwaysAllowClick = mock<() -> Unit>()
    private val onNotNowClick = mock<() -> Unit>()
    private val onNeverClick = mock<() -> Unit>()

    private fun setPrompt(showsNeverButton: Boolean = true) {
        composeRule.setContent {
            AndroidTheme(isDark = false) {
                EnableRichLinkPrompt(
                    showsNeverButton = showsNeverButton,
                    onAlwaysAllowClick = onAlwaysAllowClick,
                    onNotNowClick = onNotNowClick,
                    onNeverClick = onNeverClick,
                )
            }
        }
    }

    @Test
    fun `test that the prompt shows the title, the description and the buttons`() {
        setPrompt()

        listOf(
            sharedR.string.title_enable_rich_links,
            sharedR.string.text_enable_rich_links,
            sharedR.string.button_always_rich_links,
            sharedR.string.button_not_now_rich_links,
            sharedR.string.button_never_rich_links,
        ).forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun `test that the never confirmation shows the yes and no buttons`() {
        setPrompt()

        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_NEVER_TAG).performClick()

        composeRule.onNodeWithText(sharedR.string.general_yes).assertIsDisplayed()
        composeRule.onNodeWithText(sharedR.string.general_no).assertIsDisplayed()
    }

    @Test
    fun `test that always allow invokes onAlwaysAllowClick`() {
        setPrompt()

        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_ALWAYS_TAG).performClick()

        verify(onAlwaysAllowClick).invoke()
    }

    @Test
    fun `test that not now invokes onNotNowClick`() {
        setPrompt()

        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_NOT_NOW_TAG).performClick()

        verify(onNotNowClick).invoke()
    }

    @Test
    fun `test that the never button is hidden when showsNeverButton is false`() {
        setPrompt(showsNeverButton = false)

        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_NEVER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that never asks for a confirmation before it invokes onNeverClick`() {
        setPrompt()

        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_NEVER_TAG).performClick()

        verifyNoInteractions(onNeverClick)
        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_ALWAYS_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_YES_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that yes in the never confirmation invokes onNeverClick`() {
        setPrompt()

        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_NEVER_TAG).performClick()
        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_YES_TAG).performClick()

        verify(onNeverClick).invoke()
    }

    @Test
    fun `test that no in the never confirmation invokes onNotNowClick`() {
        setPrompt()

        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_NEVER_TAG).performClick()
        composeRule.onNodeWithTag(ENABLE_RICH_LINK_PROMPT_NO_TAG).performClick()

        verify(onNotNowClick).invoke()
        verifyNoInteractions(onNeverClick)
    }
}
