package mega.privacy.android.app.presentation.sessiontransfer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.sessiontransfer.model.SessionTransferLinkState
import mega.privacy.android.core.ui.test.fromId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionTransferTestBodyTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var createdTarget: String? = null
    private var copiedLink: String? = null
    private var openedLink: String? = null

    private fun setContent(state: SessionTransferLinkState) {
        composeRule.setContent {
            SessionTransferTestBody(
                state = state,
                onCreateLink = { createdTarget = it },
                onCopyLink = { copiedLink = it },
                onOpenLink = { openedLink = it },
            )
        }
    }

    @Test
    fun `test that create passes the typed target when the link is not loading`() {
        setContent(SessionTransferLinkState.Idle)

        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput(TARGET)
        composeRule.onNodeWithTag(TEST_TAG_CREATE).assertIsEnabled().performClick()

        assertThat(createdTarget).isEqualTo(TARGET)
    }

    @Test
    fun `test that create is disabled when the link is loading`() {
        setContent(SessionTransferLinkState.Loading)

        composeRule.onNodeWithTag(TEST_TAG_CREATE).assertIsNotEnabled()
    }

    @Test
    fun `test that the error text is shown when the link cannot be created`() {
        setContent(SessionTransferLinkState.Failed)

        composeRule.onNodeWithText(fromId(R.string.settings_qa_session_transfer_failed))
            .assertIsDisplayed()
    }

    @Test
    fun `test that copy and open pass the edited link when the link is ready`() {
        setContent(SessionTransferLinkState.Ready(LINK))

        composeRule.onAllNodes(hasSetTextAction())[1].performTextReplacement(EDITED_LINK)
        composeRule.onNodeWithTag(TEST_TAG_COPY).performClick()
        composeRule.onNodeWithTag(TEST_TAG_OPEN).performClick()

        assertThat(copiedLink).isEqualTo(EDITED_LINK)
        assertThat(openedLink).isEqualTo(EDITED_LINK)
    }

    private companion object {
        const val TARGET = "https://test.developers.mega.co.nz/d"
        const val LINK = "https://test.developers.mega.co.nz/#sitetransfer!fake!d"
        const val EDITED_LINK = "https://other.developers.mega.co.nz/#sitetransfer!fake!d"
    }
}
