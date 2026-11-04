package mega.privacy.android.app.presentation.meeting.chat.view.message.meta

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.domain.entity.chat.Giphy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GiphyMessageViewTest {

    @get:Rule
    var composeTestRule = createComposeRule()

    @Test
    fun `test that GiphyMessageView renders when width is 0`() {
        setContent(width = 0, height = 200)
        composeTestRule.onRoot().assertExists()
    }

    @Test
    fun `test that GiphyMessageView renders when width is negative`() {
        setContent(width = -100, height = 200)
        composeTestRule.onRoot().assertExists()
    }

    @Test
    fun `test that GiphyMessageView renders when height is negative`() {
        setContent(width = 200, height = -100)
        composeTestRule.onRoot().assertExists()
    }

    @Test
    fun `test that GiphyMessageView renders when height is huge`() {
        setContent(width = 1, height = Int.MAX_VALUE)
        composeTestRule.onRoot().assertExists()
    }

    private fun setContent(width: Int, height: Int) {
        composeTestRule.setContent {
            GiphyMessageView(
                gifInfo = Giphy(
                    mp4Src = null,
                    webpSrc = null,
                    title = null,
                    mp4Size = 0,
                    webpSize = 0,
                    width = width,
                    height = height,
                ),
                autoPlay = false,
            )
        }
    }
}
