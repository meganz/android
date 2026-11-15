package mega.privacy.android.feature.chat.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.feature.chat.giphy.view.GIPHY_VIEWER_LOADING_TAG
import mega.privacy.android.feature.chat.giphy.view.GIPHY_VIEWER_SEND_TAG
import mega.privacy.android.navigation.destination.GiphyViewerNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GiphyViewerEntryTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        giphyViewerScreen()
    }

    @Test
    fun `test that giphyViewerScreen loads the giphy when the source is on the MEGA Giphy endpoint`() {
        // The clock stays still so that the loader cannot finish before the assertion.
        composeRule.mainClock.autoAdvance = false
        setContent(GiphyViewerNavKey(src = "giphy://media/abc/200.webp", title = "title"))

        composeRule.onNodeWithTag(GIPHY_VIEWER_LOADING_TAG).assertExists()
    }

    @Test
    fun `test that giphyViewerScreen loads nothing when the source is not on the MEGA Giphy endpoint`() {
        composeRule.mainClock.autoAdvance = false
        setContent(GiphyViewerNavKey(src = "https://example.com/abc/200.webp", title = "title"))

        composeRule.onNodeWithTag(GIPHY_VIEWER_LOADING_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that giphyViewerScreen does not show the send button`() {
        setContent(GiphyViewerNavKey(src = "giphy://media/abc/200.webp"))

        composeRule.onNodeWithTag(GIPHY_VIEWER_SEND_TAG).assertDoesNotExist()
    }

    private fun setContent(key: NavKey) {
        val entry = underTest(key)
        composeRule.setContent { entry.Content() }
    }
}
